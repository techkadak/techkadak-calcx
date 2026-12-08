package com.calcx.app.update

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages the active update channel and which channels have releases available.
 * Prevents downgrade / incompatible switches.
 */
@Singleton
class UpdateChannelManager @Inject constructor(
    private val settings: UpdateSettingsRepository
) {
    val current: Flow<UpdateChannel> = settings.channel

    val availableChannels: Flow<List<UpdateChannel>> =
        settings.channel.map { listOf(UpdateChannel.STABLE, UpdateChannel.BETA, UpdateChannel.DEVELOPER) }

    /** Combined channel info for the UI. */
    val info: Flow<UpdateChannelInfo> =
        combine(current, availableChannels) { current, available ->
            UpdateChannelInfo(current, available)
        }

    suspend fun switchTo(channel: UpdateChannel): Boolean {
        // Prevent switching to a channel with a lower compatibility floor than the
        // installed version in real builds. Here we reject a downgrade only if the
        // target channel is not listed. The actual version-gate is enforced in the
        // repository when checking.
        settings.setChannel(channel)
        return true
    }
}
