package com.booknest.android.data.repository

import com.booknest.android.data.local.LocalUserDao
import com.booknest.android.data.local.LocalUserEntity
import com.booknest.android.data.local.PasswordHasher
import com.booknest.android.data.local.PreferencesRepository
import com.booknest.android.data.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val userDao: LocalUserDao,
    private val prefs: PreferencesRepository
) {
    val activeProfile: Flow<UserProfile?> = combine(
        prefs.activeUserId,
        prefs.isGuestMode,
        prefs.guestName
    ) { userId, isGuest, guestName ->
        when {
            !userId.isNullOrBlank() -> {
                val user = withContext(Dispatchers.IO) { userDao.findById(userId) }
                user?.let { UserProfile(id = it.id, name = it.name, email = it.email, isGuest = false) }
            }
            isGuest -> UserProfile(id = "guest", name = guestName, email = "Guest reader", isGuest = true)
            else -> null
        }
    }

    suspend fun signUp(name: String, email: String, password: String): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            val cleanName = name.trim()
            val cleanEmail = email.trim().lowercase()
            if (cleanName.length < 2) return@withContext Result.failure(IllegalArgumentException("Please enter your name."))
            if (cleanEmail.length < 4 || !cleanEmail.contains("@")) {
                return@withContext Result.failure(IllegalArgumentException("Please enter a valid email address."))
            }
            if (password.length < 6) {
                return@withContext Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
            }

            if (userDao.findByEmail(cleanEmail) != null) {
                return@withContext Result.failure(IllegalStateException("An account with this email already exists."))
            }

            val salt = PasswordHasher.generateSalt()
            val entity = LocalUserEntity(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                email = cleanEmail,
                salt = salt,
                passwordHash = PasswordHasher.hash(password, salt),
                createdAt = System.currentTimeMillis()
            )
            userDao.insertUser(entity)
            prefs.setActiveUser(entity.id)
            Result.success(UserProfile(entity.id, entity.name, entity.email, isGuest = false))
        }

    suspend fun signIn(emailOrPhone: String, password: String): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            val identifier = emailOrPhone.trim().lowercase()
            if (identifier.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Enter your email address."))
            }
            if (password.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Enter your password."))
            }

            val existing = userDao.findByEmail(identifier)
                ?: return@withContext Result.failure(IllegalStateException("No local account found for this email. Tap Sign up below!"))

            if (!PasswordHasher.verify(password, existing.salt, existing.passwordHash)) {
                return@withContext Result.failure(IllegalStateException("Incorrect password. Please try again."))
            }

            prefs.setActiveUser(existing.id)
            Result.success(UserProfile(existing.id, existing.name, existing.email, isGuest = false))
        }

    suspend fun continueAsGuest(name: String = "Reader") {
        prefs.setGuestSession(name)
    }

    suspend fun updateDisplayName(profile: UserProfile, newName: String) = withContext(Dispatchers.IO) {
        val clean = newName.trim().ifEmpty { return@withContext }
        if (profile.isGuest) {
            prefs.updateGuestName(clean)
        } else {
            userDao.updateName(profile.id, clean)
            prefs.setActiveUser(profile.id)
        }
    }

    suspend fun signOut() {
        prefs.clearSession()
    }
}
