package com.example.crm.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.example.crm.data.AppDatabase
import com.example.crm.data.ContactRepository
import com.example.crm.data.KoreanHolidays
import com.example.crm.data.PolicyStore
import com.example.crm.data.SendCounter
import com.example.crm.data.model.Contact
import com.example.crm.data.model.SentMessageLog
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class AutoSendService : LifecycleService() {

    private lateinit var db: AppDatabase
    private lateinit var contactRepo: ContactRepository
    private lateinit var policyStore: PolicyStore
    private lateinit var sendCounter: SendCounter
    private lateinit var messageGenerator: MessageGenerator
    private lateinit var smsSender: SmsSender
    private val alarmManager by lazy { getSystemService(ALARM_SERVICE) as AlarmManager }

    override fun onCreate() {
        super.onCreate()
        db = AppDatabase.getDatabase(this)
        policyStore = PolicyStore(this)
        contactRepo = ContactRepository(this, policyStore)
        sendCounter = SendCounter(this)
        messageGenerator = MessageGenerator(policyStore, db.sentMessageLogDao())
        smsSender = SmsSenderFactory.create(this)
        createNotificationChannel()
        startForegroundWithNotification("서비스 대기 중")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        if (intent?.action == null) {
            if (policyStore.policyState.value.isServiceRunning) {
                Log.w(TAG, "OS에 의해 재시작됨. 자동 발송을 재개합니다.")
                scheduleNextWork(5000)
            }
            return START_STICKY
        }

        when (intent.action) {
            ACTION_START -> {
                Log.i(TAG, "자동 발송 서비스 시작 명령 수신")
                policyStore.saveServiceRunningState(true)
                startForegroundWithNotification("다음 발송 예약 중...")
                scheduleNextWork(5000)
            }

            ACTION_STOP -> {
                Log.i(TAG, "자동 발송 서비스 중지 명령 수신")
                policyStore.saveServiceRunningState(false)
                cancelNextWork()
                stopSelf()
            }

            ACTION_DO_WORK -> {
                lifecycleScope.launch {
                    doWork()
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.w(
            TAG,
            "AutoSendService가 종료되었습니다. isServiceRunning: ${policyStore.policyState.value.isServiceRunning}"
        )
    }

    private suspend fun doWork() {
        if (!isWorkTime(Calendar.getInstance())) {
            Log.i(TAG, "발송 가능한 시간이 아닙니다. 다음 근무일까지 대기합니다.")
            scheduleNextWork(getMillisUntilNextWorkDay())
            return
        }

        val (dailyCount, monthlyCount) = sendCounter.getCounts()
        val policy = policyStore.policyState.value
        if (dailyCount >= policy.dailySendLimit || monthlyCount >= policy.monthlySendLimit) {
            Log.w(TAG, "일일 또는 월간 발송 제한에 도달했습니다.")
            scheduleNextWork(getMillisUntilNextWorkDay())
            return
        }

        startForegroundWithNotification("다음 대상 검색 중...")
        val (targetContact, groupIndex, customerIndex) = findNextTarget()

        if (targetContact == null) {
            Log.w(TAG, "모든 그룹을 확인했지만 발송할 대상을 찾지 못했습니다. 1시간 후 다시 시도합니다.")
            scheduleNextWork(ONE_HOUR_IN_MILLIS)
            return
        }

        val generationResult = messageGenerator.generateMessage(targetContact)
        if (generationResult == null) {
            Log.e(TAG, "메시지 생성 실패. 대상: ${targetContact.name}")
            scheduleNextWork(MIN_INTERVAL_IN_MILLIS)
            return
        }

        val (message, templateId) = generationResult

        startForegroundWithNotification("${targetContact.name}님에게 문자 발송 중...")
        smsSender.sendMessage(targetContact.phoneNumber, message)
        sendCounter.incrementAndGetCounts()

        val log = SentMessageLog(
            phoneNumber = targetContact.phoneNumber,
            contactName = targetContact.name,
            message = message,
            templateId = templateId,
            sentAt = Date()
        )
        db.sentMessageLogDao().insert(log)
        policyStore.saveLastSentPosition(groupIndex, customerIndex)

        Log.i(TAG, "${targetContact.name}님에게 문자 발송 완료 (템플릿: $templateId). 다음 발송을 예약합니다.")

        val delay = Random.nextLong(MIN_INTERVAL_IN_MILLIS, MAX_INTERVAL_IN_MILLIS)
        scheduleNextWork(delay)
    }

    private suspend fun findNextTarget(): Triple<Contact?, Int, Int> {
        val contactGroups = contactRepo.getContactGroups("요소수_")
        if (contactGroups.isEmpty()) return Triple(null, 0, -1)

        val policy = policyStore.policyState.value
        val baseGroupIndex =
            (policy.lastSentGroupIndex + policy.startGroupIndexOffset) % if (contactGroups.isNotEmpty()) contactGroups.size else 1
        var nextCustomerIndex = policy.lastSentCustomerIndexInGroup + 1

        for (i in 0 until contactGroups.size) {
            val currentGroupIndex = (baseGroupIndex + i) % contactGroups.size
            val group = contactGroups[currentGroupIndex]
            val contactsInGroup = contactRepo.getContactsFromGroup(group.id)

            for (j in nextCustomerIndex until contactsInGroup.size) {
                val contact = contactsInGroup[j]
                if (isEligibleForSending(contact)) {
                    return Triple(contact, currentGroupIndex, j)
                }
            }
            nextCustomerIndex = 0
        }

        return Triple(null, baseGroupIndex, -1)
    }

    private suspend fun isEligibleForSending(contact: Contact): Boolean {
        val fourteenDaysAgo = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -14) }.time
        val recentLog =
            db.sentMessageLogDao().getLatestLogForPhoneNumber(contact.phoneNumber, fourteenDaysAgo)
        return recentLog == null
    }

    private fun getMillisUntilNextWorkDay(): Long {
        val now = Calendar.getInstance()
        val nextDay = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, policyStore.policyState.value.startHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }

        while (!isWorkTime(nextDay)) {
            nextDay.add(Calendar.DAY_OF_YEAR, 1)
        }

        return nextDay.timeInMillis - now.timeInMillis
    }

    private fun isWorkTime(cal: Calendar): Boolean {
        val policy = policyStore.policyState.value
        if (cal.get(Calendar.HOUR_OF_DAY) !in policy.startHour until policy.endHour) return false
        if (policy.isWeekendSendDisabled) {
            val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            if (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY) return false
        }
        return !KoreanHolidays.isHoliday(cal)
    }

    private fun scheduleNextWork(delayMillis: Long) {
        val intent = Intent(this, AutoSendService::class.java).apply { action = ACTION_DO_WORK }
        val pendingIntent = PendingIntent.getService(
            this, PENDING_INTENT_ID, intent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_UPDATE_CURRENT
        )

        val triggerAtMillis = SystemClock.elapsedRealtime() + delayMillis
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            triggerAtMillis,
            pendingIntent
        )

        val triggerTime = Date(System.currentTimeMillis() + delayMillis)
        val formattedTime = timeFormat.format(triggerTime)
        Log.i(TAG, "다음 작업 예약 완료: $formattedTime")
        startForegroundWithNotification("다음 발송 예정: $formattedTime")
    }

    private fun cancelNextWork() {
        val intent = Intent(this, AutoSendService::class.java).apply { action = ACTION_DO_WORK }
        val pendingIntent = PendingIntent.getService(
            this,
            PENDING_INTENT_ID,
            intent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE else PendingIntent.FLAG_NO_CREATE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun startForegroundWithNotification(contentText: String) {
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("(주)빅디퍼 CRM")
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel =
                NotificationChannel(CHANNEL_ID, "자동 발송 서비스", NotificationManager.IMPORTANCE_DEFAULT)
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val TAG = "AutoSendService"
        const val ACTION_START = "com.example.crm.service.ACTION_START"
        const val ACTION_STOP = "com.example.crm.service.ACTION_STOP"
        const val ACTION_DO_WORK = "com.example.crm.service.ACTION_DO_WORK"
        private const val CHANNEL_ID = "auto_send_service_channel"
        private const val NOTIFICATION_ID = 1
        private const val PENDING_INTENT_ID = 1001
        private const val ONE_HOUR_IN_MILLIS = 3600_000L
        private const val MIN_INTERVAL_IN_MILLIS = 300_000L // 5분
        private const val MAX_INTERVAL_IN_MILLIS = 900_000L // 15분
        private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    }
}
