package com.example.data.ai

import android.util.Log
import com.example.data.model.EventType
import com.example.data.model.ParsedNaturalLanguageEvent
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.time.LocalDate

private const val TAG = "VoiceAiParser"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class VoiceAiParser {

    private val eventExtractionSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Concise title of the event, birthday, anniversary, or task"),
            "eventType" to Schema.enumeration(
                values = listOf("BIRTHDAY", "ANNIVERSARY", "EVENT", "TASK"),
                description = "Category type of the scheduled item"
            ),
            "dateIso" to Schema.string(description = "Resolved date in YYYY-MM-DD format"),
            "time24" to Schema.string(description = "Resolved 24-hour time in HH:mm format, default 09:00"),
            "contactName" to Schema.string(description = "Person's name if mentioned, or empty string"),
            "contactPhone" to Schema.string(description = "Phone number if mentioned, or empty string"),
            "categoryName" to Schema.string(description = "Suggested category name such as Birthday, Anniversary, Family & Friends, Work & Milestone, Festival & Holiday, or Daily Task"),
            "colorHex" to Schema.string(description = "Hex color string matching the category (#FF6B6B, #FFD166, #4ECDC4, #60A5FA, #F472B6, #A78BFA)"),
            "notes" to Schema.string(description = "Any extra context, gift ideas, location, or details"),
            "whatsappTemplate" to Schema.string(description = "A warm personalized WhatsApp message for this event"),
            "recurringYearly" to Schema.boolean(description = "True if birthday or anniversary or annual event"),
            "originYear" to Schema.integer(description = "Birth year or wedding year if mentioned, else 0")
        )
    )

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = eventExtractionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryWishModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = textConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackWishModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = textConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun parseNaturalLanguageToEvent(
        utterance: String,
        referenceDate: LocalDate = LocalDate.now()
    ): Result<ParsedNaturalLanguageEvent> {
        return try {
            val prompt = """
                Today's current date is $referenceDate (Year: ${referenceDate.year}, Month: ${referenceDate.monthValue}, Day: ${referenceDate.dayOfMonth}).
                Parse the following natural-language voice or text command into a structured calendar entry:
                "$utterance"
                
                Rules:
                - Resolve relative dates like "tomorrow", "next Friday", "December 18th" relative to $referenceDate in YYYY-MM-DD format.
                - If it mentions birthday, set eventType to BIRTHDAY, recurringYearly to true, colorHex to #FF6B6B, categoryName to Birthday.
                - If it mentions anniversary, set eventType to ANNIVERSARY, recurringYearly to true, colorHex to #FFD166, categoryName to Anniversary.
                - If it is a to-do or chore, set eventType to TASK, colorHex to #A78BFA, categoryName to Daily Task.
                - Otherwise set eventType to EVENT, colorHex to #4ECDC4.
                - Craft a warm, ready-to-send WhatsApp greeting message in whatsappTemplate.
            """.trimIndent()

            val jsonText = runWithFallback(
                primary = primaryStructuredModel,
                fallback = fallbackStructuredModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty response."))
            }

            val json = JSONObject(jsonText)
            val typeStr = json.optString("eventType", "EVENT")
            val eventType = EventType.fromString(typeStr)
            val rawDate = json.optString("dateIso", referenceDate.toString()).trim()
            val safeDateIso = if (Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(rawDate)) {
                rawDate
            } else {
                referenceDate.toString()
            }
            val rawTime = json.optString("time24", "09:00").trim().take(5)
            val safeTime24 = if (Regex("^[0-9]{2}:[0-9]{2}$").matches(rawTime)) rawTime else "09:00"

            val parsed = ParsedNaturalLanguageEvent(
                title = json.optString("title", utterance.take(40)).ifBlank { utterance.take(40) },
                eventType = eventType,
                dateIso = safeDateIso,
                time24 = safeTime24,
                contactName = json.optString("contactName", ""),
                contactPhone = json.optString("contactPhone", ""),
                categoryName = json.optString("categoryName", eventType.label).ifBlank { eventType.label },
                colorHex = json.optString("colorHex", eventType.defaultColorHex).ifBlank { eventType.defaultColorHex },
                notes = json.optString("notes", ""),
                whatsappTemplate = json.optString(
                    "whatsappTemplate",
                    "Happy ${eventType.label} {name}! Wishing you the very best!"
                ),
                recurringYearly = json.optBoolean(
                    "recurringYearly",
                    eventType == EventType.BIRTHDAY || eventType == EventType.ANNIVERSARY
                ),
                originYear = json.optInt("originYear", 0).coerceIn(0, 3000)
            )
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Voice AI parsing timed out", e)
            Result.failure(Exception("AI natural language parsing timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Voice AI parsing failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to parse natural language entry."))
        }
    }

    suspend fun craftPersonalizedWhatsAppWish(
        recipientName: String,
        eventType: EventType,
        tone: String,
        extraDetails: String
    ): Result<String> {
        return try {
            val prompt = """
                Write a concise, ready-to-send WhatsApp message for ${recipientName.ifBlank { "a dear friend" }}.
                Occasion: ${eventType.label}
                Tone: $tone
                Extra context: ${extraDetails.ifBlank { "Make it warm, memorable, and include tasteful emojis." }}
                Output ONLY the message text ready to paste into WhatsApp.
            """.trimIndent()

            val fullText = runWithFallback(
                primary = primaryWishModel,
                fallback = fallbackWishModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }.trim()

            if (fullText.isNotBlank()) {
                Result.success(fullText)
            } else {
                Result.failure(Exception("Model returned an empty wish message."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "WhatsApp wish generation timed out", e)
            Result.failure(Exception("Wish generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "WhatsApp wish generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Could not generate WhatsApp message."))
        }
    }
}
