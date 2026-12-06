// SPDX-License-Identifier: MIT
/*
 * SensorStatus.kt - The folded offline / spike hero and its badges
 *
 * Copyright (C) 2026 The Breathe Open Source Project
 * Copyright (C) 2026 Flashwreck <theghost3370@gmail.com>
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.sidharthify.breathe.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sidharthify.breathe.data.AqiResponse
import com.sidharthify.breathe.util.SensorState
import com.sidharthify.breathe.util.spikeHeldLine
import com.sidharthify.breathe.util.spikeReason
import com.sidharthify.breathe.util.statusClearsIn
import com.sidharthify.breathe.util.statusLastSeenLine
import com.sidharthify.breathe.util.title
import com.sidharthify.breathe.util.word

val SensorOfflineGrey = Color(0xFF5F6368)
val SensorSpikeOrange = Color(0xFFE8710A)

fun SensorState.statusColor(): Color =
    if (this == SensorState.SPIKE) {
        SensorSpikeOrange
    } else {
        SensorOfflineGrey
    }

fun SensorState.statusIcon(): ImageVector =
    if (this == SensorState.SPIKE) {
        Icons.Filled.Bolt
    } else {
        Icons.Filled.VisibilityOff
    }

@Composable
fun SensorStatusGlyph(
    state: SensorState,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    Box(
        modifier = modifier.size(size).background(state.statusColor(), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            state.statusIcon(),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.62f),
        )
    }
}

// the AQI hero becomes a short explanation of why there is no live reading,
// with the satellite number kept in a chip underneath it
@Composable
fun SensorStatusHero(
    zone: AqiResponse,
    state: SensorState,
    aqi: Int,
    useNaqi: Boolean,
    modifier: Modifier = Modifier,
) {
    val standard = if (useNaqi) "NAQI" else "US AQI"
    val explanation =
        when (state) {
            SensorState.SPIKE -> {
                val clears = zone.statusClearsIn ?: "a few minutes"
                "Triggered by very high or unnatural readings. ${zone.spikeReason()} Clears in $clears. You can still view historical data."
            }

            SensorState.OFFLINE -> {
                "${zone.statusLastSeenLine()} You can still view the historical data from when it was online."
            }
        }
    val held = if (state == SensorState.SPIKE) zone.spikeHeldLine() else null
    val tint = state.statusColor().copy(alpha = 0.12f).compositeOver(MaterialTheme.colorScheme.surfaceContainer)

    Surface(
        color = tint,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box {
            Icon(
                state.statusIcon(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                modifier =
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 4.dp)
                        .size(120.dp),
            )
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SensorStatusGlyph(state, size = 24.dp)
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        state.title(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (held != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        held,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    state.word(),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(100),
                ) {
                    Text(
                        "Satellite $aqi $standard",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}
