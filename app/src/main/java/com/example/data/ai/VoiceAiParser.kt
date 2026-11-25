package com.example.data.ai

import android.util.Log
import com.example.data.model.EventType
import com.example.data.model.ParsedNaturalLanguageEvent
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.time.LocalDate

private const val TAG = "VoiceAiParser"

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

    private val structuredParserModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = eventExtractionSchema
            }
        )
    }

    private val wishGeneratorModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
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

            val response = withTimeout(60_000L) {
                structuredParserModel.generateContent(prompt)
            }
            val jsonText = response.text ?: throw IllegalStateException("AI returned an empty response.")
            val json = JSONObject(jsonText)

            val typeStr = json.optString("eventType", "EVENT")
            val eventType = EventType.fromString(typeStr)
            val parsed = ParsedNaturalLanguageEvent(
                title = json.optString("title", utterance.take(40)),
                eventType = eventType,
                dateIso = json.optString("dateIso", referenceDate.toString()),
                time24 = json.optString("time24", "09:00").take(5),
                contactName = json.optString("contactName", ""),
                contactPhone = json.optString("contactPhone", ""),
                categoryName = json.optString("categoryName", eventType.label),
                colorHex = json.optString("colorHex", eventType.defaultColorHex),
                notes = json.optString("notes", ""),
                whatsappTemplate = json.optString(
                    "whatsappTemplate",
                    "Happy ${eventType.label} {name}! Wishing you the very best!"
                ),
                recurringYearly = json.optBoolean(
                    "recurringYearly",
                    eventType == EventType.BIRTHDAY || eventType == EventType.ANNIVERSARY
                ),
                originYear = json.optInt("originYear", 0)
            )
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Voice AI parsing timed out", e)
            Result.failure(Exception("AI natural language parsing timed out after 60 seconds. Please try again."))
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

            val response = withTimeout(60_000L) {
                wishGeneratorModel.generateContent(prompt)
            }
            val text = response.text?.trim()
            if (!text.isNullOrBlank()) {
                Result.success(text)
            } else {
                Result.failure(Exception("Model returned an empty wish message."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "WhatsApp wish generation timed out", e)
            Result.failure(Exception("Wish generation timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "WhatsApp wish generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Could not generate WhatsApp message."))
        }
    }
}
