package com.example.qrsafetyscanner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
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
    @Composable get() = if (isDarkHome) Color(0xFF0F172A) else Color(0xFFF8FAFC)

private val HomeCardBg: Color
    @Composable get() = if (isDarkHome) Color(0xFF1E293B) else Color.White

private val HomeBorder: Color
    @Composable get() = if (isDarkHome) Color(0xFF334155) else Color(0xFFE2E8F0)

private val HomeTextPrimary: Color
    @Composable get() = if (isDarkHome) Color(0xFFF8FAFC) else Color(0xFF111827)

private val HomeTextSecondary: Color
    @Composable get() = if (isDarkHome) Color(0xFF94A3B8) else Color(0xFF6B7280)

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

data class RecentScanItem(
    val id: Int,
    val content: String,
    val urlCheckState: UrlCheckState?
)

@Composable
fun HomeScreen(
    decodedText: String?,
    urlCheckState: UrlCheckState?,
    recentScans: List<RecentScanItem> = emptyList(),
    isFlashlightOn: Boolean = false,
    statusMessage: String? = null,
    onStatusMessageShown: () -> Unit = {},
    onScanClick: () -> Unit,
    onScanAgain: () -> Unit,
    onFlashlightClick: () -> Unit = {},
    onScanPhotoClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onSignOutClick: () -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun showNotImplemented(featureName: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("$featureName is not available yet.")
        }
    }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(statusMessage)
            onStatusMessageShown()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = HomeSurfaceBg,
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
                onInactiveTabClick = { tabName -> showNotImplemented(tabName) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            CentralScanSection(
                decodedText = decodedText,
                urlCheckState = urlCheckState,
                onScanClick = onScanClick,
                onScanAgain = onScanAgain
            )

            QuickActionsSection(
                onScanPhotoClick = onScanPhotoClick,
                onInactiveActionClick = { actionName -> showNotImplemented(actionName) }
            )

            RecentScansSection(recentScans = recentScans)
        }
    }
}

@Composable
private fun HomeTopBar(
    isFlashlightOn: Boolean,
    onFlashlightClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Surface(
        color = HomeCardBg,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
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
                        text = "ScanIQ",
                        color = HomeTextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onFlashlightClick),
                        shape = RoundedCornerShape(10.dp),
                        color = if (isFlashlightOn) HomeAccentTintBg else HomeCardBg,
                        border = BorderStroke(
                            1.dp,
                            if (isFlashlightOn) HomeBrandBlue else HomeBorder
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            FlashlightIcon(
                                modifier = Modifier.size(18.dp),
                                color = if (isFlashlightOn) HomeBrandBlue else HomeTextPrimary
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onSettingsClick),
                        shape = RoundedCornerShape(10.dp),
                        color = HomeCardBg,
                        border = BorderStroke(1.dp, HomeBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            SettingsGearIcon(
                                modifier = Modifier.size(18.dp),
                                color = HomeTextPrimary
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = HomeBorder)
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
    onScanClick: () -> Unit,
    onScanAgain: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = HomeCardBg),
        border = BorderStroke(1.dp, HomeBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (decodedText == null) {
                Box(
                    modifier = Modifier
                        .size(148.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFFEFF6FF))
                        .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(20.dp)),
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

                Button(
                    onClick = onScanClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HomeBrandBlue,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "Scan QR Code",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Links won’t open automatically.",
                    color = HomeTextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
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

                Button(
                    onClick = onScanAgain,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HomeBrandBlue,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "Scan another",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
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
    onScanPhotoClick: () -> Unit,
    onInactiveActionClick: (String) -> Unit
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
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onScanPhotoClick),
                shape = RoundedCornerShape(14.dp),
                color = HomeCardBg,
                border = BorderStroke(1.dp, HomeBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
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

            InactiveQuickActionCard(
                title = "Report QR",
                modifier = Modifier.weight(1f),
                onClick = { onInactiveActionClick("Report QR") }
            )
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = HomeCardBg),
                border = BorderStroke(1.dp, HomeBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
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
    val (badgeText, badgeBg, badgeColor) = when (item.urlCheckState) {
        UrlCheckState.NoKnownThreat -> Triple("Safe", SafeGreenBg, SafeGreenText)
        is UrlCheckState.KnownThreat -> Triple("Threat", DangerRedBg, DangerRedText)
        UrlCheckState.Loading -> Triple("Checking…", NeutralBadgeBg, NeutralBadgeText)
        UrlCheckState.Error -> Triple("Couldn’t check", NeutralBadgeBg, NeutralBadgeText)
        UrlCheckState.NotHttpUrl, null -> Triple("Text", NeutralBadgeBg, NeutralBadgeText)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = HomeCardBg),
        border = BorderStroke(1.dp, HomeBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
private fun HomeBottomNavigation(onInactiveTabClick: (String) -> Unit) {
    NavigationBar(
        modifier = Modifier.navigationBarsPadding(),
        containerColor = HomeCardBg,
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = true,
            onClick = {},
            icon = {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(HomeBrandBlue)
                )
            },
            label = {
                Text(
                    text = "Home",
                    fontWeight = FontWeight.Bold
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = HomeBrandBlue,
                selectedTextColor = HomeBrandBlue,
                indicatorColor = Color(0xFFEFF6FF)
            )
        )

        NavigationBarItem(
            selected = false,
            onClick = { onInactiveTabClick("History") },
            icon = {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(HomeInactiveText)
                )
            },
            label = {
                Text(
                    text = "History",
                    color = HomeInactiveText
                )
            }
        )

        NavigationBarItem(
            selected = false,
            onClick = { onInactiveTabClick("Saved") },
            icon = {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(HomeInactiveText)
                )
            },
            label = {
                Text(
                    text = "Saved",
                    color = HomeInactiveText
                )
            }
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
