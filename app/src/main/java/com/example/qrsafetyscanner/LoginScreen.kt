package com.example.qrsafetyscanner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qrsafetyscanner.ui.theme.QRSafetyScannerTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val HeaderBlueTop = Color(0xFF2563EB)
private val HeaderBlueBottom = Color(0xFF1E40AF)
private val BrandBlue = Color(0xFF1D4ED8)
private val TextPrimary = Color(0xFF111827)
private val TextSecondary = Color(0xFF6B7280)
private val FieldBackground = Color(0xFFF8FAFF)
private val FieldBorder = Color(0xFFCBD5E1)
private val FieldIconTint = Color(0xFF4B5563)
private val DividerColor = Color(0xFFE5E7EB)
private val ErrorRed = Color(0xFFDC2626)

private val SuccessBg = Color(0xFFECFDF5)
private val SuccessBorder = Color(0xFF86EFAC)
private val SuccessText = Color(0xFF166534)

private val InfoBg = Color(0xFFEFF6FF)
private val InfoBorder = Color(0xFF93C5FD)
private val InfoText = Color(0xFF1E40AF)

private val EmailPattern = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
private const val DEMO_RESET_CODE = "123456"

private enum class AuthPage {
    SIGN_IN,
    CREATE_ACCOUNT,
    FORGOT_PASSWORD
}

private enum class ForgotPasswordStep {
    ENTER_EMAIL,
    RESET_PASSWORD
}

private data class DialogMessage(
    val title: String,
    val body: String
)

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    isGoogleLoading: Boolean = false,
    errorMessage: String? = null,
    onClearError: () -> Unit = {},
    onSignInClick: (String, String) -> Unit = { _, _ -> },
    onCreateAccountSubmit: (String, String, String) -> Unit = { _, _, _ -> },
    onGoogleClick: () -> Unit = {},
    onDebugSkipClick: (() -> Unit)? = null,
    onForgotPasswordClick: () -> Unit = {},
    onCreateAccountClick: () -> Unit = {}
) {
    var currentPage by rememberSaveable { mutableStateOf(AuthPage.SIGN_IN) }
    var forgotStep by rememberSaveable { mutableStateOf(ForgotPasswordStep.ENTER_EMAIL) }
    var internalLoading by rememberSaveable { mutableStateOf(false) }
    val loading = isLoading || internalLoading || isGoogleLoading

    // Banner shown on Sign In after creating an account or resetting password
    var signInNotice by rememberSaveable { mutableStateOf<String?>(null) }

    // Pre-filled email when returning from Create Account or Forgot Password
    var prefillEmail by rememberSaveable { mutableStateOf("") }

    // Popup dialog for Sign in success or Google placeholder
    var dialogMessage by remember { mutableStateOf<DialogMessage?>(null) }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()

    fun dismissKeyboard() {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    // Always scroll back to the top when switching between pages
    LaunchedEffect(currentPage, forgotStep) {
        scrollState.scrollTo(0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            // Tapping anywhere outside a text field hides the keyboard
            .pointerInput(Unit) {
                detectTapGestures(onTap = { dismissKeyboard() })
            }
            .imePadding()
            .verticalScroll(scrollState)
    ) {
        // Shared top blue gradient header with logo & curved white bottom edge
        AuthHeader()

        // Bottom white sheet content changes based on the active page
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            when (currentPage) {
                AuthPage.SIGN_IN -> SignInForm(
                    initialEmail = prefillEmail,
                    noticeMessage = signInNotice,
                    errorMessage = errorMessage,
                    isLoading = loading,
                    isGoogleLoading = isGoogleLoading,
                    onDebugSkipClick = onDebugSkipClick,
                    onSubmitCredentials = { email, password ->
                        dismissKeyboard()
                        signInNotice = null
                        onSignInClick(email, password)
                    },
                    onDismissKeyboard = { dismissKeyboard() },
                    onGoogleClick = {
                        dismissKeyboard()
                        signInNotice = null
                        onGoogleClick()
                    },
                    onForgotPasswordClick = {
                        dismissKeyboard()
                        signInNotice = null
                        onClearError()
                        forgotStep = ForgotPasswordStep.ENTER_EMAIL
                        onForgotPasswordClick()
                        currentPage = AuthPage.FORGOT_PASSWORD
                    },
                    onCreateAccountClick = {
                        dismissKeyboard()
                        signInNotice = null
                        onClearError()
                        onCreateAccountClick()
                        currentPage = AuthPage.CREATE_ACCOUNT
                    }
                )

                AuthPage.CREATE_ACCOUNT -> CreateAccountForm(
                    isLoading = loading,
                    errorMessage = errorMessage,
                    onCreateAccount = { name, email, password ->
                        dismissKeyboard()
                        onCreateAccountSubmit(name, email, password)
                    },
                    onBackToSignIn = {
                        dismissKeyboard()
                        onClearError()
                        currentPage = AuthPage.SIGN_IN
                    },
                    onDismissKeyboard = { dismissKeyboard() }
                )

                AuthPage.FORGOT_PASSWORD -> ForgotPasswordForm(
                    step = forgotStep,
                    isLoading = loading,
                    emailExists = { true },
                    onCodeSent = {
                        dismissKeyboard()
                        forgotStep = ForgotPasswordStep.RESET_PASSWORD
                    },
                    onChangeEmail = {
                        dismissKeyboard()
                        forgotStep = ForgotPasswordStep.ENTER_EMAIL
                    },
                    onResetPassword = { email, _ ->
                        dismissKeyboard()
                        internalLoading = true
                        scope.launch {
                            delay(650)
                            internalLoading = false
                            val key = email.lowercase()
                            prefillEmail = key
                            signInNotice = "Password updated! Sign in with your new password."
                            forgotStep = ForgotPasswordStep.ENTER_EMAIL
                            currentPage = AuthPage.SIGN_IN
                        }
                    },
                    onBackToSignIn = {
                        dismissKeyboard()
                        forgotStep = ForgotPasswordStep.ENTER_EMAIL
                        currentPage = AuthPage.SIGN_IN
                    },
                    onDismissKeyboard = { dismissKeyboard() }
                )
            }
        }
    }

    dialogMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { dialogMessage = null },
            containerColor = Color.White,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Text(
                    text = msg.title,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Default
                )
            },
            text = {
                Text(
                    text = msg.body,
                    fontFamily = FontFamily.Default
                )
            },
            confirmButton = {
                TextButton(onClick = { dialogMessage = null }) {
                    Text(
                        text = "OK",
                        color = BrandBlue,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Default
                    )
                }
            }
        )
    }
}

