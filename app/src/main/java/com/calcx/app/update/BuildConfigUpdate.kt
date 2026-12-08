package com.calcx.app.update

import com.calcx.app.BuildConfig

/**
 * Access to BuildConfig fields without forcing import cycles in the verifier.
 * In production, BuildConfig.MANIFEST_PUBLIC_KEY carries the trusted Ed25519
 * public key. The placeholder value is replaced during a real release.
 */
object BuildConfigUpdate {
    val manifestPublicKey: String = BuildConfig.UPDATE_MANIFEST_PUBLIC_KEY
    val playDistribution: Boolean = BuildConfig.PLAY_DISTRIBUTION
    val directDistribution: Boolean = BuildConfig.DIRECT_DISTRIBUTION
    val updateServerBase: String = BuildConfig.UPDATE_SERVER_BASE
    val defaultChannel: String = BuildConfig.UPDATE_DEFAULT_CHANNEL
}
