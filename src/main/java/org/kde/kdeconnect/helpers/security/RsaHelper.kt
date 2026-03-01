/*
 * SPDX-FileCopyrightText: 2015 Albert Vaca Cintora <albertvaka@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
*/
package org.kde.kdeconnect.helpers.security

import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.kde.kdeconnect.helpers.preferences.PreferencesDataStore
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec

object RsaHelper: KoinComponent {
    private val preferenceRepo: PreferencesDataStore by inject()
    private const val RSA = "RSA" // KeyProperties.KEY_ALGORITHM_RSA isn't available until API 23+

    @JvmStatic
    fun initialiseRsaKeys() {
        val publicKey = runBlocking { preferenceRepo.publicKey.first() }
        val privateKey = runBlocking { preferenceRepo.privateKey.first() }

        if (publicKey == null || privateKey == null) {
            val keyPair: KeyPair
            val keyAlgorithm: String
            try {
                keyAlgorithm = KeyProperties.KEY_ALGORITHM_EC
                val generator = KeyPairGenerator.getInstance(keyAlgorithm)
                val spec = ECGenParameterSpec("secp256r1")
                generator.initialize(spec)
                keyPair = generator.generateKeyPair()
            }
            catch (e: Exception) {
                Log.e("KDE/initializeRsaKeys", "Exception", e)
                return
            }

            val publicKey = keyPair.public.encoded
            val privateKey = keyPair.private.encoded

            runBlocking {
                preferenceRepo.setPublicKey(Base64.encodeToString(publicKey, 0))
                preferenceRepo.setPrivateKey(Base64.encodeToString(privateKey, 0))
                preferenceRepo.setKeyAlgorithm(keyAlgorithm)
            }
        }
    }

    @JvmStatic
    fun getPublicKey(): PublicKey {
        val publicKeyBytes = runBlocking { Base64.decode(preferenceRepo.publicKey.first(), 0) }
        val keyAlgorithm = runBlocking { preferenceRepo.keyAlgorithm.first() }
        return KeyFactory.getInstance(keyAlgorithm).generatePublic(X509EncodedKeySpec(publicKeyBytes!!))
    }

    @JvmStatic
    fun getPrivateKey(): PrivateKey {
        val privateKeyBytes = runBlocking { Base64.decode(preferenceRepo.privateKey.first(), 0) }
        val keyAlgorithm = runBlocking { preferenceRepo.keyAlgorithm.first() }
        return KeyFactory.getInstance(keyAlgorithm).generatePrivate(PKCS8EncodedKeySpec(privateKeyBytes!!))
    }
}
