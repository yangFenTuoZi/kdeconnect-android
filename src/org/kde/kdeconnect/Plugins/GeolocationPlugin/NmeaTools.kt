/*
 * SPDX-FileCopyrightText: 2025 Daniels Šatcs <dev@dshatz.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect.Plugins.GeolocationPlugin

import android.annotation.SuppressLint
import android.location.Location
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Currently geolocation plugin only supports exchanging NMEA messages.
 * These methods help convert android Location class (e.g. from network location) into NMEA messages.
 */
object NmeaTools {
    private val timeFormatter = DateTimeFormatter.ofPattern("HHmmss").withZone(ZoneId.of("UTC"))
    private val dateFormatter = DateTimeFormatter.ofPattern("ddMMuu").withZone(ZoneId.of("UTC"))

    @SuppressLint("DefaultLocale")
    fun makeFakeNmeaMessages(location: Location, overrideAccuracy: Float? = null): List<String> {
        val latitude = makeLatitude(location.latitude)
        val longitude = makeLongitude(location.longitude)
        val (date, time) = Instant.now().run {
            dateFormatter.format(this) to timeFormatter.format(this)
        }
        val rmc = buildList<String> {
            add("GPRMC")
            add(time)
            add("A") // Status = active
            add(latitude)
            add(longitude)
            add("0.0") // speed in knots
            add("0.0") // track angle
            add(date)
            add("0.0,E")
        }.makeMessage()

        // $GPGGA,123519,4807.038,N,01131.000,E,1,08,0.9,545.4,M,46.9,M,,*47
        val gga = buildList<String> {
            add("GPGGA")
            add(time)
            add(latitude)
            add(longitude)
            add("1") // GPS Fix
            add("03") // Satellite count
            add((overrideAccuracy ?: location.accuracy).toString()) // Accuracy (quite bad)
            add(String.format("%.01f", location.altitude) + ",M")
            add("0.0,M") // Height of geoid above WGS84 ellipsoid
            add("") // Time since last DGPS update
            add("") // DGPS reference station id
        }.makeMessage()
        return listOf(gga, rmc)
    }

    private fun List<String>.makeMessage(): String {
        val checksumObject = joinToString(",")
        var checksumInt = 0
        for (char in checksumObject) {
            checksumInt = checksumInt xor char.code
        }
        val checksum = String.format("%02X", checksumInt)
        return "$$checksumObject*$checksum\n"
    }

    @SuppressLint("DefaultLocale")
    private fun makeLatitude(latitude: Double): String {
        val absLatitude = Math.abs(latitude)
        val degrees = absLatitude.toInt()
        val minutes = (absLatitude - degrees) * 60
        val nmeaLatitude = String.format("%02d%06.4f", degrees, minutes)
        val hemisphere = if (latitude >= 0) "N" else "S"
        return "$nmeaLatitude,$hemisphere"
    }

    @SuppressLint("DefaultLocale")
    private fun makeLongitude(longitude: Double): String {

        val absLongitude = Math.abs(longitude)
        val degrees = absLongitude.toInt()
        val minutes = (absLongitude - degrees) * 60
        val nmeaLongitude = String.format("%03d%06.4f", degrees, minutes)

        val hemisphere = if (longitude >= 0) "E" else "W"

        return "$nmeaLongitude,$hemisphere"
    }


}