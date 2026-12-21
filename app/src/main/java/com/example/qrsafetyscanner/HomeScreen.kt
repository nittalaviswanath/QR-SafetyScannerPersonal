package com.example.qrsafetyscanner

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qrsafetyscanner.ui.theme.QRSafetyScannerTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private val HomeHeaderTop = Color(0xFF2563EB)
private val HomeHeaderBottom = Color(0xFF1E40AF)

private val isDarkHome: Boolean
    @Composable get() = MaterialTheme.colorScheme.background.luminance() < 0.5f

private val HomeBrandBlue: Color
    @Composable get() = if (isDarkHome) Color(0xFF60A5FA) else Color(0xFF1D4ED8)

private val HomePrimaryButtonBg: Color
    @Composable get() = Color(0xFF1D4ED8)

private val HomeSurfaceBg: Color
    @Composable get() = if (isDarkHome) Color(0xFF0B1120) else Color(0xFFF6F8FC)

private val HomeCardBg: Color
    @Composable get() = glassCardColor()

private val HomeBorder: Color
    @Composable get() = glassBorderColor()

private val HomeTextPrimary: Color
    @Composable get() = if (isDarkHome) Color(0xFFF8FAFC) else Color(0xFF0F172A)

private val HomeTextSecondary: Color
    @Composable get() = if (isDarkHome) Color(0xFFCBD5E1) else Color(0xFF475569)

private val HomeInactiveBg: Color
    @Composable get() = if (isDarkHome) Color(0xFF1E293B) else Color(0xFFF1F5F9)

private val HomeInactiveText: Color
    @Composable get() = if (isDarkHome) Color(0xFF64748B) else Color(0xFF94A3B8)

private val HomeAccentTintBg: Color
    @Composable get() = if (isDarkHome) Color(0xFF172554) else Color(0xFFEFF6FF)

private val HomeAccentTintBorder: Color
    @Composable get() = if (isDarkHome) Color(0xFF1E40AF) else Color(0xFFBFDBFE)

private val SafeGreenBg: Color
    @Composable get() = if (isDarkHome) Color(0xFF052E16) else Color(0xFFECFDF5)

private val SafeGreenText: Color
    @Composable get() = if (isDarkHome) Color(0xFF86EFAC) else Color(0xFF166534)

private val DangerRedBg: Color
    @Composable get() = if (isDarkHome) Color(0xFF450A0A) else Color(0xFFFEF2F2)

private val DangerRedText: Color
    @Composable get() = if (isDarkHome) Color(0xFFFCA5A5) else Color(0xFFDC2626)

private val NeutralBadgeBg: Color
    @Composable get() = if (isDarkHome) Color(0xFF334155) else Color(0xFFF1F5F9)

private val NeutralBadgeText: Color
    @Composable get() = if (isDarkHome) Color(0xFFCBD5E1) else Color(0xFF475569)

private val WarningAmberBg: Color
    @Composable get() = if (isDarkHome) Color(0xFF451A03) else Color(0xFFFFFBEB)

private val WarningAmberBorder: Color
    @Composable get() = if (isDarkHome) Color(0xFFB45309) else Color(0xFFFCD34D)

private val WarningAmberText: Color
    @Composable get() = if (isDarkHome) Color(0xFFFDE68A) else Color(0xFF92400E)

enum class HomeTab {
    HOME,
    HISTORY,
    SAVED
}

private enum class NoteDialogMode {
    SAVE,
    REPORT
}

data class RecentScanItem(
    val id: Int,
    val content: String,
    val urlCheckState: UrlCheckState?,
    val isCommunityFlagged: Boolean = false
)

