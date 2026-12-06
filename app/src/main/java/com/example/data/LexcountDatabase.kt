package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Dao
interface DocumentDao {
    @Query("SELECT * FROM archival_documents ORDER BY sortTimestamp DESC")
    fun observeAllDocuments(): Flow<List<ArchivalDocumentEntity>>

    @Query("SELECT COUNT(*) FROM archival_documents")
    suspend fun getDocumentCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocument(document: ArchivalDocumentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(documents: List<ArchivalDocumentEntity>)

    @Query("DELETE FROM archival_documents WHERE id = :id")
    suspend fun deleteDocumentById(id: String)
}

@Database(
    entities = [ArchivalDocumentEntity::class],
    version = 1,
    exportSchema = false
)
abstract class LexcountDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao

    companion object {
        @Volatile
        private var INSTANCE: LexcountDatabase? = null

        fun getInstance(context: Context): LexcountDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LexcountDatabase::class.java,
                    "lexcount_corpus.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

class CorpusRepository(private val dao: DocumentDao) {
    val allDocuments: Flow<List<ArchivalDocument>> =
        dao.observeAllDocuments().map { list -> list.map { it.toDomain() } }

    suspend fun seedSpecimensIfEmpty() {
        if (dao.getDocumentCount() == 0) {
            dao.upsertAll(SampleSpecimens.ARCHIVAL_SPECIMENS.map { it.toEntity() })
        }
    }

    suspend fun restoreSampleSpecimens() {
        dao.upsertAll(SampleSpecimens.ARCHIVAL_SPECIMENS.map { it.toEntity() })
    }

    suspend fun saveDocument(doc: ArchivalDocument) {
        dao.upsertDocument(doc.toEntity())
    }

    suspend fun deleteDocument(id: String) {
        dao.deleteDocumentById(id)
    }
}
