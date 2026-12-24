package com.acropin.owner.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acropin.owner.ui.theme.*

internal enum class MenuPane { MANUAL, QUICK_ADD }

@Composable
internal fun MenuModeSwitcher(
    selected: MenuPane,
    onSelect: (MenuPane) -> Unit,
    darkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val barBg = if (darkTheme) AcropinDarkInput else AcropinWarmSurface
    val barBorder = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
    val activePillBg = if (darkTheme) AcropinHazyGreyFillDark else AcropinHazyGreyFillLight
    val activePillBorder = if (darkTheme) AcropinHazyGreyBorderDark else AcropinHazyGreyBorderLight
    val activePillText = if (darkTheme) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight
    val inactivePillText = if (darkTheme) TextSecondaryDark else AcropinInkMuted

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = barBg,
        border = BorderStroke(1.dp, barBorder)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MenuPane.entries.forEach { pane ->
                val active = pane == selected
                Surface(
                    onClick = { onSelect(pane) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("menu_mode_${pane.name.lowercase()}"),
                    shape = RoundedCornerShape(26.dp),
                    color = if (active) activePillBg else Color.Transparent,
                    border = if (active) BorderStroke(1.dp, activePillBorder) else null,
                    contentColor = if (active) activePillText else inactivePillText
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (pane == MenuPane.MANUAL) Icons.Outlined.Restaurant else Icons.Outlined.Code,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (pane == MenuPane.MANUAL) "Menu Catalog" else "Quick Import",
                            fontFamily = ManropeFontFamily,
                            fontSize = 14.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

internal fun LazyListScope.menuQuickAddItems(
    onScanMenuPhoto: () -> Unit,
    onUploadJson: () -> Unit,
    onPasteJson: () -> Unit,
    onOpenImageLibrary: () -> Unit,
    onOpenChatGpt: () -> Unit,
    darkTheme: Boolean = false,
    onStartFreeSetup: () -> Unit = onOpenChatGpt,
    onStartPremiumSetup: () -> Unit = onOpenImageLibrary,
    onOpenCsvImport: () -> Unit = onUploadJson
) {
    item(key = "quick_add_header", contentType = "quick_add_header") {
        val textPrimary = if (darkTheme) TextPrimaryDark else AcropinDeepInk
        val textSecondary = if (darkTheme) TextSecondaryDark else AcropinInkMuted
        Column(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 2.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "Set up your restaurant menu",
                fontFamily = ManropeFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary
            )
            Text(
                text = "Choose free library images or your own food photographs to publish fast.",
                fontFamily = InterFontFamily,
                fontSize = 13.sp,
                color = textSecondary,
                lineHeight = 18.sp
            )
        }
    }

    item(key = "menu_setup_plan_cards", contentType = "menu_setup_plan_cards") {
        MenuPlanChoiceCards(
            darkTheme = darkTheme,
            selectedPlan = null,
            onSelectFree = onStartFreeSetup,
            onSelectPremium = onStartPremiumSetup,
            modifier = Modifier.widthIn(max = 900.dp)
        )
    }
}

@Composable
internal fun MenuQuickAddContent(
    itemCount: Int,
    onScanMenuPhoto: () -> Unit,
    onUploadJson: () -> Unit,
    onPasteJson: () -> Unit,
    onOpenImageLibrary: () -> Unit,
    onOpenChatGpt: () -> Unit,
    darkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .testTag("menu_quick_add"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        menuQuickAddItems(
            onScanMenuPhoto = onScanMenuPhoto,
            onUploadJson = onUploadJson,
            onPasteJson = onPasteJson,
            onOpenImageLibrary = onOpenImageLibrary,
            onOpenChatGpt = onOpenChatGpt,
            darkTheme = darkTheme
        )
    }
}
