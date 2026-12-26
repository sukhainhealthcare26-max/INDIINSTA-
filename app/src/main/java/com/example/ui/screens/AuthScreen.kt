package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.preferences.ConsentPreferences
import com.example.ui.components.PhoneAuthSection
import com.example.ui.components.attemptAutoSignIn
import com.example.ui.components.onGoogleSignInClicked
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgGradientOrange
import com.example.ui.theme.IgGradientPink
import com.example.ui.theme.IgGradientPurple
import com.example.ui.theme.InstagramStoryBrush

enum class AuthMode {
    LOGIN,
    SIGN_UP
}

data class SignUpProfileDraft(
    val username: String,
    val displayName: String,
    val bio: String
)

object AuthValidation {
    private val USERNAME_REGEX = Regex("^[a-z0-9._]{3,30}$")

    fun normalizeUsername(raw: String): String =
        raw.trim().removePrefix("@").lowercase()

    fun validateUsername(raw: String): String? {
        val clean = normalizeUsername(raw)
        return when {
            clean.isBlank() -> "Choose a username to get started"
            clean.length < 3 -> "Username must be at least 3 characters"
            clean.length > 30 -> "Username must be 30 characters or fewer"
            !USERNAME_REGEX.matches(clean) -> "Use only lowercase letters, numbers, dots, or underscores"
            else -> null
        }
    }

    fun validateDisplayName(raw: String): String? {
        val clean = raw.trim()
        return when {
            clean.isBlank() -> "Enter your display name"
            clean.length > 80 -> "Display name must be 80 characters or fewer"
            else -> null
        }
    }
}

/**
 * Full-screen Log In & Sign Up interface backed by Jetpack Credential Manager
 * Google Sign-In (`GetSignInWithGoogleOption`) and silent startup credential check
 * (`GetGoogleIdOption`). Supports both returning-user Log In and new-account
 * onboarding Sign Up (with validated handle, display name, and bio saved to Firestore).
 */
