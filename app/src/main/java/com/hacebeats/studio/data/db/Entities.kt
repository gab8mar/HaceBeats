package com.hacebeats.studio.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "Proyecto Matrix 01",
    val bpm: Int = 128,
    val swing: Float = 0.0f,
    val stepCount: Int = 16,
    val scaleName: String = "C Minor",
    val selectedProgram: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "channels")
data class ChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val name: String,
    val tag: String,
    val drumId: Int?,
    val midiNote: Int?,
    val volume: Float = 0.9f,
    val pan: Float = 0.5f,
    val muted: Boolean = false,
    val solo: Boolean = false,
    val stepsMask: String = "0".repeat(32)
)

@Entity(tableName = "midi_notes")
data class MidiNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val midiNote: Int,
    val startStep: Int,
    val durationSteps: Int = 1,
    val velocity: Float = 0.85f,
    val program: Int = 0
)

@Entity(tableName = "audio_tracks")
data class AudioTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val name: String,
    val trackType: String, // PIANO_REC | VOCAL | SYNTH_VOICE | REMIX
    val filePath: String,
    val startBar: Int = 0,
    val durationMs: Long = 0L,
    val volume: Float = 1.0f,
    val tempoScale: Float = 1.0f,
    val pitchSemitones: Int = 0,
    val reversed: Boolean = false,
    val muted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cloud_packs")
data class CloudPackEntity(
    @PrimaryKey val id: String,
    val name: String,
    val format: String,
    val category: String,
    val sizeBytes: Long,
    val sha256: String,
    val url: String,
    val localPath: String = "",
    val isDownloaded: Boolean = false
)
