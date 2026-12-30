package com.lumilac.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumilac.ui.components.common.LumilacBrandBadge
import com.lumilac.ui.components.common.LumilacCard
import com.lumilac.ui.components.common.LumilacStatusPill
import com.lumilac.ui.components.common.LumilacTopBar
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.ui.theme.GlowingRedAlert
import com.lumilac.ui.theme.GoldAccent
import com.lumilac.ui.theme.GoldAccentSoft
import com.lumilac.ui.theme.JetBrainsMonoFamily
import com.lumilac.ui.theme.LocalIsDarkTheme
import com.lumilac.ui.theme.NavyBrand
import com.lumilac.ui.theme.NavyBrandDeep
import com.lumilac.ui.theme.NavyBrandMid
import com.lumilac.ui.viewmodel.FaceRecognitionViewModel
import com.lumilac.ui.viewmodel.UserRole
import com.lumilac.util.AppLanguage
import com.lumilac.util.LocalAppLanguage
import com.lumilac.util.LocalizedStrings
import kotlinx.coroutines.delay

@Composable
fun RolePortalScreen(
    viewModel: FaceRecognitionViewModel,
    onNavigateToEmployee: () -> Unit,
    onNavigateToAdmin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val isDark = LocalIsDarkTheme.current
    val pinLength by viewModel.adminPinLength.collectAsStateWithLifecycle()
    val isDefaultPin by viewModel.isDefaultAdminPin.collectAsStateWithLifecycle()
    val kioskDeviceId by viewModel.kioskDeviceId.collectAsStateWithLifecycle()
    val appName by viewModel.appName.collectAsStateWithLifecycle()
    val pendingDeepLinkRoute by viewModel.pendingDeepLinkRoute.collectAsStateWithLifecycle()

    var showPinScreen by remember { mutableStateOf(false) }
    var enteredPin by remember { mutableStateOf("") }
    var isPinError by remember { mutableStateOf(false) }
    var isCheckingPin by remember { mutableStateOf(false) }

    LaunchedEffect(pendingDeepLinkRoute) {
        if (pendingDeepLinkRoute == "portal_admin") {
            showPinScreen = true
            viewModel.consumeDeepLinkRoute()
        }
    }

    LaunchedEffect(enteredPin, pinLength) {
        val targetLength = pinLength.coerceAtLeast(4)
        if (enteredPin.length == targetLength) {
            isCheckingPin = true
            if (viewModel.verifyAdminPin(enteredPin)) {
                viewModel.selectRole(UserRole.ADMIN)
                onNavigateToAdmin()
                enteredPin = ""
                showPinScreen = false
                isCheckingPin = false
                isPinError = false
            } else {
                isPinError = true
                delay(800)
                enteredPin = ""
                isPinError = false
                isCheckingPin = false
            }
        }
    }

    if (showPinScreen) {
        BackHandler {
            showPinScreen = false
            enteredPin = ""
            isPinError = false
        }

        AdminPinGateScreen(
            lang = lang,
            pinLength = pinLength.coerceAtLeast(4),
            enteredPin = enteredPin,
            isPinError = isPinError,
            isDefaultPin = isDefaultPin,
            isCheckingPin = isCheckingPin,
            onToggleLanguage = { viewModel.toggleLanguage() },
            onBack = {
                showPinScreen = false
                enteredPin = ""
                isPinError = false
            },
            onAppendDigit = { digit ->
                if (!isCheckingPin && enteredPin.length < pinLength.coerceAtLeast(4)) {
                    enteredPin += digit
                }
            },
            onClear = {
                if (!isCheckingPin) enteredPin = ""
            },
            onBackspace = {
                if (!isCheckingPin && enteredPin.isNotEmpty()) {
                    enteredPin = enteredPin.dropLast(1)
                }
            }
        )
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "portal_ambient")
        val ambientPulse by infiniteTransition.animateFloat(
            initialValue = 0.98f,
            targetValue = 1.02f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ambient_pulse"
        )

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Subtle Stripe / Linear architectural radial atmosphere
            val topGlow = (if (isDark) GoldAccentSoft else GoldAccent).copy(alpha = if (isDark) 0.08f else 0.09f)
            val bottomGlow = NavyBrand.copy(alpha = if (isDark) 0.18f else 0.05f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = topGlow,
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.85f, size.height * 0.12f)
                )
                drawCircle(
                    color = bottomGlow,
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.15f, size.height * 0.88f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Bar: Device ID Chip & Language Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LumilacStatusPill(
                        text = kioskDeviceId,
                        accentColor = GlowingGreenSuccess,
                        showDot = true
                    )

                    LanguageTogglePill(
                        lang = lang,
                        onClick = { viewModel.toggleLanguage() }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Centered Brand Hero
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.scale(ambientPulse)
                    ) {
                        LumilacBrandBadge(
                            size = 112.dp,
                            cornerRadius = 26.dp,
                            innerPadding = 12.dp
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    LumilacStatusPill(
                        text = LocalizedStrings.get("unified_portal", lang).uppercase(),
                        accentColor = MaterialTheme.colorScheme.secondary,
                        showDot = false
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = if (appName.isNotBlank() && appName != "VeriFace Kiosk") {
                            appName
                        } else {
                            LocalizedStrings.get("app_name", lang)
                        },
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = LocalizedStrings.get("select_access_mode", lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                // Executive Access Mode Cards
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Primary Signature Card: Personnel Attendance Kiosk
                    PrimaryKioskModeCard(
                        title = LocalizedStrings.get("personnel_access", lang),
                        description = LocalizedStrings.get("personnel_desc", lang),
                        icon = Icons.Default.FaceRetouchingNatural,
                        testTag = "mode_personnel_card",
                        onClick = {
                            viewModel.selectRole(UserRole.EMPLOYEE)
                            onNavigateToEmployee()
                        }
                    )

                    // Secondary Architectural Card: Security Admin Console
                    SecondaryAdminModeCard(
                        title = LocalizedStrings.get("security_admin", lang),
                        description = LocalizedStrings.get("security_admin_desc", lang),
                        icon = Icons.Default.AdminPanelSettings,
                        testTag = "mode_admin_card",
                        onClick = { showPinScreen = true }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Minimal Security Footer
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = GlowingGreenSuccess,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = LocalizedStrings.get("zero_cloud_transmissions", lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageTogglePill(
    lang: AppLanguage,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .height(48.dp)
            .testTag("language_toggle_btn")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Language,
                contentDescription = "Switch Language",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (lang == AppLanguage.ARABIC) "English" else "العربية",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PrimaryKioskModeCard(
    title: String,
    description: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1.0f,
        animationSpec = spring(stiffness = 450f, dampingRatio = 0.7f),
        label = "primary_card_scale"
    )

    val gradientColors = if (isDark) {
        listOf(NavyBrand, NavyBrandDeep)
    } else {
        listOf(NavyBrand, NavyBrandMid)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag),
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.45f)),
        shadowElevation = if (isDark) 0.dp else 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientColors))
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(GoldAccent.copy(alpha = 0.22f))
                    .border(1.dp, GoldAccentSoft.copy(alpha = 0.4f), RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = GoldAccentSoft,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SecondaryAdminModeCard(
    title: String,
    description: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1.0f,
        animationSpec = spring(stiffness = 450f, dampingRatio = 0.7f),
        label = "secondary_card_scale"
    )

    LumilacCard(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .testTag(testTag),
        shape = RoundedCornerShape(22.dp),
        borderColor = MaterialTheme.colorScheme.outline,
        elevation = 2.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f),
                        RoundedCornerShape(15.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun AdminPinGateScreen(
    lang: AppLanguage,
    pinLength: Int,
    enteredPin: String,
    isPinError: Boolean,
    isDefaultPin: Boolean,
    isCheckingPin: Boolean,
    onToggleLanguage: () -> Unit,
    onBack: () -> Unit,
    onAppendDigit: (String) -> Unit,
    onClear: () -> Unit,
    onBackspace: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_pin_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            LumilacTopBar(
                title = LocalizedStrings.get("security_admin", lang),
                onBackClick = onBack,
                backTestTag = "pin_back_button",
                actions = {
                    LanguageTogglePill(lang = lang, onClick = onToggleLanguage)
                }
            )

            // Center PIN Prompt & Animated Dots
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .border(
                            1.5.dp,
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
                            RoundedCornerShape(20.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Admin Lock",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = LocalizedStrings.get("admin_pin_required", lang),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = LocalizedStrings.get("admin_pin_desc", lang),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                Spacer(modifier = Modifier.height(28.dp))

                // PIN Dots Indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(pinLength) { index ->
                        val isFilled = enteredPin.length > index
                        val dotColor = when {
                            isPinError -> GlowingRedAlert
                            isFilled -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.outline
                        }
                        val dotScale by animateFloatAsState(
                            targetValue = if (isFilled) 1.2f else 1.0f,
                            animationSpec = spring(stiffness = 380f, dampingRatio = 0.6f),
                            label = "pin_dot_scale"
                        )

                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .scale(dotScale)
                                .clip(CircleShape)
                                .background(if (isFilled || isPinError) dotColor else Color.Transparent)
                                .border(2.dp, dotColor, CircleShape)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Box(modifier = Modifier.height(20.dp), contentAlignment = Alignment.Center) {
                    if (isPinError) {
                        Text(
                            text = LocalizedStrings.get("incorrect_pin", lang),
                            color = GlowingRedAlert,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Bottom Tactile Apple/Revolut Keypad (Theme-Adaptive)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                val keyRows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("Clear", "0", "Delete")
                )

                Column(
                    modifier = Modifier
                        .widthIn(max = 310.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    keyRows.forEach { rowKeys ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            rowKeys.forEach { key ->
                                PinPadKey(
                                    key = key,
                                    lang = lang,
                                    enabled = !isCheckingPin,
                                    onClick = {
                                        when (key) {
                                            "Delete" -> onBackspace()
                                            "Clear" -> onClear()
                                            else -> onAppendDigit(key)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = if (isDefaultPin) LocalizedStrings.get("default_pin_hint", lang)
                    else LocalizedStrings.get("custom_admin_pass_set", lang),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun PinPadKey(
    key: String,
    lang: AppLanguage,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val isActionKey = key == "Delete" || key == "Clear"
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1.0f,
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.6f),
        label = "keypad_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isPressed -> MaterialTheme.colorScheme.primary
            isActionKey -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            else -> MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(100),
        label = "keypad_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            isPressed -> MaterialTheme.colorScheme.onPrimary
            isActionKey -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(100),
        label = "keypad_fg"
    )

    Box(
        modifier = Modifier
            .size(72.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(bgColor)
            .border(
                width = 1.dp,
                color = if (isPressed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = CircleShape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("pin_btn_$key"),
        contentAlignment = Alignment.Center
    ) {
        when (key) {
            "Delete" -> Icon(
                imageVector = Icons.AutoMirrored.Filled.Backspace,
                contentDescription = "Backspace",
                tint = fgColor,
                modifier = Modifier.size(22.dp)
            )
            "Clear" -> Text(
                text = if (lang == AppLanguage.ARABIC) "مسح" else "Clear",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = fgColor
            )
            else -> Text(
                text = key,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 24.sp
                ),
                color = fgColor
            )
        }
    }
}
