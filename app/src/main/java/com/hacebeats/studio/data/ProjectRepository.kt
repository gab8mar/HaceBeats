package com.hacebeats.studio.data

import com.hacebeats.studio.data.db.AudioTrackEntity
import com.hacebeats.studio.data.db.ChannelEntity
import com.hacebeats.studio.data.db.MidiNoteEntity
import com.hacebeats.studio.data.db.ProjectDao
import com.hacebeats.studio.data.db.ProjectEntity
import kotlinx.coroutines.flow.Flow

class ProjectRepository(private val dao: ProjectDao) {

    suspend fun getOrCreateDefaultProject(): ProjectEntity {
        val existing = dao.getLatestProject()
        if (existing != null) return existing

        val projectId = dao.insertProject(
            ProjectEntity(
                name = "Beat Matrix 01",
                bpm = 128,
                swing = 0.0f,
                stepCount = 16,
                scaleName = "C Minor",
                selectedProgram = 0
            )
        )

        val defaultChannels = listOf(
            ChannelEntity(
                projectId = projectId,
                name = "Kick 808",
                tag = "DRM",
                drumId = 0,
                midiNote = null,
                volume = 0.95f,
                stepsMask = maskFromIndices(listOf(0, 4, 8, 12, 16, 20, 24, 28))
            ),
            ChannelEntity(
                projectId = projectId,
                name = "Snare",
                tag = "DRM",
                drumId = 1,
                midiNote = null,
                volume = 0.85f,
                stepsMask = maskFromIndices(listOf(4, 12, 20, 28))
            ),
            ChannelEntity(
                projectId = projectId,
                name = "Hi-Hat",
                tag = "DRM",
                drumId = 2,
                midiNote = null,
                volume = 0.72f,
                stepsMask = maskFromIndices((0 until 32 step 2).toList())
            ),
            ChannelEntity(
                projectId = projectId,
                name = "Clap",
                tag = "DRM",
                drumId = 3,
                midiNote = null,
                volume = 0.75f,
                stepsMask = maskFromIndices(listOf(4, 12, 20, 28))
            ),
            ChannelEntity(
                projectId = projectId,
                name = "Bass Sub",
                tag = "SYN",
                drumId = null,
                midiNote = 48,
                volume = 0.88f,
                stepsMask = maskFromIndices(listOf(0, 6, 10, 16, 22, 26))
            )
        )
        dao.insertChannels(defaultChannels)

        val defaultNotes = listOf(
            MidiNoteEntity(projectId = projectId, midiNote = 60, startStep = 0),
            MidiNoteEntity(projectId = projectId, midiNote = 63, startStep = 2),
            MidiNoteEntity(projectId = projectId, midiNote = 67, startStep = 4),
            MidiNoteEntity(projectId = projectId, midiNote = 72, startStep = 6),
            MidiNoteEntity(projectId = projectId, midiNote = 70, startStep = 8),
            MidiNoteEntity(projectId = projectId, midiNote = 67, startStep = 10)
        )
        dao.insertMidiNotes(defaultNotes)

        return dao.getLatestProject()!!
    }

    fun observeChannels(projectId: Long): Flow<List<ChannelEntity>> = dao.observeChannels(projectId)
    fun observeMidiNotes(projectId: Long): Flow<List<MidiNoteEntity>> = dao.observeMidiNotes(projectId)
    fun observeAudioTracks(projectId: Long): Flow<List<AudioTrackEntity>> = dao.observeAudioTracks(projectId)

    suspend fun updateProject(project: ProjectEntity) {
        dao.updateProject(project.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateChannel(channel: ChannelEntity) {
        dao.updateChannel(channel)
    }

    suspend fun toggleMidiNote(projectId: Long, midiNote: Int, startStep: Int, program: Int, currentlyActive: Boolean) {
        if (currentlyActive) {
            dao.deleteMidiNoteAt(projectId, midiNote, startStep)
        } else {
            dao.insertMidiNote(
                MidiNoteEntity(
                    projectId = projectId,
                    midiNote = midiNote,
                    startStep = startStep,
                    durationSteps = 1,
                    velocity = 0.85f,
                    program = program
                )
            )
        }
    }

    suspend fun insertMidiNotes(notes: List<MidiNoteEntity>) {
        if (notes.isNotEmpty()) {
            dao.insertMidiNotes(notes)
        }
    }

    suspend fun replaceMidiNotes(projectId: Long, notes: List<MidiNoteEntity>) {
        dao.clearMidiNotes(projectId)
        if (notes.isNotEmpty()) {
            dao.insertMidiNotes(notes)
        }
    }

    suspend fun addAudioTrack(track: AudioTrackEntity): Long = dao.insertAudioTrack(track)

    suspend fun updateAudioTrack(track: AudioTrackEntity) = dao.updateAudioTrack(track)

    suspend fun deleteAudioTrack(trackId: Long) = dao.deleteAudioTrack(trackId)

    suspend fun getSnapshot(projectId: Long): Triple<List<ChannelEntity>, List<MidiNoteEntity>, List<AudioTrackEntity>> {
        return Triple(
            dao.getChannels(projectId),
            dao.getMidiNotes(projectId),
            dao.getAudioTracks(projectId)
        )
    }

    private fun maskFromIndices(indices: List<Int>): String {
        val chars = CharArray(32) { '0' }
        indices.forEach { idx -> if (idx in 0 until 32) chars[idx] = '1' }
        return String(chars)
    }
}