// ---------------------------------------------------------------------------
// Shared Top Blue Header
// ---------------------------------------------------------------------------

@Composable
private fun AuthHeader() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(bottom = 1.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(HeaderBlueTop, HeaderBlueBottom)
                    )
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = 120.dp.toPx(),
                    center = Offset(
                        x = size.width * 0.96f,
                        y = size.height * 0.22f
                    )
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = 86.dp.toPx(),
                    center = Offset(
                        x = size.width * 0.02f,
                        y = size.height * 0.84f
                    )
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 52.dp, bottom = 64.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .shadow(
                        elevation = 12.dp,
                        shape = RoundedCornerShape(20.dp),
                        ambientColor = Color.Black.copy(alpha = 0.22f),
                        spotColor = Color.Black.copy(alpha = 0.22f)
                    )
                    .background(Color.White, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                ShieldCheckLogo(
                    modifier = Modifier.size(38.dp),
                    color = HeaderBlueTop
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "QR Security Scanner",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Default,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Scan smart. Stay safe from scam links.",
                color = Color.White.copy(alpha = 0.90f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = FontFamily.Default,
                textAlign = TextAlign.Center
            )
        }

        // White rounded top edge overlapping the header
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(32.dp)
                .background(
                    color = Color.White,
                    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
                )
        )
    }
}

// ---------------------------------------------------------------------------
// 1. Sign In Form (Matches original design image)
// ---------------------------------------------------------------------------

