package com.example.util

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val isRtl: Boolean
) {
    ARABIC("ar", "العربية", true),
    ENGLISH("en", "English", false),
    FRENCH("fr", "Français", false),
    SPANISH("es", "Español", false),
    GERMAN("de", "Deutsch", false),
    TURKISH("tr", "Türkçe", false),
    PORTUGUESE("pt", "Português", false),
    RUSSIAN("ru", "Русский", false),
    JAPANESE("ja", "日本語", false),
    CHINESE("zh", "中文", false);

    val layoutDirection: LayoutDirection
        get() = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    companion object {
        fun fromCode(code: String?): AppLanguage? {
            if (code.isNullOrBlank()) return null
            val normalized = code.lowercase().substringBefore('-').substringBefore('_')
            return entries.firstOrNull { it.code == normalized }
        }
    }
}

object LocaleHelper {
    private const val SYNC_PREFS_NAME = "pulse_locale_sync"
    private const val KEY_LANGUAGE_CODE = "language_code"

    fun detectDeviceDefaultLanguage(): AppLanguage {
        val systemLocale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Resources.getSystem().configuration.locales.get(0)
        } else {
            @Suppress("DEPRECATION")
            Resources.getSystem().configuration.locale
        }
        return AppLanguage.fromCode(systemLocale?.language) ?: AppLanguage.ENGLISH
    }

    fun getSavedLanguageSync(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(SYNC_PREFS_NAME, Context.MODE_PRIVATE)
        val savedCode = prefs.getString(KEY_LANGUAGE_CODE, null)
        return AppLanguage.fromCode(savedCode) ?: detectDeviceDefaultLanguage()
    }

    fun saveLanguageSync(context: Context, language: AppLanguage) {
        context.getSharedPreferences(SYNC_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE_CODE, language.code)
            .apply()
        Locale.setDefault(Locale(language.code))
    }

    fun localizedConfiguration(baseConfig: Configuration, language: AppLanguage): Configuration {
        val locale = Locale(language.code)
        Locale.setDefault(locale)
        return Configuration(baseConfig).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
    }

    fun applyLocaleToContext(base: Context, language: AppLanguage): Context {
        val config = localizedConfiguration(base.resources.configuration, language)
        return base.createConfigurationContext(config)
    }

    @Suppress("DEPRECATION")
    fun updateResourcesLocale(context: Context, language: AppLanguage) {
        val config = localizedConfiguration(context.resources.configuration, language)
        context.resources.updateConfiguration(config, context.resources.displayMetrics)
    }
}
