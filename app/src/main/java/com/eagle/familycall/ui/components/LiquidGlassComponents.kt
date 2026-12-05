package com.eagle.familycall.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eagle.familycall.ui.theme.*
import com.example.R

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    glassIntensity: String = "Balanced",
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val bgAlpha = when (glassIntensity) {
        "Subtle" -> 0.96f
        "Rich" -> 0.78f
        else -> 0.88f
    }
    val shape = RoundedCornerShape(cornerRadius)
    val cardModifier = modifier
        .shadow(
            elevation = 12.dp,
            shape = shape,
            ambientColor = EagleNavy.copy(alpha = 0.08f),
            spotColor = EagleNavy.copy(alpha = 0.10f)
        )
        .clip(shape)
        .background(
            Brush.linearGradient(
                colors = listOf(
                    PureWhite.copy(alpha = bgAlpha),
                    SoftMistBackground.copy(alpha = bgAlpha)
                )
            )
        )
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    PureWhite,
                    GlassBorderSilver
                )
            ),
            shape = shape
        )
        .let { m ->
            if (onClick != null) m.clickable(onClick = onClick) else m
        }

    Column(
        modifier = cardModifier,
        content = content
    )
}

@Composable
fun EagleBrandLogo(
    size: Dp = 72.dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = R.drawable.img_eagle_brand_1796490040481),
        contentDescription = "Eagle Family Call Logo",
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.26f)),
        contentScale = ContentScale.Crop
    )
}

@Composable
fun UserAvatar(
    name: String,
    avatarBase64: String = "",
    size: Dp = 48.dp,
    isOnline: Boolean? = null,
    modifier: Modifier = Modifier
) {
    val decodedBitmap = remember(avatarBase64) {
        if (avatarBase64.isNotBlank()) {
            try {
                val bytes = Base64.decode(avatarBase64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        } else null
    }

    Box(modifier = modifier.size(size)) {
        if (decodedBitmap != null) {
            Image(
                bitmap = decodedBitmap,
                contentDescription = "$name avatar",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .border(1.5.dp, GlassBorderSilver, CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(EagleNavy, ElectricBlue)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = name.trim().take(1).uppercase().ifEmpty { "E" },
                    color = PureWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.4f).sp
                )
            }
        }

        if (isOnline != null) {
            Box(
                modifier = Modifier
                    .size((size.value * 0.28f).coerceAtLeast(10f).dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(PureWhite)
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(if (isOnline) EmeraldGreen else MutedGray)
                )
            }
        }
    }
}

@Composable
fun LocationPill(location: String) {
    val label = if (location.equals("Bangladesh", ignoreCase = true)) "Bangladesh" else "Qatar"
    val bgColor = if (label == "Qatar") ElectricBlueSoft else EmeraldSoft
    val textColor = if (label == "Qatar") ElectricBlue else EmeraldGreen

    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun FamilyIdCard(
    eagleId: String,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onRetry: (() -> Unit)? = null,
    onCopied: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    var copiedRecently by remember { mutableStateOf(false) }

    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 22.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MY FAMILY ID",
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateGray,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                when {
                    isLoading -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = ElectricBlue
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Loading Family ID...",
                                style = MaterialTheme.typography.titleMedium,
                                color = SlateGray
                            )
                        }
                    }
                    errorMessage != null || eagleId.isBlank() -> {
                        Text(
                            text = errorMessage ?: "Unavailable",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrimsonRed
                        )
                    }
                    else -> {
                        Text(
                            text = eagleId,
                            style = MaterialTheme.typography.headlineSmall,
                            color = EagleNavy,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("family_id_text")
                        )
                    }
                }
            }

            if (errorMessage != null && onRetry != null) {
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Retry")
                }
            } else if (!isLoading && eagleId.isNotBlank()) {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(eagleId))
                        copiedRecently = true
                        onCopied(eagleId)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (copiedRecently) EmeraldGreen else ElectricBlue,
                        contentColor = PureWhite
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("copy_family_id_button")
                ) {
                    Icon(
                        imageVector = if (copiedRecently) Icons.Filled.Check else Icons.Outlined.ContentCopy,
                        contentDescription = "Copy Family ID",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (copiedRecently) "Copied" else "Copy ID",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    FAMILY("Family", Icons.Filled.Home, Icons.Outlined.Home),
    CALLS("Calls", Icons.Filled.Call, Icons.Outlined.Call),
    CONTACTS("Contacts", Icons.Filled.People, Icons.Outlined.People),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

@Composable
fun FloatingLiquidDock(
    selectedTab: MainTab,
    pendingRequestCount: Int,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .shadow(
                    elevation = 20.dp,
                    shape = RoundedCornerShape(32.dp),
                    ambientColor = EagleNavy.copy(alpha = 0.14f),
                    spotColor = EagleNavy.copy(alpha = 0.16f)
                ),
            shape = RoundedCornerShape(32.dp),
            color = PureWhite.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, GlassBorderSilver)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MainTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) ElectricBlueSoft else Color.Transparent,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "dockPill"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) ElectricBlue else SlateGray,
                        label = "dockTint"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(pillColor)
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 8.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("tab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            BadgedBox(
                                badge = {
                                    if (tab == MainTab.CONTACTS && pendingRequestCount > 0) {
                                        Badge(containerColor = CrimsonRed) {
                                            Text(
                                                text = pendingRequestCount.coerceAtMost(9).toString(),
                                                color = PureWhite,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = contentColor,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
