package com.booknest.android.feature.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.booknest.android.core.ui.components.BookNestOutlinedButton
import com.booknest.android.core.ui.components.BookNestSolidButton
import com.booknest.android.core.ui.components.PrimaryArrowButton
import com.booknest.android.core.ui.components.SoftTextField
import com.booknest.android.core.ui.theme.BorderSubtle
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.CoralDarkText
import com.booknest.android.core.ui.theme.CoralSoft
import com.booknest.android.core.ui.theme.DividerLight
import com.booknest.android.core.ui.theme.InkMuted
import com.booknest.android.core.ui.theme.InkPrimary
import com.booknest.android.core.ui.theme.InkSecondary
import com.booknest.android.core.ui.theme.InputFill
import com.booknest.android.core.ui.theme.Literata
import com.booknest.android.core.ui.theme.SurfaceWhite
import com.booknest.android.data.model.UserProfile
import com.booknest.android.feature.splash.BookNestBrandEmblem

@Composable
fun AuthScreen(
    onBack: () -> Unit,
    onAuthenticated: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    BackHandler {
        if (!viewModel.handleBack()) {
            onBack()
        }
    }

    AnimatedContent(
        targetState = state.step,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "authStepTransition"
    ) { step ->
        when (step) {
            AuthStep.WELCOME -> AuthWelcomeScreen(
                state = state,
                onOpenSignIn = { viewModel.navigateTo(AuthStep.SIGN_IN) },
                onOpenSignUp = { viewModel.navigateTo(AuthStep.SIGN_UP) },
                onContinueWithDeviceAccount = {
                    viewModel.signInWithDeviceCredentials(context, onAuthenticated)
                },
                onSelectSavedProfile = { profile ->
                    viewModel.signInWithSavedProfile(profile, onAuthenticated)
                },
                onContinueAsGuest = { viewModel.continueAsGuest(onAuthenticated) }
            )

            AuthStep.SIGN_IN -> SignInScreen(
                state = state,
                onBack = { viewModel.navigateTo(AuthStep.WELCOME) },
                onEmailChange = viewModel::onEmailChange,
                onPasswordChange = viewModel::onPasswordChange,
                onSubmit = { viewModel.submitSignIn(onAuthenticated) },
                onUseDeviceCredentials = {
                    viewModel.signInWithDeviceCredentials(context, onAuthenticated)
                },
                onOpenForgotPassword = { viewModel.navigateTo(AuthStep.FORGOT_PASSWORD) },
                onSwitchToSignUp = { viewModel.navigateTo(AuthStep.SIGN_UP) },
                onContinueAsGuest = { viewModel.continueAsGuest(onAuthenticated) }
            )

            AuthStep.SIGN_UP -> SignUpScreen(
                state = state,
                onBack = { viewModel.navigateTo(AuthStep.WELCOME) },
                onNameChange = viewModel::onNameChange,
                onEmailChange = viewModel::onEmailChange,
                onPasswordChange = viewModel::onPasswordChange,
                onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
                onToggleSaveCredentials = viewModel::onToggleSaveToCredentialManager,
                onSubmit = { viewModel.submitSignUp(context, onAuthenticated) },
                onSwitchToSignIn = { viewModel.navigateTo(AuthStep.SIGN_IN) }
            )

            AuthStep.FORGOT_PASSWORD -> ForgotPasswordScreen(
                state = state,
                onBack = { viewModel.navigateTo(AuthStep.SIGN_IN) },
                onEmailChange = viewModel::onEmailChange,
                onPasswordChange = viewModel::onPasswordChange,
                onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
                onFindAccount = viewModel::lookupAccountForReset,
                onResetPassword = { viewModel.submitPasswordReset(onAuthenticated) }
            )
        }
    }
}

