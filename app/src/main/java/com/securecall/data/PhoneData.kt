package com.securecall.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import android.telecom.TelecomManager

data class ContactItem(val name: String, val number: String, val starred: Boolean)
data class RecentItem(val name: String?, val number: String, val type: Int, val date: Long, val isNew: Boolean)

/** Read-only access to system contacts / call log. Nothing is copied, stored or uploaded. */
object PhoneData {

    fun has(ctx: Context, perm: String) =
        ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

    fun contacts(ctx: Context): List<ContactItem> {
        if (!has(ctx, Manifest.permission.READ_CONTACTS)) return emptyList()
        val out = mutableListOf<ContactItem>()
        val p = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val cols = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.STARRED
        )
        ctx.contentResolver.query(
            p, cols, null, null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC"
        )?.use { c ->
            while (c.moveToNext()) {
                out += ContactItem(c.getString(0) ?: "", c.getString(1) ?: "", c.getInt(2) == 1)
            }
        }
        return out.distinctBy { it.name to it.number.filter(Char::isDigit) }
    }

    fun recents(ctx: Context, limit: Int = 100): List<RecentItem> {
        if (!has(ctx, Manifest.permission.READ_CALL_LOG)) return emptyList()
        val out = mutableListOf<RecentItem>()
        val cols = arrayOf(
            CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE,
            CallLog.Calls.DATE, CallLog.Calls.NEW
        )
        ctx.contentResolver.query(
            CallLog.Calls.CONTENT_URI, cols, null, null, "${CallLog.Calls.DATE} DESC"
        )?.use { c ->
            while (c.moveToNext() && out.size < limit) {
                out += RecentItem(
                    name = c.getString(1),
                    number = c.getString(0) ?: "",
                    type = c.getInt(2),
                    date = c.getLong(3),
                    isNew = c.getInt(4) == 1
                )
            }
        }
        return out
    }

    fun missedCount(ctx: Context): Int {
        if (!has(ctx, Manifest.permission.READ_CALL_LOG)) return 0
        var n = 0
        ctx.contentResolver.query(
            CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls._ID),
            "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.NEW} = 1",
            arrayOf(CallLog.Calls.MISSED_TYPE.toString()), null
        )?.use { n = it.count }
        return n
    }

    fun lookupName(ctx: Context, number: String): String? {
        if (number.isBlank() || !has(ctx, Manifest.permission.READ_CONTACTS)) return null
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)
        )
        return ctx.contentResolver.query(
            uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null
        )?.use { if (it.moveToFirst()) it.getString(0) else null }
    }

    /** Places a call through Telecom. Emergency numbers are handled by the platform. */
    fun placeCall(ctx: Context, number: String): Boolean {
        val n = number.trim()
        if (n.isEmpty() || !has(ctx, Manifest.permission.CALL_PHONE)) return false
        return try {
            ctx.getSystemService(TelecomManager::class.java)
                .placeCall(Uri.fromParts("tel", n, null), Bundle())
            true
        } catch (e: SecurityException) {
            false
        }
    }
}
