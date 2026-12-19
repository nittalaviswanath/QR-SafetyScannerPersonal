package com.example.qrsafetyscanner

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val surfaceBg = if (isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val cardBg = if (isDark) Color(0xFF1E293B) else Color.White
    val borderColor = if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDark) Color(0xFFF8FAFC) else Color(0xFF111827)
    val textSecondary = if (isDark) Color(0xFF94A3B8) else Color(0xFF6B7280)
    val brandBlue = if (isDark) Color(0xFF60A5FA) else Color(0xFF1D4ED8)
    val selectedBg = if (isDark) Color(0xFF1E3A8A) else Color(0xFFEFF6FF)
    val dangerBg = if (isDark) Color(0xFF450A0A) else Color(0xFFFEF2F2)
    val dangerText = if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = surfaceBg,
        topBar = {
            Surface(
                color = cardBg,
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. User Account
            SettingsSection(title = "User Account", textPrimary = textPrimary) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, borderColor)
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

                        OutlinedButton(
                            onClick = onSignOutClick,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, borderColor),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = brandBlue
                            )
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
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, borderColor)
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

            // 4. Help
            SettingsSection(title = "Help", textPrimary = textPrimary) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, borderColor)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "How ScanIQ keeps you safe",
                            color = textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "• The camera only opens when you tap Scan QR Code and stops as soon as scanning finishes or is cancelled.",
                            color = textSecondary,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "• HTTP and HTTPS links are checked with Google Safe Browsing before you decide whether to open them.",
                            color = textSecondary,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "• You can also inspect QR codes from saved images using Scan Photo.",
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
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) selectedBg else cardBg,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) brandBlue else borderColor
        )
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