@Composable
fun HomeScreen(
    decodedText: String?,
    urlCheckState: UrlCheckState?,
    communityFlagState: CommunityFlagState? = null,
    recentScans: List<RecentScanItem> = emptyList(),
    selectedTab: HomeTab = HomeTab.HOME,
    onTabSelected: (HomeTab) -> Unit = {},
    isSignedInUser: Boolean = false,
    historyItems: List<ScanHistoryItem> = emptyList(),
    savedItems: List<SavedQrItem> = emptyList(),
    userReports: List<UserReportItem> = emptyList(),
    isCurrentScanSaved: Boolean = false,
    isSavingQr: Boolean = false,
    onSaveQrWithNoteClick: (String?) -> Unit = {},
    onUnsaveCurrentClick: () -> Unit = {},
    onUnsaveItemClick: (SavedQrItem) -> Unit = {},
    isFlashlightOn: Boolean = false,
    isReportingQr: Boolean = false,
    statusMessage: String? = null,
    onStatusMessageShown: () -> Unit = {},
    onScanClick: () -> Unit,
    onScanAgain: () -> Unit,
    onFlashlightClick: () -> Unit = {},
    onScanPhotoClick: () -> Unit = {},
    onReportQrClick: (String?) -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onSignOutClick: () -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var noteDialogMode by remember { mutableStateOf<NoteDialogMode?>(null) }
    var noteInput by remember { mutableStateOf("") }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(statusMessage)
            onStatusMessageShown()
        }
    }

    GlassBackdrop {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                HomeTopBar(
                    isFlashlightOn = isFlashlightOn,
                    onFlashlightClick = onFlashlightClick,
                    onSettingsClick = onSettingsClick
                )
            },
            bottomBar = {
                HomeBottomNavigation(
                    selectedTab = selectedTab,
                    onTabSelected = onTabSelected
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
            when (selectedTab) {
                HomeTab.HOME -> {
                    CentralScanSection(
                        decodedText = decodedText,
                        urlCheckState = urlCheckState,
                        communityFlagState = communityFlagState,
                        isCurrentScanSaved = isCurrentScanSaved,
                        isSavingQr = isSavingQr,
                        onToggleSaveQrClick = {
                            if (isCurrentScanSaved) {
                                onUnsaveCurrentClick()
                            } else if (!isSignedInUser) {
                                onSaveQrWithNoteClick(null)
                            } else {
                                noteInput = ""
                                noteDialogMode = NoteDialogMode.SAVE
                            }
                        },
                        onScanClick = onScanClick,
                        onScanAgain = onScanAgain
                    )

                    QuickActionsSection(
                        isReportingQr = isReportingQr,
                        onScanPhotoClick = onScanPhotoClick,
                        onReportQrClick = {
                            if (decodedText == null || !isSignedInUser) {
                                onReportQrClick(null)
                            } else {
                                noteInput = ""
                                noteDialogMode = NoteDialogMode.REPORT
                            }
                        }
                    )

                    RecentScansSection(recentScans = recentScans)
                }

                HomeTab.HISTORY -> {
                    HistoryTabContent(
                        isSignedInUser = isSignedInUser,
                        historyItems = historyItems,
                        userReports = userReports
                    )
                }

            HomeTab.SAVED -> {
                SavedTabContent(
                    isSignedInUser = isSignedInUser,
                    savedItems = savedItems,
                    onUnsaveClick = onUnsaveItemClick
                )
            }
        }
        Spacer(modifier = Modifier.height(92.dp))
    }
    }
    }

    noteDialogMode?.let { mode ->
        val isSave = mode == NoteDialogMode.SAVE
        AlertDialog(
            onDismissRequest = { noteDialogMode = null },
            containerColor = HomeCardBg,
            title = {
                Text(
                    text = if (isSave) "Save QR" else "Report QR",
                    color = HomeTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isSave) {
                            "Add an optional personal label so you can recognize this item in Saved."
                        } else {
                            "Add an optional personal note for your report history. Community warnings are based on the QR content only."
                        },
                        color = HomeTextSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { updated ->
                            if (updated.length <= MAX_QR_NOTE_LENGTH) {
                                noteInput = updated
                            }
                        },
                        singleLine = true,
                        label = { Text("Personal note (optional)") },
                        placeholder = {
                            Text(
                                text = if (isSave) "e.g. menu" else "e.g. suspicious payment link"
                            )
                        },
                        supportingText = {
                            Text(
                                text = "${noteInput.length}/$MAX_QR_NOTE_LENGTH",
                                color = HomeTextSecondary
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val submittedNote = noteInput
                        noteDialogMode = null
                        if (isSave) {
                            onSaveQrWithNoteClick(submittedNote)
                        } else {
                            onReportQrClick(submittedNote)
                        }
                    }
                ) {
                    Text(
                        text = if (isSave) "Save" else "Report",
                        color = HomeBrandBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { noteDialogMode = null }) {
                    Text(
                        text = "Cancel",
                        color = HomeTextSecondary
                    )
                }
            }
        )
    }
}

