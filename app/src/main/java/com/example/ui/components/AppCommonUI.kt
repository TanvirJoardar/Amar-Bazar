package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.BengaliFormatter
import com.example.ui.theme.BazarTheme

/**
 * Check box: 26dp square, radius 8dp, 2dp border bd; when done: filled pr, white ✓.
 */
@Composable
fun AppCheckBox(
    checked: Boolean,
    onCheckedChange: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val bgColor = if (checked) BazarTheme.colors.pr else Color.Transparent
    val borderColor = if (checked) BazarTheme.colors.pr else BazarTheme.colors.bd

    Box(
        modifier = modifier
            .size(26.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(2.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onCheckedChange)
            .testTag("app_checkbox"),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "সম্পন্ন",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Progress bar: height 8dp, radius 6dp, track pr2, fill pr
 */
@Composable
fun AppProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    fillColor: Color = BazarTheme.colors.pr,
    trackColor: Color = BazarTheme.colors.pr2,
    height: Dp = 8.dp
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(targetValue = clampedProgress, label = "progress")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(6.dp))
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedProgress)
                .clip(RoundedCornerShape(6.dp))
                .background(fillColor)
        )
    }
}

/**
 * Chip: radius 20dp, bg pr2, text pr, 12sp
 */
@Composable
fun AppChip(
    text: String,
    modifier: Modifier = Modifier,
    backgroundColor: Color = BazarTheme.colors.pr2,
    textColor: Color = BazarTheme.colors.pr
) {
    Surface(
        modifier = modifier.clip(RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = backgroundColor
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/**
 * Hero circular ring: 92dp showing spent / budget as a percentage
 * White ring on translucent track; turns light red #FFB4B4 if over 100%, ring capped at full.
 */
@Composable
fun HeroProgressRing(
    progress: Float, // spent / budget
    modifier: Modifier = Modifier
) {
    val isOver = progress > 1f
    val ringColor = if (isOver) Color(0xFFFFB4B4) else Color.White
    val trackColor = Color.White.copy(alpha = 0.25f)
    val clamped = progress.coerceIn(0f, 1f)
    val percentageInt = Math.round(progress * 100)
    val bengaliPercent = BengaliFormatter.toBengaliDigits(percentageInt.toString()) + "%"

    Box(
        modifier = modifier.size(92.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            progress = { clamped },
            modifier = Modifier.fillMaxSize(),
            color = ringColor,
            trackColor = trackColor,
            strokeWidth = 7.dp,
            strokeCap = StrokeCap.Round
        )
        Text(
            text = bengaliPercent,
            color = ringColor,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Extended FAB: bottom-right, bg pr, white bold text, radius 16dp, elevation 6dp
 */
@Composable
fun AppExtendedFab(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "fab_button"
) {
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier.testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        containerColor = BazarTheme.colors.pr,
        contentColor = Color.White,
        elevation = FloatingActionButtonDefaults.elevation(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
