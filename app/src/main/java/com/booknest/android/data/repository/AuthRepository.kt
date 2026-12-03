package com.booknest.android.data.repository

import com.booknest.android.data.local.LocalUserDao
import com.booknest.android.data.local.LocalUserEntity
import com.booknest.android.data.local.PasswordHasher
import com.booknest.android.data.local.PreferencesRepository
import com.booknest.android.data.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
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

    val savedAccounts: Flow<List<UserProfile>> = userDao.observeAllUsers().map { entities ->
        entities.map { UserProfile(id = it.id, name = it.name, email = it.email, isGuest = false) }
    }

    suspend fun signUp(name: String, email: String, password: String): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            val cleanName = name.trim()
            val cleanEmail = email.trim().lowercase()
            if (cleanName.length < 2) {
                return@withContext Result.failure(IllegalArgumentException("Please enter your full name (at least 2 characters)."))
            }
            if (cleanEmail.length < 5 || !cleanEmail.contains("@") || !cleanEmail.substringAfter("@").contains(".")) {
                return@withContext Result.failure(IllegalArgumentException("Please enter a valid email address."))
            }
            if (password.length < 6) {
                return@withContext Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
            }

            if (userDao.findByEmail(cleanEmail) != null) {
                return@withContext Result.failure(IllegalStateException("An account with this email already exists. Sign in instead."))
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
                ?: return@withContext Result.failure(
                    IllegalStateException("No account found for $identifier. Tap Create Account below!")
                )

            if (!PasswordHasher.verify(password, existing.salt, existing.passwordHash)) {
                return@withContext Result.failure(
                    IllegalStateException("Incorrect password. Tap 'Forgot password?' if you need to reset it.")
                )
            }

            prefs.setActiveUser(existing.id)
            Result.success(UserProfile(existing.id, existing.name, existing.email, isGuest = false))
        }

    suspend fun signInSavedAccount(userId: String): Result<UserProfile> = withContext(Dispatchers.IO) {
        val existing = userDao.findById(userId)
            ?: return@withContext Result.failure(IllegalStateException("Account not found."))
        prefs.setActiveUser(existing.id)
        Result.success(UserProfile(existing.id, existing.name, existing.email, isGuest = false))
    }

    /**
     * Signs in or provisions a profile returned by Android Credential Manager / Google Identity.
     */
    suspend fun signInWithVerifiedIdentity(email: String, displayName: String?): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            val cleanEmail = email.trim().lowercase()
            if (cleanEmail.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Selected credential had no email."))
            }
            val existing = userDao.findByEmail(cleanEmail)
            if (existing != null) {
                prefs.setActiveUser(existing.id)
                return@withContext Result.success(
                    UserProfile(existing.id, existing.name, existing.email, isGuest = false)
                )
            }

            val fallbackName = displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() }
            val salt = PasswordHasher.generateSalt()
            val randomSecret = UUID.randomUUID().toString()
            val created = LocalUserEntity(
                id = UUID.randomUUID().toString(),
                name = fallbackName,
                email = cleanEmail,
                salt = salt,
                passwordHash = PasswordHasher.hash(randomSecret, salt),
                createdAt = System.currentTimeMillis()
            )
            userDao.insertUser(created)
            prefs.setActiveUser(created.id)
            Result.success(UserProfile(created.id, created.name, created.email, isGuest = false))
        }

    suspend fun findAccountForReset(email: String): Result<UserProfile> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return@withContext Result.failure(IllegalArgumentException("Enter the email address for your account."))
        }
        val existing = userDao.findByEmail(cleanEmail)
            ?: return@withContext Result.failure(
                IllegalStateException("No account found on this device for $cleanEmail.")
            )
        Result.success(UserProfile(existing.id, existing.name, existing.email, isGuest = false))
    }

    suspend fun resetPassword(email: String, newPassword: String): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            val cleanEmail = email.trim().lowercase()
            if (newPassword.length < 6) {
                return@withContext Result.failure(
                    IllegalArgumentException("New password must be at least 6 characters.")
                )
            }
            val existing = userDao.findByEmail(cleanEmail)
                ?: return@withContext Result.failure(IllegalStateException("Account not found."))

            val newSalt = PasswordHasher.generateSalt()
            val newHash = PasswordHasher.hash(newPassword, newSalt)
            userDao.updatePassword(existing.id, newSalt, newHash)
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