@Composable
private fun HomeTopBar(
    isFlashlightOn: Boolean,
    onFlashlightClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Surface(
        color = glassBarColor(),
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(HomeHeaderTop, HomeHeaderBottom)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        TopBarQrIcon(
                            modifier = Modifier.size(20.dp),
                            color = Color.White
                        )
                    }
                    Text(
                        text = "ScanQr",
                        color = HomeTextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                val isDark = isDarkGlassTheme()
                val topCapsuleBrush = if (isDark) {
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF334155).copy(alpha = 0.82f),
                            Color(0xFF1E293B).copy(alpha = 0.78f)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF9AA5B4).copy(alpha = 0.56f),
                            Color(0xFF6B7785).copy(alpha = 0.52f)
                        )
                    )
                }
                val topCapsuleRim = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (isDark) 0.35f else 0.88f),
                        Color.White.copy(alpha = if (isDark) 0.12f else 0.28f)
                    )
                )
                val activeTopPillBrush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.94f),
                        Color(0xFFDDE6F2).copy(alpha = 0.88f)
                    )
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .shadow(
                                elevation = 10.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.16f),
                                spotColor = Color.Black.copy(alpha = 0.16f)
                            )
                            .clip(CircleShape)
                            .background(if (isFlashlightOn) activeTopPillBrush else topCapsuleBrush)
                            .border(
                                width = 1.dp,
                                brush = if (isFlashlightOn) {
                                    Brush.verticalGradient(listOf(Color.White, Color.White))
                                } else {
                                    topCapsuleRim
                                },
                                shape = CircleShape
                            )
                            .clickable(onClick = onFlashlightClick),
                        contentAlignment = Alignment.Center
                    ) {
                        FlashlightIcon(
                            modifier = Modifier.size(18.dp),
                            color = if (isFlashlightOn) Color(0xFF1D6CE0)
                            else Color.White.copy(alpha = 0.92f)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .shadow(
                                elevation = 10.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.16f),
                                spotColor = Color.Black.copy(alpha = 0.16f)
                            )
                            .clip(CircleShape)
                            .background(topCapsuleBrush)
                            .border(1.dp, topCapsuleRim, CircleShape)
                            .clickable(onClick = onSettingsClick),
                        contentAlignment = Alignment.Center
                    ) {
                        SettingsGearIcon(
                            modifier = Modifier.size(18.dp),
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = glassSubtleBorderColor())
        }
    }
}

