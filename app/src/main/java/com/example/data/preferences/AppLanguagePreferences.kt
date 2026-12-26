package com.example.data.preferences

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/**
 * Lightweight local preference for InstaIndi's in-app EN / HI language toggle.
 */
object AppLanguagePreferences {
    private const val PREFS_NAME = "instaindi_language_prefs"
    private const val KEY_LANGUAGE_CODE = "app_language_code"

    const val LANG_EN = "en"
    const val LANG_HI = "hi"

    fun getLanguageCode(context: Context): String {
        val saved = runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LANGUAGE_CODE, null)
        }.getOrNull()
        if (saved == LANG_EN || saved == LANG_HI) return saved
        return if (Locale.getDefault().language.equals(LANG_HI, ignoreCase = true)) {
            LANG_HI
        } else {
            LANG_EN
        }
    }

    fun setLanguageCode(context: Context, languageCode: String) {
        val normalized = if (languageCode == LANG_HI) LANG_HI else LANG_EN
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LANGUAGE_CODE, normalized)
                .apply()
        }
    }

    fun toggle(context: Context): String {
        val next = if (getLanguageCode(context) == LANG_HI) LANG_EN else LANG_HI
        setLanguageCode(context, next)
        return next
    }
}

/**
 * Wraps the Compose hierarchy with a locale-configured [Context] while preserving
 * the outer Activity context chain via [ContextWrapper] so `stringResource(...)`
 * reflects the chosen EN / HI language immediately without losing Activity access.
 */
@Composable
fun ProvideAppLanguage(
    languageCode: String,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, languageCode) {
        val locale = Locale.forLanguageTag(languageCode)
        val config = Configuration(baseContext.resources.configuration).apply {
            setLocale(locale)
        }
        val configContext = baseContext.createConfigurationContext(config)
        object : ContextWrapper(baseContext) {
            override fun getResources() = configContext.resources
        }
    }
    CompositionLocalProvider(LocalContext provides localizedContext) {
        content()
    }
}
