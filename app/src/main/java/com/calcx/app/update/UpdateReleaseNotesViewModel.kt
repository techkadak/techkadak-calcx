package com.calcx.app.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WhatsNewState(
    val manifest: UpdateManifest? = null,
    val shouldShow: Boolean = false
)

/**
 * Handles the release-notes and "What's New" flows, including showing the
 * What's New screen once per newly installed version.
 */
@HiltViewModel
class UpdateReleaseNotesViewModel @Inject constructor(
    private val settings: UpdateSettingsRepository
) : ViewModel() {

    private val _seenNotes = MutableStateFlow<Set<String>>(emptySet())
    val seenNotes: StateFlow<Set<String>> = _seenNotes.asStateFlow()

    private val _shownWhatNewFor = MutableStateFlow(-1)
    val shownWhatsNewFor: StateFlow<Int> = _shownWhatNewFor.asStateFlow()

    val whatsNew: StateFlow<WhatsNewState> = combine(
        settings.lastManifestJson,
        settings.shownWhatsNewFor
    ) { json, shown ->
        val manifest = json?.let { raw ->
            runCatching {
                kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                    .decodeFromString(UpdateManifest.serializer(), raw)
            }.getOrNull()
        }
        val installedCode = com.calcx.app.BuildConfig.VERSION_CODE
        WhatsNewState(
            manifest = manifest,
            shouldShow = manifest != null &&
                shown != installedCode &&
                manifest.versionCode > com.calcx.app.BuildConfig.VERSION_CODE - 1 && // never older than installed
                manifest.versionCode <= installedCode
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WhatsNewState())

    init {
        viewModelScope.launch {
            settings.seenReleaseNotes.collect { _seenNotes.value = it }
        }
        viewModelScope.launch {
            settings.shownWhatsNewFor.collect { _shownWhatNewFor.value = it }
        }
    }

    fun markSeen(versionName: String) {
        viewModelScope.launch { settings.markReleaseNotesSeen(versionName) }
    }

    fun markWhatsNewShown(versionCode: Int) {
        viewModelScope.launch { settings.setShownWhatsNewFor(versionCode) }
    }

    /** True if the What's New sheet should show for this version (once per version). */
    fun shouldShowWhatsNew(versionCode: Int): Boolean =
        _shownWhatNewFor.value != versionCode
}
