package com.example.data.preferences

import android.content.Context

/**
 * Stores explicit user acceptance of InstaIndi's Privacy Policy, Terms of Use,
 * and Community Guidelines with a policy version so updates can re-prompt cleanly.
 */
object ConsentPreferences {
    private const val PREFS_NAME = "instaindi_consent_prefs"
    private const val KEY_ACCEPTED_VERSION = "privacy_consent_accepted_version"
    private const val KEY_ACCEPTED_AT_MS = "privacy_consent_accepted_at_ms"
    const val CURRENT_POLICY_VERSION = 1

    fun hasAcceptedCurrentPolicy(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_ACCEPTED_VERSION, 0) >= CURRENT_POLICY_VERSION
    }

    fun setAcceptedCurrentPolicy(context: Context, accepted: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (accepted) {
            prefs.edit()
                .putInt(KEY_ACCEPTED_VERSION, CURRENT_POLICY_VERSION)
                .putLong(KEY_ACCEPTED_AT_MS, System.currentTimeMillis())
                .apply()
        } else {
            prefs.edit()
                .remove(KEY_ACCEPTED_VERSION)
                .remove(KEY_ACCEPTED_AT_MS)
                .apply()
        }
    }

    fun getAcceptedTimestampMs(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_ACCEPTED_AT_MS, 0L)
    }
}
