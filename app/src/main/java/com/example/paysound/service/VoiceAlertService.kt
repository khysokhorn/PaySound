package com.example.paysound.service

import android.content.Context
import com.example.paysound.data.PreferenceManager
import com.example.paysound.model.VoiceAlertRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class VoiceAlertService private constructor(private val context: Context) {

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    data class PlaybackState(
        val isPlaying: Boolean = false,
        val queueSize: Int = 0,
        val lastMessage: String = "Ready"
    )

    fun enqueueAlert(request: VoiceAlertRequest) {
        val prefs = PreferenceManager.getInstance(context)
        val language = prefs.getVoiceLanguage().key
        val voiceType = prefs.getVoiceType().key

        _state.value = _state.value.copy(
            isPlaying = true,
            lastMessage = "Playing: ${request.amount} ${request.currency}"
        )

        AudioPlaybackService.play(
            context = context,
            amount = request.amount,
            currency = request.currency.lowercase(),
            language = language,
            voiceType = voiceType
        )
    }

    fun shutdown() {
        _state.value = PlaybackState()
    }

    companion object {
        @Volatile
        private var instance: VoiceAlertService? = null

        fun getInstance(context: Context): VoiceAlertService {
            return instance ?: synchronized(this) {
                instance ?: VoiceAlertService(context.applicationContext).also { instance = it }
            }
        }
    }
}
