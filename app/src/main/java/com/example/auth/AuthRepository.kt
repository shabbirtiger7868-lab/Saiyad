package com.example.auth

import android.os.Build
import android.database.sqlite.SQLiteConstraintException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class AuthUser(
  val id: Long,
  val fullName: String,
  val identifier: String,
  val role: UserRole,
  val createdAtMs: Long,
  val lastLoginAtMs: Long,
)

data class ActiveSessionInfo(
  val id: Long,
  val deviceLabel: String,
  val rememberMe: Boolean,
  val createdAtMs: Long,
  val lastActiveAtMs: Long,
  val expiresAtMs: Long,
  val isCurrent: Boolean,
)

data class AuthenticatedSession(
  val user: AuthUser,
  val currentSession: ActiveSessionInfo,
)

sealed interface AuthOutcome<out T> {
  data class Success<T>(val data: T) : AuthOutcome<T>

  data class Failure(val reason: AuthError) : AuthOutcome<Nothing>
}

sealed interface AuthError {
  data object InvalidName : AuthError

  data object InvalidIdentifier : AuthError

  data object WeakPassword : AuthError

  data object PasswordMismatch : AuthError

  data object AccountAlreadyExists : AuthError

  data object InvalidCredentials : AuthError

  data class AccountLocked(val remainingSeconds: Int) : AuthError

  data object CurrentPasswordWrong : AuthError

  data object SamePassword : AuthError

  data object GenericFailure : AuthError
}

