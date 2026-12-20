package com.example.qrsafetyscanner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseUser

@Composable
fun SettingsScreen(
    currentUser: FirebaseUser?,
    flaggedScans: List<RecentScanItem>,
    isDarkTheme: Boolean,
    onThemeSelected: (Boolean) -> Unit,
    onBackClick: () -> Unit,
    onSignOutClick: () -> Unit
) {
    val isDark = isDarkGlassTheme()
    val cardBg = glassCardColor()
    val borderColor = glassSubtleBorderColor()
    val textPrimary = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val textSecondary = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
    val brandBlue = if (isDark) Color(0xFF60A5FA) else Color(0xFF1D4ED8)
    val selectedBg = if (isDark) Color(0xFF1E3A8A).copy(alpha = 0.72f) else Color(0xFFEFF6FF).copy(alpha = 0.90f)
    val dangerBg = if (isDark) Color(0xFF450A0A) else Color(0xFFFEF2F2)
    val dangerText = if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)

    GlassBackdrop {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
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
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(onClick = onBackClick) {
                                Text(
                                    text = "← Back",
                                    color = brandBlue,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "Settings",
                                color = textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.padding(horizontal = 24.dp))
                        }
                        HorizontalDivider(thickness = 1.dp, color = borderColor)
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. User Account
                SettingsSection(title = "User Account", textPrimary = textPrimary) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 20.dp,
                        shadowElevation = 8.dp
                    ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (currentUser != null) {
                            val displayName = currentUser.displayName?.takeIf { it.isNotBlank() }
                            if (displayName != null) {
                                Text(
                                    text = displayName,
                                    color = textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = currentUser.email?.takeIf { it.isNotBlank() }
                                    ?: "Signed in with Firebase",
                                color = textSecondary,
                                fontSize = 14.sp
                            )
                        } else {
                            Text(
                                text = "No signed-in account",
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Account details are unavailable while using the debug sign-in bypass.",
                                color = textSecondary,
                                fontSize = 13.sp
                            )
                        }

                        GlassOutlinedPillButton(
                            onClick = onSignOutClick,
                            modifier = Modifier.fillMaxWidth(),
                            contentColor = brandBlue,
                            borderColor = borderColor,
                            height = 46.dp
                        ) {
                            Text(
                                text = if (currentUser != null) "Sign out" else "Return to sign-in",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // 2. Flagged QR Codes
            SettingsSection(title = "Flagged QR Codes", textPrimary = textPrimary) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (flaggedScans.isEmpty()) {
                            Text(
                                text = "No flagged QR codes",
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "QR codes flagged as security threats during this session will appear here.",
                                color = textSecondary,
                                fontSize = 13.sp
                            )
                        } else {
                            flaggedScans.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = item.content,
                                        color = textPrimary,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 10.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(dangerBg)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Threat",
                                            color = dangerText,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Theme
            SettingsSection(title = "Theme", textPrimary = textPrimary) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ThemeOptionCard(
                        label = "Light",
                        selected = !isDarkTheme,
                        cardBg = cardBg,
                        selectedBg = selectedBg,
                        borderColor = borderColor,
                        brandBlue = brandBlue,
                        textPrimary = textPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = { onThemeSelected(false) }
                    )
                    ThemeOptionCard(
                        label = "Dark",
                        selected = isDarkTheme,
                        cardBg = cardBg,
                        selectedBg = selectedBg,
                        borderColor = borderColor,
                        brandBlue = brandBlue,
                        textPrimary = textPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = { onThemeSelected(true) }
                    )
                }
            }

            // 4. About ScanIQ
            SettingsSection(title = "About ScanIQ", textPrimary = textPrimary) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AboutAccordionCard(
                        title = "What is ScanIQ?",
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        iconBg = selectedBg,
                        borderColor = borderColor,
                        bullets = listOf(
                            "ScanIQ scans QR codes without automatically opening their links.",
                            "It analyses QR contents and identifies potentially malicious or suspicious URLs.",
                            "Users remain in control of whether to open scanned links."
                        ),
                        icon = {
                            AboutQrIcon(
                                modifier = Modifier.size(16.dp),
                                color = brandBlue
                            )
                        }
                    )

                    AboutAccordionCard(
                        title = "How Does Threat Detection Work?",
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        iconBg = selectedBg,
                        borderColor = borderColor,
                        bullets = listOf(
                            "URL structure analysis.",
                            "Suspicious URL pattern detection.",
                            "Google Safe Browsing integration.",
                            "Risk assessment before users decide to open links."
                        ),
                        icon = {
                            AboutShieldIcon(
                                modifier = Modifier.size(16.dp),
                                color = brandBlue
                            )
                        }
                    )

                    AboutAccordionCard(
                        title = "Technologies & Security Services",
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        iconBg = selectedBg,
                        borderColor = borderColor,
                        bullets = listOf(
                            "Kotlin",
                            "Jetpack Compose",
                            "Google Safe Browsing API",
                            "Android Camera and QR scanning functionality."
                        ),
                        icon = {
                            AboutLayersIcon(
                                modifier = Modifier.size(16.dp),
                                color = brandBlue
                            )
                        }
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    textPrimary: Color,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            color = textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        content()
    }
}

@Composable
private fun ThemeOptionCard(
    label: String,
    selected: Boolean,
    cardBg: Color,
    selectedBg: Color,
    borderColor: Color,
    brandBlue: Color,
    textPrimary: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        cornerRadius = 16.dp,
        shadowElevation = if (selected) 8.dp else 4.dp,
        containerColor = if (selected) selectedBg else cardBg,
        borderColor = if (selected) brandBlue else glassBorderColor()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) brandBlue else textPrimary,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun AboutAccordionCard(
    title: String,
    textPrimary: Color,
    textSecondary: Color,
    iconBg: Color,
    borderColor: Color,
    bullets: List<String>,
    icon: @Composable () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "accordionChevronRotation"
    )

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { expanded = !expanded },
        cornerRadius = 18.dp,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        icon()
                    }
                    Text(
                        text = title,
                        color = textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                ChevronDownIcon(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(18.dp)
                        .rotate(chevronRotation),
                    color = textSecondary
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = tween(200)) + fadeIn(tween(200)),
                exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(tween(180))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(thickness = 1.dp, color = borderColor)
                    Spacer(modifier = Modifier.height(2.dp))
                    bullets.forEach { bullet ->
                        Text(
                            text = "• $bullet",
                            color = textSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChevronDownIcon(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val chevron = Path().apply {
            moveTo(w * 0.22f, h * 0.36f)
            lineTo(w * 0.50f, h * 0.64f)
            lineTo(w * 0.78f, h * 0.36f)
        }
        drawPath(path = chevron, color = color, style = stroke)
    }
}

@Composable
private fun AboutQrIcon(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.11f, join = StrokeJoin.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.12f, h * 0.12f),
            size = Size(w * 0.30f, h * 0.30f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = stroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.58f, h * 0.12f),
            size = Size(w * 0.30f, h * 0.30f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = stroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.12f, h * 0.58f),
            size = Size(w * 0.30f, h * 0.30f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = stroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.60f, h * 0.60f),
            size = Size(w * 0.24f, h * 0.24f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
    }
}

@Composable
private fun AboutShieldIcon(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.10f)
            lineTo(w * 0.84f, h * 0.24f)
            lineTo(w * 0.84f, h * 0.50f)
            cubicTo(w * 0.84f, h * 0.72f, w * 0.66f, h * 0.86f, w * 0.50f, h * 0.92f)
            cubicTo(w * 0.34f, h * 0.86f, w * 0.16f, h * 0.72f, w * 0.16f, h * 0.50f)
            lineTo(w * 0.16f, h * 0.24f)
            close()
        }
        drawPath(path = shield, color = color, style = stroke)
        val check = Path().apply {
            moveTo(w * 0.35f, h * 0.52f)
            lineTo(w * 0.46f, h * 0.63f)
            lineTo(w * 0.67f, h * 0.40f)
        }
        drawPath(path = check, color = color, style = stroke)
    }
}

@Composable
private fun AboutLayersIcon(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val topDiamond = Path().apply {
            moveTo(w * 0.50f, h * 0.14f)
            lineTo(w * 0.86f, h * 0.34f)
            lineTo(w * 0.50f, h * 0.54f)
            lineTo(w * 0.14f, h * 0.34f)
            close()
        }
        drawPath(path = topDiamond, color = color, style = stroke)
        val midLine = Path().apply {
            moveTo(w * 0.16f, h * 0.54f)
            lineTo(w * 0.50f, h * 0.72f)
            lineTo(w * 0.84f, h * 0.54f)
        }
        drawPath(path = midLine, color = color, style = stroke)
        val bottomLine = Path().apply {
            moveTo(w * 0.16f, h * 0.72f)
            lineTo(w * 0.50f, h * 0.90f)
            lineTo(w * 0.84f, h * 0.72f)
        }
        drawPath(path = bottomLine, color = color, style = stroke)
    }
}
