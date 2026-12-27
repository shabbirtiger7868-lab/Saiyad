package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.ActiveSessionInfo
import com.example.auth.AppAuthState
import com.example.auth.AuthDatabase
import com.example.auth.AuthRepository
import com.example.auth.AuthUser
import com.example.auth.AuthViewModel
import com.example.auth.AuthenticatedSession
import com.example.auth.EncryptedSessionStore
import com.example.auth.UserRole
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.signOutFromGoogle
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.SessionCheckingScreen
import com.example.ui.theme.TannuConstructionTheme
import com.example.workspace.WorkspaceScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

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
        val scope = rememberCoroutineScope()
        val credentialManager = remember { CredentialManager.create(this@MainActivity) }
        var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }

        DisposableEffect(Unit) {
          val listener = FirebaseAuth.AuthStateListener { auth -> firebaseUser = auth.currentUser }
          Firebase.auth.addAuthStateListener(listener)
          onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }

        LaunchedEffect(Unit) {
          if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
              context = this@MainActivity,
              credentialManager = credentialManager,
              scope = scope,
              onAuthSuccess = { firebaseUser = Firebase.auth.currentUser },
              onUnauthenticated = {},
            )
          }
        }

        val currentFirebaseUser = firebaseUser

        when (val state = uiState.authState) {
          AppAuthState.Checking -> SessionCheckingScreen()
          AppAuthState.Unauthenticated -> {
            if (currentFirebaseUser != null) {
              val now = System.currentTimeMillis()
              val syntheticSession =
                remember(currentFirebaseUser.uid) {
                  AuthenticatedSession(
                    user =
                      AuthUser(
                        id = -1L,
                        fullName =
                          currentFirebaseUser.displayName
                            ?: currentFirebaseUser.email?.substringBefore('@')
                            ?: "Google User",
                        identifier = currentFirebaseUser.email ?: currentFirebaseUser.uid,
                        role = UserRole.ADMIN,
                        createdAtMs = now,
                        lastLoginAtMs = now,
                      ),
                    currentSession =
                      ActiveSessionInfo(
                        id = -1L,
                        deviceLabel = "Google Sign-In",
                        rememberMe = true,
                        createdAtMs = now,
                        lastActiveAtMs = now,
                        expiresAtMs = now + 30L * 24L * 60L * 60L * 1000L,
                        isCurrent = true,
                      ),
                  )
                }
              key(currentFirebaseUser.uid) {
                WorkspaceScreen(
                  session = syntheticSession,
                  activeSessions = listOf(syntheticSession.currentSession),
                  sessionNotice = null,
                  isChangingPassword = false,
                  changePasswordError = null,
                  changePasswordSuccess = false,
                  onRevokeSession = { _, _ -> },
                  onSignOutCurrent = {
                    signOutFromGoogle(credentialManager, scope) {
                      firebaseUser = null
                    }
                  },
                  onSignOutAll = {
                    signOutFromGoogle(credentialManager, scope) {
                      firebaseUser = null
                    }
                  },
                  onChangePassword = { _, _, _ -> },
                  onResetChangePassword = {},
                  onClearNotice = {},
                  firebaseUser = currentFirebaseUser,
                  onSignOutGoogle = {
                    signOutFromGoogle(credentialManager, scope) {
                      firebaseUser = null
                    }
                  },
                )
              }
            } else {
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
                onGoogleAuthSuccess = { firebaseUser = Firebase.auth.currentUser },
              )
            }
          }
          is AppAuthState.Authenticated ->
            key(state.session.user.id, state.session.currentSession.id, currentFirebaseUser?.uid) {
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
                firebaseUser = currentFirebaseUser,
                onSignOutGoogle = {
                  signOutFromGoogle(credentialManager, scope) {
                    firebaseUser = null
                  }
                },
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
