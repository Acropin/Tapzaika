package com.acropin.owner.ui.components

import android.annotation.SuppressLint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acropin.owner.data.model.StorefrontThemeCatalog
import com.acropin.owner.ui.theme.*

@SuppressLint("DiscouragedApi")
@Composable
fun StorefrontThemeSection(
    businessSlug: String,
    selectedThemeId: String,
    onOpenMenuThemeScreen: () -> Unit,
    darkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    inputBg: Color,
    inputBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    iconBg: Color,
    iconTint: Color
) {
    val context = LocalContext.current
    val activeTheme = remember(selectedThemeId) { StorefrontThemeCatalog.findById(selectedThemeId) }
    val totalThemes = StorefrontThemeCatalog.themes.size
    val previewResId = remember(activeTheme.previewDrawableName, context) {
        context.resources.getIdentifier(activeTheme.previewDrawableName, "drawable", context.packageName)
    }

    val pillBg = if (darkTheme) AcropinHazyGreyFillDark else AcropinHazyGreyFillLight
    val pillBorder = if (darkTheme) AcropinHazyGreyBorderDark else AcropinHazyGreyBorderLight
    val pillText = if (darkTheme) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("storefront_theme_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(if (darkTheme) 1.dp else 1.2.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = if (darkTheme) 0.dp else 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 76.dp)
                .clickable(onClick = onOpenMenuThemeScreen)
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("open_menu_theme_screen_btn"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (previewResId != 0) {
                Image(
                    painter = painterResource(id = previewResId),
                    contentDescription = "${activeTheme.name} active theme preview",
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier
                        .size(width = 44.dp, height = 58.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 58.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "Menu Theme",
                    fontFamily = ManropeFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(activeTheme.name)
                        if (activeTheme.sampleBrandName.isNotBlank()) {
                            append(" · ")
                            append(activeTheme.sampleBrandName)
                        }
                        append(" · $totalThemes Themes")
                    },
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (businessSlug.isNotBlank()) {
                    val friendlyVenue = StorefrontThemeCatalog.seededVenues
                        .firstOrNull { it.slug.equals(businessSlug, ignoreCase = true) }
                        ?.displayName
                    Text(
                        text = if (friendlyVenue != null) "Connected · $friendlyVenue" else "Connected to Customer Menu",
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = pillBg,
                border = BorderStroke(1.dp, pillBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Gallery",
                        fontFamily = InterFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pillText
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Open Theme Gallery",
                        tint = pillText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