@Composable
private fun TopBarInactiveIconButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .alpha(0.75f),
        shape = RoundedCornerShape(10.dp),
        color = HomeInactiveBg,
        border = BorderStroke(1.dp, HomeBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun CentralScanSection(
    decodedText: String?,
    urlCheckState: UrlCheckState?,
    communityFlagState: CommunityFlagState?,
    isCurrentScanSaved: Boolean,
    isSavingQr: Boolean,
    onToggleSaveQrClick: () -> Unit,
    onScanClick: () -> Unit,
    onScanAgain: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 24.dp,
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (decodedText == null) {
                Box(
                    modifier = Modifier
                        .size(152.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(HomeAccentTintBg.copy(alpha = 0.72f))
                        .border(1.dp, HomeAccentTintBorder, RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    ViewfinderQrIcon(
                        modifier = Modifier.size(86.dp),
                        color = HomeBrandBlue
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Ready to Scan",
                    color = HomeTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Point your camera at a QR code to inspect its contents and check URLs for threats.",
                    color = HomeTextSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                GlassPillButton(
                    onClick = onScanClick,
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = HomePrimaryButtonBg
                ) {
                    Text(
                        text = "Scan QR Code",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))


            } else {
                Text(
                    text = "Scanned Content",
                    color = HomeTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(HomeSurfaceBg)
                        .border(1.dp, HomeBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = decodedText,
                        color = HomeTextPrimary,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (communityFlagState == CommunityFlagState.Flagged) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = WarningAmberBg),
                        border = BorderStroke(1.dp, WarningAmberBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Flagged by community reports",
                                color = WarningAmberText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "A user reported this QR content as suspicious. This warning is from user reports, not Google Safe Browsing.",
                                color = WarningAmberText,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                when (urlCheckState) {
                    UrlCheckState.Loading -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            color = HomeBrandBlue,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Checking URL safety…",
                            color = HomeTextSecondary,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    is UrlCheckState.KnownThreat -> {
                        Text(
                            text = "Known threat",
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (urlCheckState.threatTypes.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                urlCheckState.threatTypes.forEach { threatType ->
                                    val explanation = explainThreatType(threatType)
                                    ThreatExplanationCard(explanation = explanation)
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Google Safe Browsing flagged this URL as a potential security threat.",
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    UrlCheckState.NoKnownThreat -> {
                        Surface(
                            color = SafeGreenBg,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "No known threat found",
                                color = SafeGreenText,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }

                    UrlCheckState.Error -> {
                        Text(
                            text = "Couldn’t check",
                            color = HomeTextSecondary,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    UrlCheckState.NotHttpUrl -> {
                        Text(
                            text = "Not an HTTP or HTTPS URL — safety check skipped.",
                            color = HomeTextSecondary,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    null -> Unit
                }

                Spacer(modifier = Modifier.height(18.dp))

                GlassPillButton(
                    onClick = onScanAgain,
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = HomePrimaryButtonBg,
                    height = 50.dp
                ) {
                    Text(
                        text = "Scan another",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                GlassOutlinedPillButton(
                    onClick = onToggleSaveQrClick,
                    enabled = !isSavingQr,
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = if (isCurrentScanSaved) HomeAccentTintBg else HomeCardBg,
                    contentColor = if (isCurrentScanSaved) HomeBrandBlue else HomeTextPrimary,
                    borderColor = if (isCurrentScanSaved) HomeBrandBlue else glassSubtleBorderColor()
                ) {
                    if (isSavingQr) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = HomeBrandBlue
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Saving…",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        BookmarkNavIcon(
                            modifier = Modifier.size(18.dp),
                            color = if (isCurrentScanSaved) HomeBrandBlue else HomeTextPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isCurrentScanSaved) "Saved" else "Save QR",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Links won’t open automatically.",
                    color = HomeTextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun QuickActionsSection(
    isReportingQr: Boolean,
    onScanPhotoClick: () -> Unit,
    onReportQrClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Quick Actions",
            color = HomeTextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassCard(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onScanPhotoClick),
                cornerRadius = 18.dp,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PhotoScanIcon(
                        modifier = Modifier.size(18.dp),
                        color = HomeBrandBlue
                    )
                    Text(
                        text = "Scan Photo",
                        color = HomeTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            GlassCard(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(enabled = !isReportingQr, onClick = onReportQrClick),
                cornerRadius = 18.dp,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isReportingQr) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = DangerRedText
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(DangerRedBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "!",
                                color = DangerRedText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = if (isReportingQr) "Reporting…" else "Report QR",
                        color = HomeTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun InactiveQuickActionCard(
    title: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .alpha(0.72f),
        shape = RoundedCornerShape(14.dp),
        color = HomeInactiveBg,
        border = BorderStroke(1.dp, HomeBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                color = HomeTextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Soon",
                    color = HomeInactiveText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun RecentScansSection(recentScans: List<RecentScanItem>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Recent Scans",
            color = HomeTextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )

        if (recentScans.isEmpty()) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No scans yet",
                        color = HomeTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Scans from this session will appear here.",
                        color = HomeTextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                recentScans.forEach { item ->
                    RecentScanRow(item = item)
                }
            }
        }
    }
}

@Composable
private fun RecentScanRow(item: RecentScanItem) {
    val (badgeText, badgeBg, badgeColor) = when {
        item.urlCheckState is UrlCheckState.KnownThreat -> Triple("Threat", DangerRedBg, DangerRedText)
        item.isCommunityFlagged -> Triple("Reported", WarningAmberBg, WarningAmberText)
        item.urlCheckState == UrlCheckState.NoKnownThreat -> Triple("Safe", SafeGreenBg, SafeGreenText)
        item.urlCheckState == UrlCheckState.Loading -> Triple("Checking…", NeutralBadgeBg, NeutralBadgeText)
        item.urlCheckState == UrlCheckState.Error -> Triple("Couldn’t check", NeutralBadgeBg, NeutralBadgeText)
        else -> Triple("Text", NeutralBadgeBg, NeutralBadgeText)
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = item.content,
                color = HomeTextPrimary,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(badgeBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = badgeText,
                    color = badgeColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun HistoryTabContent(
    isSignedInUser: Boolean,
    historyItems: List<ScanHistoryItem>,
    userReports: List<UserReportItem>
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (isSignedInUser && userReports.isNotEmpty()) {
            Text(
                text = "Your Reports",
                color = HomeTextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                userReports.forEach { report ->
                    PersistedQrItemCard(
                        content = report.content,
                        note = report.note,
                        timestampMillis = report.reportedAtMillis,
                        safetyStatus = null,
                        communityFlagged = true
                    )
                }
            }
        }

        Text(
            text = "Scan History",
            color = HomeTextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )

        when {
            !isSignedInUser -> {
                EmptyTabCard(
                    title = "Sign in required",
                    subtitle = "Sign in with Google to persist and view your QR scan history."
                )
            }
            historyItems.isEmpty() -> {
                EmptyTabCard(
                    title = "No scan history yet",
                    subtitle = "Your scanned QR codes and safety results will appear here."
                )
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    historyItems.forEach { item ->
                        PersistedQrItemCard(
                            content = item.content,
                            note = null,
                            timestampMillis = item.scannedAtMillis,
                            safetyStatus = item.safetyStatus,
                            isActivelyChecking = item.id.startsWith("local-"),
                            communityFlagged = item.communityFlagged
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedTabContent(
    isSignedInUser: Boolean,
    savedItems: List<SavedQrItem>,
    onUnsaveClick: (SavedQrItem) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Saved QR Codes",
            color = HomeTextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )

        when {
            !isSignedInUser -> {
                EmptyTabCard(
                    title = "Sign in required",
                    subtitle = "Sign in with Google to save QR codes and view them here."
                )
            }
            savedItems.isEmpty() -> {
                EmptyTabCard(
                    title = "No saved QR codes yet",
                    subtitle = "Tap Save QR on any scan result to save it here."
                )
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    savedItems.forEach { item ->
                        PersistedQrItemCard(
                            content = item.content,
                            note = item.note,
                            timestampMillis = item.savedAtMillis,
                            safetyStatus = item.safetyStatus,
                            communityFlagged = item.communityFlagged,
                            actionLabel = "Unsave",
                            onActionClick = { onUnsaveClick(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyTabCard(title: String, subtitle: String) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                color = HomeTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = HomeTextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PersistedQrItemCard(
    content: String,
    note: String?,
    timestampMillis: Long?,
    safetyStatus: String?,
    isActivelyChecking: Boolean = false,
    communityFlagged: Boolean,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val badgeTriple = when (safetyStatus) {
        "THREAT" -> Triple("Threat", DangerRedBg, DangerRedText)
        "SAFE" -> Triple("Safe", SafeGreenBg, SafeGreenText)
        "ERROR" -> Triple("Couldn’t check", NeutralBadgeBg, NeutralBadgeText)
        "CHECKING" -> Triple(
            if (isActivelyChecking) "Checking…" else "Not checked",
            NeutralBadgeBg,
            NeutralBadgeText
        )
        "NOT_URL" -> Triple("Not a URL", NeutralBadgeBg, NeutralBadgeText)
        else -> null
    }
    val formattedTime = remember(timestampMillis) {
        timestampMillis?.let {
            SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(it))
        }
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!note.isNullOrBlank()) {
                Text(
                    text = note,
                    color = HomeBrandBlue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = content,
                color = HomeTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (badgeTriple != null) {
                        val (badgeText, badgeBg, badgeColor) = badgeTriple
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(badgeBg)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = badgeText,
                                color = badgeColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (communityFlagged) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(WarningAmberBg)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Reported",
                                color = WarningAmberText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (formattedTime != null) {
                        Text(
                            text = formattedTime,
                            color = HomeTextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                if (actionLabel != null && onActionClick != null) {
                    Text(
                        text = actionLabel,
                        color = HomeBrandBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onActionClick)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeBottomNavigation(
    selectedTab: HomeTab,
    onTabSelected: (HomeTab) -> Unit
) {
    val isDark = isDarkGlassTheme()
    val islandShadow = if (isDark) {
        Color.Black.copy(alpha = 0.50f)
    } else {
        Color(0xFF0F172A).copy(alpha = 0.18f)
    }
    val outerCapsuleBrush = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color(0xFF334155).copy(alpha = 0.84f),
                Color(0xFF1E293B).copy(alpha = 0.80f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFF9AA5B4).copy(alpha = 0.62f),
                Color(0xFF6B7785).copy(alpha = 0.58f)
            )
        )
    }
    val outerRimBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (isDark) 0.35f else 0.90f),
            Color.White.copy(alpha = if (isDark) 0.12f else 0.25f)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 18.dp,
                    shape = CircleShape,
                    ambientColor = islandShadow,
                    spotColor = islandShadow
                )
                .clip(CircleShape)
                .background(outerCapsuleBrush)
                .border(1.dp, outerRimBrush, CircleShape)
                .padding(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FloatingNavTabItem(
                    label = "Home",
                    selected = selectedTab == HomeTab.HOME,
                    onClick = { onTabSelected(HomeTab.HOME) },
                    modifier = Modifier.weight(1f),
                    icon = { color, selected ->
                        HomeNavIcon(
                            modifier = Modifier.size(22.dp),
                            color = color,
                            filled = selected
                        )
                    }
                )
                FloatingNavTabItem(
                    label = "History",
                    selected = selectedTab == HomeTab.HISTORY,
                    onClick = { onTabSelected(HomeTab.HISTORY) },
                    modifier = Modifier.weight(1f),
                    icon = { color, _ ->
                        HistoryNavIcon(modifier = Modifier.size(22.dp), color = color)
                    }
                )
                FloatingNavTabItem(
                    label = "Saved",
                    selected = selectedTab == HomeTab.SAVED,
                    onClick = { onTabSelected(HomeTab.SAVED) },
                    modifier = Modifier.weight(1f),
                    icon = { color, selected ->
                        BookmarkNavIcon(
                            modifier = Modifier.size(22.dp),
                            color = color,
                            filled = selected
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun FloatingNavTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Color, Boolean) -> Unit
) {
    val activeBlue = Color(0xFF1D6CE0)
    val contentColor by animateColorAsState(
        targetValue = if (selected) activeBlue else Color.White.copy(alpha = 0.88f),
        animationSpec = tween(durationMillis = 180),
        label = "navContentColor"
    )
    val activePillBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = 0.94f),
            Color(0xFFDDE6F2).copy(alpha = 0.88f)
        )
    )

    Column(
        modifier = modifier
            .then(
                if (selected) {
                    Modifier
                        .shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = Color.White.copy(alpha = 0.45f),
                            spotColor = Color.Black.copy(alpha = 0.16f)
                        )
                        .clip(CircleShape)
                        .background(activePillBrush)
                        .border(1.dp, Color.White.copy(alpha = 0.95f), CircleShape)
                } else {
                    Modifier.clip(CircleShape)
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        icon(contentColor, selected)
        Text(
            text = label,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun TopBarQrIcon(modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val boxStroke = Stroke(width = w * 0.11f, join = StrokeJoin.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.10f, h * 0.10f),
            size = Size(w * 0.32f, h * 0.32f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = boxStroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.58f, h * 0.10f),
            size = Size(w * 0.32f, h * 0.32f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = boxStroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.10f, h * 0.58f),
            size = Size(w * 0.32f, h * 0.32f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = boxStroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.58f, h * 0.58f),
            size = Size(w * 0.13f, h * 0.13f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.77f, h * 0.77f),
            size = Size(w * 0.13f, h * 0.13f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
        )
    }
}

@Composable
private fun FlashlightIcon(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val body = Path().apply {
            moveTo(w * 0.30f, h * 0.16f)
            lineTo(w * 0.70f, h * 0.16f)
            lineTo(w * 0.70f, h * 0.32f)
            lineTo(w * 0.60f, h * 0.46f)
            lineTo(w * 0.60f, h * 0.86f)
            lineTo(w * 0.40f, h * 0.86f)
            lineTo(w * 0.40f, h * 0.46f)
            lineTo(w * 0.30f, h * 0.32f)
            close()
        }
        drawPath(path = body, color = color, style = stroke)
        drawLine(
            color = color,
            start = Offset(w * 0.32f, h * 0.30f),
            end = Offset(w * 0.68f, h * 0.30f),
            strokeWidth = stroke.width
        )
    }
}

@Composable
private fun PhotoScanIcon(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.12f, h * 0.16f),
            size = Size(w * 0.76f, h * 0.68f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = stroke
        )
        drawCircle(
            color = color,
            radius = w * 0.08f,
            center = Offset(w * 0.34f, h * 0.38f)
        )
        val mountain = Path().apply {
            moveTo(w * 0.22f, h * 0.74f)
            lineTo(w * 0.46f, h * 0.50f)
            lineTo(w * 0.62f, h * 0.64f)
            lineTo(w * 0.72f, h * 0.54f)
            lineTo(w * 0.82f, h * 0.74f)
        }
        drawPath(path = mountain, color = color, style = stroke)
    }
}

@Composable
private fun SettingsGearIcon(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val center = Offset(w * 0.50f, h * 0.50f)
        drawCircle(
            color = color,
            radius = w * 0.16f,
            center = center,
            style = stroke
        )
        drawCircle(
            color = color,
            radius = w * 0.31f,
            center = center,
            style = stroke
        )
        for (i in 0 until 8) {
            rotate(degrees = i * 45f, pivot = center) {
                drawLine(
                    color = color,
                    start = Offset(w * 0.50f, h * 0.09f),
                    end = Offset(w * 0.50f, h * 0.19f),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun ViewfinderQrIcon(modifier: Modifier = Modifier, color: Color = HomeBrandBlue) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.06f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cornerLen = w * 0.22f

        // Top-left bracket
        drawLine(color, Offset(w * 0.06f, h * 0.06f), Offset(w * 0.06f + cornerLen, h * 0.06f), stroke.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.06f, h * 0.06f), Offset(w * 0.06f, h * 0.06f + cornerLen), stroke.width, StrokeCap.Round)

        // Top-right bracket
        drawLine(color, Offset(w * 0.94f - cornerLen, h * 0.06f), Offset(w * 0.94f, h * 0.06f), stroke.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.94f, h * 0.06f), Offset(w * 0.94f, h * 0.06f + cornerLen), stroke.width, StrokeCap.Round)

        // Bottom-left bracket
        drawLine(color, Offset(w * 0.06f, h * 0.94f - cornerLen), Offset(w * 0.06f, h * 0.94f), stroke.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.06f, h * 0.94f), Offset(w * 0.06f + cornerLen, h * 0.94f), stroke.width, StrokeCap.Round)

        // Bottom-right bracket
        drawLine(color, Offset(w * 0.94f, h * 0.94f - cornerLen), Offset(w * 0.94f, h * 0.94f), stroke.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.94f - cornerLen, h * 0.94f), Offset(w * 0.94f, h * 0.94f), stroke.width, StrokeCap.Round)

        // Inner QR finder squares
        val boxStroke = Stroke(width = w * 0.05f, join = StrokeJoin.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.22f, h * 0.22f),
            size = Size(w * 0.20f, h * 0.20f),
            cornerRadius = CornerRadius(w * 0.03f, h * 0.03f),
            style = boxStroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.58f, h * 0.22f),
            size = Size(w * 0.20f, h * 0.20f),
            cornerRadius = CornerRadius(w * 0.03f, h * 0.03f),
            style = boxStroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.22f, h * 0.58f),
            size = Size(w * 0.20f, h * 0.20f),
            cornerRadius = CornerRadius(w * 0.03f, h * 0.03f),
            style = boxStroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.58f, h * 0.58f),
            size = Size(w * 0.08f, h * 0.08f),
            cornerRadius = CornerRadius(w * 0.02f, h * 0.02f)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.70f, h * 0.70f),
            size = Size(w * 0.08f, h * 0.08f),
            cornerRadius = CornerRadius(w * 0.02f, h * 0.02f)
        )
    }
}

@Composable
private fun HomeNavIcon(
    modifier: Modifier = Modifier,
    color: Color,
    filled: Boolean = false
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val house = Path().apply {
            moveTo(w * 0.14f, h * 0.46f)
            lineTo(w * 0.50f, h * 0.14f)
            lineTo(w * 0.86f, h * 0.46f)
            lineTo(w * 0.86f, h * 0.86f)
            lineTo(w * 0.60f, h * 0.86f)
            lineTo(w * 0.60f, h * 0.58f)
            lineTo(w * 0.40f, h * 0.58f)
            lineTo(w * 0.40f, h * 0.86f)
            lineTo(w * 0.14f, h * 0.86f)
            close()
        }
        if (filled) {
            drawPath(path = house, color = color)
            drawPath(path = house, color = color, style = stroke)
        } else {
            drawPath(path = house, color = color, style = stroke)
        }
    }
}

@Composable
private fun HistoryNavIcon(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawArc(
            color = color,
            startAngle = -140f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(w * 0.14f, h * 0.14f),
            size = Size(w * 0.72f, h * 0.72f),
            style = stroke
        )
        // Counter-clockwise arrow tip
        val arrow = Path().apply {
            moveTo(w * 0.12f, h * 0.22f)
            lineTo(w * 0.16f, h * 0.40f)
            lineTo(w * 0.34f, h * 0.36f)
        }
        drawPath(path = arrow, color = color, style = stroke)
        // Clock hands
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.32f),
            end = Offset(w * 0.50f, h * 0.52f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.52f),
            end = Offset(w * 0.64f, h * 0.60f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun BookmarkNavIcon(
    modifier: Modifier = Modifier,
    color: Color,
    filled: Boolean = false
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val ribbon = Path().apply {
            moveTo(w * 0.24f, h * 0.14f)
            lineTo(w * 0.76f, h * 0.14f)
            lineTo(w * 0.76f, h * 0.86f)
            lineTo(w * 0.50f, h * 0.68f)
            lineTo(w * 0.24f, h * 0.86f)
            close()
        }
        if (filled) {
            drawPath(path = ribbon, color = color)
        } else {
            drawPath(path = ribbon, color = color, style = stroke)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    QRSafetyScannerTheme {
        HomeScreen(
            decodedText = null,
            urlCheckState = null,
            recentScans = emptyList(),
            onScanClick = {},
            onScanAgain = {}
        )
    }
}
