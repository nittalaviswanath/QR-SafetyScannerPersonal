package com.example.qrsafetyscanner

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.qrsafetyscanner.ui.theme.QRSafetyScannerTheme
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val systemDark = isSystemInDarkTheme()
            var isDarkTheme by rememberSaveable { mutableStateOf(systemDark) }
            QRSafetyScannerTheme(darkTheme = isDarkTheme) {
                QRSafetyScannerRoot(
                    isDarkTheme = isDarkTheme,
                    onThemeSelected = { isDarkTheme = it }
                )
            }
        }
    }
}

@Composable
fun QRSafetyScannerRoot(
    isDarkTheme: Boolean = false,
    onThemeSelected: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    val auth = remember { FirebaseAuth.getInstance() }
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var isEmailVerified by remember { mutableStateOf(auth.currentUser?.isEmailVerified == true) }
    var debugBypassSignIn by remember { mutableStateOf(false) }
    var isEmailLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var isCheckingVerification by remember { mutableStateOf(false) }
    var isResendingVerification by remember { mutableStateOf(false) }
    var resendCooldownSeconds by remember { mutableIntStateOf(0) }
    var verificationNotice by remember { mutableStateOf<String?>(null) }
    var verificationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(resendCooldownSeconds) {
        if (resendCooldownSeconds > 0) {
            delay(1_000L)
            resendCooldownSeconds -= 1
        }
    }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            currentUser = user
            isEmailVerified = user?.isEmailVerified == true
        }
        auth.addAuthStateListener(listener)
        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    val isGoogleUser = currentUser?.providerData?.any {
        it.providerId == GoogleAuthProvider.PROVIDER_ID
    } == true
    val isAuthenticatedAndVerified = currentUser != null && (isEmailVerified || isGoogleUser)
    val needsEmailVerification = currentUser != null && !isAuthenticatedAndVerified

    if (isAuthenticatedAndVerified || (BuildConfig.DEBUG && debugBypassSignIn)) {
        QRScannerApp(
            isDarkTheme = isDarkTheme,
            onThemeSelected = onThemeSelected,
            onSignOut = {
                auth.signOut()
                debugBypassSignIn = false
                currentUser = null
                isEmailVerified = false
            }
        )
    } else if (needsEmailVerification) {
        CheckEmailVerificationScreen(
            email = currentUser?.email,
            isChecking = isCheckingVerification,
            isResending = isResendingVerification,
            resendCooldownSeconds = resendCooldownSeconds,
            noticeMessage = verificationNotice,
            errorMessage = verificationError,
            onVerifiedClick = {
                val user = auth.currentUser ?: return@CheckEmailVerificationScreen
                if (isCheckingVerification || isResendingVerification) return@CheckEmailVerificationScreen
                verificationError = null
                verificationNotice = null
                isCheckingVerification = true
                user.reload()
                    .addOnSuccessListener {
                        isCheckingVerification = false
                        val reloaded = auth.currentUser
                        currentUser = reloaded
                        val verified = reloaded?.isEmailVerified == true
                        isEmailVerified = verified
                        if (!verified) {
                            verificationError =
                                "Your email is not verified yet. Open the link in your inbox and try again."
                        }
                    }
                    .addOnFailureListener { exception ->
                        isCheckingVerification = false
                        verificationError = formatFirebaseAuthError(exception)
                    }
            },
            onResendClick = {
                val user = auth.currentUser ?: return@CheckEmailVerificationScreen
                if (isCheckingVerification || isResendingVerification || resendCooldownSeconds > 0) {
                    return@CheckEmailVerificationScreen
                }
                verificationError = null
                verificationNotice = null
                isResendingVerification = true
                user.sendEmailVerification()
                    .addOnSuccessListener {
                        isResendingVerification = false
                        resendCooldownSeconds = 30
                        verificationNotice = "Verification email sent! Check your inbox."
                    }
                    .addOnFailureListener { exception ->
                        isResendingVerification = false
                        verificationError = formatFirebaseAuthError(exception)
                    }
            },
            onBackToSignInClick = {
                auth.signOut()
                currentUser = null
                isEmailVerified = false
                verificationNotice = null
                verificationError = null
                resendCooldownSeconds = 0
            }
        )
    } else {
        LoginScreen(
            isLoading = isEmailLoading,
            isGoogleLoading = isGoogleLoading,
            errorMessage = authError,
            onClearError = { authError = null },
            onSignInClick = { email, password ->
                if (isEmailLoading || isGoogleLoading) return@LoginScreen
                authError = null
                isEmailLoading = true
                auth.signInWithEmailAndPassword(email, password)
                    .addOnSuccessListener {
                        isEmailLoading = false
                        currentUser = auth.currentUser
                        isEmailVerified = auth.currentUser?.isEmailVerified == true
                    }
                    .addOnFailureListener { exception ->
                        isEmailLoading = false
                        authError = formatFirebaseAuthError(exception)
                    }
            },
            onCreateAccountSubmit = { name, email, password ->
                if (isEmailLoading || isGoogleLoading) return@LoginScreen
                authError = null
                isEmailLoading = true
                auth.createUserWithEmailAndPassword(email, password)
                    .addOnSuccessListener { result ->
                        val createdUser = result.user
                        fun sendVerificationAndProceed() {
                            val user = auth.currentUser ?: createdUser
                            if (user == null) {
                                isEmailLoading = false
                                return
                            }
                            user.sendEmailVerification()
                                .addOnSuccessListener {
                                    isEmailLoading = false
                                    verificationError = null
                                    verificationNotice = "Verification email sent! Check your inbox."
                                    resendCooldownSeconds = 30
                                    currentUser = auth.currentUser
                                    isEmailVerified = auth.currentUser?.isEmailVerified == true
                                }
                                .addOnFailureListener { exception ->
                                    isEmailLoading = false
                                    verificationNotice = null
                                    verificationError = formatFirebaseAuthError(exception)
                                    currentUser = auth.currentUser
                                    isEmailVerified = auth.currentUser?.isEmailVerified == true
                                }
                        }

                        if (createdUser != null && name.isNotBlank()) {
                            val profileUpdates = UserProfileChangeRequest.Builder()
                                .setDisplayName(name)
                                .build()
                            createdUser.updateProfile(profileUpdates)
                                .addOnCompleteListener {
                                    sendVerificationAndProceed()
                                }
                        } else {
                            sendVerificationAndProceed()
                        }
                    }
                    .addOnFailureListener { exception ->
                        isEmailLoading = false
                        authError = formatFirebaseAuthError(exception)
                    }
            },
            onDebugSkipClick = if (BuildConfig.DEBUG) {
                {
                    authError = null
                    debugBypassSignIn = true
                }
            } else {
                null
            },
            onGoogleClick = {
                if (isGoogleLoading) return@LoginScreen
                if (activity == null) {
                    authError = "Unable to start Google sign-in from this context."
                    return@LoginScreen
                }
                authError = null
                isGoogleLoading = true
                scope.launch {
                    try {
                        val webClientId = activity.getString(R.string.default_web_client_id)
                        val credentialManager = CredentialManager.create(activity)
                        val result = requestGoogleCredential(
                            activity = activity,
                            webClientId = webClientId,
                            credentialManager = credentialManager
                        )

                        val credential = result.credential
                        if (credential is CustomCredential &&
                            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                        ) {
                            val googleIdTokenCredential =
                                GoogleIdTokenCredential.createFrom(credential.data)
                            val firebaseCredential =
                                GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                            auth.signInWithCredential(firebaseCredential)
                                .addOnSuccessListener {
                                    isGoogleLoading = false
                                    currentUser = auth.currentUser
                                    isEmailVerified = auth.currentUser?.isEmailVerified == true
                                }
                                .addOnFailureListener { exception ->
                                    isGoogleLoading = false
                                    authError = exception.localizedMessage
                                        ?: "Firebase sign-in failed. Please try again."
                                }
                        } else {
                            isGoogleLoading = false
                            authError = "Unexpected credential type returned by Google Sign-In."
                        }
                    } catch (e: GetCredentialCancellationException) {
                        isGoogleLoading = false
                        authError = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                            ?: "Google sign-in was cancelled."
                    } catch (_: NoCredentialException) {
                        isGoogleLoading = false
                        authError =
                            "No Google account available on this device. Please add a Google account or check Google Play services."
                    } catch (e: GoogleIdTokenParsingException) {
                        isGoogleLoading = false
                        authError = e.localizedMessage ?: "Failed to parse Google ID token."
                    } catch (e: GetCredentialException) {
                        isGoogleLoading = false
                        authError = e.errorMessage?.toString()
                            ?: e.localizedMessage
                            ?: "Google sign-in failed. Please try again."
                    } catch (e: Exception) {
                        isGoogleLoading = false
                        authError = e.localizedMessage ?: "Google sign-in failed. Please try again."
                    }
                }
            }
        )
    }
}

