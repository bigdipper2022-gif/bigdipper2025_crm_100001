package com.example.crm

import android.content.ContentResolver
import android.content.Context
import android.provider.ContactsContract
import android.util.Log

class ContactRepository(private val context: Context, private val policyStore: PolicyStore) {

    fun getContactsFromGroup(groupNamePrefix: String): List<Contact> {
        val contentResolver: ContentResolver = context.contentResolver
        val groupId = findGroupId(contentResolver, groupNamePrefix)
        if (groupId == null) {
            Log.w("ContactRepository", "'${groupNamePrefix}'로 시작하는 그룹을 찾을 수 없습니다.")
            return emptyList()
        }

        val contacts = mutableListOf<Contact>()
        val blacklist = policyStore.policyState.value.blacklist.map { normalizePhoneNumber(it) }
        val seenNumbers = mutableSetOf<String>()

        val cursor = contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.GroupMembership.CONTACT_ID,
                ContactsContract.Data.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            "${ContactsContract.CommonDataKinds.GroupMembership.GROUP_ROW_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
            arrayOf(groupId, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE),
            ContactsContract.Data.DISPLAY_NAME + " ASC"
        )

        cursor?.use {
            val idIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.GroupMembership.CONTACT_ID)
            val nameIndex = it.getColumnIndex(ContactsContract.Data.DISPLAY_NAME)
            val numberIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

            while (it.moveToNext()) {
                val name = it.getString(nameIndex)
                val rawNumber = it.getString(numberIndex)
                val normalizedNumber = normalizePhoneNumber(rawNumber)

                if (normalizedNumber.isNotBlank() && !seenNumbers.contains(normalizedNumber) && !blacklist.contains(normalizedNumber)) {
                    contacts.add(Contact(name, normalizedNumber))
                    seenNumbers.add(normalizedNumber)
                }
            }
        }

        Log.i("ContactRepository", "그룹에서 ${contacts.size}개의 연락처를 로드했습니다.")
        return contacts
    }

    private fun findGroupId(contentResolver: ContentResolver, groupNamePrefix: String): String? {
        val cursor = contentResolver.query(
            ContactsContract.Groups.CONTENT_URI,
            arrayOf(ContactsContract.Groups._ID, ContactsContract.Groups.TITLE),
            "${ContactsContract.Groups.TITLE} LIKE ?",
            arrayOf("$groupNamePrefix%"),
            null
        )

        cursor?.use {
            if (it.moveToFirst()) {
                val idIndex = it.getColumnIndex(ContactsContract.Groups._ID)
                val groupId = it.getString(idIndex)
                val groupName = it.getString(it.getColumnIndex(ContactsContract.Groups.TITLE))
                Log.i("ContactRepository", "'${groupNamePrefix}' 검색 -> '${groupName}' 그룹(ID: $groupId)을 찾았습니다.")
                return groupId
            }
        }
        return null
    }

    private fun normalizePhoneNumber(phone: String): String {
        return phone.replace(Regex("[^0-9]"), "")
    }
}
