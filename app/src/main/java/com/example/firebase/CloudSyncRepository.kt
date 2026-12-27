package com.example.firebase

import android.content.Context
import android.os.Build
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  fun buildDeviceLabel(): String {
    val model = Build.MODEL?.trim().orEmpty()
    val manufacturer = Build.MANUFACTURER?.trim()?.replaceFirstChar { it.uppercase() }.orEmpty()
    val combined =
      when {
        model.isBlank() -> "Android device"
        model.startsWith(manufacturer, ignoreCase = true) -> model
        else -> "$manufacturer $model".trim()
      }
    return combined.take(MAX_DEVICE_LABEL_LENGTH)
  }

  suspend fun upsertUserProfile(
    displayName: String,
    email: String?,
  ): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val cleanName = displayName.trim().ifBlank { "Tannu User" }.take(MAX_DISPLAY_NAME_LENGTH)
      val cleanEmail = email?.trim()?.take(MAX_EMAIL_LENGTH)?.ifBlank { null }
      val deviceLabel = buildDeviceLabel()
      val docRef = db.collection(USERS_COLLECTION).document(uid)
      docPath = docRef.path

      val existing = docRef.get().await()
      if (existing.exists()) {
        val updatePayload = buildMap<String, Any> {
          put("displayName", cleanName)
          if (cleanEmail != null) put("email", cleanEmail)
          put("deviceLabel", deviceLabel)
          put("updatedAt", FieldValue.serverTimestamp())
        }
        docRef.update(updatePayload).await()
      } else {
        val createPayload = buildMap<String, Any> {
          put("userId", uid)
          put("displayName", cleanName)
          if (cleanEmail != null) put("email", cleanEmail)
          put("deviceLabel", deviceLabel)
          put("createdAt", FieldValue.serverTimestamp())
          put("updatedAt", FieldValue.serverTimestamp())
        }
        docRef.set(createPayload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  fun observeBackups(userId: String): Flow<List<CloudBackup>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch for backups stream." }
    val path = "$USERS_COLLECTION/$uid/$BACKUPS_SUBCOLLECTION"
    emitAll(
      db.collection(USERS_COLLECTION)
        .document(uid)
        .collection(BACKUPS_SUBCOLLECTION)
        .orderBy("updatedAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            CloudBackup::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun saveBackup(
    label: String,
    payloadJson: String,
  ): Result<String> {
    var docPath = "$USERS_COLLECTION/${auth.currentUser?.uid ?: "unauthenticated"}/$BACKUPS_SUBCOLLECTION"
    return try {
      val uid = requireUserId()
      val cleanLabel = label.trim().ifBlank { "Workspace Backup" }.take(MAX_LABEL_LENGTH)
      val cleanPayload = payloadJson.ifBlank { "{}" }
      val byteLength = cleanPayload.toByteArray(Charsets.UTF_8).size
      require(cleanPayload.length in 1..MAX_PAYLOAD_CHARS && byteLength in 0..MAX_PAYLOAD_CHARS) {
        "Workspace backup is too large for a single cloud snapshot."
      }
      val docRef =
        db.collection(USERS_COLLECTION)
          .document(uid)
          .collection(BACKUPS_SUBCOLLECTION)
          .document()
      docPath = docRef.path

      val payload =
        mapOf<String, Any>(
          "userId" to uid,
          "label" to cleanLabel,
          "payloadJson" to cleanPayload,
          "byteSize" to byteLength.toLong(),
          "deviceLabel" to buildDeviceLabel(),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun getBackupPayload(backupId: String): Result<String> {
    var docPath = "$USERS_COLLECTION/${auth.currentUser?.uid ?: "unauthenticated"}/$BACKUPS_SUBCOLLECTION/$backupId"
    return try {
      val uid = requireUserId()
      require(backupId.isNotBlank()) { "Backup ID cannot be blank." }
      val docRef =
        db.collection(USERS_COLLECTION)
          .document(uid)
          .collection(BACKUPS_SUBCOLLECTION)
          .document(backupId)
      docPath = docRef.path
      val snapshot = docRef.get().await()
      val payload = snapshot.getString("payloadJson")
        ?: throw IllegalStateException("Backup payload is empty or missing.")
      Result.success(payload)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteBackup(backupId: String): Result<Unit> {
    var docPath = "$USERS_COLLECTION/${auth.currentUser?.uid ?: "unauthenticated"}/$BACKUPS_SUBCOLLECTION/$backupId"
    return try {
      val uid = requireUserId()
      require(backupId.isNotBlank()) { "Backup ID cannot be blank." }
      val docRef =
        db.collection(USERS_COLLECTION)
          .document(uid)
          .collection(BACKUPS_SUBCOLLECTION)
          .document(backupId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  companion object {
    const val USERS_COLLECTION = "users"
    const val BACKUPS_SUBCOLLECTION = "backups"
    private const val MAX_DISPLAY_NAME_LENGTH = 100
    private const val MAX_EMAIL_LENGTH = 160
    private const val MAX_DEVICE_LABEL_LENGTH = 80
    private const val MAX_LABEL_LENGTH = 80
    private const val MAX_PAYLOAD_CHARS = 800_000
  }
}
