package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CalendarEvent
import com.example.data.model.EventCategory
import com.example.data.model.MessageTemplate
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class EventRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeEvents(userId: String = requireUserId()): Flow<List<CalendarEvent>> = flow {
        val path = "users/$userId/events"
        emitAll(
            db.collection("users").document(userId).collection("events")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CalendarEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCategories(userId: String = requireUserId()): Flow<List<EventCategory>> = flow {
        val path = "users/$userId/categories"
        emitAll(
            db.collection("users").document(userId).collection("categories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        EventCategory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTemplates(userId: String = requireUserId()): Flow<List<MessageTemplate>> = flow {
        val path = "users/$userId/templates"
        emitAll(
            db.collection("users").document(userId).collection("templates")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MessageTemplate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createEvent(event: CalendarEvent): Result<String> {
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("events").document()
            val safeDateIso = if (Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(event.dateIso.trim())) {
                event.dateIso.trim()
            } else {
                "2026-11-19"
            }
            val safeTime24 = event.time24.trim().take(5).let { if (it.length == 5) it else "09:00" }
            val safeEventType = com.example.data.model.EventType.fromString(event.eventType).name
            val payload = mapOf(
                "userId" to uid,
                "title" to event.title.trim().take(200).ifEmpty { "Untitled Event" },
                "dateIso" to safeDateIso,
                "time24" to safeTime24,
                "eventType" to safeEventType,
                "categoryId" to event.categoryId.trim().take(100).ifBlank { "cat_event" },
                "categoryName" to event.categoryName.trim().take(60).ifBlank { "Event" },
                "colorHex" to event.colorHex.trim().take(12).ifBlank { "#4ECDC4" },
                "notes" to event.notes.take(1000),
                "contactName" to event.contactName.take(120),
                "contactPhone" to event.contactPhone.take(40),
                "whatsappTemplate" to event.whatsappTemplate.take(1000),
                "whatsappReminderEnabled" to event.whatsappReminderEnabled,
                "reminderDaysBefore" to event.reminderDaysBefore.coerceIn(0L, 365L),
                "recurringYearly" to event.recurringYearly,
                "isCompleted" to event.isCompleted,
                "syncedToGoogleCalendar" to event.syncedToGoogleCalendar,
                "originYear" to event.originYear.coerceIn(0L, 3000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/events")
            Result.failure(e)
        }
    }

    suspend fun updateEvent(event: CalendarEvent): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/events/${event.id}"
        return try {
            val uid = requireUserId()
            require(event.id.isNotBlank()) { "Event ID must not be blank for update" }
            val docRef = db.collection("users").document(uid).collection("events").document(event.id)
            docPath = docRef.path
            val safeDateIso = if (Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(event.dateIso.trim())) {
                event.dateIso.trim()
            } else {
                "2026-11-19"
            }
            val safeTime24 = event.time24.trim().take(5).let { if (it.length == 5) it else "09:00" }
            val safeEventType = com.example.data.model.EventType.fromString(event.eventType).name
            val payload = mapOf(
                "title" to event.title.trim().take(200).ifEmpty { "Untitled Event" },
                "dateIso" to safeDateIso,
                "time24" to safeTime24,
                "eventType" to safeEventType,
                "categoryId" to event.categoryId.trim().take(100).ifBlank { "cat_event" },
                "categoryName" to event.categoryName.trim().take(60).ifBlank { "Event" },
                "colorHex" to event.colorHex.trim().take(12).ifBlank { "#4ECDC4" },
                "notes" to event.notes.take(1000),
                "contactName" to event.contactName.take(120),
                "contactPhone" to event.contactPhone.take(40),
                "whatsappTemplate" to event.whatsappTemplate.take(1000),
                "whatsappReminderEnabled" to event.whatsappReminderEnabled,
                "reminderDaysBefore" to event.reminderDaysBefore.coerceIn(0L, 365L),
                "recurringYearly" to event.recurringYearly,
                "isCompleted" to event.isCompleted,
                "syncedToGoogleCalendar" to event.syncedToGoogleCalendar,
                "originYear" to event.originYear.coerceIn(0L, 3000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleEventCompleted(event: CalendarEvent): Result<Unit> {
        return updateEvent(event.copy(isCompleted = !event.isCompleted))
    }

    suspend fun deleteEvent(eventId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("events").document(eventId)
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/events/$eventId")
            Result.failure(e)
        }
    }

    suspend fun getEventById(ownerUserId: String, eventId: String): Result<CalendarEvent?> {
        val docRef = db.collection("users").document(ownerUserId).collection("events").document(eventId)
        return try {
            val snap = docRef.get().await()
            Result.success(
                snap.toObject(
                    CalendarEvent::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun getUserEventsOnce(userId: String = requireUserId()): Result<List<CalendarEvent>> {
        val colRef = db.collection("users").document(userId).collection("events")
        return try {
            val snap = colRef.get().await()
            Result.success(
                snap.toObjects(
                    CalendarEvent::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, colRef.path)
            Result.failure(e)
        }
    }

    suspend fun createCategory(category: EventCategory): Result<String> {
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("categories").document()
            val payload = mapOf(
                "userId" to uid,
                "name" to category.name.trim().take(60).ifEmpty { "Custom" },
                "colorHex" to category.colorHex.ifBlank { "#4ECDC4" },
                "iconName" to category.iconName.ifBlank { "label" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/categories")
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("categories").document(categoryId)
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/categories/$categoryId")
            Result.failure(e)
        }
    }

    suspend fun createTemplate(template: MessageTemplate): Result<String> {
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("templates").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to template.title.trim().take(100).ifEmpty { "Custom Template" },
                "eventType" to template.eventType,
                "messageBody" to template.messageBody.trim().take(1000).ifEmpty { "Happy {event}, {name}!" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/templates")
            Result.failure(e)
        }
    }

    suspend fun deleteTemplate(templateId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("templates").document(templateId)
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/templates/$templateId")
            Result.failure(e)
        }
    }
}