@Composable
private fun AuthWelcomeScreen(
    state: AuthUiState,
    onOpenSignIn: () -> Unit,
    onOpenSignUp: () -> Unit,
    onContinueWithDeviceAccount: () -> Unit,
    onSelectSavedProfile: (UserProfile) -> Unit,
    onContinueAsGuest: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceWhite)
            .verticalScroll(rememberScrollState())
    ) {
        // Editorial dark hero header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                .background(CharcoalDark)
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BookNestBrandEmblem(size = 82.dp)
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Welcome to Book",
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = Literata),
                    color = SurfaceWhite
                )
                Text(
                    text = "Nest",
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = Literata),
                    color = CoralAccent
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Your personal sanctuary for classics, university textbooks, borrowed modern books & audiobooks.",
                style = MaterialTheme.typography.bodyMedium,
                color = SurfaceWhite.copy(alpha = 0.72f),
                textAlign = TextAlign.Center
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Saved local profiles quick-switcher (1-tap sign back in!)
            if (state.savedAccounts.isNotEmpty()) {
                Text(
                    text = "Saved accounts on this phone",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary
                )
                state.savedAccounts.take(3).forEach { account ->
                    SavedProfileCard(
                        profile = account,
                        onClick = { onSelectSavedProfile(account) }
                    )
                }
                Spacer(Modifier.height(4.dp))
            }

            PrimaryArrowButton(
                text = "Sign In with Email",
                onClick = onOpenSignIn,
                enabled = !state.isSubmitting,
                modifier = Modifier.fillMaxWidth()
            )

            BookNestOutlinedButton(
                text = "Create Free Account",
                onClick = onOpenSignUp,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = DividerLight)
                Text("OR", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                HorizontalDivider(modifier = Modifier.weight(1f), color = DividerLight)
            }

            // Native Android Credential Manager button
            OutlinedButton(
                onClick = onContinueWithDeviceAccount,
                enabled = !state.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = CoralAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Sign in with Saved Phone Credential",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = InkPrimary
                )
            }

            AuthFeedbackBanners(state)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Continue as Guest Reader",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onContinueAsGuest)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun SavedProfileCard(
    profile: UserProfile,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = InputFill,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(CoralAccent),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = profile.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = SurfaceWhite
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = profile.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Continue as ${profile.name}",
                tint = InkSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SignInScreen(
    state: AuthUiState,
    onBack: () -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onUseDeviceCredentials: () -> Unit,
    onOpenForgotPassword: () -> Unit,
    onSwitchToSignUp: () -> Unit,
    onContinueAsGuest: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceWhite)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Spacer(Modifier.height(8.dp))
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = InkPrimary
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Sign in to BookNest",
                style = MaterialTheme.typography.headlineLarge,
                color = InkPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Welcome back — pick up right where you left off.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )

            Spacer(Modifier.height(26.dp))

            SoftTextField(
                value = state.email,
                onValueChange = onEmailChange,
                placeholder = "Enter your email address",
                label = "Email",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                )
            )

            Spacer(Modifier.height(14.dp))

            SoftTextField(
                value = state.password,
                onValueChange = onPasswordChange,
                placeholder = "Enter password",
                label = "Password",
                isPassword = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmit() })
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Use saved password",
                    style = MaterialTheme.typography.labelMedium,
                    color = CoralAccent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onUseDeviceCredentials)
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                )
                Text(
                    text = "Forgot password?",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenForgotPassword)
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }

            AuthFeedbackBanners(state)

            Spacer(Modifier.height(22.dp))

            BookNestSolidButton(
                text = if (state.isSubmitting) "Signing in…" else "Sign In",
                onClick = onSubmit,
                enabled = !state.isSubmitting,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Continue as Guest",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onContinueAsGuest)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Don't have an account? ",
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary
            )
            Text(
                text = "Create account",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = CoralAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onSwitchToSignUp)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun SignUpScreen(
    state: AuthUiState,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onToggleSaveCredentials: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onSwitchToSignIn: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceWhite)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Spacer(Modifier.height(8.dp))
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = InkPrimary
                )
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = "Create Account",
                style = MaterialTheme.typography.headlineLarge,
                color = InkPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Save your shelves, highlights, bookmarks, and reading streaks.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )

            Spacer(Modifier.height(22.dp))

            SoftTextField(
                value = state.name,
                onValueChange = onNameChange,
                placeholder = "Enter your full name",
                label = "Full Name",
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                )
            )

            Spacer(Modifier.height(12.dp))

            SoftTextField(
                value = state.email,
                onValueChange = onEmailChange,
                placeholder = "Enter your email address",
                label = "Email",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                )
            )

            Spacer(Modifier.height(12.dp))

            SoftTextField(
                value = state.password,
                onValueChange = onPasswordChange,
                placeholder = "Create password (6+ characters)",
                label = "Password",
                isPassword = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next
                )
            )

            if (state.password.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                PasswordStrengthBar(
                    score = state.passwordStrengthScore,
                    label = state.passwordStrengthLabel
                )
            }

            Spacer(Modifier.height(12.dp))

            SoftTextField(
                value = state.confirmPassword,
                onValueChange = onConfirmPasswordChange,
                placeholder = "Re-enter password",
                label = "Confirm Password",
                isPassword = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmit() })
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onToggleSaveCredentials(!state.saveToCredentialManager) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = state.saveToCredentialManager,
                    onCheckedChange = onToggleSaveCredentials,
                    colors = CheckboxDefaults.colors(checkedColor = CoralAccent)
                )
                Text(
                    text = "Save to Android Password Manager for 1-tap sign-in",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }

            AuthFeedbackBanners(state)

            Spacer(Modifier.height(18.dp))

            BookNestSolidButton(
                text = if (state.isSubmitting) "Creating account…" else "Create Free Account",
                onClick = onSubmit,
                enabled = !state.isSubmitting,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 22.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Already have an account? ",
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary
            )
            Text(
                text = "Sign in",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = CoralAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onSwitchToSignIn)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun ForgotPasswordScreen(
    state: AuthUiState,
    onBack: () -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onFindAccount: () -> Unit,
    onResetPassword: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceWhite)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back to sign in",
                tint = InkPrimary
            )
        }

        Spacer(Modifier.height(16.dp))

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CoralSoft,
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.LockReset,
                    contentDescription = null,
                    tint = CoralAccent,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = "Reset Password",
            style = MaterialTheme.typography.headlineLarge,
            color = InkPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (state.resetAccountMatch == null) {
                "Enter the email address linked to your BookNest profile on this device."
            } else {
                "Set a new password for ${state.resetAccountMatch.name} (${state.resetAccountMatch.email})."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = InkSecondary
        )

        Spacer(Modifier.height(24.dp))

        SoftTextField(
            value = state.email,
            onValueChange = onEmailChange,
            placeholder = "Enter account email",
            label = "Email",
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = if (state.resetAccountMatch == null) ImeAction.Done else ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onDone = { if (state.resetAccountMatch == null) onFindAccount() }
            )
        )

        if (state.resetAccountMatch != null) {
            Spacer(Modifier.height(14.dp))

            SoftTextField(
                value = state.password,
                onValueChange = onPasswordChange,
                placeholder = "Enter new password (6+ characters)",
                label = "New Password",
                isPassword = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next
                )
            )

            if (state.password.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                PasswordStrengthBar(
                    score = state.passwordStrengthScore,
                    label = state.passwordStrengthLabel
                )
            }

            Spacer(Modifier.height(14.dp))

            SoftTextField(
                value = state.confirmPassword,
                onValueChange = onConfirmPasswordChange,
                placeholder = "Confirm new password",
                label = "Confirm Password",
                isPassword = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onResetPassword() })
            )
        }

        AuthFeedbackBanners(state)

        Spacer(Modifier.height(24.dp))

        BookNestSolidButton(
            text = when {
                state.isSubmitting -> "Please wait…"
                state.resetAccountMatch == null -> "Find My Account"
                else -> "Update Password & Sign In"
            },
            onClick = {
                if (state.resetAccountMatch == null) onFindAccount() else onResetPassword()
            },
            enabled = !state.isSubmitting,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PasswordStrengthBar(
    score: Int,
    label: String
) {
    val activeColor = when (score) {
        1 -> Color(0xFFD9534F)
        2 -> Color(0xFFE6A23C)
        3 -> Color(0xFF35A862)
        else -> Color(0xFF1E7E34)
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (i in 1..4) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (i <= score) activeColor else DividerLight)
                )
            }
        }
        Text(
            text = "Password strength: $label",
            style = MaterialTheme.typography.labelSmall,
            color = activeColor
        )
    }
}

@Composable
private fun AuthFeedbackBanners(state: AuthUiState) {
    state.errorMessage?.let { err ->
        Spacer(Modifier.height(12.dp))
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = CoralSoft,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = CoralDarkText,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }

    state.infoMessage?.let { msg ->
        Spacer(Modifier.height(12.dp))
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = InputFill,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (state.resetAccountMatch != null) Icons.Rounded.CheckCircle else Icons.Rounded.PersonOutline,
                    contentDescription = null,
                    tint = CoralAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        }
    }
}