private fun formatFirebaseAuthError(exception: Exception): String {
    return when (exception) {
        is FirebaseAuthInvalidUserException ->
            "No account found for this email. Tap Create account."
        is FirebaseAuthInvalidCredentialsException ->
            "Incorrect email or password. Please try again."
        is FirebaseAuthUserCollisionException ->
            "An account with this email already exists."
        is FirebaseAuthWeakPasswordException ->
            "Password is too weak. Use at least 6 characters."
        is FirebaseNetworkException ->
            "Network error. Check your internet connection and try again."
        else -> exception.localizedMessage ?: "Authentication failed. Please try again."
    }
}

private suspend fun requestGoogleCredential(
    activity: Activity,
    webClientId: String,
    credentialManager: CredentialManager
): GetCredentialResponse {
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(webClientId)
        .setAutoSelectEnabled(false)
        .build()

    val bottomSheetRequest = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return try {
        credentialManager.getCredential(
            request = bottomSheetRequest,
            context = activity
        )
    } catch (_: NoCredentialException) {
        // Fallback to the explicit Sign in with Google button flow (e.g. when bottom-sheet
        // sign-in prompts are disabled in Google Account settings on the device/emulator).
        val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(
            serverClientId = webClientId
        ).build()

        val buttonRequest = GetCredentialRequest.Builder()
            .addCredentialOption(signInWithGoogleOption)
            .build()

        credentialManager.getCredential(
            request = buttonRequest,
            context = activity
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun QRScannerApp(
    isDarkTheme: Boolean = false,
    onThemeSelected: (Boolean) -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    var scanning by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var decodedText by remember { mutableStateOf<String?>(null) }
    var scanCounter by remember { mutableIntStateOf(0) }
    var urlCheckState by remember { mutableStateOf<UrlCheckState?>(null) }
    var communityFlagState by remember { mutableStateOf<CommunityFlagState?>(null) }
    var isReportingQr by remember { mutableStateOf(false) }
    var isSavingQr by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(HomeTab.HOME) }
    var recentScans by remember { mutableStateOf<List<RecentScanItem>>(emptyList()) }
    var historyItems by remember { mutableStateOf<List<ScanHistoryItem>>(emptyList()) }
    var savedItems by remember { mutableStateOf<List<SavedQrItem>>(emptyList()) }
    var userReports by remember { mutableStateOf<List<UserReportItem>>(emptyList()) }
    val currentUid = FirebaseAuth.getInstance().currentUser?.uid
    val appScope = rememberCoroutineScope()

    LaunchedEffect(currentUid) {
        if (currentUid == null) {
            historyItems = emptyList()
            savedItems = emptyList()
            userReports = emptyList()
        } else {
            launch { historyItems = UserQrRepository.loadScanHistory() }
            launch { savedItems = UserQrRepository.loadSavedQrs() }
            launch { userReports = UserQrRepository.loadUserReports() }
        }
    }
    var isFlashlightOn by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraManager = remember(context) {
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    }
    val torchCameraId = remember(cameraManager) {
        findTorchCameraId(cameraManager)
    }

    DisposableEffect(cameraManager, torchCameraId) {
        if (cameraManager == null || torchCameraId == null) {
            onDispose {}
        } else {
            val callback = object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == torchCameraId) {
                        isFlashlightOn = enabled
                    }
                }
            }
            cameraManager.registerTorchCallback(callback, null)
            onDispose {
                cameraManager.unregisterTorchCallback(callback)
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val image = InputImage.fromFilePath(context, uri)
            BarcodeScanning.getClient().process(image)
                .addOnSuccessListener { barcodes ->
                    val qrValue = barcodes.firstOrNull {
                        it.format == Barcode.FORMAT_QR_CODE
                    }?.rawValue
                    if (qrValue != null) {
                        decodedText = qrValue
                        scanCounter += 1
                    } else {
                        statusMessage = "No QR code found in the selected image."
                    }
                }
                .addOnFailureListener {
                    statusMessage = "Could not read QR code from the selected image."
                }
        } catch (_: Exception) {
            statusMessage = "Could not open the selected image."
        }
    }

    LaunchedEffect(decodedText, scanCounter) {
        val text = decodedText
        if (text == null) {
            urlCheckState = null
            communityFlagState = null
            return@LaunchedEffect
        }
        val currentScanId = scanCounter
        val validUrl = extractValidHttpUrl(text)
        val initialState = if (validUrl == null) {
            UrlCheckState.NotHttpUrl
        } else {
            UrlCheckState.Loading
        }
        urlCheckState = initialState
        communityFlagState = CommunityFlagState.Loading
        recentScans = listOf(
            RecentScanItem(
                id = currentScanId,
                content = text,
                urlCheckState = initialState
            )
        ) + recentScans.filterNot { it.id == currentScanId }

        val normalized = normalizeQrContent(text)
        val contentHash = hashNormalizedQrContent(normalized)
        val localId = "local-$currentScanId"

        if (currentUid != null) {
            historyItems = listOf(
                ScanHistoryItem(
                    id = localId,
                    content = text,
                    normalizedContent = normalized,
                    contentHash = contentHash,
                    safetyStatus = toSafetyStatusCode(initialState),
                    communityFlagged = false,
                    scannedAtMillis = System.currentTimeMillis()
                )
            ) + historyItems
        }

        // Run checks and persist only after both resolve so Firestore never stores "CHECKING".
        appScope.launch {
            val flagDeferred = async {
                val flagResult = QrReportRepository.checkIfReported(text)
                if (scanCounter == currentScanId && decodedText == text) {
                    communityFlagState = flagResult
                }
                val isFlagged = flagResult == CommunityFlagState.Flagged
                if (isFlagged) {
                    recentScans = recentScans.map { item ->
                        if (item.id == currentScanId) item.copy(isCommunityFlagged = true) else item
                    }
                    historyItems = historyItems.map { item ->
                        if (item.id == localId) item.copy(communityFlagged = true) else item
                    }
                }
                isFlagged
            }

            val urlDeferred = if (validUrl != null) {
                async {
                    val resultState = checkUrlSafety(validUrl)
                    if (scanCounter == currentScanId && decodedText == text) {
                        urlCheckState = resultState
                    }
                    recentScans = recentScans.map { item ->
                        if (item.id == currentScanId) item.copy(urlCheckState = resultState) else item
                    }
                    val statusCode = toSafetyStatusCode(resultState)
                    historyItems = historyItems.map { item ->
                        if (item.id == localId) item.copy(safetyStatus = statusCode) else item
                    }
                    resultState
                }
            } else {
                null
            }

            val finalFlagged = flagDeferred.await()
            val finalUrlState = urlDeferred?.await() ?: initialState

            if (currentUid != null) {
                val savedDocId = UserQrRepository.addScanHistory(text, finalUrlState, finalFlagged)
                if (savedDocId != null) {
                    historyItems = historyItems.map { item ->
                        if (item.id == localId) item.copy(id = savedDocId) else item
                    }
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (granted) scanning = true
    }

    when {
        scanning && permissionGranted -> CameraScanner(
            onQrDetected = { result ->
                decodedText = result
                scanCounter += 1
                scanning = false
            },
            onCancel = { scanning = false }
        )

        showSettings -> SettingsScreen(
            currentUser = FirebaseAuth.getInstance().currentUser,
            flaggedScans = recentScans.filter {
                it.urlCheckState is UrlCheckState.KnownThreat || it.isCommunityFlagged
            },
            isDarkTheme = isDarkTheme,
            onThemeSelected = onThemeSelected,
            onBackClick = { showSettings = false },
            onSignOutClick = {
                showSettings = false
                onSignOut()
            }
        )

        else -> {
            val currentContentHash = decodedText?.let { hashNormalizedQrContent(normalizeQrContent(it)) }
            val isCurrentScanSaved = currentContentHash != null &&
                savedItems.any { it.contentHash == currentContentHash }

            HomeScreen(
                decodedText = decodedText,
                urlCheckState = urlCheckState,
                communityFlagState = communityFlagState,
                recentScans = recentScans,
                selectedTab = selectedTab,
                onTabSelected = { tab -> selectedTab = tab },
                isSignedInUser = currentUid != null,
                historyItems = historyItems,
                savedItems = savedItems,
                userReports = userReports,
                isCurrentScanSaved = isCurrentScanSaved,
                isSavingQr = isSavingQr,
                onSaveQrWithNoteClick = { note ->
                    val contentToSave = decodedText ?: return@HomeScreen
                    if (currentUid == null) {
                        statusMessage = "Sign in with Google to save QR codes."
                        return@HomeScreen
                    }
                    if (isSavingQr) return@HomeScreen
                    isSavingQr = true
                    appScope.launch {
                        val result = UserQrRepository.saveQr(
                            rawContent = contentToSave,
                            urlCheckState = urlCheckState,
                            communityFlagged = communityFlagState == CommunityFlagState.Flagged,
                            rawNote = note
                        )
                        isSavingQr = false
                        result.onSuccess { saved ->
                            savedItems = listOf(saved) + savedItems.filterNot {
                                it.contentHash == saved.contentHash
                            }
                            statusMessage = "Saved"
                        }.onFailure { err ->
                            statusMessage = err.localizedMessage ?: "Could not save QR code."
                        }
                    }
                },
                onUnsaveCurrentClick = {
                    val targetHash = currentContentHash ?: return@HomeScreen
                    if (isSavingQr) return@HomeScreen
                    isSavingQr = true
                    appScope.launch {
                        val result = UserQrRepository.unsaveQr(targetHash)
                        isSavingQr = false
                        result.onSuccess {
                            savedItems = savedItems.filterNot { it.contentHash == targetHash }
                            statusMessage = "Removed from Saved."
                        }.onFailure { err ->
                            statusMessage = err.localizedMessage ?: "Could not unsave QR code."
                        }
                    }
                },
                onUnsaveItemClick = { item ->
                    appScope.launch {
                        val result = UserQrRepository.unsaveQr(item.contentHash)
                        result.onSuccess {
                            savedItems = savedItems.filterNot { it.contentHash == item.contentHash }
                            statusMessage = "Removed from Saved."
                        }.onFailure { err ->
                            statusMessage = err.localizedMessage ?: "Could not remove saved item."
                        }
                    }
                },
                isFlashlightOn = isFlashlightOn,
                isReportingQr = isReportingQr,
                statusMessage = statusMessage,
                onStatusMessageShown = { statusMessage = null },
            onScanClick = {
                if (permissionGranted) {
                    scanning = true
                } else {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onScanAgain = {
                decodedText = null
                urlCheckState = null
                communityFlagState = null
                if (permissionGranted) {
                    scanning = true
                } else {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onFlashlightClick = {
                if (cameraManager == null || torchCameraId == null) {
                    statusMessage = "Flashlight is not available on this device."
                } else {
                    try {
                        val nextState = !isFlashlightOn
                        cameraManager.setTorchMode(torchCameraId, nextState)
                        isFlashlightOn = nextState
                    } catch (_: Exception) {
                        statusMessage = "Unable to toggle flashlight."
                    }
                }
            },
            onScanPhotoClick = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onReportQrClick = { note ->
                val contentToReport = decodedText
                if (contentToReport == null) {
                    statusMessage = "Scan a QR code first to report it."
                    return@HomeScreen
                }
                if (isReportingQr) return@HomeScreen
                isReportingQr = true
                val targetScanId = scanCounter
                appScope.launch {
                    val result = QrReportRepository.reportQrContent(contentToReport)
                    when (result) {
                        ReportSubmitResult.Reported -> {
                            communityFlagState = CommunityFlagState.Flagged
                            recentScans = recentScans.map { item ->
                                if (item.id == targetScanId) item.copy(isCommunityFlagged = true) else item
                            }
                            UserQrRepository.saveUserReport(contentToReport, note)
                                .onSuccess { report ->
                                    userReports = listOf(report) + userReports.filterNot {
                                        it.contentHash == report.contentHash
                                    }
                                }
                            statusMessage = "QR code reported and flagged."
                        }
                        ReportSubmitResult.AlreadyReported -> {
                            communityFlagState = CommunityFlagState.Flagged
                            recentScans = recentScans.map { item ->
                                if (item.id == targetScanId) item.copy(isCommunityFlagged = true) else item
                            }
                            if (!note.isNullOrBlank()) {
                                UserQrRepository.saveUserReport(contentToReport, note)
                                    .onSuccess { report ->
                                        userReports = listOf(report) + userReports.filterNot {
                                            it.contentHash == report.contentHash
                                        }
                                    }
                            }
                            statusMessage = "This QR code was already reported."
                        }
                        ReportSubmitResult.NotSignedIn -> {
                            statusMessage = "Sign in with Google to report a QR code."
                        }
                        is ReportSubmitResult.Error -> {
                            statusMessage = result.message
                        }
                    }
                    isReportingQr = false
                }
            },
                onSettingsClick = { showSettings = true },
                onSignOutClick = onSignOut
            )
        }
    }
}

private fun findTorchCameraId(cameraManager: CameraManager?): String? {
    if (cameraManager == null) return null
    return try {
        val ids = cameraManager.cameraIdList
        ids.firstOrNull { id ->
            val characteristics = cameraManager.getCameraCharacteristics(id)
            val hasFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            val isBack = characteristics.get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_BACK
            hasFlash && isBack
        } ?: ids.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
fun ThreatExplanationCard(explanation: ThreatExplanation) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.88f),
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = explanation.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = explanation.description,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
fun CameraScanner(
    onQrDetected: (String) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var handledCode by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            cameraProviderFuture.addListener(
                {
                    cameraProviderFuture.get().unbindAll()
                },
                ContextCompat.getMainExecutor(context)
            )
            cameraExecutor.shutdown()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                createCameraPreview(
                    context = ctx,
                    lifecycleOwner = lifecycleOwner,
                    executor = cameraExecutor,
                    onQrDetected = { value ->
                        if (!handledCode) {
                            handledCode = true
                            onQrDetected(value)
                        }
                    }
                )
            }
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Point the camera at a QR code",
                color = androidx.compose.ui.graphics.Color.White,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onCancel) {
                Text("Cancel")
            }
        }
    }
}
@androidx.camera.core.ExperimentalGetImage
fun createCameraPreview(
    context: Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    executor: java.util.concurrent.ExecutorService,
    onQrDetected: (String) -> Unit
): PreviewView {
    val previewView = PreviewView(context)
    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

    cameraProviderFuture.addListener({
        val cameraProvider = cameraProviderFuture.get()
        val preview = Preview.Builder().build().also {
            it.surfaceProvider = previewView.surfaceProvider
        }

        val scanner = BarcodeScanning.getClient()
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()

        analysis.setAnalyzer(executor) { imageProxy ->
            val mediaImage = imageProxy.image
            if (mediaImage != null) {
                val image = InputImage.fromMediaImage(
                    mediaImage,
                    imageProxy.imageInfo.rotationDegrees
                )
                scanner.process(image)
                    .addOnSuccessListener { barcodes ->
                        val qr = barcodes.firstOrNull {
                            it.format == Barcode.FORMAT_QR_CODE
                        }
                        qr?.rawValue?.let(onQrDetected)
                    }
                    .addOnCompleteListener {
                        imageProxy.close()
                    }
            } else {
                imageProxy.close()
            }
        }

        try {
            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                analysis
            )
        } catch (exception: Exception) {
            exception.printStackTrace()
        }
    }, ContextCompat.getMainExecutor(context))

    return previewView
}