@Composable
fun AuthScreen(
    onAuthSuccess: (SignUpProfileDraft?) -> Unit,
    modifier: Modifier = Modifier,
    initialMode: AuthMode = AuthMode.LOGIN,
    allowAutoSignIn: Boolean = true,
    onGoogleSignInOverride: ((SignUpProfileDraft?) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var authMode by remember { mutableStateOf(initialMode) }
    var usePhoneAuth by remember { mutableStateOf(false) }
    var consentAccepted by remember {
        mutableStateOf(ConsentPreferences.hasAcceptedCurrentPolicy(context))
    }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }

    var usernameError by remember { mutableStateOf<String?>(null) }
    var displayNameError by remember { mutableStateOf<String?>(null) }
    var authError by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var isCheckingSession by remember { mutableStateOf(allowAutoSignIn) }

    val consentRequiredMsg = stringResource(R.string.privacy_consent_required_error)

    if (showPrivacyPolicy) {
        PrivacyPolicyScreen(
            onBack = { showPrivacyPolicy = false },
            showAcceptAction = true,
            onAccept = {
                ConsentPreferences.setAcceptedCurrentPolicy(context, true)
                consentAccepted = true
                authError = null
                showPrivacyPolicy = false
            }
        )
        return
    }

    LaunchedEffect(allowAutoSignIn) {
        if (!allowAutoSignIn) {
            isCheckingSession = false
            return@LaunchedEffect
        }
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingSession = false
                onAuthSuccess(null)
            },
            onUnauthenticated = {
                isCheckingSession = false
            },
            scope = scope
        )
    }

    fun launchGoogleAuth(draft: SignUpProfileDraft?) {
        focusManager.clearFocus()
        if (!consentAccepted) {
            authError = consentRequiredMsg
            return
        }
        authError = null
        val customHandler = onGoogleSignInOverride
        if (customHandler != null) {
            customHandler(draft)
            return
        }
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess(draft)
            },
            onAuthError = { message ->
                isLoading = false
                authError = message
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
                authError = "Sign-in was cancelled. Select a Google account to continue."
            }
        )
    }

    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        IgGradientPurple.copy(alpha = 0.06f),
                        IgGradientPink.copy(alpha = 0.05f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("auth_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 460.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                // Brand Emblem
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(InstagramStoryBrush)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "InstaIndi Logo",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "InstaIndi",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("auth_brand_title")
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Photos, Reels, Stories & End-to-End Encrypted Chats",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Mode Switcher (Log In | Sign Up)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AuthModeTab(
                            label = "Log In",
                            selected = authMode == AuthMode.LOGIN,
                            onClick = {
                                authMode = AuthMode.LOGIN
                                authError = null
                            },
                            testTag = "auth_mode_login",
                            modifier = Modifier.weight(1f)
                        )
                        AuthModeTab(
                            label = "Sign Up",
                            selected = authMode == AuthMode.SIGN_UP,
                            onClick = {
                                authMode = AuthMode.SIGN_UP
                                authError = null
                            },
                            testTag = "auth_mode_signup",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Auth Card
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        AnimatedVisibility(visible = authError != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 14.dp)
                                    .testTag("auth_error_banner")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = authError.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { authError = null },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Dismiss error",
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = authMode,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "auth_mode_content"
                        ) { mode ->
                            when (mode) {
                                AuthMode.LOGIN -> {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "Welcome back",
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Log in with your Google account to access your personalized feed, looping Reels, and encrypted direct messages.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Spacer(modifier = Modifier.height(14.dp))

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            FilterChip(
                                                selected = !usePhoneAuth,
                                                onClick = {
                                                    usePhoneAuth = false
                                                    authError = null
                                                },
                                                label = { Text(stringResource(R.string.phone_auth_tab_google)) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("auth_method_google")
                                            )
                                            FilterChip(
                                                selected = usePhoneAuth,
                                                onClick = {
                                                    usePhoneAuth = true
                                                    authError = null
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Phone,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                label = { Text(stringResource(R.string.phone_auth_tab_otp)) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("auth_method_phone")
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(14.dp))

                                        if (usePhoneAuth) {
                                            PhoneAuthSection(
                                                isConsentAccepted = consentAccepted,
                                                onConsentRequired = { authError = consentRequiredMsg },
                                                onAuthSuccess = { onAuthSuccess(null) },
                                                onError = { authError = it },
                                                isExternalLoading = isCheckingSession
                                            )
                                        } else {
                                        Button(
                                            onClick = { launchGoogleAuth(draft = null) },
                                            enabled = !isLoading && !isCheckingSession,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = IgBlue,
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .testTag("auth_google_login_button")
                                        ) {
                                            if (isLoading || isCheckingSession) {
                                                CircularProgressIndicator(
                                                    color = Color.White,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = if (isCheckingSession) "Checking session..." else "Signing in...",
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 15.sp
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Login,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = "Sign in with Google",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp
                                                )
                                            }
                                        }
                                        }

                                        Spacer(modifier = Modifier.height(14.dp))

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "New to InstaIndi?",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            TextButton(
                                                onClick = {
                                                    authMode = AuthMode.SIGN_UP
                                                    authError = null
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("auth_switch_to_signup")
                                            ) {
                                                Text(
                                                    text = "Create an account",
                                                    color = IgBlue,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }

                                AuthMode.SIGN_UP -> {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "Create your account",
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Pick your handle and profile name, then verify with Google.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Spacer(modifier = Modifier.height(16.dp))

                                        OutlinedTextField(
                                            value = username,
                                            onValueChange = { next ->
                                                username = next
                                                if (usernameError != null) {
                                                    usernameError = AuthValidation.validateUsername(next)
                                                }
                                            },
                                            label = { Text("Username") },
                                            placeholder = { Text("creative_explorer") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.AlternateEmail,
                                                    contentDescription = null
                                                )
                                            },
                                            isError = usernameError != null,
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(
                                                capitalization = KeyboardCapitalization.None,
                                                imeAction = ImeAction.Next
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = IgBlue
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("signup_username_input")
                                        )
                                        if (usernameError != null) {
                                            Text(
                                                text = usernameError.orEmpty(),
                                                color = MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier
                                                    .padding(top = 4.dp, start = 4.dp)
                                                    .testTag("signup_username_error")
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(12.dp))

                                        OutlinedTextField(
                                            value = displayName,
                                            onValueChange = { next ->
                                                displayName = next
                                                if (displayNameError != null) {
                                                    displayNameError = AuthValidation.validateDisplayName(next)
                                                }
                                            },
                                            label = { Text("Display Name") },
                                            placeholder = { Text("Aria Vance") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Person,
                                                    contentDescription = null
                                                )
                                            },
                                            isError = displayNameError != null,
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(
                                                capitalization = KeyboardCapitalization.Words,
                                                imeAction = ImeAction.Next
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = IgBlue
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("signup_display_name_input")
                                        )
                                        if (displayNameError != null) {
                                            Text(
                                                text = displayNameError.orEmpty(),
                                                color = MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier
                                                    .padding(top = 4.dp, start = 4.dp)
                                                    .testTag("signup_display_name_error")
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(12.dp))

                                        OutlinedTextField(
                                            value = bio,
                                            onValueChange = { if (it.length <= 160) bio = it },
                                            label = { Text("Bio (optional)") },
                                            placeholder = { Text("Photographer • Reels & Stories") },
                                            maxLines = 3,
                                            keyboardOptions = KeyboardOptions(
                                                capitalization = KeyboardCapitalization.Sentences,
                                                imeAction = ImeAction.Done
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onDone = { focusManager.clearFocus() }
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = IgBlue
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("signup_bio_input")
                                        )

                                        Spacer(modifier = Modifier.height(12.dp))

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            FilterChip(
                                                selected = !usePhoneAuth,
                                                onClick = {
                                                    usePhoneAuth = false
                                                    authError = null
                                                },
                                                label = { Text(stringResource(R.string.phone_auth_tab_google)) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("signup_method_google")
                                            )
                                            FilterChip(
                                                selected = usePhoneAuth,
                                                onClick = {
                                                    usePhoneAuth = true
                                                    authError = null
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Phone,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                label = { Text(stringResource(R.string.phone_auth_tab_otp)) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("signup_method_phone")
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(12.dp))

                                        if (usePhoneAuth) {
                                            PhoneAuthSection(
                                                isConsentAccepted = consentAccepted,
                                                onConsentRequired = { authError = consentRequiredMsg },
                                                onAuthSuccess = {
                                                    onAuthSuccess(
                                                        SignUpProfileDraft(
                                                            username = AuthValidation.normalizeUsername(username),
                                                            displayName = displayName.trim(),
                                                            bio = bio.trim()
                                                        )
                                                    )
                                                },
                                                onError = { authError = it },
                                                isExternalLoading = isCheckingSession,
                                                onBeforeStart = {
                                                    val uErr = AuthValidation.validateUsername(username)
                                                    val dErr = AuthValidation.validateDisplayName(displayName)
                                                    usernameError = uErr
                                                    displayNameError = dErr
                                                    uErr == null && dErr == null
                                                }
                                            )
                                        } else {
                                        Button(
                                            onClick = {
                                                val uErr = AuthValidation.validateUsername(username)
                                                val dErr = AuthValidation.validateDisplayName(displayName)
                                                usernameError = uErr
                                                displayNameError = dErr
                                                if (uErr == null && dErr == null) {
                                                    val draft = SignUpProfileDraft(
                                                        username = AuthValidation.normalizeUsername(username),
                                                        displayName = displayName.trim(),
                                                        bio = bio.trim()
                                                    )
                                                    launchGoogleAuth(draft = draft)
                                                }
                                            },
                                            enabled = !isLoading && !isCheckingSession,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = IgBlue,
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .testTag("auth_google_signup_button")
                                        ) {
                                            if (isLoading) {
                                                CircularProgressIndicator(
                                                    color = Color.White,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text("Creating account...", fontWeight = FontWeight.SemiBold)
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.PersonAdd,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = "Sign up with Google",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp
                                                )
                                            }
                                        }
                                        }

                                        Spacer(modifier = Modifier.height(12.dp))

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Already have an account?",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            TextButton(
                                                onClick = {
                                                    authMode = AuthMode.LOGIN
                                                    authError = null
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("auth_switch_to_login")
                                            ) {
                                                Text(
                                                    text = "Log in",
                                                    color = IgBlue,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = !consentAccepted
                                    consentAccepted = next
                                    ConsentPreferences.setAcceptedCurrentPolicy(context, next)
                                    if (next) authError = null
                                }
                                .testTag("auth_privacy_consent_row")
                        ) {
                            Checkbox(
                                checked = consentAccepted,
                                onCheckedChange = { checked ->
                                    consentAccepted = checked
                                    ConsentPreferences.setAcceptedCurrentPolicy(context, checked)
                                    if (checked) authError = null
                                },
                                modifier = Modifier.testTag("auth_privacy_consent_checkbox")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.privacy_consent_checkbox),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = { showPrivacyPolicy = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("auth_privacy_policy_link")
                                ) {
                                    Text(
                                        text = stringResource(R.string.privacy_consent_link),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = IgBlue
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Secured with Google Sign-In, Phone OTP & Firebase Auth",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun AuthModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
