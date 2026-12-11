package com.hacebeats.studio.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hacebeats.studio.audio.AudioFileDecoder
import com.hacebeats.studio.audio.DevicePerformanceOptimizer
import com.hacebeats.studio.audio.DevicePerformanceProfile
import com.hacebeats.studio.audio.LameMp3Encoder
import com.hacebeats.studio.audio.NativeAudioBridge
import com.hacebeats.studio.audio.OfflineMixRenderer
import com.hacebeats.studio.audio.ShareHelper
import com.hacebeats.studio.audio.VocalRecorder
import com.hacebeats.studio.data.CloudCatalogRepository
import com.hacebeats.studio.data.ProjectRepository
import com.hacebeats.studio.data.db.AudioTrackEntity
import com.hacebeats.studio.data.db.ChannelEntity
import com.hacebeats.studio.data.db.CloudPackEntity
import com.hacebeats.studio.data.db.HaceBeatsDatabase
import com.hacebeats.studio.data.db.MidiNoteEntity
import com.hacebeats.studio.data.db.ProjectEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class DspUiParams(
    val eqLowDb: Float = 0f,
    val eqMidDb: Float = 0f,
    val eqHighDb: Float = 0f,
    val reverbMix: Float = 0.08f,
    val delayMix: Float = 0f,
    val compAmount: Float = 0.25f,
    val bitcrushMix: Float = 0f
)

