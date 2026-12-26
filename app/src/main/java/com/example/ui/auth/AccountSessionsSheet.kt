package com.example.ui.auth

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.ActiveSessionInfo
import com.example.auth.AuthError
import com.example.auth.AuthenticatedSession
import com.example.auth.PasswordHasher
import com.example.auth.UserRole
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.SuccessGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSessionsSheet(
  session: AuthenticatedSession,
  activeSessions: List<ActiveSessionInfo>,
  sessionNotice: String?,
  isChangingPassword: Boolean,
  changePasswordError: AuthError?,
  changePasswordSuccess: Boolean,
  onDismiss: () -> Unit,
  onRevokeSession: (Long, String) -> Unit,
  onSignOutCurrent: () -> Unit,
  onSignOutAll: () -> Unit,
  onChangePassword: (String, String, String) -> Unit,
  onResetChangePassword: () -> Unit,
  onClearNotice: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var showSignOutDialog by remember { mutableStateOf(false) }
  var showSignOutAllDialog by remember { mutableStateOf(false) }
  var showChangePasswordDialog by remember { mutableStateOf(false) }
  val revokedNotice = stringResource(R.string.msg_session_revoked)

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
        text = stringResource(R.string.account_sheet_title),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(14.dp))

      if (sessionNotice != null) {
        StatusBanner(
          text = sessionNotice,
          isError = false,
          icon = Icons.Outlined.CheckCircle,
          modifier = Modifier.padding(bottom = 12.dp),
        )
      }

      // User Profile Card
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f)),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val initials =
            session.user.fullName
              .trim()
              .split(" ")
              .filter { it.isNotBlank() }
              .take(2)
              .joinToString("") { it.take(1).uppercase() }
              .ifEmpty { "TC" }
          Box(
            modifier = Modifier.size(50.dp).clip(CircleShape).background(GoldPrimary),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = initials,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = session.user.fullName,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = session.user.identifier,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
            ) {
              Text(
                text =
                  stringResource(
                    if (session.user.role == UserRole.ADMIN) R.string.role_admin
                    else R.string.role_employee
                  ),
                style = MaterialTheme.typography.labelSmall,
                color = GoldPrimary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Current Session Metadata Card
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.Shield,
              contentDescription = null,
              tint = SuccessGreen,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.session_status_active),
              style = MaterialTheme.typography.labelLarge,
              color = SuccessGreen,
            )
          }
          Spacer(modifier = Modifier.height(10.dp))
          SessionDetailRow(
            label = stringResource(R.string.session_started_label),
            value = formatTimestamp(session.currentSession.createdAtMs),
          )
          SessionDetailRow(
            label = stringResource(R.string.session_expires_label),
            value = formatTimestamp(session.currentSession.expiresAtMs),
          )
          SessionDetailRow(
            label = stringResource(R.string.session_persistence_label),
            value =
              stringResource(
                if (session.currentSession.rememberMe) R.string.session_persistence_long
                else R.string.session_persistence_short
              ),
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Text(
        text = stringResource(R.string.active_sessions_title, activeSessions.size),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(8.dp))

      activeSessions.forEach { info ->
        Surface(
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector =
                if (info.isCurrent) Icons.Outlined.PhoneAndroid else Icons.Outlined.DevicesOther,
              contentDescription = null,
              tint = if (info.isCurrent) GoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text =
                  if (info.isCurrent) stringResource(R.string.session_this_device)
                  else info.deviceLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text =
                  "${stringResource(R.string.session_other_label)} • ${formatTimestamp(info.lastActiveAtMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (!info.isCurrent) {
              TextButton(
                onClick = { onRevokeSession(info.id, revokedNotice) },
                modifier = Modifier.height(48.dp).testTag("revoke_session_${info.id}"),
              ) {
                Text(
                  text = stringResource(R.string.action_revoke),
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
      Spacer(modifier = Modifier.height(14.dp))

      OutlinedButton(
        onClick = {
          onClearNotice()
          onResetChangePassword()
          showChangePasswordDialog = true
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_change_password_button"),
      ) {
        Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.action_change_password))
      }

      Spacer(modifier = Modifier.height(10.dp))

      OutlinedButton(
        onClick = { showSignOutAllDialog = true },
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("logout_all_button"),
      ) {
        Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.action_logout_all))
      }

      Spacer(modifier = Modifier.height(10.dp))

      Button(
        onClick = { showSignOutDialog = true },
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
      ) {
        Icon(
          Icons.AutoMirrored.Outlined.Logout,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.action_sign_out))
      }
    }
  }

  if (showSignOutDialog) {
    AlertDialog(
      onDismissRequest = { showSignOutDialog = false },
      title = { Text(stringResource(R.string.dialog_logout_confirm_title)) },
      text = { Text(stringResource(R.string.dialog_logout_confirm_body)) },
      confirmButton = {
        TextButton(
          onClick = {
            showSignOutDialog = false
            onDismiss()
            onSignOutCurrent()
          },
          modifier = Modifier.testTag("confirm_sign_out_button"),
        ) {
          Text(stringResource(R.string.action_sign_out), color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { showSignOutDialog = false }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }

  if (showSignOutAllDialog) {
    AlertDialog(
      onDismissRequest = { showSignOutAllDialog = false },
      title = { Text(stringResource(R.string.dialog_logout_all_confirm_title)) },
      text = { Text(stringResource(R.string.dialog_logout_all_confirm_body)) },
      confirmButton = {
        TextButton(
          onClick = {
            showSignOutAllDialog = false
            onDismiss()
            onSignOutAll()
          },
          modifier = Modifier.testTag("confirm_logout_all_button"),
        ) {
          Text(stringResource(R.string.action_logout_all), color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { showSignOutAllDialog = false }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }

  if (showChangePasswordDialog) {
    ChangePasswordDialog(
      isLoading = isChangingPassword,
      error = changePasswordError,
      success = changePasswordSuccess,
      onSubmit = onChangePassword,
      onDismiss = {
        showChangePasswordDialog = false
        onResetChangePassword()
      },
    )
  }
}

@Composable
private fun ChangePasswordDialog(
  isLoading: Boolean,
  error: AuthError?,
  success: Boolean,
  onSubmit: (String, String, String) -> Unit,
  onDismiss: () -> Unit,
) {
  var currentPw by remember { mutableStateOf("") }
  var newPw by remember { mutableStateOf("") }
  var confirmPw by remember { mutableStateOf("") }
  var showCurrent by remember { mutableStateOf(false) }
  var showNew by remember { mutableStateOf(false) }
  val policy = remember(newPw) { PasswordHasher.evaluatePassword(newPw) }

  AlertDialog(
    onDismissRequest = { if (!isLoading) onDismiss() },
    title = { Text(stringResource(R.string.dialog_change_password_title)) },
    text = {
      Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        if (success) {
          StatusBanner(
            text = stringResource(R.string.dialog_password_changed_msg),
            isError = false,
            icon = Icons.Outlined.CheckCircle,
          )
        } else {
          if (error != null) {
            StatusBanner(
              text = authErrorMessage(error),
              isError = true,
              icon = Icons.Outlined.ErrorOutline,
              modifier = Modifier.padding(bottom = 10.dp),
            )
          }

          OutlinedTextField(
            value = currentPw,
            onValueChange = { currentPw = it },
            label = { Text(stringResource(R.string.label_current_password)) },
            trailingIcon = {
              IconButton(onClick = { showCurrent = !showCurrent }) {
                Icon(
                  imageVector =
                    if (showCurrent) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                  contentDescription =
                    stringResource(
                      if (showCurrent) R.string.action_hide_password else R.string.action_show_password
                    ),
                  modifier = Modifier.size(20.dp),
                )
              }
            },
            visualTransformation =
              if (showCurrent) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            enabled = !isLoading,
            shape = RoundedCornerShape(12.dp),
            colors = authFieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("change_current_password_input"),
          )

          Spacer(modifier = Modifier.height(10.dp))

          OutlinedTextField(
            value = newPw,
            onValueChange = { newPw = it },
            label = { Text(stringResource(R.string.label_new_password)) },
            trailingIcon = {
              IconButton(onClick = { showNew = !showNew }) {
                Icon(
                  imageVector =
                    if (showNew) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                  contentDescription =
                    stringResource(
                      if (showNew) R.string.action_hide_password else R.string.action_show_password
                    ),
                  modifier = Modifier.size(20.dp),
                )
              }
            },
            visualTransformation =
              if (showNew) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            enabled = !isLoading,
            shape = RoundedCornerShape(12.dp),
            colors = authFieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("change_new_password_input"),
          )

          if (newPw.isNotEmpty()) {
            PasswordStrengthIndicator(policy = policy, modifier = Modifier.padding(top = 8.dp))
          }

          Spacer(modifier = Modifier.height(10.dp))

          OutlinedTextField(
            value = confirmPw,
            onValueChange = { confirmPw = it },
            label = { Text(stringResource(R.string.label_confirm_password)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            enabled = !isLoading,
            isError = confirmPw.isNotEmpty() && confirmPw != newPw,
            shape = RoundedCornerShape(12.dp),
            colors = authFieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("change_confirm_password_input"),
          )
        }
      }
    },
    confirmButton = {
      if (success) {
        TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) }
      } else {
        TextButton(
          onClick = { onSubmit(currentPw, newPw, confirmPw) },
          enabled = !isLoading,
          modifier = Modifier.testTag("submit_change_password_button"),
        ) {
          if (isLoading) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
          } else {
            Text(stringResource(R.string.action_save_password))
          }
        }
      }
    },
    dismissButton = {
      if (!success) {
        TextButton(onClick = onDismiss, enabled = !isLoading) {
          Text(stringResource(R.string.action_cancel))
        }
      }
    },
  )
}

@Composable
private fun SessionDetailRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

private fun formatTimestamp(epochMs: Long): String {
  if (epochMs <= 0L) return "—"
  val formatter = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
  return formatter.format(Date(epochMs))
}
