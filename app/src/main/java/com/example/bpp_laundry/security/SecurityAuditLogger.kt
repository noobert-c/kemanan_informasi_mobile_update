package com.example.bpp_laundry.security

import android.util.Log

/**
 * Pencatat peristiwa keamanan sisi klien (tanpa mencatat token atau kata sandi).
 */
object SecurityAuditLogger {
    private const val TAG = "SecurityAudit"

    private fun maskIdentifier(raw: String): String {
        val clean = raw.trim()
        if (clean.length <= 4) return "***"
        return clean.take(2) + "***" + clean.takeLast(2)
    }

    fun logLoginFailed(identifier: String, reason: String) {
        Log.w(TAG, "LOGIN_FAILED | identifier=${maskIdentifier(identifier)} | reason=$reason")
    }

    fun logAccessDenied(endpoint: String, httpCode: Int, reason: String) {
        Log.w(TAG, "ACCESS_DENIED | status=$httpCode | endpoint=$endpoint | reason=$reason")
    }
}
