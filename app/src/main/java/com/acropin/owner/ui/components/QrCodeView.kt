package com.acropin.owner.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.acropin.owner.R
import com.acropin.owner.data.model.QrCodeGenerator
import com.acropin.owner.data.model.QrErrorCorrectionLevel

@Composable
fun QrCodeView(
    payload: String,
    modifier: Modifier = Modifier,
    contentDescriptionText: String = "Scannable QR code",
    quietZonePadding: Dp = 10.dp,
    moduleColor: Color = Color(0xFF0F172A),
    containerColor: Color = Color.White,
    showCenterLogo: Boolean = true,
    centerLogoTag: String? = null
) {
    val requestedLevel = if (showCenterLogo) QrErrorCorrectionLevel.H else QrErrorCorrectionLevel.M
    val matrix = remember(payload, requestedLevel) {
        runCatching { QrCodeGenerator.encode(payload, requestedLevel) }.getOrNull()
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .padding(quietZonePadding)
            .semantics { contentDescription = contentDescriptionText },
        contentAlignment = Alignment.Center
    ) {
        if (matrix != null) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val count = matrix.size
                    val cellWidth = size.width / count
                    val cellHeight = size.height / count
                    // Slight overlap (0.5f px) prevents hairline subpixel anti-aliasing gaps between modules.
                    val drawSize = Size(cellWidth + 0.5f, cellHeight + 0.5f)
                    for (y in 0 until count) {
                        val top = y * cellHeight
                        for (x in 0 until count) {
                            if (matrix[x, y]) {
                                drawRect(
                                    color = moduleColor,
                                    topLeft = Offset(x * cellWidth, top),
                                    size = drawSize
                                )
                            }
                        }
                    }
                }

                // Cover <= 4.8% of center area when Level-H (30% recovery) is active so cameras scan effortlessly
                if (showCenterLogo && matrix.errorCorrectionLevel == QrErrorCorrectionLevel.H) {
                    val badgeSize = (maxWidth * 0.22f).coerceIn(22.dp, 46.dp)
                    val shieldPadding = (badgeSize * 0.11f).coerceIn(2.dp, 4.dp)
                    Surface(
                        modifier = Modifier
                            .size(badgeSize)
                            .then(
                                if (centerLogoTag != null) Modifier.testTag(centerLogoTag) else Modifier
                            ),
                        shape = RoundedCornerShape(percent = 26),
                        color = containerColor,
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        shadowElevation = 2.dp
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.acropin_launcher_icon_1024),
                            contentDescription = "Tapzaika branded QR badge",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(shieldPadding)
                                .clip(RoundedCornerShape(percent = 22))
                        )
                    }
                }
            }
        }
    }
}
