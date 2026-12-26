package com.example.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthMode {
  LOGIN,
  SIGNUP,
}

sealed interface AppAuthState {
  data object Checking : AppAuthState

  data object Unauthenticated : AppAuthState

  data class Authenticated(val session: AuthenticatedSession) : AppAuthState
}

data class AuthUiState(
  val authState: AppAuthState = AppAuthState.Checking,
  val mode: AuthMode = AuthMode.LOGIN,
  val hasAnyAccount: Boolean = false,
  val isSubmitting: Boolean = false,
  val fullName: String = "",
  val identifier: String = "",
  val password: String = "",
  val confirmPassword: String = "",
  val selectedRole: UserRole = UserRole.ADMIN,
  val rememberMe: Boolean = true,
  val passwordPolicy: PasswordPolicyCheck = PasswordHasher.evaluatePassword(""),
  val error: AuthError? = null,
  val noticeExpired: Boolean = false,
  val noticeSignedOut: Boolean = false,
  val lockoutRemainingSeconds: Int = 0,
  val activeSessions: List<ActiveSessionInfo> = emptyList(),
  val isChangingPassword: Boolean = false,
  val changePasswordError: AuthError? = null,
  val changePasswordSuccess: Boolean = false,
  val sessionNotice: String? = null,
)

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {
  private val _uiState = MutableStateFlow(AuthUiState())
  val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

  private var sessionsObserverJob: Job? = null
  private var lockoutTimerJob: Job? = null

  init {
    restoreSessionOnStart()
  }

  private fun restoreSessionOnStart() {
    viewModelScope.launch {
      val hasAny = repository.hasAnyAccount()
      val (session, expired) = repository.restoreSession()
      if (session != null) {
        onAuthenticated(session, hasAny = true)
      } else {
        _uiState.update {
          it.copy(
            authState = AppAuthState.Unauthenticated,
            hasAnyAccount = hasAny,
            mode = if (hasAny) AuthMode.LOGIN else AuthMode.SIGNUP,
            noticeExpired = expired,
          )
        }
      }
    }
  }

  fun switchMode(mode: AuthMode) {
    _uiState.update {
      it.copy(
        mode = mode,
        error = null,
        noticeExpired = false,
        noticeSignedOut = false,
        password = "",
        confirmPassword = "",
        passwordPolicy = PasswordHasher.evaluatePassword(""),
      )
    }
  }

  fun onFullNameChange(value: String) {
    _uiState.update { it.copy(fullName = value, error = null) }
  }

  fun onIdentifierChange(value: String) {
    _uiState.update { it.copy(identifier = value, error = null) }
  }

  fun onPasswordChange(value: String) {
    _uiState.update {
      it.copy(
        password = value,
        passwordPolicy = PasswordHasher.evaluatePassword(value),
        error = null,
      )
    }
  }

  fun onConfirmPasswordChange(value: String) {
    _uiState.update { it.copy(confirmPassword = value, error = null) }
  }

  fun onRoleChange(role: UserRole) {
    _uiState.update { it.copy(selectedRole = role) }
  }

  fun onRememberMeChange(remember: Boolean) {
    _uiState.update { it.copy(rememberMe = remember) }
  }

  fun submitLogin() {
    val state = _uiState.value
    if (state.isSubmitting || state.lockoutRemainingSeconds > 0) return

    _uiState.update {
      it.copy(isSubmitting = true, error = null, noticeExpired = false, noticeSignedOut = false)
    }
    viewModelScope.launch {
      when (
        val outcome =
          repository.login(
            rawIdentifier = state.identifier,
            password = state.password,
            rememberMe = state.rememberMe,
          )
      ) {
        is AuthOutcome.Success -> onAuthenticated(outcome.data, hasAny = true)
        is AuthOutcome.Failure -> {
          val reason = outcome.reason
          _uiState.update { it.copy(isSubmitting = false, error = reason, password = "") }
          if (reason is AuthError.AccountLocked) {
            startLockoutCountdown(reason.remainingSeconds)
          }
        }
      }
    }
  }

  fun submitSignUp() {
    val state = _uiState.value
    if (state.isSubmitting) return

    _uiState.update {
      it.copy(isSubmitting = true, error = null, noticeExpired = false, noticeSignedOut = false)
    }
    viewModelScope.launch {
      when (
        val outcome =
          repository.signUp(
            fullName = state.fullName,
            rawIdentifier = state.identifier,
            password = state.password,
            confirmPassword = state.confirmPassword,
            role = state.selectedRole,
            rememberMe = state.rememberMe,
          )
      ) {
        is AuthOutcome.Success -> onAuthenticated(outcome.data, hasAny = true)
        is AuthOutcome.Failure -> {
          _uiState.update { it.copy(isSubmitting = false, error = outcome.reason) }
        }
      }
    }
  }

  fun signOutCurrent() {
    viewModelScope.launch {
      sessionsObserverJob?.cancel()
      repository.signOutCurrent()
      val hasAny = repository.hasAnyAccount()
      _uiState.update {
        AuthUiState(
          authState = AppAuthState.Unauthenticated,
          mode = AuthMode.LOGIN,
          hasAnyAccount = hasAny,
          noticeSignedOut = true,
        )
      }
    }
  }

  fun signOutAllSessions() {
    val currentUser = (_uiState.value.authState as? AppAuthState.Authenticated)?.session?.user
      ?: return
    viewModelScope.launch {
      sessionsObserverJob?.cancel()
      repository.signOutAllSessions(currentUser.id)
      val hasAny = repository.hasAnyAccount()
      _uiState.update {
        AuthUiState(
          authState = AppAuthState.Unauthenticated,
          mode = AuthMode.LOGIN,
          hasAnyAccount = hasAny,
          noticeSignedOut = true,
        )
      }
    }
  }

  fun revokeSession(sessionId: Long, noticeText: String) {
    val authenticated = (_uiState.value.authState as? AppAuthState.Authenticated)?.session ?: return
    if (sessionId == authenticated.currentSession.id) {
      signOutCurrent()
      return
    }
    viewModelScope.launch {
      repository.revokeSession(userId = authenticated.user.id, sessionId = sessionId)
      _uiState.update { it.copy(sessionNotice = noticeText) }
    }
  }

  fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String) {
    val authenticated = (_uiState.value.authState as? AppAuthState.Authenticated)?.session ?: return
    if (_uiState.value.isChangingPassword) return

    _uiState.update {
      it.copy(
        isChangingPassword = true,
        changePasswordError = null,
        changePasswordSuccess = false,
      )
    }
    viewModelScope.launch {
      when (
        val result =
          repository.changePassword(
            userId = authenticated.user.id,
            currentSessionId = authenticated.currentSession.id,
            currentPassword = currentPassword,
            newPassword = newPassword,
            confirmPassword = confirmPassword,
          )
      ) {
        is AuthOutcome.Success -> {
          _uiState.update {
            it.copy(
              isChangingPassword = false,
              changePasswordError = null,
              changePasswordSuccess = true,
            )
          }
        }
        is AuthOutcome.Failure -> {
          _uiState.update {
            it.copy(
              isChangingPassword = false,
              changePasswordError = result.reason,
              changePasswordSuccess = false,
            )
          }
        }
      }
    }
  }

  fun resetChangePasswordDialog() {
    _uiState.update {
      it.copy(
        isChangingPassword = false,
        changePasswordError = null,
        changePasswordSuccess = false,
      )
    }
  }

  fun clearSessionNotice() {
    _uiState.update { it.copy(sessionNotice = null) }
  }

  fun checkSessionOnResume() {
    val current = _uiState.value.authState as? AppAuthState.Authenticated ?: return
    viewModelScope.launch {
      val (restored, expired) = repository.restoreSession()
      if (restored == null || restored.user.id != current.session.user.id) {
        sessionsObserverJob?.cancel()
        val hasAny = repository.hasAnyAccount()
        _uiState.update {
          AuthUiState(
            authState = AppAuthState.Unauthenticated,
            mode = AuthMode.LOGIN,
            hasAnyAccount = hasAny,
            noticeExpired = expired,
          )
        }
      }
    }
  }

  private fun onAuthenticated(session: AuthenticatedSession, hasAny: Boolean) {
    lockoutTimerJob?.cancel()
    _uiState.update {
      AuthUiState(
        authState = AppAuthState.Authenticated(session),
        hasAnyAccount = hasAny,
        activeSessions = listOf(session.currentSession),
      )
    }
    sessionsObserverJob?.cancel()
    sessionsObserverJob =
      viewModelScope.launch {
        repository
          .observeActiveSessions(
            userId = session.user.id,
            currentSessionId = session.currentSession.id,
          )
          .collect { list -> _uiState.update { it.copy(activeSessions = list) } }
      }
  }

  private fun startLockoutCountdown(seconds: Int) {
    lockoutTimerJob?.cancel()
    lockoutTimerJob =
      viewModelScope.launch {
        var remaining = seconds.coerceAtLeast(1)
        while (remaining > 0) {
          _uiState.update {
            it.copy(
              lockoutRemainingSeconds = remaining,
              error = AuthError.AccountLocked(remaining),
            )
          }
          delay(1000L)
          remaining--
        }
        _uiState.update {
          it.copy(
            lockoutRemainingSeconds = 0,
            error = if (it.error is AuthError.AccountLocked) null else it.error,
          )
        }
      }
  }

  override fun onCleared() {
    super.onCleared()
    sessionsObserverJob?.cancel()
    lockoutTimerJob?.cancel()
  }

  companion object {
    fun factory(repository: AuthRepository): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return AuthViewModel(repository) as T
        }
      }
  }
}
