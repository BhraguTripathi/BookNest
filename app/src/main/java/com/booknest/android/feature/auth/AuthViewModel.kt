package com.booknest.android.feature.auth

import android.content.Context
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPasswordOption
import androidx.credentials.PasswordCredential
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.booknest.android.data.model.UserProfile
import com.booknest.android.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AuthStep {
    WELCOME,
    SIGN_IN,
    SIGN_UP,
    FORGOT_PASSWORD
}

data class AuthUiState(
    val step: AuthStep = AuthStep.WELCOME,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val resetAccountMatch: UserProfile? = null,
    val savedAccounts: List<UserProfile> = emptyList(),
    val saveToCredentialManager: Boolean = true,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
) {
    val passwordStrengthScore: Int
        get() {
            if (password.isEmpty()) return 0
            var score = 0
            if (password.length >= 6) score++
            if (password.length >= 10) score++
            if (password.any { it.isDigit() } && password.any { it.isLetter() }) score++
            if (password.any { it.isUpperCase() } || password.any { !it.isLetterOrDigit() }) score++
            return score.coerceIn(1, 4)
        }

    val passwordStrengthLabel: String
        get() = when (passwordStrengthScore) {
            0 -> ""
            1 -> "Weak"
            2 -> "Fair"
            3 -> "Good"
            else -> "Strong"
        }
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.savedAccounts.collect { accounts ->
                _uiState.update { cur ->
                    cur.copy(savedAccounts = accounts)
                }
            }
        }
    }

    fun navigateTo(step: AuthStep) {
        _uiState.update {
            it.copy(
                step = step,
                password = "",
                confirmPassword = "",
                resetAccountMatch = null,
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    /** Returns true if handled internally (navigated back to Welcome), false if caller should pop route. */
    fun handleBack(): Boolean {
        val current = _uiState.value.step
        return when (current) {
            AuthStep.WELCOME -> false
            AuthStep.FORGOT_PASSWORD -> {
                navigateTo(AuthStep.SIGN_IN)
                true
            }
            AuthStep.SIGN_IN, AuthStep.SIGN_UP -> {
                navigateTo(AuthStep.WELCOME)
                true
            }
        }
    }

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value, errorMessage = null) }
    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value, errorMessage = null) }
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, errorMessage = null) }
    fun onConfirmPasswordChange(value: String) = _uiState.update { it.copy(confirmPassword = value, errorMessage = null) }
    fun onToggleSaveToCredentialManager(enabled: Boolean) =
        _uiState.update { it.copy(saveToCredentialManager = enabled) }

    fun submitSignIn(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
            authRepository.signIn(state.email, state.password)
                .onSuccess {
                    _uiState.update { it.copy(isSubmitting = false) }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = err.message ?: "Could not sign in."
                        )
                    }
                }
        }
    }

    fun submitSignUp(activityContext: Context, onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.isSubmitting) return
        if (state.password != state.confirmPassword) {
            _uiState.update { it.copy(errorMessage = "Passwords do not match.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
            authRepository.signUp(state.name, state.email, state.password)
                .onSuccess { profile ->
                    if (state.saveToCredentialManager) {
                        runCatching {
                            val credentialManager = CredentialManager.create(activityContext)
                            credentialManager.createCredential(
                                context = activityContext,
                                request = CreatePasswordRequest(
                                    id = profile.email,
                                    password = state.password
                                )
                            )
                        }
                    }
                    _uiState.update { it.copy(isSubmitting = false) }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = err.message ?: "Could not create account."
                        )
                    }
                }
        }
    }

    fun signInWithSavedProfile(profile: UserProfile, onSuccess: () -> Unit) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            authRepository.signInSavedAccount(profile.id)
                .onSuccess {
                    _uiState.update { it.copy(isSubmitting = false) }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isSubmitting = false, errorMessage = err.message ?: "Could not switch account.")
                    }
                }
        }
    }

    /**
     * Launches Android's native Credential Manager bottom sheet to pick saved device passwords
     * or accounts without opening any external browser.
     */
    fun signInWithDeviceCredentials(activityContext: Context, onSuccess: () -> Unit) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
            runCatching {
                val credentialManager = CredentialManager.create(activityContext)
                val request = GetCredentialRequest(
                    credentialOptions = listOf(GetPasswordOption())
                )
                val result = credentialManager.getCredential(
                    context = activityContext,
                    request = request
                )
                when (val cred = result.credential) {
                    is PasswordCredential -> {
                        val signInRes = authRepository.signIn(cred.id, cred.password)
                        if (signInRes.isSuccess) {
                            signInRes.getOrThrow()
                        } else {
                            authRepository.signInWithVerifiedIdentity(
                                email = cred.id,
                                displayName = cred.id.substringBefore("@")
                            ).getOrThrow()
                        }
                    }
                    else -> throw NoCredentialException("Unsupported credential type")
                }
            }.onSuccess {
                _uiState.update { it.copy(isSubmitting = false) }
                onSuccess()
            }.onFailure { err ->
                when (err) {
                    is GetCredentialCancellationException -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                    }
                    is NoCredentialException -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                step = AuthStep.SIGN_UP,
                                infoMessage = "No saved BookNest credential on this device yet — create one below and Android Password Manager will remember it for 1-tap sign-in."
                            )
                        }
                    }
                    else -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                step = AuthStep.SIGN_IN,
                                infoMessage = "Sign in with your email below, or create a free BookNest account."
                            )
                        }
                    }
                }
            }
        }
    }

    fun lookupAccountForReset() {
        val state = _uiState.value
        if (state.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
            authRepository.findAccountForReset(state.email)
                .onSuccess { profile ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            resetAccountMatch = profile,
                            infoMessage = "Account found for ${profile.name}. Choose a new password below."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            resetAccountMatch = null,
                            errorMessage = err.message ?: "Account not found."
                        )
                    }
                }
        }
    }

    fun submitPasswordReset(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.isSubmitting) return
        if (state.password != state.confirmPassword) {
            _uiState.update { it.copy(errorMessage = "New passwords do not match.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            authRepository.resetPassword(state.email, state.password)
                .onSuccess {
                    _uiState.update { it.copy(isSubmitting = false) }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = err.message ?: "Could not reset password."
                        )
                    }
                }
        }
    }

    fun continueAsGuest(onSuccess: () -> Unit) {
        viewModelScope.launch {
            authRepository.continueAsGuest("Reader")
            onSuccess()
        }
    }
}