@Composable
private fun ColumnScope.SignInForm(
    initialEmail: String,
    noticeMessage: String?,
    errorMessage: String?,
    isLoading: Boolean,
    isGoogleLoading: Boolean,
    onDebugSkipClick: (() -> Unit)?,
    onSubmitCredentials: (String, String) -> Unit,
    onDismissKeyboard: () -> Unit,
    onGoogleClick: () -> Unit,
    onForgotPasswordClick: () -> Unit,
    onCreateAccountClick: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf(initialEmail) }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var hasAttemptedSubmit by rememberSaveable { mutableStateOf(false) }
    var emailServerError by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordServerError by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(initialEmail) {
        if (initialEmail.isNotEmpty()) {
            email = initialEmail
            password = ""
            hasAttemptedSubmit = false
            emailServerError = null
            passwordServerError = null
        }
    }

    val focusManager = LocalFocusManager.current
    val trimmedEmail = email.trim()

    val emailError = when {
        emailServerError != null -> emailServerError
        hasAttemptedSubmit && trimmedEmail.isEmpty() -> "Email is required."
        hasAttemptedSubmit && !EmailPattern.matches(trimmedEmail) -> "Enter a valid email address."
        else -> null
    }

    val passwordError = when {
        passwordServerError != null -> passwordServerError
        hasAttemptedSubmit && password.isEmpty() -> "Password is required."
        else -> null
    }

    fun submitLogin() {
        if (isLoading) return
        onDismissKeyboard()
        hasAttemptedSubmit = true
        val formatOk = trimmedEmail.isNotEmpty() &&
                EmailPattern.matches(trimmedEmail) &&
                password.isNotEmpty()
        if (!formatOk) return

        emailServerError = null
        passwordServerError = null
        onSubmitCredentials(trimmedEmail, password)
    }

    Text(
        text = "Welcome back",
        color = TextPrimary,
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Default
    )

    Spacer(modifier = Modifier.height(4.dp))

    Text(
        text = "Sign in to continue",
        color = TextSecondary,
        fontSize = 14.sp,
        fontFamily = FontFamily.Default
    )

    if (noticeMessage != null) {
        Spacer(modifier = Modifier.height(14.dp))
        StatusBanner(
            text = noticeMessage,
            backgroundColor = SuccessBg,
            borderColor = SuccessBorder,
            textColor = SuccessText
        )
    }

    if (errorMessage != null) {
        Spacer(modifier = Modifier.height(14.dp))
        StatusBanner(
            text = errorMessage,
            backgroundColor = Color(0xFFFEF2F2),
            borderColor = Color(0xFFFCA5A5),
            textColor = ErrorRed
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    FieldLabel("Email")
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(
        value = email,
        onValueChange = {
            email = it
            emailServerError = null
        },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("you@example.com", fontSize = 15.sp, fontFamily = FontFamily.Default) },
        leadingIcon = { MailOutlineIcon(Modifier.size(20.dp), FieldIconTint) },
        isError = emailError != null,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = authFieldColors(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusManager.moveFocus(FocusDirection.Down) }
        )
    )
    ErrorCaption(emailError)

    Spacer(modifier = Modifier.height(16.dp))

    FieldLabel("Password")
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(
        value = password,
        onValueChange = {
            password = it
            passwordServerError = null
        },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Enter your password", fontSize = 15.sp, fontFamily = FontFamily.Default) },
        leadingIcon = { LockOutlineIcon(Modifier.size(20.dp), FieldIconTint) },
        trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                EyeToggleIcon(passwordVisible, Modifier.size(20.dp), FieldIconTint)
            }
        },
        visualTransformation = if (passwordVisible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        isError = passwordError != null,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = authFieldColors(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { submitLogin() })
    )
    ErrorCaption(passwordError)

    Spacer(modifier = Modifier.height(10.dp))

    Box(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Forgot password?",
            color = BrandBlue,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Default,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onForgotPasswordClick)
                .padding(horizontal = 4.dp, vertical = 4.dp)
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    PrimaryBlueButton(
        text = "Sign in",
        isLoading = isLoading,
        onClick = { submitLogin() }
    )

    Spacer(modifier = Modifier.height(20.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), thickness = 1.dp, color = DividerColor)
        Text(
            text = "or",
            color = TextSecondary,
            fontSize = 13.sp,
            fontFamily = FontFamily.Default,
            modifier = Modifier.padding(horizontal = 14.dp)
        )
        HorizontalDivider(modifier = Modifier.weight(1f), thickness = 1.dp, color = DividerColor)
    }

    Spacer(modifier = Modifier.height(20.dp))

    OutlinedButton(
        onClick = onGoogleClick,
        enabled = !isLoading,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, BrandBlue),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = BrandBlue
        )
    ) {
        if (isGoogleLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = BrandBlue
            )
            Spacer(modifier = Modifier.size(10.dp))
            Text(
                text = "Signing in…",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Default
            )
        } else {
            Text(
                text = "Continue with Google",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Default
            )
        }
    }

    if (BuildConfig.DEBUG && onDebugSkipClick != null) {
        Spacer(modifier = Modifier.height(10.dp))
        TextButton(
            onClick = onDebugSkipClick,
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Skip sign-in (Debug only)",
                color = TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.Default
            )
        }
    }

    Spacer(modifier = Modifier.height(24.dp))

    FooterLinkRow(
        prefix = "New here? ",
        actionText = "Create account",
        onActionClick = onCreateAccountClick
    )
}

