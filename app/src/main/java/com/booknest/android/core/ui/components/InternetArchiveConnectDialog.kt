package com.booknest.android.core.ui.components

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.booknest.android.core.ui.theme.BorderSubtle
import com.booknest.android.core.ui.theme.CanvasLight
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.CoralSoft
import com.booknest.android.core.ui.theme.DividerLight
import com.booknest.android.core.ui.theme.InkPrimary
import com.booknest.android.core.ui.theme.InkSecondary
import com.booknest.android.core.ui.theme.InputFill
import com.booknest.android.core.ui.theme.SurfaceWhite
import com.booknest.android.data.repository.InternetArchiveSession
import com.booknest.android.data.repository.InternetArchiveSessionManager
import com.booknest.android.data.repository.SignInResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InternetArchiveConnectDialog(
    onDismiss: () -> Unit,
    onConnected: (InternetArchiveSession) -> Unit,
    onSignInWithEmail: (suspend (email: String, password: String) -> SignInResult)? = null,
    initialUrl: String = InternetArchiveSessionManager.ARCHIVE_LOGIN_URL,
    title: String = "Connect Internet Archive",
    subtitle: String = "Borrow & read lending books directly inside BookNest",
    autoCloseOnLogin: Boolean = true,
) {
    // Prefer instant native email/password form when signing in; allow switching to WebView for signup/reset/loans
    val startsInNativeForm = onSignInWithEmail != null && autoCloseOnLogin &&
        initialUrl == InternetArchiveSessionManager.ARCHIVE_LOGIN_URL
    var activeWebUrl by remember { mutableStateOf(if (startsInNativeForm) null else initialUrl) }
    var webPageTitle by remember { mutableStateOf(title) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        if (activeWebUrl == null && onSignInWithEmail != null) {
            NativeInternetArchiveSignInContent(
                title = title,
                subtitle = subtitle,
                onDismiss = onDismiss,
                onConnected = onConnected,
                onSignInWithEmail = onSignInWithEmail,
                onOpenWebPage = { url, pageTitle ->
                    webPageTitle = pageTitle
                    activeWebUrl = url
                }
            )
        } else {
            WebInternetArchiveContent(
                url = activeWebUrl ?: initialUrl,
                title = webPageTitle,
                subtitle = subtitle,
                canReturnToNative = startsInNativeForm,
                autoCloseOnLogin = autoCloseOnLogin,
                onBackToNative = { activeWebUrl = null },
                onDismiss = onDismiss,
                onConnected = onConnected
            )
        }
    }
}

