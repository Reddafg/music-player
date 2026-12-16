package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.example.data.local.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqBandUi(
    val index: Int,
    val centerFreqHz: Int,
    val label: String,
    val levelMb: Int
)

data class EqualizerUiState(
    val isAvailable: Boolean = false,
    val isEnabled: Boolean = false,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bands: List<EqBandUi> = defaultBands(),
    val presets: List<String> = listOf("Normal", "Pop", "Rock", "Jazz", "Classical", "Bass Boost", "Custom"),
    val selectedPreset: String = "Normal",
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0
) {
    companion object {
        fun defaultBands(): List<EqBandUi> = listOf(
            EqBandUi(0, 60, "60Hz", 0),
            EqBandUi(1, 230, "230Hz", 0),
            EqBandUi(2, 910, "910Hz", 0),
            EqBandUi(3, 3600, "3.6kHz", 0),
            EqBandUi(4, 14000, "14kHz", 0)
        )
    }
}

class EqualizerController {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var currentSessionId: Int = 0
    private var latestSettings: UserSettings = UserSettings()

    private val _state = MutableStateFlow(EqualizerUiState())
    val state: StateFlow<EqualizerUiState> = _state.asStateFlow()

    fun attachToSession(audioSessionId: Int, settings: UserSettings) {
        latestSettings = settings
        if (audioSessionId == 0) return
        if (currentSessionId == audioSessionId && equalizer != null) {
            applySettings(settings)
            return
        }
        release()
        currentSessionId = audioSessionId

        runCatching {
            val eq = Equalizer(0, audioSessionId)
            equalizer = eq
            bassBoost = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
            virtualizer = runCatching { Virtualizer(0, audioSessionId) }.getOrNull()

            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val numBands = eq.numberOfBands.toInt()
            val presets = buildList {
                for (i in 0 until eq.numberOfPresets.toInt()) {
                    add(eq.getPresetName(i.toShort()))
                }
                if (none { it.equals("Custom", ignoreCase = true) }) add("Custom")
            }

            val bands = (0 until numBands).map { i ->
                val freqHz = eq.getCenterFreq(i.toShort()) / 1000
                val label = if (freqHz >= 1000) {
                    val k = freqHz / 1000f
                    if (k % 1f == 0f) "${k.toInt()}kHz" else String.format("%.1fkHz", k)
                } else {
                    "${freqHz}Hz"
                }
                EqBandUi(
                    index = i,
                    centerFreqHz = freqHz,
                    label = label,
                    levelMb = eq.getBandLevel(i.toShort()).toInt()
                )
            }

            _state.value = EqualizerUiState(
                isAvailable = true,
                isEnabled = settings.eqEnabled,
                minLevelMb = minMb,
                maxLevelMb = maxMb,
                bands = bands,
                presets = presets,
                selectedPreset = settings.eqPresetName,
                bassBoostStrength = settings.bassBoostStrength,
                virtualizerStrength = settings.virtualizerStrength
            )
            applySettings(settings)
        }.onFailure {
            // Device/emulator audio effect session unavailable; keep state cleanly editable
            _state.value = _state.value.copy(
                isAvailable = false,
                isEnabled = settings.eqEnabled,
                selectedPreset = settings.eqPresetName,
                bassBoostStrength = settings.bassBoostStrength,
                virtualizerStrength = settings.virtualizerStrength
            )
        }
    }

    fun applySettings(settings: UserSettings) {
        latestSettings = settings
        val eq = equalizer
        val current = _state.value

        if (eq != null) {
            runCatching {
                eq.enabled = settings.eqEnabled
                val numBands = eq.numberOfBands.toInt()
                val minMb = current.minLevelMb
                val maxMb = current.maxLevelMb

                if (settings.eqBandLevels.size == numBands) {
                    settings.eqBandLevels.forEachIndexed { idx, level ->
                        val clamped = level.coerceIn(minMb, maxMb)
                        eq.setBandLevel(idx.toShort(), clamped.toShort())
                    }
                } else if (settings.eqPresetName != "Custom") {
                    val presetIdx = (0 until eq.numberOfPresets.toInt()).firstOrNull {
                        eq.getPresetName(it.toShort()).equals(settings.eqPresetName, ignoreCase = true)
                    }
                    if (presetIdx != null) {
                        eq.usePreset(presetIdx.toShort())
                    }
                }

                bassBoost?.let { bb ->
                    bb.enabled = settings.eqEnabled && settings.bassBoostStrength > 0
                    if (bb.strengthSupported) {
                        bb.setStrength(settings.bassBoostStrength.coerceIn(0, 1000).toShort())
                    }
                }
                virtualizer?.let { virt ->
                    virt.enabled = settings.eqEnabled && settings.virtualizerStrength > 0
                    if (virt.strengthSupported) {
                        virt.setStrength(settings.virtualizerStrength.coerceIn(0, 1000).toShort())
                    }
                }

                val updatedBands = current.bands.mapIndexed { idx, band ->
                    band.copy(levelMb = eq.getBandLevel(idx.toShort()).toInt())
                }
                _state.value = current.copy(
                    isEnabled = settings.eqEnabled,
                    bands = updatedBands,
                    selectedPreset = settings.eqPresetName,
                    bassBoostStrength = settings.bassBoostStrength,
                    virtualizerStrength = settings.virtualizerStrength
                )
            }
        } else {
            val updatedBands = if (settings.eqBandLevels.size == current.bands.size) {
                current.bands.mapIndexed { idx, band -> band.copy(levelMb = settings.eqBandLevels[idx]) }
            } else current.bands
            _state.value = current.copy(
                isEnabled = settings.eqEnabled,
                bands = updatedBands,
                selectedPreset = settings.eqPresetName,
                bassBoostStrength = settings.bassBoostStrength,
                virtualizerStrength = settings.virtualizerStrength
            )
        }
    }

    fun getPresetBandLevels(presetName: String): List<Int> {
        val eq = equalizer
        val current = _state.value
        if (eq != null) {
            val presetIdx = (0 until eq.numberOfPresets.toInt()).firstOrNull {
                eq.getPresetName(it.toShort()).equals(presetName, ignoreCase = true)
            }
            if (presetIdx != null) {
                runCatching {
                    eq.usePreset(presetIdx.toShort())
                    return (0 until eq.numberOfBands.toInt()).map {
                        eq.getBandLevel(it.toShort()).toInt()
                    }
                }
            }
        }
        return when (presetName.lowercase()) {
            "pop" -> listOf(-100, 300, 600, 400, -100)
            "rock" -> listOf(600, 300, -100, 400, 600)
            "jazz" -> listOf(400, 200, -200, 300, 500)
            "classical" -> listOf(500, 300, -100, 300, 400)
            "bass boost" -> listOf(900, 600, 100, 0, 0)
            else -> List(current.bands.size) { 0 }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        currentSessionId = 0
    }
}