data class StudioUiState(
    val project: ProjectEntity = ProjectEntity(),
    val channels: List<ChannelEntity> = emptyList(),
    val midiNotes: List<MidiNoteEntity> = emptyList(),
    val audioTracks: List<AudioTrackEntity> = emptyList(),
    val isPlaying: Boolean = false,
    val currentStep: Int = -1,
    val isRecordingPiano: Boolean = false,
    val isRecordingVocal: Boolean = false,
    val lastVocalPath: String? = null,
    val dspParams: DspUiParams = DspUiParams(),
    val cloudPacks: List<CloudPackEntity> = emptyList(),
    val lastImportedRawPath: String? = null,
    val performanceProfile: DevicePerformanceProfile = DevicePerformanceProfile(0L, false, 32, "Detectando..."),
    val isExporting: Boolean = false,
    val exportStatus: String = "Listo para renderizar offline a MP3 (LAME)",
    val lastExportedPath: String? = null,
    val engineInfo: String = "Inicializando Oboe...",
    val statusBanner: String? = null
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val db = HaceBeatsDatabase.getInstance(application)
    private val repository = ProjectRepository(db.projectDao())
    private val cloudRepository = CloudCatalogRepository(application, db.cloudPackDao())

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var transportJob: Job? = null
    private var pendingRecordingFile: File? = null
    private val vocalRecorder = VocalRecorder()
    private var activeProjectId: Long = -1L

    init {
        val perfProfile = DevicePerformanceOptimizer.detectAndApply(application)
        _uiState.update { it.copy(performanceProfile = perfProfile) }

        viewModelScope.launch {
            val project = repository.getOrCreateDefaultProject()
            activeProjectId = project.id
            _uiState.update { it.copy(project = project) }

            launch {
                repository.observeChannels(project.id).collect { list ->
                    _uiState.update { it.copy(channels = list) }
                }
            }
            launch {
                repository.observeMidiNotes(project.id).collect { notes ->
                    _uiState.update { it.copy(midiNotes = notes) }
                }
            }
            launch {
                repository.observeAudioTracks(project.id).collect { tracks ->
                    _uiState.update { it.copy(audioTracks = tracks) }
                    syncAudioTracksWithNative(tracks)
                }
            }
            launch {
                cloudRepository.syncCatalog()
            }
            launch {
                cloudRepository.observePacks().collect { packs ->
                    _uiState.update { it.copy(cloudPacks = packs) }
                }
            }
        }
    }

    fun onEngineLifecycleStart() {
        NativeAudioBridge.startEngine()
        NativeAudioBridge.setMaxPolyphony(_uiState.value.performanceProfile.maxPolyphony)
        _uiState.update { it.copy(engineInfo = NativeAudioBridge.getEngineInfo()) }
        syncAudioTracksWithNative(_uiState.value.audioTracks)
    }

    fun onEngineLifecycleStop() {
        if (_uiState.value.isRecordingPiano) {
            stopPianoRecordingInternal()
        }
        stopPlayback()
        NativeAudioBridge.stopEngine()
        _uiState.update { it.copy(engineInfo = NativeAudioBridge.getEngineInfo()) }
    }

    fun refreshEngineInfo() {
        _uiState.update { it.copy(engineInfo = NativeAudioBridge.getEngineInfo()) }
    }

    fun updateBpm(newBpm: Int) {
        val clamped = newBpm.coerceIn(60, 200)
        val updated = _uiState.value.project.copy(bpm = clamped)
        _uiState.update { it.copy(project = updated) }
        viewModelScope.launch { repository.updateProject(updated) }
    }

    fun updateSwing(newSwing: Float) {
        val clamped = newSwing.coerceIn(0.0f, 0.5f)
        val updated = _uiState.value.project.copy(swing = clamped)
        _uiState.update { it.copy(project = updated) }
        viewModelScope.launch { repository.updateProject(updated) }
    }

    fun updateStepCount(count: Int) {
        val valid = if (count == 32) 32 else 16
        val updated = _uiState.value.project.copy(stepCount = valid)
        _uiState.update { it.copy(project = updated) }
        viewModelScope.launch { repository.updateProject(updated) }
    }

    fun updateSelectedProgram(program: Int) {
        val updated = _uiState.value.project.copy(selectedProgram = program)
        _uiState.update { it.copy(project = updated) }
        viewModelScope.launch { repository.updateProject(updated) }
    }

    fun toggleChannelStep(channel: ChannelEntity, stepIndex: Int) {
        if (stepIndex !in 0 until 32) return
        val chars = channel.stepsMask.padEnd(32, '0').toCharArray()
        val enabling = chars[stepIndex] != '1'
        chars[stepIndex] = if (enabling) '1' else '0'
        val updated = channel.copy(stepsMask = String(chars))
        viewModelScope.launch { repository.updateChannel(updated) }
        if (enabling && channel.drumId != null) {
            NativeAudioBridge.triggerDrum(channel.drumId, channel.volume)
        }
    }

    fun toggleChannelMute(channel: ChannelEntity) {
        viewModelScope.launch { repository.updateChannel(channel.copy(muted = !channel.muted)) }
    }

    fun toggleChannelSolo(channel: ChannelEntity) {
        viewModelScope.launch { repository.updateChannel(channel.copy(solo = !channel.solo)) }
    }

    fun previewChannel(channel: ChannelEntity) {
        if (channel.drumId != null) {
            NativeAudioBridge.triggerDrum(channel.drumId, channel.volume)
        } else if (channel.midiNote != null) {
            NativeAudioBridge.noteOn(channel.midiNote, channel.volume, program = 1)
            viewModelScope.launch {
                delay(200L)
                NativeAudioBridge.noteOff(channel.midiNote)
            }
        }
    }

    fun toggleMidiGridNote(midiNote: Int, startStep: Int) {
        val project = _uiState.value.project
        if (project.id <= 0L) return
        val currentlyActive = _uiState.value.midiNotes.any {
            it.midiNote == midiNote && it.startStep == startStep
        }
        viewModelScope.launch {
            repository.toggleMidiNote(
                projectId = project.id,
                midiNote = midiNote,
                startStep = startStep,
                program = project.selectedProgram,
                currentlyActive = currentlyActive
            )
        }
        if (!currentlyActive) {
            NativeAudioBridge.noteOn(midiNote, 0.85f, project.selectedProgram)
            viewModelScope.launch {
                delay(180L)
                NativeAudioBridge.noteOff(midiNote)
            }
        }
    }

    fun onPianoKeyDown(midiNote: Int) {
        val state = _uiState.value
        val program = state.project.selectedProgram
        NativeAudioBridge.noteOn(midiNote, 0.9f, program)

        // Si el botón RECORD está activo, anotamos también la nota en el Piano Roll en tiempo real
        if (state.isRecordingPiano && state.project.id > 0L) {
            val step = if (state.currentStep >= 0) state.currentStep else 0
            val alreadyExists = state.midiNotes.any {
                it.midiNote == midiNote && it.startStep == step
            }
            if (!alreadyExists) {
                viewModelScope.launch {
                    repository.insertMidiNotes(
                        listOf(
                            MidiNoteEntity(
                                projectId = state.project.id,
                                midiNote = midiNote,
                                startStep = step,
                                durationSteps = 1,
                                velocity = 0.9f,
                                program = program
                            )
                        )
                    )
                }
            }
        }
    }

    fun onPianoKeyUp(midiNote: Int) {
        NativeAudioBridge.noteOff(midiNote)
    }

    fun togglePlay() {
        if (_uiState.value.isPlaying) {
            if (_uiState.value.isRecordingPiano) {
                stopPianoRecordingInternal()
            }
            stopPlayback()
        } else {
            startPlayback()
        }
    }

    fun togglePianoRecord() {
        if (_uiState.value.isRecordingPiano) {
            stopPianoRecordingInternal()
            stopPlayback()
        } else {
            startPianoRecording()
        }
    }

    private fun startPianoRecording() {
        if (!NativeAudioBridge.isRunning()) {
            NativeAudioBridge.startEngine()
            refreshEngineInfo()
        }
        val projectId = _uiState.value.project.id.coerceAtLeast(1L)
        val projectDir = File(getApplication<Application>().filesDir, "projects/proj_$projectId")
        projectDir.mkdirs()
        val wavFile = File(projectDir, "piano_take_${System.currentTimeMillis()}.wav")

        if (NativeAudioBridge.startOutputRecording(wavFile.absolutePath)) {
            pendingRecordingFile = wavFile
            _uiState.update {
                it.copy(
                    isRecordingPiano = true,
                    statusBanner = "REC ACTIVO: Toca el piano, se graba en audio y en el Piano Roll"
                )
            }
            if (!_uiState.value.isPlaying) {
                startPlayback()
            }
        } else {
            _uiState.update {
                it.copy(statusBanner = "No se pudo iniciar la grabación de piano")
            }
        }
    }

    private fun stopPianoRecordingInternal() {
        val durationMs = NativeAudioBridge.stopOutputRecording()
        val file = pendingRecordingFile
        pendingRecordingFile = null
        _uiState.update { it.copy(isRecordingPiano = false) }

        if (file != null && file.exists() && file.length() > 44L) {
            val projectId = _uiState.value.project.id.coerceAtLeast(1L)
            val takeNumber = _uiState.value.audioTracks.count { it.trackType == "PIANO_REC" } + 1
            val trackName = "Toma Piano #$takeNumber"
            viewModelScope.launch {
                val trackId = repository.addAudioTrack(
                    AudioTrackEntity(
                        projectId = projectId,
                        name = trackName,
                        trackType = "PIANO_REC",
                        filePath = file.absolutePath,
                        durationMs = durationMs.coerceAtLeast(250L)
                    )
                )
                val secText = String.format("%.1f", durationMs / 1000.0)
                _uiState.update {
                    it.copy(statusBanner = "Pista '$trackName' guardada en el proyecto (${secText}s) [ID $trackId]")
                }
            }
        } else {
            file?.delete()
            _uiState.update {
                it.copy(statusBanner = "Grabación cancelada (sin audio suficiente)")
            }
        }
    }

    fun toggleTrackMute(track: AudioTrackEntity) {
        viewModelScope.launch {
            repository.updateAudioTrack(track.copy(muted = !track.muted))
        }
    }

    fun deleteTrack(track: AudioTrackEntity) {
        viewModelScope.launch {
            NativeAudioBridge.removeAudioTrack(track.id.toInt())
            repository.deleteAudioTrack(track.id)
            withContext(Dispatchers.IO) {
                runCatching { File(track.filePath).delete() }
            }
            _uiState.update { it.copy(statusBanner = "Pista '${track.name}' eliminada") }
        }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun updateDspParams(updated: DspUiParams) {
        _uiState.update { it.copy(dspParams = updated) }
        NativeAudioBridge.setDspParams(
            eqLowDb = updated.eqLowDb,
            eqMidDb = updated.eqMidDb,
            eqHighDb = updated.eqHighDb,
            reverbMix = updated.reverbMix,
            delayMix = updated.delayMix,
            compAmount = updated.compAmount,
            bitcrushMix = updated.bitcrushMix,
            bpm = _uiState.value.project.bpm.toFloat()
        )
    }

    fun toggleVocalRecording() {
        if (_uiState.value.isRecordingVocal) {
            stopVocalRecording()
        } else {
            val projectId = _uiState.value.project.id.coerceAtLeast(1L)
            val dir = File(getApplication<Application>().filesDir, "projects/proj_$projectId")
            dir.mkdirs()
            val wavFile = File(dir, "vocal_take_${System.currentTimeMillis()}.wav")
            if (vocalRecorder.start(wavFile)) {
                _uiState.update {
                    it.copy(
                        isRecordingVocal = true,
                        statusBanner = "Grabando voz/tarareo desde micrófono..."
                    )
                }
            } else {
                _uiState.update {
                    it.copy(statusBanner = "Error iniciando micrófono (verifica permiso RECORD_AUDIO)")
                }
            }
        }
    }

    private fun stopVocalRecording() {
        val (file, durationMs) = vocalRecorder.stop()
        _uiState.update { it.copy(isRecordingVocal = false) }
        if (file != null && file.exists() && file.length() > 44L) {
            val projectId = _uiState.value.project.id.coerceAtLeast(1L)
            val takeNum = _uiState.value.audioTracks.count { it.trackType == "VOCAL" } + 1
            val name = "Toma Vocal #$takeNum"
            _uiState.update { it.copy(lastVocalPath = file.absolutePath) }
            viewModelScope.launch {
                repository.addAudioTrack(
                    AudioTrackEntity(
                        projectId = projectId,
                        name = name,
                        trackType = "VOCAL",
                        filePath = file.absolutePath,
                        durationMs = durationMs.coerceAtLeast(250L)
                    )
                )
                _uiState.update {
                    it.copy(statusBanner = "'$name' guardada (${String.format("%.1f", durationMs / 1000.0)}s). Puedes pasarla a MIDI o Voz Sintética.")
                }
            }
        } else {
            file?.delete()
            _uiState.update { it.copy(statusBanner = "Toma vocal vacía descartada") }
        }
    }

    fun convertLastVocalToMidi() {
        val vocalPath = _uiState.value.lastVocalPath
            ?: _uiState.value.audioTracks.firstOrNull { it.trackType == "VOCAL" }?.filePath
        if (vocalPath == null || !File(vocalPath).exists()) {
            _uiState.update { it.copy(statusBanner = "Primero graba una toma vocal o tarareo") }
            return
        }
        val project = _uiState.value.project
        viewModelScope.launch(Dispatchers.IO) {
            val extracted = NativeAudioBridge.extractMidiFromWav(
                wavPath = vocalPath,
                bpm = project.bpm,
                maxSteps = project.stepCount
            )
            if (extracted.isEmpty()) {
                _uiState.update { it.copy(statusBanner = "No se detectaron notas claras (tararea más cerca del mic)") }
                return@launch
            }
            val entities = extracted.map { (midi, step, dur) ->
                MidiNoteEntity(
                    projectId = project.id,
                    midiNote = midi,
                    startStep = step,
                    durationSteps = dur,
                    velocity = 0.88f,
                    program = project.selectedProgram
                )
            }
            repository.insertMidiNotes(entities)
            _uiState.update {
                it.copy(statusBanner = "YIN detectó ${entities.size} notas y las insertó en el Piano Roll")
            }
        }
    }

    fun renderSynthVoiceFromLastVocal() {
        val vocalPath = _uiState.value.lastVocalPath
            ?: _uiState.value.audioTracks.firstOrNull { it.trackType == "VOCAL" }?.filePath
        if (vocalPath == null || !File(vocalPath).exists()) {
            _uiState.update { it.copy(statusBanner = "Primero graba una toma vocal o tarareo") }
            return
        }
        val projectId = _uiState.value.project.id.coerceAtLeast(1L)
        val outFile = File(
            getApplication<Application>().filesDir,
            "projects/proj_$projectId/synth_voice_${System.currentTimeMillis()}.wav"
        )
        viewModelScope.launch(Dispatchers.IO) {
            val ok = NativeAudioBridge.renderSynthVoice(vocalPath, outFile.absolutePath)
            if (!ok || !outFile.exists()) {
                _uiState.update { it.copy(statusBanner = "Error generando Voz Sintética") }
                return@launch
            }
            val sourceDur = _uiState.value.audioTracks.firstOrNull { it.filePath == vocalPath }?.durationMs ?: 2000L
            val num = _uiState.value.audioTracks.count { it.trackType == "SYNTH_VOICE" } + 1
            repository.addAudioTrack(
                AudioTrackEntity(
                    projectId = projectId,
                    name = "Voz Sintética #$num",
                    trackType = "SYNTH_VOICE",
                    filePath = outFile.absolutePath,
                    durationMs = sourceDur
                )
            )
            _uiState.update {
                it.copy(statusBanner = "Voz Sintética #$num generada (oscilador/vocoder) y guardada en Timeline")
            }
        }
    }

    fun importLocalAudioForRemix(uri: Uri) {
        val projectId = _uiState.value.project.id.coerceAtLeast(1L)
        val dir = File(getApplication<Application>().filesDir, "projects/proj_$projectId")
        dir.mkdirs()
        val rawWav = File(dir, "imported_${System.currentTimeMillis()}.wav")

        _uiState.update { it.copy(statusBanner = "Decodificando pista local...") }
        viewModelScope.launch(Dispatchers.IO) {
            val durMs = AudioFileDecoder.decodeUriToWav(getApplication(), uri, rawWav)
            if (durMs <= 0L || !rawWav.exists()) {
                _uiState.update { it.copy(statusBanner = "No se pudo decodificar el archivo de audio") }
                return@launch
            }
            _uiState.update { it.copy(lastImportedRawPath = rawWav.absolutePath) }
            val num = _uiState.value.audioTracks.count { it.trackType == "REMIX" } + 1
            repository.addAudioTrack(
                AudioTrackEntity(
                    projectId = projectId,
                    name = "Base Remix #$num",
                    trackType = "REMIX",
                    filePath = rawWav.absolutePath,
                    durationMs = durMs
                )
            )
            _uiState.update {
                it.copy(statusBanner = "Base Remix #$num importada (${String.format("%.1f", durMs / 1000.0)}s). Ajusta Tempo/Pitch/Chops abajo.")
            }
        }
    }

    fun applyRemixTransform(
        tempoScale: Float,
        pitchSemitones: Int,
        chopStart: Float,
        chopEnd: Float,
        reverse: Boolean
    ) {
        val srcPath = _uiState.value.lastImportedRawPath
            ?: _uiState.value.audioTracks.firstOrNull { it.trackType == "REMIX" }?.filePath
        if (srcPath == null || !File(srcPath).exists()) {
            _uiState.update { it.copy(statusBanner = "Primero importa una pista local (MP3/WAV/OGG)") }
            return
        }
        val projectId = _uiState.value.project.id.coerceAtLeast(1L)
        val outWav = File(
            getApplication<Application>().filesDir,
            "projects/proj_$projectId/remix_wsola_${System.currentTimeMillis()}.wav"
        )
        _uiState.update { it.copy(statusBanner = "Procesando deformación WSOLA en C++...") }
        viewModelScope.launch(Dispatchers.IO) {
            val ok = NativeAudioBridge.processRemixTrack(
                inputWavPath = srcPath,
                outputWavPath = outWav.absolutePath,
                tempoScale = tempoScale,
                pitchSemitones = pitchSemitones,
                chopStart = chopStart,
                chopEnd = chopEnd,
                reverse = reverse
            )
            if (!ok || !outWav.exists()) {
                _uiState.update { it.copy(statusBanner = "Error aplicando WSOLA a la pista") }
                return@launch
            }
            val num = _uiState.value.audioTracks.count { it.trackType == "REMIX" } + 1
            repository.addAudioTrack(
                AudioTrackEntity(
                    projectId = projectId,
                    name = "Remix WSOLA #$num",
                    trackType = "REMIX",
                    filePath = outWav.absolutePath,
                    durationMs = 4000L,
                    tempoScale = tempoScale,
                    pitchSemitones = pitchSemitones,
                    reversed = reverse
                )
            )
            _uiState.update {
                it.copy(statusBanner = "Remix WSOLA #$num guardado en Timeline")
            }
        }
    }

    fun syncCloudCatalog() {
        viewModelScope.launch {
            val msg = cloudRepository.syncCatalog()
            _uiState.update { it.copy(statusBanner = msg) }
        }
    }

    fun toggleCloudPackDownload(pack: CloudPackEntity) {
        viewModelScope.launch {
            if (pack.isDownloaded) {
                cloudRepository.deletePackCache(pack)
                _uiState.update { it.copy(statusBanner = "Caché liberado: ${pack.name}") }
            } else {
                _uiState.update { it.copy(statusBanner = "Descargando ${pack.name}...") }
                val res = cloudRepository.downloadPack(pack)
                res.onSuccess { updated ->
                    if (updated.localPath.endsWith(".sf2", ignoreCase = true)) {
                        NativeAudioBridge.loadSoundFont(updated.localPath)
                    }
                    _uiState.update { it.copy(statusBanner = "${updated.name} descargado y verificado (SHA-256)") }
                }.onFailure { err ->
                    _uiState.update { it.copy(statusBanner = "Descarga remota pendiente: ${err.message}") }
                }
            }
        }
    }

    fun loadSoundFontFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val sf2Dir = File(getApplication<Application>().filesDir, "sound_cache/custom").apply { mkdirs() }
            val dest = File(sf2Dir, "custom_${System.currentTimeMillis()}.sf2")
            runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { out -> input.copyTo(out) }
                }
            }
            if (dest.exists() && NativeAudioBridge.loadSoundFont(dest.absolutePath)) {
                updateSelectedProgram(3)
                _uiState.update { it.copy(statusBanner = "SoundFont .sf2 cargado en Oboe (programa SF2 Bank)") }
            } else {
                dest.delete()
                _uiState.update { it.copy(statusBanner = "Archivo .sf2 inválido o no soportado") }
            }
        }
    }

    fun exportAndShareMp3(bitrateKbps: Int, preferWhatsApp: Boolean) {
        if (_uiState.value.isExporting) return
        val snapshot = _uiState.value
        _uiState.update {
            it.copy(
                isExporting = true,
                exportStatus = "Renderizando mezcla offline y codificando MP3 ($bitrateKbps kbps)..."
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val pcm = OfflineMixRenderer.renderProject(
                project = snapshot.project,
                channels = snapshot.channels,
                midiNotes = snapshot.midiNotes,
                audioTracks = snapshot.audioTracks
            )
            val result = LameMp3Encoder.encodeAndSave(
                context = getApplication(),
                pcm = pcm,
                bitrateKbps = bitrateKbps,
                projectName = snapshot.project.name
            )
            withContext(Dispatchers.Main) {
                result.onSuccess { res ->
                    val shareMsg = ShareHelper.shareMp3(
                        context = getApplication(),
                        mp3File = res.shareFile,
                        preferWhatsApp = preferWhatsApp
                    )
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            lastExportedPath = res.publicDisplayPath,
                            exportStatus = "Exportado (${String.format("%.1f", res.durationSec)}s @ ${res.bitrateKbps} kbps) • $shareMsg",
                            statusBanner = "MP3 guardado en ${res.publicDisplayPath}"
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            exportStatus = "Error al exportar MP3: ${err.message}"
                        )
                    }
                }
            }
        }
    }

    private fun startPlayback() {
        if (!NativeAudioBridge.isRunning()) {
            NativeAudioBridge.startEngine()
            refreshEngineInfo()
        }
        NativeAudioBridge.setTracksPlaying(playing = true, resetPosition = true)
        _uiState.update { it.copy(isPlaying = true, currentStep = 0) }

        transportJob?.cancel()
        transportJob = viewModelScope.launch(Dispatchers.Default) {
            var step = 0
            while (isActive && _uiState.value.isPlaying) {
                val snapshot = _uiState.value
                val stepCount = snapshot.project.stepCount
                if (step >= stepCount) {
                    step = 0
                    NativeAudioBridge.setTracksPlaying(playing = true, resetPosition = true)
                }

                _uiState.update { it.copy(currentStep = step) }
                triggerStepEvents(snapshot, step)

                val baseStepMs = 60_000.0 / (snapshot.project.bpm * 4.0)
                val swingOffset = if (step % 2 == 0) {
                    1.0 + snapshot.project.swing * 0.45
                } else {
                    1.0 - snapshot.project.swing * 0.45
                }
                val delayMs = (baseStepMs * swingOffset).toLong().coerceAtLeast(35L)
                delay(delayMs)
                step = (step + 1) % stepCount
            }
        }
    }

    private fun stopPlayback() {
        transportJob?.cancel()
        transportJob = null
        NativeAudioBridge.setTracksPlaying(playing = false, resetPosition = true)
        NativeAudioBridge.allNotesOff()
        _uiState.update { it.copy(isPlaying = false, currentStep = -1) }
    }

    private fun triggerStepEvents(snapshot: StudioUiState, step: Int) {
        val anySolo = snapshot.channels.any { it.solo }
        snapshot.channels.forEach { ch ->
            val audible = if (anySolo) ch.solo else !ch.muted
            val active = step < ch.stepsMask.length && ch.stepsMask[step] == '1'
            if (audible && active) {
                if (ch.drumId != null) {
                    NativeAudioBridge.triggerDrum(ch.drumId, ch.volume)
                } else if (ch.midiNote != null) {
                    val note = ch.midiNote
                    NativeAudioBridge.noteOn(note, ch.volume, program = 1)
                    viewModelScope.launch(Dispatchers.Default) {
                        delay(140L)
                        NativeAudioBridge.noteOff(note)
                    }
                }
            }
        }

        // Notas del Piano Roll (si no estamos grabando encima en este instante para evitar duplicar toque)
        val notesAtStep = snapshot.midiNotes.filter { it.startStep == step }
        notesAtStep.forEach { note ->
            NativeAudioBridge.noteOn(note.midiNote, note.velocity, note.program)
            val durMs = ((60_000.0 / (snapshot.project.bpm * 4.0)) * note.durationSteps * 0.85)
                .toLong()
                .coerceIn(90L, 1200L)
            viewModelScope.launch(Dispatchers.Default) {
                delay(durMs)
                NativeAudioBridge.noteOff(note.midiNote)
            }
        }
    }

    private fun syncAudioTracksWithNative(tracks: List<AudioTrackEntity>) {
        viewModelScope.launch(Dispatchers.IO) {
            tracks.forEach { t ->
                val f = File(t.filePath)
                if (f.exists()) {
                    NativeAudioBridge.loadAudioTrack(
                        trackId = t.id.toInt(),
                        filePath = t.filePath,
                        volume = t.volume,
                        muted = t.muted
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        transportJob?.cancel()
        if (_uiState.value.isRecordingVocal) {
            vocalRecorder.stop()
        }
        if (_uiState.value.isRecordingPiano) {
            NativeAudioBridge.stopOutputRecording()
        }
        NativeAudioBridge.stopEngine()
    }
}
