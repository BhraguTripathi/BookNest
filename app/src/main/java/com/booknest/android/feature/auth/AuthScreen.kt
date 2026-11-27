package com.booknest.android.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.booknest.android.core.ui.components.BookNestSolidButton
import com.booknest.android.core.ui.components.SoftTextField
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.CoralDarkText
import com.booknest.android.core.ui.theme.CoralSoft
import com.booknest.android.core.ui.theme.InkPrimary
import com.booknest.android.core.ui.theme.InkSecondary
import com.booknest.android.core.ui.theme.SurfaceWhite

@Composable
fun AuthScreen(
    onBack: () -> Unit,
    onAuthenticated: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceWhite)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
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
                text = if (state.isSignUpMode) "Create BookNest Account" else "Sign in Using BookNest",
                style = MaterialTheme.typography.headlineLarge,
                color = InkPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (state.isSignUpMode) {
                    "Start your free library of classics, textbooks & audiobooks"
                } else {
                    "Unlock a world of connections with BookNest"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )

            Spacer(Modifier.height(28.dp))

            if (state.isSignUpMode) {
                SoftTextField(
                    value = state.name,
                    onValueChange = viewModel::onNameChange,
                    placeholder = "Enter your full name",
                    label = "Name",
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                Spacer(Modifier.height(14.dp))
            }

            SoftTextField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                placeholder = "Enter phone number or Email",
                label = "Email",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                )
            )

            Spacer(Modifier.height(14.dp))

            SoftTextField(
                value = state.password,
                onValueChange = viewModel::onPasswordChange,
                placeholder = "Enter password",
                label = "Password",
                isPassword = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { viewModel.submit(onAuthenticated) })
            )

            if (!state.isSignUpMode) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = "forgot password?",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = viewModel::showForgotPasswordNote)
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            }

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
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }

            Spacer(Modifier.height(24.dp))

            BookNestSolidButton(
                text = if (state.isSignUpMode) "Sign up" else "Sign in",
                onClick = { viewModel.submit(onAuthenticated) },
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
                        .clickable { viewModel.continueAsGuest(onAuthenticated) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Bottom toggle matching screenshot 2 ("Don't have an account? Sign up" in coral)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (state.isSignUpMode) "Already have an account? " else "Don't have an account? ",
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary
            )
            Text(
                text = if (state.isSignUpMode) "Sign in" else "Sign up",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = CoralAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = viewModel::toggleMode)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}
