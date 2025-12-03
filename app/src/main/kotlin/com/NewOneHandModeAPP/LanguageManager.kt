package com.NewOneHandModeAPP

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import java.util.Locale

class LanguageManager private constructor() {
    
    companion object {
        private const val PREF_NAME = "language_pref"
        private const val KEY_LANGUAGE = "current_language"
        private const val LANGUAGE_ENGLISH = "en"
        private const val LANGUAGE_CHINESE = "zh"
        
        @Volatile
        private var INSTANCE: LanguageManager? = null
        
        fun getInstance(): LanguageManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LanguageManager().also { INSTANCE = it }
            }
        }
    }
    
    private fun getPreferences(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }
    
    fun getCurrentLanguage(context: Context): String {
        // 如果SharedPreferences中没有保存语言，使用系统语言作为默认值
        // 如果系统语言检测失败，使用英文作为最终fallback
        return getPreferences(context).getString(KEY_LANGUAGE, getSystemLanguage()) ?: LANGUAGE_ENGLISH
    }
    
    private fun getSystemLanguage(): String {
        val locale = Locale.getDefault()
        return if (locale.language == "zh") LANGUAGE_CHINESE else LANGUAGE_ENGLISH
    }
    
    fun setLanguage(context: Context, language: String) {
        getPreferences(context).edit().putString(KEY_LANGUAGE, language).apply()
        applyLanguage(context, language)
    }
    
    fun applyLanguage(context: Context, language: String) {
        val locale = when (language) {
            LANGUAGE_ENGLISH -> Locale.ENGLISH
            LANGUAGE_CHINESE -> Locale.SIMPLIFIED_CHINESE
            else -> Locale.SIMPLIFIED_CHINESE
        }
        
        Locale.setDefault(locale)
        val config = Configuration()
        config.setLocale(locale)
        context.resources.updateConfiguration(config, context.resources.displayMetrics)
    }
    
    fun initializeLanguage(context: Context) {
        val currentLanguage = getCurrentLanguage(context)
        applyLanguage(context, currentLanguage)
    }
    
    fun switchLanguage(context: Context) {
        val currentLanguage = getCurrentLanguage(context)
        val newLanguage = if (currentLanguage == LANGUAGE_CHINESE) LANGUAGE_ENGLISH else LANGUAGE_CHINESE
        setLanguage(context, newLanguage)
    }
    
    fun isEnglish(context: Context): Boolean {
        return getCurrentLanguage(context) == LANGUAGE_ENGLISH
    }
    
    fun isChinese(context: Context): Boolean {
        return getCurrentLanguage(context) == LANGUAGE_CHINESE
    }
}


