package com.example.paysound.data

import android.content.Context
import android.content.SharedPreferences
import com.example.paysound.model.VoiceLanguage
import com.example.paysound.model.VoiceType

class PreferenceManager private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isPaySoundEnabled(): Boolean =
        prefs.getBoolean(KEY_PAY_SOUND_ENABLED, false)

    fun setPaySoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PAY_SOUND_ENABLED, enabled).apply()
    }

    fun getVoiceType(): VoiceType =
        VoiceType.fromKey(prefs.getString(KEY_VOICE_TYPE, VoiceType.FEMALE.key) ?: VoiceType.FEMALE.key)

    fun setVoiceType(type: VoiceType) {
        prefs.edit().putString(KEY_VOICE_TYPE, type.key).apply()
    }

    fun getVoiceLanguage(): VoiceLanguage =
        VoiceLanguage.fromKey(prefs.getString(KEY_VOICE_LANGUAGE, VoiceLanguage.ENGLISH.key) ?: VoiceLanguage.ENGLISH.key)

    fun setVoiceLanguage(language: VoiceLanguage) {
        prefs.edit().putString(KEY_VOICE_LANGUAGE, language.key).apply()
    }

    fun isMuted(): Boolean =
        prefs.getBoolean(KEY_MUTED, false)

    fun setMuted(muted: Boolean) {
        prefs.edit().putBoolean(KEY_MUTED, muted).apply()
    }

    fun getApiKey(): String =
        prefs.getString(KEY_API_KEY, "") ?: ""

    fun setApiKey(key: String) {
        prefs.edit().putString(KEY_API_KEY, key).apply()
    }

    companion object {
        private const val PREFS_NAME = "paysound_prefs"
        private const val KEY_PAY_SOUND_ENABLED = "pay_sound_enabled"
        private const val KEY_VOICE_TYPE = "pay_sound_voice_type"
        private const val KEY_VOICE_LANGUAGE = "pay_sound_language"
        private const val KEY_MUTED = "pay_sound_muted"
        private const val KEY_API_KEY = "google_cloud_tts_api_key"

        @Volatile
        private var instance: PreferenceManager? = null

        fun getInstance(context: Context): PreferenceManager {
            return instance ?: synchronized(this) {
                instance ?: PreferenceManager(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }
}
