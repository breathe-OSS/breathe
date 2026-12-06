// SPDX-License-Identifier: MIT
/*
 * SensorStatus.kt - Offline and spike states sent with a sensor's reading
 *
 * Copyright (C) 2026 The Breathe Open Source Project
 * Copyright (C) 2026 FlashWreck <theghost3370@gmail.com>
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

package com.sidharthify.breathe.util

import com.sidharthify.breathe.data.AqiResponse
import kotlin.math.roundToInt

enum class SensorState {
    OFFLINE,
    SPIKE,
}

/**
 * Why a grounded sensor has no live reading, or null when it is reporting.
 * Older payloads without status_detail still count as offline when the
 * backend swapped in Open-Meteo numbers for the whole sensor.
 */
val AqiResponse.sensorState: SensorState?
    get() {
        val detail = statusDetail
        if (detail != null) {
            return when (detail.state?.lowercase()) {
                "spike" -> SensorState.SPIKE
                "offline" -> SensorState.OFFLINE
                else -> null
            }
        }
        return if (isSensorOffline) SensorState.OFFLINE else null
    }

fun SensorState.word(): String = if (this == SensorState.SPIKE) "SPIKE" else "OFFLINE"

fun SensorState.title(): String =
    if (this == SensorState.SPIKE) {
        "Spike protection triggered"
    } else {
        "Sensor offline"
    }

// the one line under a zone name, e.g. Offline · last seen 2h ago
fun AqiResponse.statusShortLine(): String {
    val state = sensorState ?: return ""
    val detail = statusDetail
    if (state == SensorState.SPIKE) {
        val clears = clearsInText(detail?.spike?.clearsAt)
        return if (clears != null) {
            "Spike protection · clears in $clears"
        } else {
            "Held back by spike protection"
        }
    }
    return if (detail?.lastSeen != null) {
        "Offline · last seen ${statusAgo(detail.lastSeen)}"
    } else {
        "Offline · showing a satellite estimate"
    }
}

// "Last reported 2h ago" without the Offline prefix, used in the hero copy
fun AqiResponse.statusLastSeenLine(): String? {
    if (sensorState != SensorState.OFFLINE) {
        return null
    }
    val seen = statusDetail?.lastSeen
    return if (seen != null) {
        "Last reported ${statusAgo(seen)}."
    } else {
        "This sensor isn't reporting right now."
    }
}

fun AqiResponse.spikeReason(): String {
    val spike = statusDetail?.spike ?: return ""
    return if (spike.kind == "ceiling") {
        "Absolute limit. A reading went over ${spike.pm25Limit?.roundToInt() ?: 600} PM2.5 or ${spike.pm10Limit?.roundToInt() ?: 900} PM10."
    } else {
        val jump = spike.jump?.roundToInt() ?: 0
        "Rolling limit. PM2.5 rose $jump in an hour, over the ${spike.jumpLimit?.roundToInt() ?: 200} allowed."
    }
}

fun AqiResponse.spikeHeldLine(): String? {
    val spike = statusDetail?.spike ?: return null
    val pm25 = spike.pm25 ?: return null
    val pm10 = spike.pm10
    return if (pm10 != null) {
        "Held back PM2.5 ${pm25.roundToInt()} · PM10 ${pm10.roundToInt()} µg/m³"
    } else {
        "Held back PM2.5 ${pm25.roundToInt()} µg/m³"
    }
}

val AqiResponse.statusClearsIn: String?
    get() = clearsInText(statusDetail?.spike?.clearsAt)

private fun clearsInText(clearsAt: Double?): String? {
    if (clearsAt == null || clearsAt <= 0) {
        return null
    }
    val minutes = ((clearsAt - nowSeconds()) / 60.0).roundToInt().coerceAtLeast(1)
    return "$minutes min"
}

private fun statusAgo(ts: Double?): String {
    if (ts == null || ts <= 0) {
        return "a while ago"
    }
    val minutes = ((nowSeconds() - ts) / 60.0).roundToInt().coerceAtLeast(0)
    return when {
        minutes < 60 -> "${minutes}m ago"
        minutes < 48 * 60 -> "${(minutes / 60.0).roundToInt()}h ago"
        else -> "${(minutes / 1440.0).roundToInt()}d ago"
    }
}

private fun nowSeconds(): Double = System.currentTimeMillis() / 1000.0
