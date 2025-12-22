package com.example.crm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class AutoSendService : LifecycleService() {

    private lateinit var policyStore: PolicyStore
    private lateinit var sendCounter: SendCounter
    private lateinit var messageGenerator: MessageGenerator
    private lateinit var contactRepository: ContactRepository

    private val supervisorJob = SupervisorJob()
    private val serviceScope: CoroutineScope by lazy { CoroutineScope(Dispatchers.IO + supervisorJob) }

    private var sendingJob: Job? = null
    private var currentStatus = "서비스가 중지되었습니다."

    // --- Public Holidays in South Korea (Fixed Dates) ---
    private val publicHolidays = setOf(
        "01-01", // New Year's Day
        "03-01", // Independence Movement Day
        "05-05", // Children's Day
        "06-06", // Memorial Day
        "08-15", // Liberation Day
        "10-03", // National Foundation Day
        "10-09", // Hangeul Day
        "12-25"  // Christmas Day
        // Note: Lunar New Year (Seollal) and Buddha's Birthday (Bucheonim Osin Nal) are lunar and change each year.
        // Adding them for the next few years would be a good improvement.
    )

    override fun onCreate() {
        super.onCreate()
        policyStore = PolicyStore(this)
        sendCounter = SendCounter(this)
        messageGenerator = MessageGenerator(policyStore)
        contactRepository = ContactRepository(this, policyStore)

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification(currentStatus))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> startSending()
            ACTION_STOP -> stopSending()
        }
        return START_STICKY
    }

    private fun startSending() {
        if (sendingJob?.isActive == true) return

        currentStatus = "자동 발송 시작됨. 정책 확인 중..."
        updateNotification(currentStatus)

        sendingJob = serviceScope.launch {
            val contacts = contactRepository.getContactsFromGroup("요소수_")
            if (contacts.isEmpty()) {
                currentStatus = "발송할 연락처가 없습니다. (그룹: 요소수_)"
                updateNotification(currentStatus)
                stopSelf()
                return@launch
            }
            var contactIndex = 0

            while (isActive) {
                val policy = policyStore.policyState.value
                val (dailyCount, monthlyCount) = sendCounter.getCounts()
                val now = Calendar.getInstance()

                val isWorkingDay = isNotWeekend(now, policy) && isNotPublicHoliday(now)
                val isTimeToSend = isWithinTimeWindow(now, policy) && isWorkingDay
                val isUnderLimit = dailyCount < policy.dailySendLimit && monthlyCount < policy.monthlySendLimit

                if (isTimeToSend && isUnderLimit) {
                    val smsSender = SmsSenderFactory.create(this@AutoSendService)
                    val contact = contacts[contactIndex % contacts.size]
                    val message = messageGenerator.generateMessage(contact.name)

                    smsSender.sendMessage(contact.phoneNumber, message)
                    sendCounter.incrementAndGetCounts()
                    contactIndex++

                    val nextDelayMinutes = calculateNextDelay(policy)
                    currentStatus = "${dailyCount + 1}번째 발송 완료. 다음 발송까지 약 ${nextDelayMinutes}분..."
                    updateNotification(currentStatus)

                    delay(TimeUnit.MINUTES.toMillis(nextDelayMinutes))
                } else {
                    currentStatus = getWaitingMessage(now, policy, dailyCount, monthlyCount)
                    updateNotification(currentStatus)
                    delay(TimeUnit.MINUTES.toMillis(5))
                }
            }
        }
    }

    private fun stopSending() {
        currentStatus = "자동 발송이 중지되었습니다."
        updateNotification(currentStatus)
        supervisorJob.cancelChildren()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun isWithinTimeWindow(cal: Calendar, policy: Policy): Boolean {
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return hour >= policy.startHour && hour < policy.endHour
    }

    private fun isNotWeekend(cal: Calendar, policy: Policy): Boolean {
        if (!policy.isWeekendSendDisabled) return true
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        return dayOfWeek != Calendar.SATURDAY && dayOfWeek != Calendar.SUNDAY
    }

    private fun isNotPublicHoliday(cal: Calendar): Boolean {
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val dateString = String.format("%02d-%02d", month, day)
        return !publicHolidays.contains(dateString)
    }

    private fun calculateNextDelay(policy: Policy): Long {
        val totalMinutesInDay = (policy.endHour - policy.startHour) * 60
        if (policy.dailySendLimit <= 0) return totalMinutesInDay.toLong()
        val averageInterval = totalMinutesInDay.toDouble() / policy.dailySendLimit
        val jitter = averageInterval * 0.6 * (Random.nextDouble() - 0.5)
        val nextDelay = (averageInterval + jitter).toLong()
        return maxOf(1, nextDelay)
    }

    private fun getWaitingMessage(cal: Calendar, policy: Policy, daily: Int, monthly: Int): String {
        return when {
            daily >= policy.dailySendLimit -> "일일 발송량(${policy.dailySendLimit}개) 도달. 내일 재개합니다."
            monthly >= policy.monthlySendLimit -> "월간 발송량(${policy.monthlySendLimit}개) 도달. 다음 달에 재개합니다."
            !isWithinTimeWindow(cal, policy) -> "발송 시간( ${policy.startHour}시 - ${policy.endHour}시)이 아님. 대기 중..."
            !isNotWeekend(cal, policy) -> "주말 발송 금지. 월요일에 재개합니다."
            !isNotPublicHoliday(cal) -> "공휴일 발송 금지. 다음 영업일에 재개합니다."
            else -> "알 수 없는 이유로 대기 중..."
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "CRM 자동 발송 서비스", NotificationManager.IMPORTANCE_LOW)
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(text: String) {
        val notification = createNotification(text)
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun createNotification(text: String): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, 
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("(주)빅디퍼 CRM 서비스")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_foreground) 
            .setContentIntent(pendingIntent)
            .setOnlyAlertOnce(true)
            .build()
    }

    override fun onDestroy() {
        supervisorJob.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.crm.ACTION_START"
        const val ACTION_STOP = "com.example.crm.ACTION_STOP"
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "CrmAutoSendServiceChannel"
    }
}
