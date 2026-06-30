# PaySound App - Implementation Design Document

## Overview

PaySound intercepts ABA Bank payment notifications and plays voice alerts using a local TTS API server. This document explains the full end-to-end flow so that any junior developer can follow the implementation.

---

## Architecture

```
+-------------------+     +---------------------------+     +---------------------+
| ABA Bank App      | --> | NotificationInterceptor   | --> | AudioPlaybackService|
| (com.paygo24.ibank)|    | Service                   |     | (Foreground Service)|
+-------------------+     +---------------------------+     +---------------------+
                                                                     |
                                                                     v
                                                            +------------------+
                                                            | Local TTS API    |
                                                            | 127.0.0.1:8090   |
                                                            +------------------+
                                                                     |
                                                                     v
                                                            +------------------+
                                                            | ExoPlayer        |
                                                            | (plays WAV)      |
                                                            +------------------+
```

---

## End-to-End Flow (Mermaid)

```mermaid
sequenceDiagram
    participant ABA as ABA Bank App
    participant Android as Android OS
    participant NIS as NotificationInterceptorService
    participant Prefs as PreferenceManager
    participant APS as AudioPlaybackService
    participant API as Local TTS API (8090)
    participant Cache as AudioCacheManager
    participant Player as ExoPlayer

    ABA->>Android: Post notification ("You received 10.00 USD")
    Android->>NIS: onNotificationPosted(sbn)
    NIS->>NIS: parsePayment(text) → {amount: 10.0, currency: "USD"}
    NIS->>Prefs: Check isMuted(), getVoiceLanguage(), getVoiceType()
    Prefs-->>NIS: muted=false, lang="khmer", voice="female"
    NIS->>APS: AudioPlaybackService.play(context, 10.0, "usd", "khmer", "female")
    
    Note over APS: Starts as Foreground Service with notification
    
    APS->>Cache: getCachedAudio("10.0", "usd", "female", "khmer")
    
    alt Cache HIT
        Cache-->>APS: Uri to cached .wav file
        APS->>Player: setMediaItem(uri) → prepare() → play()
    else Cache MISS
        APS->>API: POST /api/v1/playsound {amount:10.0, ccy:"usd", lang:"khmer", voice_type:"female", audio_format:"wav", sign:""}
        API-->>APS: Raw WAV bytes
        APS->>Cache: saveAudio() → returns Uri
        APS->>Player: setMediaItem(uri) → prepare() → play()
    end
    
    Player-->>APS: onPlaybackStateChanged(STATE_ENDED)
    APS->>APS: playNext() from queue
    
    alt Queue empty
        APS->>APS: isPlaying = false, update notification
    else More items in queue
        APS->>APS: playNext() → fetch & play next item
    end
```

---

## Component Flowchart

```mermaid
flowchart TD
    A[ABA notification arrives] --> B{Is package com.paygo24.ibank?}
    B -->|No| Z[Ignore]
    B -->|Yes| C[Extract title + text + bigText]
    C --> D{parsePayment: contains amount + currency?}
    D -->|No| E[Broadcast as non-payment, done]
    D -->|Yes| F[PaymentInfo: amount, currency]
    F --> G{isMuted?}
    G -->|Yes| H[Log & skip]
    G -->|No| I[Read preferences: language, voiceType]
    I --> J[AudioPlaybackService.play]
    J --> K[Add to queue]
    K --> L{isPlaying?}
    L -->|Yes| M[Wait in queue]
    L -->|No| N[playNext]
    N --> O{Cache hit?}
    O -->|Yes| P[Play cached file]
    O -->|No| Q[POST to local API]
    Q --> R{Response OK & size > 100?}
    R -->|Yes| S[Save to cache + Play]
    R -->|No| T[Log warning, skip to next]
    P --> U[ExoPlayer plays WAV]
    S --> U
    U --> V[STATE_ENDED callback]
    V --> W{Queue empty?}
    W -->|Yes| X[Done - update notification]
    W -->|No| N
```

---

## Class Diagram

```mermaid
classDiagram
    class NotificationInterceptorService {
        +onNotificationPosted(sbn)
        -triggerPlayback(payment)
        -parsePayment(text): PaymentInfo?
        -broadcastNotificationData()
    }

    class AudioPlaybackService {
        -player: ExoPlayer
        -queue: ConcurrentLinkedQueue
        -isPlaying: Boolean
        -cacheManager: AudioCacheManager
        -cloudTTS: CloudTTSService
        +onStartCommand(intent): Int
        -playNext()
        -playUri(uri)
        -onTrackFinished()
        +play(context, amount, currency, lang, voice)$
    }

    class CloudTTSService {
        -client: OkHttpClient
        +synthesize(amount, currency, language, voiceType, id): ByteArray?
        +baseUrl: String$
        +isConfigured(): Boolean$
    }

    class AudioCacheManager {
        -cacheDir: String
        +saveAudio(amount, currency, voice, lang, bytes): Uri
        +getCachedAudio(amount, currency, voice, lang): Uri?
        +cleanupIfNeeded()
        +clearCache()
    }

    class VoiceAlertService {
        -_state: MutableStateFlow
        +state: StateFlow
        +enqueueAlert(request)
        +shutdown()
    }

    class PreferenceManager {
        +isPaySoundEnabled(): Boolean
        +isMuted(): Boolean
        +getVoiceType(): VoiceType
        +getVoiceLanguage(): VoiceLanguage
    }

    NotificationInterceptorService --> AudioPlaybackService : triggers
    NotificationInterceptorService --> PreferenceManager : reads settings
    AudioPlaybackService --> CloudTTSService : fetches audio
    AudioPlaybackService --> AudioCacheManager : cache read/write
    VoiceAlertService --> AudioPlaybackService : delegates playback
    VoiceAlertService --> PreferenceManager : reads settings
```