// ---------------------------------------------------------------------------
// 2. Create Account Form
// ---------------------------------------------------------------------------

@Composable
private fun ColumnScope.CreateAccountForm(
    isLoading: Boolean,
    errorMessage: String?,
    onCreateAccount: (name: String, email: String, password: String) -> Unit,
    onBackToSignIn: () -> Unit,
    onDismissKeyboard: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmVisible by rememberSaveable { mutableStateOf(false) }
    var hasAttemptedSubmit by rememberSaveable { mutableStateOf(false) }
    var duplicateEmailError by rememberSaveable { mutableStateOf<String?>(null) }

    val focusManager = LocalFocusManager.current
    val trimmedName = name.trim()
    val trimmedEmail = email.trim()

    val nameError = if (hasAttemptedSubmit && trimmedName.isEmpty()) {
        "Full name is required."
    } else null

    val emailError = when {
        duplicateEmailError != null -> duplicateEmailError
        hasAttemptedSubmit && trimmedEmail.isEmpty() -> "Email is required."
        hasAttemptedSubmit && !EmailPattern.matches(trimmedEmail) -> "Enter a valid email address."
        else -> null
    }

    val passwordError = when {
        hasAttemptedSubmit && password.isEmpty() -> "Password is required."
        hasAttemptedSubmit && password.length < 6 -> "Password must be at least 6 characters."
        else -> null
    }

    val confirmError = when {
        hasAttemptedSubmit && confirmPassword.isEmpty() -> "Please confirm your password."
        hasAttemptedSubmit && confirmPassword != password -> "Passwords do not match."
        else -> null
    }

    fun submitCreate() {
        if (isLoading) return
        onDismissKeyboard()
        hasAttemptedSubmit = true
        val validName = trimmedName.isNotEmpty()
        val validEmail = trimmedEmail.isNotEmpty() && EmailPattern.matches(trimmedEmail)
        val validPassword = password.length >= 6
        val validConfirm = confirmPassword == password && confirmPassword.isNotEmpty()
        if (!validName || !validEmail || !validPassword || !validConfirm) return

        duplicateEmailError = null
        onCreateAccount(trimmedName, trimmedEmail, password)
    }

    Text(
        text = "Create account",
        color = TextPrimary,
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Default
    )

    Spacer(modifier = Modifier.height(4.dp))

    Text(
        text = "Sign up to protect your QR scans",
        color = TextSecondary,
        fontSize = 14.sp,
        fontFamily = FontFamily.Default
    )

    if (errorMessage != null) {
        Spacer(modifier = Modifier.height(14.dp))
        StatusBanner(
            text = errorMessage,
            backgroundColor = Color(0xFFFEF2F2),
            borderColor = Color(0xFFFCA5A5),
            textColor = ErrorRed
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    FieldLabel("Full name")
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Your full name", fontSize = 15.sp, fontFamily = FontFamily.Default) },
        leadingIcon = { UserOutlineIcon(Modifier.size(20.dp), FieldIconTint) },
        isError = nameError != null,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = authFieldColors(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Next
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusManager.moveFocus(FocusDirection.Down) }
        )
    )
    ErrorCaption(nameError)

    Spacer(modifier = Modifier.height(14.dp))

    FieldLabel("Email")
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(
        value = email,
        onValueChange = {
            email = it
            duplicateEmailError = null
        },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("you@example.com", fontSize = 15.sp, fontFamily = FontFamily.Default) },
        leadingIcon = { MailOutlineIcon(Modifier.size(20.dp), FieldIconTint) },
        isError = emailError != null,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = authFieldColors(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusManager.moveFocus(FocusDirection.Down) }
        )
    )
    ErrorCaption(emailError)

    Spacer(modifier = Modifier.height(14.dp))

    FieldLabel("Password")
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("At least 6 characters", fontSize = 15.sp, fontFamily = FontFamily.Default) },
        leadingIcon = { LockOutlineIcon(Modifier.size(20.dp), FieldIconTint) },
        trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                EyeToggleIcon(passwordVisible, Modifier.size(20.dp), FieldIconTint)
            }
        },
        visualTransformation = if (passwordVisible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        isError = passwordError != null,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = authFieldColors(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Next
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusManager.moveFocus(FocusDirection.Down) }
        )
    )
    ErrorCaption(passwordError)

    Spacer(modifier = Modifier.height(14.dp))

    FieldLabel("Confirm password")
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(
        value = confirmPassword,
        onValueChange = { confirmPassword = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Re-enter your password", fontSize = 15.sp, fontFamily = FontFamily.Default) },
        leadingIcon = { LockOutlineIcon(Modifier.size(20.dp), FieldIconTint) },
        trailingIcon = {
            IconButton(onClick = { confirmVisible = !confirmVisible }) {
                EyeToggleIcon(confirmVisible, Modifier.size(20.dp), FieldIconTint)
            }
        },
        visualTransformation = if (confirmVisible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        isError = confirmError != null,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = authFieldColors(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { submitCreate() })
    )
    ErrorCaption(confirmError)

    Spacer(modifier = Modifier.height(22.dp))

    PrimaryBlueButton(
        text = "Create account",
        isLoading = isLoading,
        onClick = { submitCreate() }
    )

    Spacer(modifier = Modifier.height(24.dp))

    FooterLinkRow(
        prefix = "Already have an account? ",
        actionText = "Sign in",
        onActionClick = onBackToSignIn
    )
}

// ---------------------------------------------------------------------------
// 3. Forgot Password / Reset Password Form
// ---------------------------------------------------------------------------

@Composable
private fun ColumnScope.ForgotPasswordForm(
    step: ForgotPasswordStep,
    isLoading: Boolean,
    emailExists: (String) -> Boolean,
    onCodeSent: () -> Unit,
    onChangeEmail: () -> Unit,
    onResetPassword: (email: String, newPassword: String) -> Unit,
    onBackToSignIn: () -> Unit,
    onDismissKeyboard: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var newPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmVisible by rememberSaveable { mutableStateOf(false) }
    var attemptedEmail by rememberSaveable { mutableStateOf(false) }
    var attemptedReset by rememberSaveable { mutableStateOf(false) }
    var notFoundError by rememberSaveable { mutableStateOf<String?>(null) }

    val focusManager = LocalFocusManager.current
    val trimmedEmail = email.trim()

    if (step == ForgotPasswordStep.ENTER_EMAIL) {
        val emailError = when {
            notFoundError != null -> notFoundError
            attemptedEmail && trimmedEmail.isEmpty() -> "Email is required."
            attemptedEmail && !EmailPattern.matches(trimmedEmail) -> "Enter a valid email address."
            else -> null
        }

        fun submitEmail() {
            if (isLoading) return
            onDismissKeyboard()
            attemptedEmail = true
            val validEmail = trimmedEmail.isNotEmpty() && EmailPattern.matches(trimmedEmail)
            if (!validEmail) return

            if (!emailExists(trimmedEmail)) {
                notFoundError = "No account found with this email."
                return
            }
            attemptedReset = false
            code = ""
            newPassword = ""
            confirmPassword = ""
            onCodeSent()
        }

        Text(
            text = "Forgot password?",
            color = TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Default
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Enter your email to reset your password",
            color = TextSecondary,
            fontSize = 14.sp,
            fontFamily = FontFamily.Default
        )

        Spacer(modifier = Modifier.height(20.dp))

        FieldLabel("Email")
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it
                notFoundError = null
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("you@example.com", fontSize = 15.sp, fontFamily = FontFamily.Default) },
            leadingIcon = { MailOutlineIcon(Modifier.size(20.dp), FieldIconTint) },
            isError = emailError != null,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = authFieldColors(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { submitEmail() })
        )
        ErrorCaption(emailError)

        Spacer(modifier = Modifier.height(22.dp))

        PrimaryBlueButton(
            text = "Send reset code",
            isLoading = isLoading,
            onClick = { submitEmail() }
        )

        Spacer(modifier = Modifier.height(24.dp))

        FooterLinkRow(
            prefix = "Remembered it? ",
            actionText = "Back to sign in",
            onActionClick = onBackToSignIn
        )
    } else {
        val codeError = when {
            attemptedReset && code.trim().isEmpty() -> "Enter the 6-digit code."
            attemptedReset && code.trim() != DEMO_RESET_CODE -> "Invalid code. Use $DEMO_RESET_CODE for this demo."
            else -> null
        }
        val passError = when {
            attemptedReset && newPassword.isEmpty() -> "Enter a new password."
            attemptedReset && newPassword.length < 6 -> "Password must be at least 6 characters."
            else -> null
        }
        val confirmError = when {
            attemptedReset && confirmPassword.isEmpty() -> "Please confirm your new password."
            attemptedReset && confirmPassword != newPassword -> "Passwords do not match."
            else -> null
        }

        fun submitReset() {
            if (isLoading) return
            onDismissKeyboard()
            attemptedReset = true
            val ok = code.trim() == DEMO_RESET_CODE &&
                    newPassword.length >= 6 &&
                    confirmPassword == newPassword
            if (ok) {
                onResetPassword(trimmedEmail, newPassword)
            }
        }

        Text(
            text = "Reset password",
            color = TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Default
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Enter the code and choose a new password",
            color = TextSecondary,
            fontSize = 14.sp,
            fontFamily = FontFamily.Default
        )

        Spacer(modifier = Modifier.height(14.dp))

        StatusBanner(
            text = "Demo mode: reset code for $trimmedEmail is $DEMO_RESET_CODE",
            backgroundColor = InfoBg,
            borderColor = InfoBorder,
            textColor = InfoText
        )

        Spacer(modifier = Modifier.height(18.dp))

        FieldLabel("Verification code")
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = code,
            onValueChange = { code = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Enter 6-digit code", fontSize = 15.sp, fontFamily = FontFamily.Default) },
            leadingIcon = { ShieldCheckLogo(Modifier.size(20.dp), FieldIconTint) },
            isError = codeError != null,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = authFieldColors(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) }
            )
        )
        ErrorCaption(codeError)

        Spacer(modifier = Modifier.height(14.dp))

        FieldLabel("New password")
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = newPassword,
            onValueChange = { newPassword = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("At least 6 characters", fontSize = 15.sp, fontFamily = FontFamily.Default) },
            leadingIcon = { LockOutlineIcon(Modifier.size(20.dp), FieldIconTint) },
            trailingIcon = {
                IconButton(onClick = { newPasswordVisible = !newPasswordVisible }) {
                    EyeToggleIcon(newPasswordVisible, Modifier.size(20.dp), FieldIconTint)
                }
            },
            visualTransformation = if (newPasswordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            isError = passError != null,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = authFieldColors(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) }
            )
        )
        ErrorCaption(passError)

        Spacer(modifier = Modifier.height(14.dp))

        FieldLabel("Confirm new password")
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Re-enter new password", fontSize = 15.sp, fontFamily = FontFamily.Default) },
            leadingIcon = { LockOutlineIcon(Modifier.size(20.dp), FieldIconTint) },
            trailingIcon = {
                IconButton(onClick = { confirmVisible = !confirmVisible }) {
                    EyeToggleIcon(confirmVisible, Modifier.size(20.dp), FieldIconTint)
                }
            },
            visualTransformation = if (confirmVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            isError = confirmError != null,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = authFieldColors(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { submitReset() })
        )
        ErrorCaption(confirmError)

        Spacer(modifier = Modifier.height(22.dp))

        PrimaryBlueButton(
            text = "Reset password",
            isLoading = isLoading,
            onClick = { submitReset() }
        )

        Spacer(modifier = Modifier.height(20.dp))

        FooterLinkRow(
            prefix = "Wrong email? ",
            actionText = "Change email",
            onActionClick = onChangeEmail
        )

        Spacer(modifier = Modifier.height(10.dp))

        FooterLinkRow(
            prefix = "Remembered it? ",
            actionText = "Back to sign in",
            onActionClick = onBackToSignIn
        )
    }
}

