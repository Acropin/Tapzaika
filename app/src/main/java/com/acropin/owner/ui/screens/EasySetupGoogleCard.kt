package com.acropin.owner.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.acropin.owner.R
import com.acropin.owner.data.model.OwnerSession
import com.acropin.owner.ui.theme.OnboardingBorderDark
import com.acropin.owner.ui.theme.OnboardingBorderLight
import com.acropin.owner.ui.theme.OnboardingCardDark
import com.acropin.owner.ui.theme.OnboardingCardLight
import com.acropin.owner.ui.theme.OnboardingSelectedDark
import com.acropin.owner.ui.theme.OnboardingSurfaceDark
import com.acropin.owner.ui.theme.StatusAmber
import com.acropin.owner.ui.theme.StatusAmberBg
import com.acropin.owner.ui.theme.StatusEmerald
import com.acropin.owner.ui.theme.StatusEmeraldBg
import com.acropin.owner.ui.theme.StatusEmeraldLightText
import com.acropin.owner.ui.theme.StatusEmeraldLightWash

@Composable
internal fun EasySetupGoogleCard(
    session: OwnerSession,
    isSigningIn: Boolean,
    errorMessage: String? = null,
    shakeTrigger: Int = 0,
    onContinueWithGoogle: () -> Unit,
    darkTheme: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    modifier: Modifier = Modifier
) {
    val isGoogleConnected = session.isGoogleConnected
    val hasGoogleProfile = session.authProvider == "GOOGLE" && session.ownerEmail.isNotBlank()
    val containerBg = if (darkTheme) OnboardingSurfaceDark else OnboardingCardLight
    val containerBorder = when {
        errorMessage != null && !hasGoogleProfile -> MaterialTheme.colorScheme.error
        isGoogleConnected -> StatusEmerald.copy(alpha = 0.55f)
        hasGoogleProfile -> StatusAmber.copy(alpha = 0.55f)
        darkTheme -> OnboardingBorderDark
        else -> OnboardingBorderLight
    }
    val badgeBg = if (darkTheme) OnboardingCardDark else Color(0xFFF8FAFC)
    val buttonBg = if (darkTheme) OnboardingSelectedDark else Color(0xFFF8FAFC)

    val initials = session.displayName
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifEmpty {
            session.ownerEmail.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "G"
        }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerBg,
        border = BorderStroke(if (errorMessage != null && !hasGoogleProfile) 1.5.dp else 1.dp, containerBorder),
        modifier = modifier
            .fillMaxWidth()
            .subtleValidationShake(if (errorMessage != null && !hasGoogleProfile) shakeTrigger else 0)
            .testTag("easy_setup_google_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasGoogleProfile) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(badgeBg)
                            .border(
                                width = 1.5.dp,
                                color = if (isGoogleConnected) StatusEmerald.copy(alpha = 0.65f) else StatusAmber.copy(alpha = 0.65f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isValidImageSource(session.photoUrl)) {
                            SubcomposeAsyncImage(
                                model = session.photoUrl,
                                contentDescription = stringResource(R.string.settings_profile_avatar_cd),
                                contentScale = ContentScale.Crop,
                                loading = {
                                    Text(
                                        text = initials,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                },
                                error = {
                                    Text(
                                        text = initials,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Text(
                                text = initials,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(badgeBg)
                            .border(1.dp, if (darkTheme) OnboardingBorderDark else OnboardingBorderLight, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_google_g),
                            contentDescription = stringResource(R.string.easy_setup_google_icon_cd),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (hasGoogleProfile) {
                                session.displayName.ifBlank { session.ownerEmail.substringBefore("@") }
                            } else {
                                stringResource(R.string.easy_setup_google_title)
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        when {
                            isGoogleConnected -> {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash,
                                    modifier = Modifier.testTag("easy_setup_google_connected_badge")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = StatusEmerald,
                                            modifier = Modifier.size(10.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.easy_setup_google_connected),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (darkTheme) Color(0xFFA7F3D0) else StatusEmeraldLightText
                                        )
                                    }
                                }
                            }
                            hasGoogleProfile -> {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (darkTheme) StatusAmberBg else Color(0xFFFEF3C7),
                                    modifier = Modifier.testTag("easy_setup_google_connected_badge")
                                ) {
                                    Text(
                                        text = "Verified",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (darkTheme) Color(0xFFFCD34D) else Color(0xFF92400E),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            else -> {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (darkTheme) Color(0xFF2B1F16) else Color(0xFFFFF7ED),
                                    border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "REQUIRED",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.4.sp,
                                        color = if (darkTheme) Color(0xFFFCD34D) else Color(0xFF9A3412),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = if (hasGoogleProfile) {
                            session.ownerEmail
                        } else {
                            stringResource(R.string.easy_setup_google_subtitle)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    onClick = onContinueWithGoogle,
                    enabled = !isSigningIn,
                    shape = RoundedCornerShape(50),
                    color = buttonBg,
                    border = BorderStroke(1.dp, if (darkTheme) OnboardingBorderDark else OnboardingBorderLight),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("easy_setup_google_sign_in_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                color = textPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier
                                    .size(15.dp)
                                    .testTag("easy_setup_google_loading")
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Connecting",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary
                            )
                        } else {
                            Text(
                                text = if (hasGoogleProfile) "Switch" else "Connect",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary
                            )
                        }
                    }
                }
            }

            if (errorMessage != null && !hasGoogleProfile) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .testTag("easy_setup_google_error_text")
                )
            }
        }
    }
}
