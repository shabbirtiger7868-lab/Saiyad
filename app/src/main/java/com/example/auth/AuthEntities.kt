package com.example.auth

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class UserRole(val code: String) {
  ADMIN("admin"),
  EMPLOYEE("employee");

  companion object {
    fun fromCode(code: String): UserRole =
      entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EMPLOYEE
  }
}

@Entity(
  tableName = "users",
  indices = [Index(value = ["identifier"], unique = true)],
)
data class UserEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val fullName: String,
  val identifier: String,
  val roleCode: String,
  val passwordHash: String,
  val passwordSalt: String,
  val hashIterations: Int,
  val hashAlgorithm: String,
  val failedAttempts: Int = 0,
  val lockedUntilMs: Long = 0L,
  val createdAtMs: Long,
  val lastLoginAtMs: Long = 0L,
)

@Entity(
  tableName = "sessions",
  foreignKeys =
    [
      ForeignKey(
        entity = UserEntity::class,
        parentColumns = ["id"],
        childColumns = ["userId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [
    Index(value = ["tokenHash"], unique = true),
    Index(value = ["userId"]),
  ],
)
data class SessionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val userId: Long,
  val tokenHash: String,
  val deviceLabel: String,
  val rememberMe: Boolean,
  val createdAtMs: Long,
  val lastActiveAtMs: Long,
  val expiresAtMs: Long,
  val isRevoked: Boolean = false,
)
