package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.AppAuthState
import com.example.auth.AuthDatabase
import com.example.auth.AuthRepository
import com.example.auth.AuthViewModel
import com.example.auth.EncryptedSessionStore
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.SessionCheckingScreen
import com.example.ui.theme.TannuConstructionTheme
import com.example.workspace.WorkspaceScreen

class MainActivity : ComponentActivity() {
  private lateinit var authViewModel: AuthViewModel

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val database = AuthDatabase.getInstance(applicationContext)
    val sessionStore = EncryptedSessionStore(applicationContext)
    val repository = AuthRepository(database.authDao(), sessionStore)
    authViewModel =
      ViewModelProvider(this, AuthViewModel.factory(repository))[AuthViewModel::class.java]

    setContent {
      TannuConstructionTheme {
        val uiState by authViewModel.uiState.collectAsStateWithLifecycle()

        when (val state = uiState.authState) {
          AppAuthState.Checking -> SessionCheckingScreen()
          AppAuthState.Unauthenticated ->
            AuthScreen(
              uiState = uiState,
              onSwitchMode = authViewModel::switchMode,
              onFullNameChange = authViewModel::onFullNameChange,
              onIdentifierChange = authViewModel::onIdentifierChange,
              onPasswordChange = authViewModel::onPasswordChange,
              onConfirmPasswordChange = authViewModel::onConfirmPasswordChange,
              onRoleChange = authViewModel::onRoleChange,
              onRememberMeChange = authViewModel::onRememberMeChange,
              onSubmitLogin = authViewModel::submitLogin,
              onSubmitSignUp = authViewModel::submitSignUp,
            )
          is AppAuthState.Authenticated ->
            key(state.session.user.id, state.session.currentSession.id) {
              WorkspaceScreen(
                session = state.session,
                activeSessions = uiState.activeSessions,
                sessionNotice = uiState.sessionNotice,
                isChangingPassword = uiState.isChangingPassword,
                changePasswordError = uiState.changePasswordError,
                changePasswordSuccess = uiState.changePasswordSuccess,
                onRevokeSession = authViewModel::revokeSession,
                onSignOutCurrent = authViewModel::signOutCurrent,
                onSignOutAll = authViewModel::signOutAllSessions,
                onChangePassword = authViewModel::changePassword,
                onResetChangePassword = authViewModel::resetChangePasswordDialog,
                onClearNotice = authViewModel::clearSessionNotice,
              )
            }
        }
      }
    }
  }

  override fun onResume() {
    super.onResume()
    if (::authViewModel.isInitialized) {
      authViewModel.checkSessionOnResume()
    }
  }
}