// ---------------------------------------------------------------------------
// Small Reusable UI Helpers
// ---------------------------------------------------------------------------

@Composable
private fun authFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = FieldBackground,
    unfocusedContainerColor = FieldBackground,
    errorContainerColor = FieldBackground,
    focusedBorderColor = BrandBlue,
    unfocusedBorderColor = FieldBorder,
    errorBorderColor = ErrorRed,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    errorTextColor = TextPrimary,
    cursorColor = BrandBlue,
    errorCursorColor = ErrorRed,
    focusedPlaceholderColor = Color(0xFF818A98),
    unfocusedPlaceholderColor = Color(0xFF818A98)
)

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        color = TextPrimary,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = FontFamily.Default
    )
}

@Composable
private fun ErrorCaption(message: String?) {
    if (message != null) {
        Text(
            text = message,
            color = ErrorRed,
            fontSize = 12.sp,
            fontFamily = FontFamily.Default,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
        )
    }
}

@Composable
private fun StatusBanner(
    text: String,
    backgroundColor: Color,
    borderColor: Color,
    textColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(backgroundColor, RoundedCornerShape(12.dp))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 13.sp,
            fontFamily = FontFamily.Default
        )
    }
}

@Composable
private fun PrimaryBlueButton(
    text: String,
    isLoading: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = BrandBlue,
            contentColor = Color.White,
            disabledContainerColor = BrandBlue.copy(alpha = 0.7f),
            disabledContentColor = Color.White
        )
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = Color.White,
                strokeWidth = 2.5.dp
            )
        } else {
            Text(
                text = text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Default
            )
        }
    }
}

