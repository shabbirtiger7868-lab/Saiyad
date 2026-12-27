package com.example.firebase

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CloudActionState(
  val isBusy: Boolean = false,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
)

class CloudSyncViewModel(
  private val repository: CloudSyncRepository,
  private val currentUserId: String,
  private val displayName: String,
  private val email: String?,
) : ViewModel() {
  private val _actionState = MutableStateFlow(CloudActionState())
  val actionState: StateFlow<CloudActionState> = _actionState.asStateFlow()

  val backupsState: StateFlow<CloudUiState<List<CloudBackup>>> =
    repository
      .observeBackups(currentUserId)
      .map<List<CloudBackup>, CloudUiState<List<CloudBackup>>> { CloudUiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing cloud backups", rootError)
        emit(CloudUiState.Error(rootError.message ?: "Failed to load cloud backups."))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudUiState.Loading,
      )

  init {
    viewModelScope.launch {
      repository.upsertUserProfile(displayName = displayName, email = email)
    }
  }

  fun saveWorkspaceBackup(label: String, payloadJson: String) {
    if (_actionState.value.isBusy) return
    val resolvedLabel =
      label.trim().ifBlank {
        "Backup " + SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())
      }
    _actionState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
    viewModelScope.launch {
      repository
        .saveBackup(label = resolvedLabel, payloadJson = payloadJson)
        .onSuccess {
          _actionState.update {
            it.copy(
              isBusy = false,
              statusMessage = "Cloud backup saved: $resolvedLabel",
              errorMessage = null,
            )
          }
        }
        .onFailure { err ->
          _actionState.update {
            it.copy(
              isBusy = false,
              statusMessage = null,
              errorMessage = err.localizedMessage ?: "Failed to save cloud backup.",
            )
          }
        }
    }
  }

  fun restoreBackup(backup: CloudBackup, onPayloadReady: (String) -> Unit) {
    if (_actionState.value.isBusy) return
    _actionState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
    viewModelScope.launch {
      repository
        .getBackupPayload(backup.id)
        .onSuccess { payload ->
          onPayloadReady(payload)
          _actionState.update {
            it.copy(
              isBusy = false,
              statusMessage = "Restored backup: ${backup.label}",
              errorMessage = null,
            )
          }
        }
        .onFailure { err ->
          _actionState.update {
            it.copy(
              isBusy = false,
              statusMessage = null,
              errorMessage = err.localizedMessage ?: "Failed to restore cloud backup.",
            )
          }
        }
    }
  }

  fun deleteBackup(backup: CloudBackup) {
    if (_actionState.value.isBusy) return
    _actionState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
    viewModelScope.launch {
      repository
        .deleteBackup(backup.id)
        .onSuccess {
          _actionState.update {
            it.copy(
              isBusy = false,
              statusMessage = "Deleted backup: ${backup.label}",
              errorMessage = null,
            )
          }
        }
        .onFailure { err ->
          _actionState.update {
            it.copy(
              isBusy = false,
              statusMessage = null,
              errorMessage = err.localizedMessage ?: "Failed to delete cloud backup.",
            )
          }
        }
    }
  }

  fun clearMessages() {
    _actionState.update { it.copy(statusMessage = null, errorMessage = null) }
  }

  private companion object {
    const val TAG = "CloudSyncVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