class AuthRepository(
  private val dao: AuthDao,
  private val sessionStore: EncryptedSessionStore,
) {
  companion object {
    private const val MAX_FAILED_ATTEMPTS = 5
    private const val LOCKOUT_DURATION_MS = 30_000L
    private const val SHORT_SESSION_MS = 12L * 60L * 60L * 1000L // 12 hours
    private const val LONG_SESSION_MS = 30L * 24L * 60L * 60L * 1000L // 30 days
  }

  suspend fun hasAnyAccount(): Boolean = withContext(Dispatchers.IO) { dao.countUsers() > 0 }

  suspend fun restoreSession(): Pair<AuthenticatedSession?, Boolean> =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      dao.purgeExpiredAndRevokedSessions(now)
      val rawToken = sessionStore.readSessionToken() ?: return@withContext null to false
      val tokenHash = PasswordHasher.hashTokenSha256(rawToken)
      val session = dao.findSessionByTokenHash(tokenHash)
      if (session == null || session.isRevoked || session.expiresAtMs <= now) {
        sessionStore.clear()
        return@withContext null to (session != null && session.expiresAtMs <= now)
      }
      val user = dao.findUserById(session.userId)
      if (user == null) {
        sessionStore.clear()
        return@withContext null to false
      }
      dao.touchSession(session.id, now)
      val updatedSession = session.copy(lastActiveAtMs = now)
      AuthenticatedSession(
        user = user.toDomain(),
        currentSession = updatedSession.toDomain(isCurrent = true),
      ) to false
    }

  suspend fun signUp(
    fullName: String,
    rawIdentifier: String,
    password: String,
    confirmPassword: String,
    role: UserRole,
    rememberMe: Boolean,
  ): AuthOutcome<AuthenticatedSession> =
    withContext(Dispatchers.IO) {
      val cleanName = fullName.trim()
      if (cleanName.length < 2) return@withContext AuthOutcome.Failure(AuthError.InvalidName)

      val normalizedIdentifier =
        PasswordHasher.normalizeIdentifier(rawIdentifier)
          ?: return@withContext AuthOutcome.Failure(AuthError.InvalidIdentifier)

      if (!PasswordHasher.evaluatePassword(password).isValid) {
        return@withContext AuthOutcome.Failure(AuthError.WeakPassword)
      }
      if (password != confirmPassword) {
        return@withContext AuthOutcome.Failure(AuthError.PasswordMismatch)
      }

      if (dao.findUserByIdentifier(normalizedIdentifier) != null) {
        return@withContext AuthOutcome.Failure(AuthError.AccountAlreadyExists)
      }

      val now = System.currentTimeMillis()
      val hashRecord = PasswordHasher.hashPassword(password)
      val userId =
        try {
          dao.insertUser(
            UserEntity(
              fullName = cleanName,
              identifier = normalizedIdentifier,
              roleCode = role.code,
              passwordHash = hashRecord.hashBase64,
              passwordSalt = hashRecord.saltBase64,
              hashIterations = hashRecord.iterations,
              hashAlgorithm = hashRecord.algorithm,
              createdAtMs = now,
              lastLoginAtMs = now,
            )
          )
        } catch (_: SQLiteConstraintException) {
          return@withContext AuthOutcome.Failure(AuthError.AccountAlreadyExists)
        }

      val user =
        dao.findUserById(userId) ?: return@withContext AuthOutcome.Failure(AuthError.GenericFailure)
      val session = createAndStoreSession(user.id, rememberMe, now)
      AuthOutcome.Success(AuthenticatedSession(user.toDomain(), session))
    }

  suspend fun login(
    rawIdentifier: String,
    password: String,
    rememberMe: Boolean,
  ): AuthOutcome<AuthenticatedSession> =
    withContext(Dispatchers.IO) {
      val normalizedIdentifier =
        PasswordHasher.normalizeIdentifier(rawIdentifier)
          ?: return@withContext AuthOutcome.Failure(AuthError.InvalidIdentifier)
      if (password.isEmpty()) return@withContext AuthOutcome.Failure(AuthError.InvalidCredentials)

      val now = System.currentTimeMillis()
      val user =
        dao.findUserByIdentifier(normalizedIdentifier)
          ?: run {
            // Perform dummy hash check to reduce account-enumeration timing differences
            PasswordHasher.hashPassword(password)
            return@withContext AuthOutcome.Failure(AuthError.InvalidCredentials)
          }

      if (user.lockedUntilMs > now) {
        val remaining = ((user.lockedUntilMs - now + 999L) / 1000L).toInt().coerceAtLeast(1)
        return@withContext AuthOutcome.Failure(AuthError.AccountLocked(remaining))
      }

      val verified =
        PasswordHasher.verifyPassword(
          password = password,
          storedHashBase64 = user.passwordHash,
          storedSaltBase64 = user.passwordSalt,
          iterations = user.hashIterations,
          algorithm = user.hashAlgorithm,
        )

      if (!verified) {
        val nextAttempts = if (user.lockedUntilMs in 1..now) 1 else user.failedAttempts + 1
        if (nextAttempts >= MAX_FAILED_ATTEMPTS) {
          val lockUntil = now + LOCKOUT_DURATION_MS
          dao.updateLockout(user.id, 0, lockUntil)
          return@withContext AuthOutcome.Failure(
            AuthError.AccountLocked((LOCKOUT_DURATION_MS / 1000L).toInt())
          )
        } else {
          dao.updateLockout(user.id, nextAttempts, 0L)
          return@withContext AuthOutcome.Failure(AuthError.InvalidCredentials)
        }
      }

      dao.recordSuccessfulLogin(user.id, now)
      val session = createAndStoreSession(user.id, rememberMe, now)
      AuthOutcome.Success(
        AuthenticatedSession(
          user = user.copy(failedAttempts = 0, lockedUntilMs = 0L, lastLoginAtMs = now).toDomain(),
          currentSession = session,
        )
      )
    }

  fun observeActiveSessions(userId: Long, currentSessionId: Long): Flow<List<ActiveSessionInfo>> =
    dao
      .observeActiveSessions(userId = userId, nowMs = System.currentTimeMillis())
      .map { list -> list.map { it.toDomain(isCurrent = it.id == currentSessionId) } }

  suspend fun changePassword(
    userId: Long,
    currentSessionId: Long,
    currentPassword: String,
    newPassword: String,
    confirmPassword: String,
  ): AuthOutcome<Unit> =
    withContext(Dispatchers.IO) {
      val user =
        dao.findUserById(userId) ?: return@withContext AuthOutcome.Failure(AuthError.GenericFailure)

      val matchesCurrent =
        PasswordHasher.verifyPassword(
          password = currentPassword,
          storedHashBase64 = user.passwordHash,
          storedSaltBase64 = user.passwordSalt,
          iterations = user.hashIterations,
          algorithm = user.hashAlgorithm,
        )
      if (!matchesCurrent) {
        return@withContext AuthOutcome.Failure(AuthError.CurrentPasswordWrong)
      }
      if (!PasswordHasher.evaluatePassword(newPassword).isValid) {
        return@withContext AuthOutcome.Failure(AuthError.WeakPassword)
      }
      if (newPassword != confirmPassword) {
        return@withContext AuthOutcome.Failure(AuthError.PasswordMismatch)
      }
      if (currentPassword == newPassword) {
        return@withContext AuthOutcome.Failure(AuthError.SamePassword)
      }

      val newRecord = PasswordHasher.hashPassword(newPassword)
      dao.updatePassword(
        userId = userId,
        hash = newRecord.hashBase64,
        salt = newRecord.saltBase64,
        iterations = newRecord.iterations,
        algorithm = newRecord.algorithm,
      )
      dao.revokeOtherSessions(userId = userId, keepSessionId = currentSessionId)
      AuthOutcome.Success(Unit)
    }

  suspend fun revokeSession(userId: Long, sessionId: Long) =
    withContext(Dispatchers.IO) { dao.revokeSessionById(sessionId = sessionId, userId = userId) }

  suspend fun signOutCurrent() =
    withContext(Dispatchers.IO) {
      val rawToken = sessionStore.readSessionToken()
      if (rawToken != null) {
        val hash = PasswordHasher.hashTokenSha256(rawToken)
        dao.revokeSessionByTokenHash(hash)
      }
      sessionStore.clear()
    }

  suspend fun signOutAllSessions(userId: Long) =
    withContext(Dispatchers.IO) {
      dao.revokeAllSessionsForUser(userId)
      sessionStore.clear()
    }

  private suspend fun createAndStoreSession(
    userId: Long,
    rememberMe: Boolean,
    nowMs: Long,
  ): ActiveSessionInfo {
    val rawToken = PasswordHasher.generateSessionToken()
    val tokenHash = PasswordHasher.hashTokenSha256(rawToken)
    val duration = if (rememberMe) LONG_SESSION_MS else SHORT_SESSION_MS
    val expiresAtMs = nowMs + duration
    val deviceLabel = buildDeviceLabel()
    val sessionId =
      dao.insertSession(
        SessionEntity(
          userId = userId,
          tokenHash = tokenHash,
          deviceLabel = deviceLabel,
          rememberMe = rememberMe,
          createdAtMs = nowMs,
          lastActiveAtMs = nowMs,
          expiresAtMs = expiresAtMs,
          isRevoked = false,
        )
      )
    sessionStore.saveSessionToken(rawToken)
    return ActiveSessionInfo(
      id = sessionId,
      deviceLabel = deviceLabel,
      rememberMe = rememberMe,
      createdAtMs = nowMs,
      lastActiveAtMs = nowMs,
      expiresAtMs = expiresAtMs,
      isCurrent = true,
    )
  }

  private fun buildDeviceLabel(): String {
    val model = Build.MODEL?.trim().orEmpty()
    val manufacturer = Build.MANUFACTURER?.trim()?.replaceFirstChar { it.uppercase() }.orEmpty()
    return when {
      model.isBlank() -> "Android device"
      model.startsWith(manufacturer, ignoreCase = true) -> model
      else -> "$manufacturer $model".trim()
    }
  }

  private fun UserEntity.toDomain(): AuthUser =
    AuthUser(
      id = id,
      fullName = fullName,
      identifier = identifier,
      role = UserRole.fromCode(roleCode),
      createdAtMs = createdAtMs,
      lastLoginAtMs = lastLoginAtMs,
    )

  private fun SessionEntity.toDomain(isCurrent: Boolean): ActiveSessionInfo =
    ActiveSessionInfo(
      id = id,
      deviceLabel = deviceLabel,
      rememberMe = rememberMe,
      createdAtMs = createdAtMs,
      lastActiveAtMs = lastActiveAtMs,
      expiresAtMs = expiresAtMs,
      isCurrent = isCurrent,
    )
}