@Composable
private fun FooterLinkRow(
    prefix: String,
    actionText: String,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = prefix,
            color = TextSecondary,
            fontSize = 14.sp,
            fontFamily = FontFamily.Default
        )
        Text(
            text = actionText,
            color = BrandBlue,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Default,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onActionClick)
                .padding(horizontal = 2.dp, vertical = 2.dp)
        )
    }
}

// ---------------------------------------------------------------------------
// Canvas Icons (No extra icon library needed)
// ---------------------------------------------------------------------------

@Composable
private fun ShieldCheckLogo(
    modifier: Modifier = Modifier,
    color: Color = HeaderBlueTop
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(
            width = 2.1f * minOf(sx, sy),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        val shieldPath = Path().apply {
            moveTo(12f * sx, 2.4f * sy)
            lineTo(19.8f * sx, 5.5f * sy)
            lineTo(19.8f * sx, 11.4f * sy)
            cubicTo(
                19.8f * sx, 16.4f * sy,
                16.5f * sx, 20.2f * sy,
                12f * sx, 21.8f * sy
            )
            cubicTo(
                7.5f * sx, 20.2f * sy,
                4.2f * sx, 16.4f * sy,
                4.2f * sx, 11.4f * sy
            )
            lineTo(4.2f * sx, 5.5f * sy)
            close()
        }

        val checkPath = Path().apply {
            moveTo(8.6f * sx, 12.1f * sy)
            lineTo(11.0f * sx, 14.5f * sy)
            lineTo(15.5f * sx, 9.7f * sy)
        }

        drawPath(path = shieldPath, color = color, style = stroke)
        drawPath(path = checkPath, color = color, style = stroke)
    }
}