---

## API Contract

### Endpoint
```
POST http://127.0.0.1:8090/api/v1/playsound
```

### Request
```json
{
    "amount": 0.01,
    "ccy": "usd",
    "lang": "khmer",
    "voice_type": "male",
    "audio_format": "wav",
    "sign": ""
}
```

| Field | Type | Values | Description |
|-------|------|--------|-------------|
| amount | Double | any positive number | Payment amount |
| ccy | String | "usd", "khr" | Currency code (lowercase) |
| lang | String | "english", "khmer" | Voice language |
| voice_type | String | "male", "female" | Voice gender |
| audio_format | String | "wav" | Output audio format |
| sign | String | "" (empty) | Not validated by server |

### Response
- **Success**: Raw WAV audio bytes (Content-Type: audio/wav)
- **Failure**: HTTP error code with message body

### curl Example
```bash
curl --location 'http://127.0.0.1:8090/api/v1/playsound' \
  --header 'Content-Type: application/json' \
  --data '{
    "amount": 0.01,
    "ccy": "usd",
    "lang": "khmer",
    "voice_type": "male",
    "audio_format": "wav",
    "sign": ""
  }'
```

---

## File Structure

```
app/src/main/java/com/example/paysound/
├── MainActivity.kt                          # Entry point, tabs
├── data/
│   └── PreferenceManager.kt                 # SharedPreferences wrapper
├── model/
│   └── VoiceAlertRequest.kt                 # Data classes + enums
├── service/
│   ├── AudioPlaybackService.kt              # Foreground service, queue, ExoPlayer
│   ├── AudioCacheManager.kt                 # Disk cache for WAV files
│   ├── CloudTTSService.kt                   # HTTP client for local TTS API
│   ├── InterceptedNotification.kt           # Data model for UI display
│   ├── NotificationInterceptorService.kt    # Listens to ABA notifications
│   └── VoiceAlertService.kt                 # UI-facing service (delegates to AudioPlaybackService)
├── theme/
│   ├── Color.kt
│   ├── Theme.kt
│   └── Type.kt
├── tts/
│   └── TTSManager.kt                        # On-device TTS fallback
└── ui/
    ├── InterceptorScreen.kt                 # Notification log screen
    └── PaySoundScreen.kt                    # Settings + manual test screen
```

---

## Step-by-Step Implementation Guide (for Junior Developer)

### Step 1: Prerequisites
1. Android Studio installed
2. Local TTS API server running at `http://127.0.0.1:8090`
3. Phone connected via USB with USB debugging enabled
4. ABA app installed on the phone

### Step 2: Grant Notification Access
1. Install the app on your phone
2. Open PaySound app
3. Go to "Interceptor" tab
4. Click "Open Settings"
5. Find "PaySound" in the list and enable it
6. Go back to PaySound app - should show "Listening"

### Step 3: Configure Preferences
1. Go to "PaySound" tab
2. Enable PaySound toggle
3. Choose voice type (Female = Bopha, Male = Dara)
4. Choose language (Khmer or English)
5. Make sure "Cloud TTS API" toggle is ON

### Step 4: Test Manually
1. On "PaySound" tab, enter amount (e.g. 10.50)
2. Select USD or KHR
3. Click "Play Voice Alert"
4. You should hear the voice announce the amount

### Step 5: Test with Real Notification
1. Send a payment to the ABA account on the phone
2. When notification arrives, PaySound will automatically:
   - Intercept the notification
   - Parse the amount and currency
   - Call the local TTS API
   - Play the audio through ExoPlayer

---

## Key Design Decisions (Following ABA Style)

| Decision | Reason |
|----------|--------|
| Foreground Service | Playback continues with screen off |
| Queue-based playback | Multiple payments play sequentially |
| ExoPlayer (not MediaPlayer) | Better codec support, smoother |
| Cache-first strategy | Avoid re-downloading same amounts |
| `usesCleartextTraffic=true` | Required for HTTP (not HTTPS) local API |
| WAV format (not OGG) | Direct playback, no transcoding |
| Empty `sign` field | Server doesn't validate it |

---

## Permissions Required

| Permission | Why |
|------------|-----|
| `INTERNET` | Call the TTS API |
| `POST_NOTIFICATIONS` | Show foreground service notification |
| `FOREGROUND_SERVICE` | Keep service alive in background |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Required for media type foreground service |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Read other apps' notifications |

---

## Troubleshooting

| Problem | Solution |
|---------|----------|
| No sound plays | Check if TTS API server is running on 8090 |
| "Permission Required" | Enable notification listener in Settings |
| App crashes on notification | Check logcat for `ABA_INTERCEPT` tag |
| Cache not working | Check disk space, look in app cache dir |
| Can't reach API | Ensure `usesCleartextTraffic=true` in manifest |
| Sound plays but cuts off | Check WAV file size in logcat (`CloudTTS` tag) |