@Composable
private fun NativeInternetArchiveSignInContent(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onConnected: (InternetArchiveSession) -> Unit,
    onSignInWithEmail: suspend (email: String, password: String) -> SignInResult,
    onOpenWebPage: (url: String, pageTitle: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (isSubmitting) return
        scope.launch {
            isSubmitting = true
            errorMessage = null
            val result = onSignInWithEmail(email, password)
            isSubmitting = false
            if (result.success) {
                onConnected(result.session)
            } else {
                errorMessage = result.message
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasLight)
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Header bar
        Surface(
            color = CharcoalDark,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = SurfaceWhite
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = SurfaceWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = SurfaceWhite.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Identity badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CoralSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalance,
                        contentDescription = null,
                        tint = CoralAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sign in to archive.org",
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = "Fast direct sign-in — your password is never saved by BookNest.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }

            // Form Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SurfaceWhite,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            errorMessage = null
                        },
                        label = { Text("Internet Archive Email") },
                        placeholder = { Text("you@example.com") },
                        singleLine = true,
                        enabled = !isSubmitting,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CoralAccent,
                            unfocusedBorderColor = BorderSubtle,
                            focusedLabelColor = CoralAccent,
                            focusedContainerColor = InputFill.copy(alpha = 0.4f),
                            unfocusedContainerColor = InputFill.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorMessage = null
                        },
                        label = { Text("Password") },
                        singleLine = true,
                        enabled = !isSubmitting,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password",
                                    tint = InkSecondary
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CoralAccent,
                            unfocusedBorderColor = BorderSubtle,
                            focusedLabelColor = CoralAccent,
                            focusedContainerColor = InputFill.copy(alpha = 0.4f),
                            unfocusedContainerColor = InputFill.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CoralSoft,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralAccent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Button(
                        onClick = ::submit,
                        enabled = !isSubmitting && email.isNotBlank() && password.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CoralAccent,
                            contentColor = SurfaceWhite,
                            disabledContainerColor = CoralAccent.copy(alpha = 0.45f),
                            disabledContentColor = SurfaceWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                color = SurfaceWhite,
                                strokeWidth = 2.2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Signing in…",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        } else {
                            Text(
                                text = "Sign In & Connect",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }
            }

            // Helpful tip for Google-linked archive.org accounts
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceWhite,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = CoralAccent,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Signed up with Google on archive.org?",
                            style = MaterialTheme.typography.labelLarge,
                            color = InkPrimary
                        )
                        Text(
                            text = "Google blocks one-tap phone account pickers inside in-app browsers. Tap 'Set Password' below once with your Gmail to add an archive.org password, then sign in here in under a second.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
            }

            // Quick secondary actions (100% in-app)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        onOpenWebPage(
                            InternetArchiveSessionManager.ARCHIVE_SIGNUP_URL,
                            "Create Free IA Account"
                        )
                    }
                ) {
                    Text(
                        text = "Create Free Account",
                        color = CoralAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(
                    onClick = {
                        onOpenWebPage(
                            InternetArchiveSessionManager.ARCHIVE_FORGOT_PASSWORD_URL,
                            "Set / Reset Password"
                        )
                    }
                ) {
                    Text(
                        text = "Set Password",
                        color = InkPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onOpenWebPage(
                            InternetArchiveSessionManager.ARCHIVE_LOGIN_URL,
                            "Web Sign-In"
                        )
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Or use archive.org Web Sign-In",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebInternetArchiveContent(
    url: String,
    title: String,
    subtitle: String,
    canReturnToNative: Boolean,
    autoCloseOnLogin: Boolean,
    onBackToNative: () -> Unit,
    onDismiss: () -> Unit,
    onConnected: (InternetArchiveSession) -> Unit,
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var hasNotifiedConnected by remember { mutableStateOf(false) }

    fun checkSessionAndNotify() {
        if (!autoCloseOnLogin || hasNotifiedConnected) return
        val session = runCatching {
            val cm = CookieManager.getInstance()
            cm.flush()
            InternetArchiveSessionManager.parseArchiveCookies(
                cm.getCookie(InternetArchiveSessionManager.ARCHIVE_BASE_URL)
            )
        }.getOrNull() ?: return

        if (session.isConnected) {
            hasNotifiedConnected = true
            onConnected(session)
        }
    }

    LaunchedEffect(autoCloseOnLogin) {
        if (!autoCloseOnLogin) return@LaunchedEffect
        while (!hasNotifiedConnected) {
            delay(900L)
            checkSessionAndNotify()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { CookieManager.getInstance().flush() }
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasLight)
            .navigationBarsPadding()
    ) {
        Surface(
            color = CharcoalDark,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = if (canReturnToNative) onBackToNative else onDismiss) {
                        Icon(
                            imageVector = if (canReturnToNative) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Close,
                            contentDescription = if (canReturnToNative) "Back" else "Close",
                            tint = SurfaceWhite
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = SurfaceWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = SurfaceWhite.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { webViewRef?.reload() }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reload",
                            tint = SurfaceWhite
                        )
                    }
                }

                if (loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        color = CoralAccent,
                        trackColor = CharcoalDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceWhite)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = InkSecondary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Direct secure session with archive.org · Stays inside BookNest",
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DividerLight)
        )

        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.setSupportMultipleWindows(false)
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    settings.userAgentString = settings.userAgentString.replace("; wv", "")

                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)
                    cookieManager.setAcceptThirdPartyCookies(this, true)

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val scheme = request?.url?.scheme?.lowercase().orEmpty()
                            return scheme != "http" && scheme != "https"
                        }

                        override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                            super.onPageFinished(view, loadedUrl)
                            checkSessionAndNotify()
                        }

                        override fun doUpdateVisitedHistory(
                            view: WebView?,
                            loadedUrl: String?,
                            isReload: Boolean,
                        ) {
                            super.doUpdateVisitedHistory(view, loadedUrl, isReload)
                            checkSessionAndNotify()
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            loadProgress = newProgress
                        }
                    }

                    webViewRef = this
                    tag = url
                    loadUrl(url)
                }
            },
            update = { view ->
                if (view.tag != url) {
                    view.tag = url
                    view.loadUrl(url)
                }
            }
        )
    }
}