@Composable
private fun UserOutlineIcon(
    modifier: Modifier = Modifier,
    color: Color = FieldIconTint
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(
            width = 1.8f * minOf(sx, sy),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        drawCircle(
            color = color,
            radius = 3.6f * minOf(sx, sy),
            center = Offset(12f * sx, 8f * sy),
            style = stroke
        )

        val shoulders = Path().apply {
            moveTo(4.5f * sx, 19.8f * sy)
            cubicTo(
                4.5f * sx, 15.8f * sy,
                7.8f * sx, 13.8f * sy,
                12f * sx, 13.8f * sy
            )
            cubicTo(
                16.2f * sx, 13.8f * sy,
                19.5f * sx, 15.8f * sy,
                19.5f * sx, 19.8f * sy
            )
        }
        drawPath(path = shoulders, color = color, style = stroke)
    }
}

@Composable
private fun MailOutlineIcon(
    modifier: Modifier = Modifier,
    color: Color = FieldIconTint
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(
            width = 1.8f * minOf(sx, sy),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        drawRoundRect(
            color = color,
            topLeft = Offset(3f * sx, 5.5f * sy),
            size = Size(18f * sx, 13f * sy),
            cornerRadius = CornerRadius(2f * sx, 2f * sy),
            style = stroke
        )

        val flapPath = Path().apply {
            moveTo(3.6f * sx, 6.8f * sy)
            lineTo(12f * sx, 13f * sy)
            lineTo(20.4f * sx, 6.8f * sy)
        }
        drawPath(path = flapPath, color = color, style = stroke)
    }
}

