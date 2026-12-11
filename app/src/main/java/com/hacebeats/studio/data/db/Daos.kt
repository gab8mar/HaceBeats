package com.hacebeats.studio.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestProject(): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("SELECT * FROM channels WHERE projectId = :projectId ORDER BY id ASC")
    fun observeChannels(projectId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE projectId = :projectId ORDER BY id ASC")
    suspend fun getChannels(projectId: Long): List<ChannelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<ChannelEntity>)

    @Update
    suspend fun updateChannel(channel: ChannelEntity)

    @Query("SELECT * FROM midi_notes WHERE projectId = :projectId ORDER BY startStep ASC, midiNote ASC")
    fun observeMidiNotes(projectId: Long): Flow<List<MidiNoteEntity>>

    @Query("SELECT * FROM midi_notes WHERE projectId = :projectId ORDER BY startStep ASC, midiNote ASC")
    suspend fun getMidiNotes(projectId: Long): List<MidiNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMidiNote(note: MidiNoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMidiNotes(notes: List<MidiNoteEntity>)

    @Query("DELETE FROM midi_notes WHERE projectId = :projectId AND midiNote = :midiNote AND startStep = :startStep")
    suspend fun deleteMidiNoteAt(projectId: Long, midiNote: Int, startStep: Int)

    @Query("DELETE FROM midi_notes WHERE projectId = :projectId")
    suspend fun clearMidiNotes(projectId: Long)

    @Query("SELECT * FROM audio_tracks WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeAudioTracks(projectId: Long): Flow<List<AudioTrackEntity>>

    @Query("SELECT * FROM audio_tracks WHERE projectId = :projectId ORDER BY createdAt DESC")
    suspend fun getAudioTracks(projectId: Long): List<AudioTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudioTrack(track: AudioTrackEntity): Long

    @Update
    suspend fun updateAudioTrack(track: AudioTrackEntity)

    @Query("DELETE FROM audio_tracks WHERE id = :trackId")
    suspend fun deleteAudioTrack(trackId: Long)
}

@Dao
interface CloudPackDao {
    @Query("SELECT * FROM cloud_packs ORDER BY category ASC, name ASC")
    fun observePacks(): Flow<List<CloudPackEntity>>

    @Query("SELECT * FROM cloud_packs")
    suspend fun getAllPacks(): List<CloudPackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPacks(packs: List<CloudPackEntity>)

    @Update
    suspend fun updatePack(pack: CloudPackEntity)
}
