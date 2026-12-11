package com.example.data.local

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DeviceMissedCall(
    val callLogId: Long,
    val phoneNumber: String,
    val callerName: String?,
    val missedAtMillis: Long,
)

class CallLogSyncHelper(private val context: Context) {

    fun hasCallLogPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

    suspend fun fetchRecentMissedCalls(limit: Int = 25): List<DeviceMissedCall> =
        withContext(Dispatchers.IO) {
            if (!hasCallLogPermission()) return@withContext emptyList()

            val results = mutableListOf<DeviceMissedCall>()
            val projection = arrayOf(
                CallLog.Calls._ID,
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.DATE,
                CallLog.Calls.TYPE,
            )
            val selection = "${CallLog.Calls.TYPE} = ?"
            val selectionArgs = arrayOf(CallLog.Calls.MISSED_TYPE.toString())
            val sortOrder = "${CallLog.Calls.DATE} DESC"

            try {
                context.contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    sortOrder
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndex(CallLog.Calls._ID)
                    val numCol = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                    val nameCol = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                    val dateCol = cursor.getColumnIndex(CallLog.Calls.DATE)

                    while (cursor.moveToNext() && results.size < limit) {
                        val id = if (idCol >= 0) cursor.getLong(idCol) else continue
                        val rawNumber = if (numCol >= 0) cursor.getString(numCol).orEmpty() else ""
                        val number = rawNumber.ifBlank { "Private / Unknown" }
                        val cachedName = if (nameCol >= 0) cursor.getString(nameCol) else null
                        val date = if (dateCol >= 0) cursor.getLong(dateCol) else System.currentTimeMillis()
                        val resolvedName = cachedName?.takeIf { it.isNotBlank() }
                            ?: lookupContactName(number)

                        results.add(
                            DeviceMissedCall(
                                callLogId = id,
                                phoneNumber = number,
                                callerName = resolvedName,
                                missedAtMillis = date,
                            )
                        )
                    }
                }
            } catch (e: SecurityException) {
                Log.w("CallLogSyncHelper", "Missing READ_CALL_LOG permission", e)
            } catch (e: Exception) {
                Log.e("CallLogSyncHelper", "Failed querying call log", e)
            }

            results
        }

    fun lookupContactName(phoneNumber: String): String? {
        if (!hasContactsPermission() || phoneNumber.isBlank() || phoneNumber == "Private / Unknown") {
            return null
        }
        return try {
            val lookupUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            context.contentResolver.query(
                lookupUri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            Log.w("CallLogSyncHelper", "Contact lookup failed", e)
            null
        }
    }
}
