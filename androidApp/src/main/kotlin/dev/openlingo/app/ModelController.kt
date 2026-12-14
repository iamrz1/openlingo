package dev.openlingo.app

import dev.openlingo.shared.ai.ModelCatalog
import dev.openlingo.shared.ai.ModelCatalogState
import dev.openlingo.shared.voice.SpeechException
import dev.openlingo.shared.voice.SpeechSynthesizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** VoicePreview is the voice being heard in the picker, or why it could not be heard. */
data class VoicePreview(val playing: String? = null, val error: String? = null)

/**
 * ModelController lets any screen show and change the AI model and voice without owning the work.
 * It runs on the app scope, so a refresh that was started on one screen is not cancelled by leaving it.
 */
class ModelController(
    private val catalog: ModelCatalog,
    private val scope: CoroutineScope,
    private val speaker: SpeechSynthesizer,
) {
    val state: StateFlow<ModelCatalogState> = catalog.state

    private val _preview = MutableStateFlow(VoicePreview())
    val preview: StateFlow<VoicePreview> = _preview.asStateFlow()
    private var previewJob: Job? = null

    fun refresh() {
        scope.launch { catalog.refresh() }
    }

    fun select(modelId: String) {
        scope.launch { catalog.select(modelId) }
    }

    fun selectSpeech(modelId: String) {
        scope.launch { catalog.selectSpeech(modelId) }
    }

    fun selectVoice(voice: String) {
        scope.launch { catalog.selectVoice(voice) }
    }

    /** previewVoice plays a Czech sentence in the voice. Tapping the voice that is playing stops it. */
    fun previewVoice(voice: String) {
        val wasPlaying = _preview.value.playing == voice
        previewJob?.cancel()
        if (wasPlaying) {
            _preview.value = VoicePreview()
            return
        }
        _preview.value = VoicePreview(playing = voice)
        previewJob = scope.launch {
            var error: String? = null
            try {
                speaker.previewVoice(voice)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SpeechException) {
                error = e.message
            }
            // a newer preview has already replaced this one, and keeps its own state
            _preview.update { if (it.playing == voice) VoicePreview(error = error) else it }
        }
    }

    fun selectProvider(id: String) {
        scope.launch {
            catalog.selectProvider(id)
            catalog.refresh()
        }
    }
}
