package com.example.auth

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AuthDao {
  @Query("SELECT COUNT(*) FROM users")
  suspend fun countUsers(): Int

  @Query("SELECT * FROM users WHERE identifier = :identifier LIMIT 1")
  suspend fun findUserByIdentifier(identifier: String): UserEntity?

  @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
  suspend fun findUserById(userId: Long): UserEntity?

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertUser(user: UserEntity): Long

  @Query(
    "UPDATE users SET failedAttempts = :attempts, lockedUntilMs = :lockedUntilMs WHERE id = :userId"
  )
  suspend fun updateLockout(userId: Long, attempts: Int, lockedUntilMs: Long)

  @Query(
    "UPDATE users SET failedAttempts = 0, lockedUntilMs = 0, lastLoginAtMs = :nowMs WHERE id = :userId"
  )
  suspend fun recordSuccessfulLogin(userId: Long, nowMs: Long)

  @Query(
    """
    UPDATE users
    SET passwordHash = :hash,
        passwordSalt = :salt,
        hashIterations = :iterations,
        hashAlgorithm = :algorithm
    WHERE id = :userId
    """
  )
  suspend fun updatePassword(
    userId: Long,
    hash: String,
    salt: String,
    iterations: Int,
    algorithm: String,
  )

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertSession(session: SessionEntity): Long

  @Query("SELECT * FROM sessions WHERE tokenHash = :tokenHash LIMIT 1")
  suspend fun findSessionByTokenHash(tokenHash: String): SessionEntity?

  @Query(
    """
    SELECT * FROM sessions
    WHERE userId = :userId AND isRevoked = 0 AND expiresAtMs > :nowMs
    ORDER BY lastActiveAtMs DESC
    """
  )
  fun observeActiveSessions(userId: Long, nowMs: Long): Flow<List<SessionEntity>>

  @Query("UPDATE sessions SET lastActiveAtMs = :nowMs WHERE id = :sessionId")
  suspend fun touchSession(sessionId: Long, nowMs: Long)

  @Query("UPDATE sessions SET isRevoked = 1 WHERE id = :sessionId AND userId = :userId")
  suspend fun revokeSessionById(sessionId: Long, userId: Long)

  @Query("UPDATE sessions SET isRevoked = 1 WHERE tokenHash = :tokenHash")
  suspend fun revokeSessionByTokenHash(tokenHash: String)

  @Query("UPDATE sessions SET isRevoked = 1 WHERE userId = :userId AND id != :keepSessionId")
  suspend fun revokeOtherSessions(userId: Long, keepSessionId: Long)

  @Query("UPDATE sessions SET isRevoked = 1 WHERE userId = :userId")
  suspend fun revokeAllSessionsForUser(userId: Long)

  @Query("DELETE FROM sessions WHERE expiresAtMs <= :nowMs OR isRevoked = 1")
  suspend fun purgeExpiredAndRevokedSessions(nowMs: Long)
}
