package com.example.paysound.model

data class VoiceAlertRequest(
    val amount: Double,
    val currency: String,
    val accountName: String,
    val voiceType: VoiceType = VoiceType.FEMALE,
    val language: VoiceLanguage = VoiceLanguage.ENGLISH
)

enum class VoiceType(val key: String, val displayName: String) {
    FEMALE("female", "Bopha (Female)"),
    MALE("male", "Dara (Male)");

    companion object {
        fun fromKey(key: String): VoiceType =
            entries.find { it.key == key } ?: FEMALE
    }
}

enum class VoiceLanguage(val key: String, val displayName: String, val locale: String) {
    ENGLISH("english", "English", "en_US"),
    KHMER("khmer", "Khmer", "km_KH");

    companion object {
        fun fromKey(key: String): VoiceLanguage =
            entries.find { it.key == key } ?: ENGLISH
    }
}
