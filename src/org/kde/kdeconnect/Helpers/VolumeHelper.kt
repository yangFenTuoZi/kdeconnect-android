/*
 * SPDX-FileCopyrightText: 2021 Art Pinch <leonardo90690@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.Helpers

const val DEFAULT_MAX_VOLUME_REMOTE = 100
const val DEFAULT_VOLUME_STEP_REMOTE = 5

// Number of Steps on the android volume control
const val DEFAULT_MAX_VOLUME_LOCAL = DEFAULT_MAX_VOLUME_REMOTE / DEFAULT_VOLUME_STEP_REMOTE
const val DEFAULT_VOLUME_STEP_LOCAL = 1

fun calculateNewVolumeRemote(currentVolume: Int, maxVolume: Int, stepPercent: Int): Int {
    val adjustedStepPercent = stepPercent.coerceIn(-100, 100)

    val step = maxVolume * adjustedStepPercent / 100

    val newVolume = currentVolume + step

    return newVolume.coerceIn(0, maxVolume)
}

fun calculateNewVolumeLocal(currentVolume: Int, maxVolume: Int, stepCount: Int): Int {

    val adjustedStepCount = stepCount.coerceIn(-1, 1)

    val newVolume = currentVolume + adjustedStepCount

    return newVolume.coerceIn(0, maxVolume)
}