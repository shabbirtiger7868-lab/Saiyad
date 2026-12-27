package com.example.ui.cloud

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.firebase.CloudBackup
import com.example.firebase.CloudSyncRepository
import com.example.firebase.CloudSyncViewModel
import com.example.firebase.CloudUiState
import com.example.firebase.onGoogleSignInClicked
import com.example.firebase.signOutFromGoogle
import com.example.ui.auth.StatusBanner
import com.example.ui.auth.authFieldColors
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.SuccessGreen
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudSyncSheet(
  firebaseUser: FirebaseUser?,
  onRequestBackupPayload: ((String) -> Unit) -> Unit,
  onRestoreBackupPayload: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp)
    ) {
      Text(
        text = stringResource(R.string.cloud_sync_title),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.cloud_sync_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(16.dp))

      if (firebaseUser == null) {
        CloudSignInSection()
      } else {
        AuthenticatedCloudSyncContent(
          firebaseUser = firebaseUser,
          onRequestBackupPayload = onRequestBackupPayload,
          onRestoreBackupPayload = onRestoreBackupPayload,
        )
      }
    }
  }
}

@Composable
private fun CloudSignInSection() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  var isLoading by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(
        modifier =
          Modifier.size(52.dp)
            .clip(CircleShape)
            .background(GoldPrimary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Outlined.CloudOff,
          contentDescription = null,
          tint = GoldPrimary,
          modifier = Modifier.size(26.dp),
        )
      }
      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = stringResource(R.string.cloud_sign_in_heading),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.cloud_sign_in_body),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (errorText != null) {
        Spacer(modifier = Modifier.height(12.dp))
        StatusBanner(
          text = errorText!!,
          isError = true,
          icon = Icons.Outlined.ErrorOutline,
        )
      }
      Spacer(modifier = Modifier.height(16.dp))
      Button(
        onClick = {
          errorText = null
          isLoading = true
          onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { isLoading = false },
            onAuthError = { msg ->
              isLoading = false
              errorText = msg
            },
            onAuthCancelled = { isLoading = false },
          )
        },
        enabled = !isLoading,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("cloud_google_sign_in_button"),
      ) {
        if (isLoading) {
          CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            color = Color.White,
            strokeWidth = 2.dp,
          )
        } else {
          Text(
            text = stringResource(R.string.action_sign_in_google),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}

@Composable
private fun AuthenticatedCloudSyncContent(
  firebaseUser: FirebaseUser,
  onRequestBackupPayload: ((String) -> Unit) -> Unit,
  onRestoreBackupPayload: (String) -> Unit,
) {
  val uid = firebaseUser.uid
  val displayName = firebaseUser.displayName ?: firebaseUser.email?.substringBefore('@') ?: "Tannu User"
  val email = firebaseUser.email
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val viewModel: CloudSyncViewModel =
    viewModel(
      key = uid,
      factory =
        viewModelFactory {
          initializer {
            val app =
              checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
            val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
            CloudSyncViewModel(
              repository = CloudSyncRepository(db),
              currentUserId = uid,
              displayName = displayName,
              email = email,
            )
          }
        },
    )

  val backupsState by viewModel.backupsState.collectAsStateWithLifecycle()
  val actionState by viewModel.actionState.collectAsStateWithLifecycle()
  var backupLabel by remember { mutableStateOf("") }
  var pendingDelete by remember { mutableStateOf<CloudBackup?>(null) }

  // Connected Account Card
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
    border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.4f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Outlined.CloudDone,
        contentDescription = null,
        tint = SuccessGreen,
        modifier = Modifier.size(24.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = displayName,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = email ?: stringResource(R.string.cloud_connected_label),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      TextButton(
        onClick = { signOutFromGoogle(credentialManager, scope) },
        modifier = Modifier.height(48.dp).testTag("cloud_sign_out_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Outlined.Logout,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(stringResource(R.string.action_disconnect))
      }
    }
  }

  Spacer(modifier = Modifier.height(14.dp))

  if (actionState.statusMessage != null) {
    StatusBanner(
      text = actionState.statusMessage!!,
      isError = false,
      icon = Icons.Outlined.CheckCircle,
      modifier = Modifier.padding(bottom = 12.dp),
    )
  }
  if (actionState.errorMessage != null) {
    StatusBanner(
      text = actionState.errorMessage!!,
      isError = true,
      icon = Icons.Outlined.ErrorOutline,
      modifier = Modifier.padding(bottom = 12.dp),
    )
  }

  // Backup Now Form
  OutlinedTextField(
    value = backupLabel,
    onValueChange = { backupLabel = it.take(80) },
    label = { Text(stringResource(R.string.label_backup_name)) },
    placeholder = { Text(stringResource(R.string.hint_backup_name)) },
    singleLine = true,
    enabled = !actionState.isBusy,
    shape = RoundedCornerShape(14.dp),
    colors = authFieldColors(),
    modifier = Modifier.fillMaxWidth().testTag("cloud_backup_label_input"),
  )

  Spacer(modifier = Modifier.height(10.dp))

  Button(
    onClick = {
      viewModel.clearMessages()
      onRequestBackupPayload { jsonPayload ->
        viewModel.saveWorkspaceBackup(label = backupLabel, payloadJson = jsonPayload)
        backupLabel = ""
      }
    },
    enabled = !actionState.isBusy,
    shape = RoundedCornerShape(14.dp),
    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = Color.White),
    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("cloud_backup_now_button"),
  ) {
    if (actionState.isBusy) {
      CircularProgressIndicator(
        modifier = Modifier.size(20.dp),
        color = Color.White,
        strokeWidth = 2.dp,
      )
    } else {
      Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text(stringResource(R.string.action_backup_now))
    }
  }

  Spacer(modifier = Modifier.height(18.dp))
  HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
  Spacer(modifier = Modifier.height(14.dp))

  Text(
    text = stringResource(R.string.cloud_backups_heading),
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.onSurface,
  )
  Spacer(modifier = Modifier.height(10.dp))

  when (val state = backupsState) {
    CloudUiState.Loading -> {
      Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator(color = GoldPrimary, strokeWidth = 2.5.dp)
      }
    }
    is CloudUiState.Error -> {
      StatusBanner(
        text = state.message,
        isError = true,
        icon = Icons.Outlined.ErrorOutline,
      )
    }
    is CloudUiState.Success -> {
      if (state.data.isEmpty()) {
        Text(
          text = stringResource(R.string.cloud_backups_empty),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 12.dp),
        )
      } else {
        state.data.forEach { backup ->
          Surface(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = backup.label,
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                val ts = backup.updatedAt ?: backup.createdAt
                val dateText =
                  ts?.toDate()?.let {
                    SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(it)
                  } ?: "Syncing…"
                val kb = ((backup.byteSize + 1023L) / 1024L).coerceAtLeast(1L)
                Text(
                  text = "$dateText • ${kb} KB" +
                    if (backup.deviceLabel.isNotBlank()) " • ${backup.deviceLabel}" else "",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              OutlinedButton(
                onClick = {
                  viewModel.restoreBackup(backup) { payload -> onRestoreBackupPayload(payload) }
                },
                enabled = !actionState.isBusy,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(48.dp).testTag("restore_backup_${backup.id}"),
              ) {
                Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.action_restore))
              }
              IconButton(
                onClick = { pendingDelete = backup },
                enabled = !actionState.isBusy,
                modifier = Modifier.testTag("delete_backup_${backup.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.DeleteOutline,
                  contentDescription = stringResource(R.string.action_delete_backup),
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }
    }
  }

  pendingDelete?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingDelete = null },
      title = { Text(stringResource(R.string.dialog_delete_backup_title)) },
      text = { Text(stringResource(R.string.dialog_delete_backup_body, target.label)) },
      confirmButton = {
        TextButton(
          onClick = {
            pendingDelete = null
            viewModel.deleteBackup(target)
          },
          modifier = Modifier.testTag("confirm_delete_backup_button"),
        ) {
          Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDelete = null }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}
