package com.example.crm.data

import android.content.ContentResolver
import android.content.Context
import android.provider.ContactsContract
import android.util.Log
import com.example.crm.data.model.Contact

data class ContactGroup(val id: String, val title: String)

class ContactRepository(private val context: Context, private val policyStore: PolicyStore) {

    private val contentResolver: ContentResolver = context.contentResolver

    suspend fun getContactGroups(prefix: String): List<ContactGroup> {
        val groups = mutableListOf<ContactGroup>()
        val cursor = contentResolver.query(
            ContactsContract.Groups.CONTENT_URI,
            arrayOf(ContactsContract.Groups._ID, ContactsContract.Groups.TITLE),
            "${ContactsContract.Groups.TITLE} LIKE ?",
            arrayOf("$prefix%"),
            ContactsContract.Groups.TITLE + " ASC"
        )

        cursor?.use {
            val idIndex = it.getColumnIndex(ContactsContract.Groups._ID)
            val titleIndex = it.getColumnIndex(ContactsContract.Groups.TITLE)
            while (it.moveToNext()) {
                val id = it.getString(idIndex)
                val title = it.getString(titleIndex)
                if (title.matches(Regex("^${prefix}_\\d+$"))) {
                    groups.add(ContactGroup(id, title))
                }
            }
        }
        Log.i(TAG, "'$prefix' 패턴과 일치하는 그룹 ${groups.size}개를 찾았습니다.")
        return groups
    }

    suspend fun getContactsFromGroup(groupId: String): List<Contact> {
        val contacts = mutableListOf<Contact>()
        val blackCustomers =
            policyStore.policyState.value.blackCustomers.map { normalizePhoneNumber(it) }
        val seenNumbers = mutableSetOf<String>()

        val cursor = contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(
                ContactsContract.Data.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            "${ContactsContract.CommonDataKinds.GroupMembership.GROUP_ROW_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
            arrayOf(groupId, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE),
            ContactsContract.Data.DISPLAY_NAME + " ASC"
        )

        cursor?.use {
            val nameIndex = it.getColumnIndex(ContactsContract.Data.DISPLAY_NAME)
            val numberIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

            while (it.moveToNext()) {
                val name = it.getString(nameIndex)
                val rawNumber = it.getString(numberIndex) ?: continue
                val normalizedNumber = normalizePhoneNumber(rawNumber)

                if (normalizedNumber.isNotBlank() && !seenNumbers.contains(normalizedNumber) && !blackCustomers.contains(
                        normalizedNumber
                    )
                ) {
                    contacts.add(Contact(name, normalizedNumber))
                    seenNumbers.add(normalizedNumber)
                }
            }
        }
        Log.i(TAG, "그룹(ID: $groupId)에서 고유 연락처 ${contacts.size}개를 로드했습니다.")
        return contacts
    }

    private fun normalizePhoneNumber(phone: String): String {
        return phone.replace(Regex("[^0-9]"), "")
    }

    companion object {
        private const val TAG = "ContactRepository"
    }
}