@Composable
private fun LockOutlineIcon(
    modifier: Modifier = Modifier,
    color: Color = FieldIconTint
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(
            width = 1.8f * minOf(sx, sy),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        drawRoundRect(
            color = color,
            topLeft = Offset(5f * sx, 10.5f * sy),
            size = Size(14f * sx, 10f * sy),
            cornerRadius = CornerRadius(2f * sx, 2f * sy),
            style = stroke
        )

        val shacklePath = Path().apply {
            moveTo(8f * sx, 10.5f * sy)
            lineTo(8f * sx, 7.6f * sy)
            cubicTo(
                8f * sx, 5.2f * sy,
                9.8f * sx, 3.5f * sy,
                12f * sx, 3.5f * sy
            )
            cubicTo(
                14.2f * sx, 3.5f * sy,
                16f * sx, 5.2f * sy,
                16f * sx, 7.6f * sy
            )
            lineTo(16f * sx, 10.5f * sy)
        }
        drawPath(path = shacklePath, color = color, style = stroke)

        drawCircle(
            color = color,
            radius = 1.1f * minOf(sx, sy),
            center = Offset(12f * sx, 15.5f * sy)
        )
    }
}

@Composable
private fun EyeToggleIcon(
    visible: Boolean,
    modifier: Modifier = Modifier,
    color: Color = FieldIconTint
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(
            width = 1.8f * minOf(sx, sy),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        val eyePath = Path().apply {
            moveTo(2.5f * sx, 12f * sy)
            cubicTo(
                5f * sx, 7.2f * sy,
                8.2f * sx, 5.5f * sy,
                12f * sx, 5.5f * sy
            )
            cubicTo(
                15.8f * sx, 5.5f * sy,
                19f * sx, 7.2f * sy,
                21.5f * sx, 12f * sy
            )
            cubicTo(
                19f * sx, 16.8f * sy,
                15.8f * sx, 18.5f * sy,
                12f * sx, 18.5f * sy
            )
            cubicTo(
                8.2f * sx, 18.5f * sy,
                5f * sx, 16.8f * sy,
                2.5f * sx, 12f * sy
            )
            close()
        }
        drawPath(path = eyePath, color = color, style = stroke)

        drawCircle(
            color = color,
            radius = 2.7f * minOf(sx, sy),
            center = Offset(12f * sx, 12f * sy),
            style = stroke
        )

        if (visible) {
            drawLine(
                color = color,
                start = Offset(4.5f * sx, 4.5f * sy),
                end = Offset(19.5f * sx, 19.5f * sy),
                strokeWidth = 1.8f * minOf(sx, sy),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun CheckEmailVerificationScreen(
    email: String?,
    isChecking: Boolean,
    isResending: Boolean,
    resendCooldownSeconds: Int,
    noticeMessage: String?,
    errorMessage: String?,
    onVerifiedClick: () -> Unit,
    onResendClick: () -> Unit,
    onBackToSignInClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .verticalScroll(rememberScrollState())
    ) {
        AuthHeader()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Check your email",
                color = TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Default
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (!email.isNullOrBlank()) {
                    "We sent a verification link to $email. Open the link in your inbox, then tap below."
                } else {
                    "We sent a verification link to your email address. Open the link in your inbox, then tap below."
                },
                color = TextSecondary,
                fontSize = 14.sp,
                fontFamily = FontFamily.Default
            )

            if (noticeMessage != null) {
                Spacer(modifier = Modifier.height(14.dp))
                StatusBanner(
                    text = noticeMessage,
                    backgroundColor = SuccessBg,
                    borderColor = SuccessBorder,
                    textColor = SuccessText
                )
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(14.dp))
                StatusBanner(
                    text = errorMessage,
                    backgroundColor = Color(0xFFFEF2F2),
                    borderColor = Color(0xFFFCA5A5),
                    textColor = ErrorRed
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            PrimaryBlueButton(
                text = "I’ve verified",
                isLoading = isChecking,
                onClick = onVerifiedClick
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
                onClick = onResendClick,
                enabled = !isChecking && !isResending && resendCooldownSeconds <= 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.5.dp,
                    if (resendCooldownSeconds > 0 || isResending) DividerColor else BrandBlue
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White,
                    contentColor = BrandBlue
                )
            ) {
                Text(
                    text = when {
                        isResending -> "Sending…"
                        resendCooldownSeconds > 0 -> "Resend in ${resendCooldownSeconds}s"
                        else -> "Resend verification email"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Default
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            FooterLinkRow(
                prefix = "Wrong email? ",
                actionText = "Back to sign in",
                onActionClick = onBackToSignInClick
            )
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun LoginScreenPreview() {
    QRSafetyScannerTheme {
        LoginScreen()
    }
}