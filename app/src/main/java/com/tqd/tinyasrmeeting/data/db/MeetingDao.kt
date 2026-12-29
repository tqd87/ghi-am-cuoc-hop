package com.tqd.tinyasrmeeting.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MeetingDao {
    @Query("SELECT * FROM meetings ORDER BY createdAtMs DESC")
    fun observeMeetings(): Flow<List<MeetingEntity>>

    @Query("SELECT * FROM meetings WHERE id = :id LIMIT 1")
    fun observeMeeting(id: String): Flow<MeetingEntity?>

    @Query("SELECT * FROM meetings WHERE id = :id LIMIT 1")
    suspend fun getMeeting(id: String): MeetingEntity?

    @Query("SELECT * FROM meetings WHERE status = 'RECORDING'")
    suspend fun getRecordingMeetings(): List<MeetingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeeting(meeting: MeetingEntity)

    @Query("UPDATE meetings SET status = :status, progress = :progress, errorMessage = :error WHERE id = :id")
    suspend fun updateMeetingStatus(id: String, status: MeetingStatus, progress: Float, error: String? = null)

    @Query("UPDATE meetings SET progress = :progress WHERE id = :id AND status = 'TRANSCRIBING'")
    suspend fun updateTranscribingProgress(id: String, progress: Float)

    @Query("UPDATE meetings SET title = :title, participants = :participants, terms = :terms WHERE id = :id")
    suspend fun updateMeetingContext(id: String, title: String, participants: String, terms: String)

    @Query(
        "UPDATE meetings SET status = 'TRANSCRIBED', progress = 1.0, transcriptText = :text, " +
            "transcriptSegmentsJson = :segmentsJson, durationMs = :durationMs, errorMessage = NULL " +
            "WHERE id = :id"
    )
    suspend fun saveTranscript(id: String, text: String, segmentsJson: String, durationMs: Long)

    @Query("UPDATE meetings SET audioPath = :audioPath WHERE id = :id")
    suspend fun updateAudioPath(id: String, audioPath: String)

    @Query("DELETE FROM meetings WHERE id = :id")
    suspend fun deleteMeeting(id: String)

    @Query("SELECT * FROM meeting_documents ORDER BY updatedAtMs DESC")
    fun observeAllDocuments(): Flow<List<MeetingDocumentEntity>>

    @Query("SELECT * FROM meeting_documents WHERE meetingId = :meetingId ORDER BY updatedAtMs DESC")
    fun observeDocuments(meetingId: String): Flow<List<MeetingDocumentEntity>>

    @Query("SELECT * FROM meeting_documents WHERE meetingId = :meetingId AND template = :template LIMIT 1")
    suspend fun getDocument(meetingId: String, template: RewriteTemplate): MeetingDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocument(doc: MeetingDocumentEntity)

    @Query("DELETE FROM meeting_documents WHERE meetingId = :meetingId")
    suspend fun deleteDocumentsForMeeting(meetingId: String)
}
