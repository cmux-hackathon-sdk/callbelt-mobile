package com.hackathon.spamshield.stt

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class DeepgramResponse(
    val channel: Channel? = null,
    val is_final: Boolean? = null,
    val speech_final: Boolean? = null
)

@Serializable
data class Channel(
    val alternatives: List<Alternative>? = null
)

@Serializable
data class Alternative(
    val transcript: String? = null,
    val confidence: Double? = null
)

object DeepgramParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(jsonString: String): String? {
        return try {
            val response = json.decodeFromString<DeepgramResponse>(jsonString)
            response.channel?.alternatives?.firstOrNull()?.transcript
        } catch (e: Exception) {
            null
        }
    }
}
