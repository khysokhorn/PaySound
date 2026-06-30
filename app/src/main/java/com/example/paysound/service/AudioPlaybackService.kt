package com.example.paysound.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.paysound.MainActivity
import com.example.paysound.R
import com.example.paysound.data.PreferenceManager
import com.example.paysound.model.VoiceAlertRequest
import kotlinx.coroutines.*
import java.util.concurrent.ConcurrentLinkedQueue

class AudioPlaybackService : Service() {

    private var player: ExoPlayer? = null
    private val queue = ConcurrentLinkedQueue<PlayRequest>()
    private var isPlaying = false
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val cloudTTS = CloudTTSService()
    private lateinit var cacheManager: AudioCacheManager

    data class PlayRequest(
        val amount: Double,
        val currency: String,
        val language: String,
        val voiceType: String
    )

    override fun onCreate() {
        super.onCreate()
        cacheManager = AudioCacheManager(this)
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("PaySound Ready"))
        initPlayer()
    }

    private fun initPlayer() {
        player = ExoPlayer.Builder(this).build().apply {
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        onTrackFinished()
                    }
                }
            })
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                val amount = intent.getDoubleExtra(EXTRA_AMOUNT, 0.0)
                val currency = intent.getStringExtra(EXTRA_CURRENCY) ?: "usd"
                val language = intent.getStringExtra(EXTRA_LANGUAGE) ?: "khmer"
                val voiceType = intent.getStringExtra(EXTRA_VOICE_TYPE) ?: "female"

                val request = PlayRequest(amount, currency, language, voiceType)
                queue.add(request)
                Log.d(TAG, "Queued: $amount $currency ($language/$voiceType) | queue size=${queue.size}")

                if (!isPlaying) {
                    playNext()
                }
            }
            ACTION_STOP -> {
                queue.clear()
                player?.stop()
                isPlaying = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun playNext() {
        val request = queue.poll()
        if (request == null) {
            isPlaying = false
            updateNotification("PaySound Ready")
            return
        }

        isPlaying = true
        updateNotification("Playing: ${request.amount} ${request.currency.uppercase()}")

        scope.launch {
            try {
                val cachedUri = cacheManager.getCachedAudio(
                    request.amount.toString(), request.currency, request.voiceType, request.language
                )

                if (cachedUri != null) {
                    Log.d(TAG, "Cache hit: $cachedUri")
                    playUri(cachedUri)
                    return@launch
                }

                val audioBytes = withContext(Dispatchers.IO) {
                    cloudTTS.synthesize(
                        request.amount,
                        request.currency,
                        com.example.paysound.model.VoiceLanguage.fromKey(request.language),
                        com.example.paysound.model.VoiceType.fromKey(request.voiceType),
                        "${System.currentTimeMillis()}_paysound"
                    )
                }

                if (audioBytes != null && audioBytes.size > 100) {
                    val uri = withContext(Dispatchers.IO) {
                        cacheManager.saveAudio(
                            request.amount.toString(), request.currency,
                            request.voiceType, request.language, audioBytes
                        )
                    }
                    Log.d(TAG, "Downloaded & cached: ${audioBytes.size} bytes")
                    playUri(uri)
                } else {
                    Log.w(TAG, "No audio received, skipping")
                    onTrackFinished()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Playback error: ${e.message}")
                onTrackFinished()
            }
        }
    }

    private fun playUri(uri: Uri) {
        player?.let {
            it.setMediaItem(MediaItem.fromUri(uri))
            it.prepare()
            it.play()
        }
    }

    private fun onTrackFinished() {
        if (queue.isNotEmpty()) {
            playNext()
        } else {
            isPlaying = false
            updateNotification("PaySound Ready | Queue empty")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "PaySound Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when PaySound is playing voice alerts"
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("PaySound")
            .setContentText(text)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(text))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        player?.release()
        player = null
    }

    companion object {
        const val TAG = "AudioPlaybackSvc"
        const val CHANNEL_ID = "paysound_playback"
        const val NOTIFICATION_ID = 101
        const val ACTION_PLAY = "com.example.paysound.ACTION_PLAY"
        const val ACTION_STOP = "com.example.paysound.ACTION_STOP"
        const val EXTRA_AMOUNT = "amount"
        const val EXTRA_CURRENCY = "currency"
        const val EXTRA_LANGUAGE = "language"
        const val EXTRA_VOICE_TYPE = "voice_type"

        fun play(context: Context, amount: Double, currency: String, language: String, voiceType: String) {
            val intent = Intent(context, AudioPlaybackService::class.java).apply {
                action = ACTION_PLAY
                putExtra(EXTRA_AMOUNT, amount)
                putExtra(EXTRA_CURRENCY, currency)
                putExtra(EXTRA_LANGUAGE, language)
                putExtra(EXTRA_VOICE_TYPE, voiceType)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
