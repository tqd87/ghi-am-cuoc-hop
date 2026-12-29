package com.tqd.tinyasrmeeting.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter fun fromMeetingStatus(v: MeetingStatus): String = v.name
    @TypeConverter fun toMeetingStatus(v: String): MeetingStatus = MeetingStatus.valueOf(v)
    @TypeConverter fun fromDocumentStatus(v: DocumentStatus): String = v.name
    @TypeConverter fun toDocumentStatus(v: String): DocumentStatus = DocumentStatus.valueOf(v)
    @TypeConverter fun fromTemplate(v: RewriteTemplate): String = v.name
    @TypeConverter fun toTemplate(v: String): RewriteTemplate = RewriteTemplate.valueOf(v)
}

@Database(
    entities = [MeetingEntity::class, MeetingDocumentEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class MeetingDatabase : RoomDatabase() {
    abstract fun meetingDao(): MeetingDao

    companion object {
        @Volatile
        private var instance: MeetingDatabase? = null

        fun getInstance(context: Context): MeetingDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MeetingDatabase::class.java,
                    "sohop_meetings.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}
