package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class AppLanguageOption(
    val tag: String,
    val label: String,
    val shortCode: String
)

private class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}

object AppLanguageManager {
    private const val PREFS_NAME = "youvideo_prefs"
    private const val KEY_LANGUAGE = "app_language_tag"

    const val LANG_PT_BR = "pt-BR"
    const val LANG_EN = "en"
    const val LANG_ES = "es"

    val supportedLanguages = listOf(
        AppLanguageOption(LANG_PT_BR, "Português", "PT"),
        AppLanguageOption(LANG_EN, "English", "EN"),
        AppLanguageOption(LANG_ES, "Español", "ES")
    )

    private val _currentLanguageTag = MutableStateFlow(LANG_PT_BR)
    val currentLanguageTag: StateFlow<String> = _currentLanguageTag.asStateFlow()

    fun initialize(context: Context) {
        _currentLanguageTag.value = getSavedLanguage(context)
    }

    fun getSavedLanguage(context: Context): String {
        return runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val saved = prefs.getString(KEY_LANGUAGE, LANG_PT_BR)
            if (saved in supportedLanguages.map { it.tag }) saved ?: LANG_PT_BR else LANG_PT_BR
        }.getOrDefault(LANG_PT_BR)
    }

    fun setLanguage(context: Context, languageTag: String) {
        val valid = if (languageTag in supportedLanguages.map { it.tag }) languageTag else LANG_PT_BR
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LANGUAGE, valid)
                .apply()
        }
        _currentLanguageTag.value = valid
    }

    fun createLocalizedContext(base: Context, languageTag: String): Context {
        return runCatching {
            val locale = Locale.forLanguageTag(languageTag)
            val config = Configuration(base.resources.configuration).apply {
                setLocale(locale)
            }
            val localizedResources = base.createConfigurationContext(config).resources
            LocalizedContextWrapper(base, localizedResources)
        }.getOrDefault(base)
    }

    fun createLocalizedConfiguration(base: Context, languageTag: String): Configuration {
        val locale = Locale.forLanguageTag(languageTag)
        return Configuration(base.resources.configuration).apply {
            setLocale(locale)
        }
    }

    tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
