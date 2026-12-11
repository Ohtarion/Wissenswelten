package de.wissenswelten.app.data.progress

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.Index
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import de.wissenswelten.app.domain.progress.XpEventKind

@Entity(tableName = "xp_events")
data class XpEventEntity(
    @PrimaryKey val eventId: String,
    val kind: XpEventKind,
    val amount: Long,
    val occurredAtEpochMillis: Long?,
    val localDate: String?,
    val timezoneId: String?,
    val lessonId: String?,
    val questionId: String?,
    val moduleId: String?,
    val attemptId: String?,
    val contentVersion: String?,
    val schemaVersion: Int
)

@Entity(tableName = "reward_claims")
data class RewardClaimEntity(
    @PrimaryKey val claimKey: String,
    val kind: String,
    val source: String,
    val lessonId: String?,
    val questionId: String?,
    val moduleId: String?,
    val attemptId: String?,
    val recordedAtEpochMillis: Long,
    val isHistorical: Boolean,
    val contentVersion: String?
)

@Entity(
    tableName = "answered_questions",
    primaryKeys = ["attemptId", "lessonId", "questionId"]
)
data class AnsweredQuestionEntity(
    val attemptId: String,
    val lessonId: String,
    val questionId: String,
    val contentVersion: String,
    val processedAtEpochMillis: Long
)

@Entity(
    tableName = "attempt_question_history",
    primaryKeys = ["attemptId", "lessonId", "questionId"]
)
data class AttemptQuestionHistoryEntity(
    val attemptId: String,
    val lessonId: String,
    val questionId: String,
    val hadIncorrectAnswer: Boolean,
    val updatedAtEpochMillis: Long
)

@Entity(
    tableName = "current_attempts",
    indices = [Index(value = ["attemptId"], unique = true)]
)
data class CurrentAttemptEntity(
    @PrimaryKey val lessonId: String,
    val attemptId: String,
    val contentVersion: String,
    val startedAtEpochMillis: Long,
    val completedAtEpochMillis: Long?,
    val lastUpdatedEpochMillis: Long
)

@Entity(tableName = "migration_state")
data class MigrationStateEntity(
    @PrimaryKey val migrationKey: String,
    val status: String,
    val schemaVersion: Int,
    val legacyXp: Long,
    val appliedAtEpochMillis: Long?
)

@Entity(tableName = "pending_completions")
data class PendingCompletionEntity(
    @PrimaryKey val completionId: String,
    val lessonId: String,
    val correctAnswers: Int,
    val attemptId: String,
    val isPerfect: Boolean,
    val moduleIdsJson: String,
    val contentVersion: String,
    val occurredAtEpochMillis: Long,
    val localDate: String,
    val timezoneId: String,
    val preferencesSaved: Boolean = false
)

data class DailyXpTotal(
    val total: Long
)

@Entity(
    tableName = "level_up_events",
    indices = [Index(value = ["acknowledged", "occurredAtEpochMillis", "reachedLevel"])]
)
data class LevelUpEventEntity(
    @PrimaryKey val eventId: String,
    val reachedLevel: Int,
    val previousLevel: Int,
    val triggeringXpEventId: String,
    val lifetimeXpAtLevelUp: Long,
    val occurredAtEpochMillis: Long,
    val acknowledged: Boolean = false
)

class GamificationConverters {
    @androidx.room.TypeConverter
    fun eventKindToString(kind: XpEventKind): String = kind.name

    @androidx.room.TypeConverter
    fun stringToEventKind(value: String): XpEventKind = XpEventKind.valueOf(value)
}

@Dao
interface GamificationDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertXpEvent(event: XpEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertClaim(claim: RewardClaimEntity): Long

    @Query("SELECT * FROM reward_claims WHERE claimKey = :key LIMIT 1")
    suspend fun getClaim(key: String): RewardClaimEntity?

    @Query("SELECT * FROM xp_events WHERE eventId = :eventId LIMIT 1")
    suspend fun getEvent(eventId: String): XpEventEntity?

    @Query("SELECT COALESCE(SUM(amount), 0) FROM xp_events")
    suspend fun lifetimeXp(): Long

    @Query("SELECT COALESCE(SUM(amount), 0) FROM xp_events WHERE localDate = :date AND kind IN (:kinds)")
    suspend fun dailyEligibleXp(date: String, kinds: List<XpEventKind>): Long

    @Query("SELECT COALESCE(SUM(amount), 0) FROM xp_events WHERE localDate = :date AND kind = :kind")
    suspend fun dailyXpByKind(date: String, kind: XpEventKind): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAnsweredQuestion(answer: AnsweredQuestionEntity): Long

    @Query(
        "SELECT EXISTS(SELECT 1 FROM answered_questions WHERE attemptId = :attemptId AND lessonId = :lessonId AND questionId = :questionId)"
    )
    suspend fun hasAnsweredQuestion(attemptId: String, lessonId: String, questionId: String): Boolean

    @Query("SELECT COUNT(*) FROM answered_questions WHERE attemptId = :attemptId AND lessonId = :lessonId")
    suspend fun answeredQuestionCount(attemptId: String, lessonId: String): Int

    @Query("SELECT questionId FROM answered_questions WHERE attemptId = :attemptId AND lessonId = :lessonId")
    suspend fun correctQuestionIds(attemptId: String, lessonId: String): List<String>

    @Query("SELECT questionId FROM attempt_question_history WHERE attemptId = :attemptId AND lessonId = :lessonId AND hadIncorrectAnswer = 1")
    suspend fun incorrectQuestionIds(attemptId: String, lessonId: String): List<String>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM attempt_question_history WHERE attemptId = :attemptId AND lessonId = :lessonId AND questionId = :questionId AND hadIncorrectAnswer = 1)"
    )
    suspend fun hadIncorrectAnswer(attemptId: String, lessonId: String, questionId: String): Boolean

    @Upsert
    suspend fun upsertAttemptQuestionHistory(history: AttemptQuestionHistoryEntity)

    @Query(
        "SELECT EXISTS(SELECT 1 FROM attempt_question_history WHERE attemptId = :attemptId AND lessonId = :lessonId AND hadIncorrectAnswer = 1)"
    )
    suspend fun attemptHadIncorrectAnswer(attemptId: String, lessonId: String): Boolean

    @Query("SELECT COALESCE(SUM(amount), 0) FROM xp_events WHERE attemptId = :attemptId")
    suspend fun xpForAttempt(attemptId: String): Long

    @Query("SELECT * FROM pending_completions WHERE completionId = :completionId LIMIT 1")
    suspend fun getPendingCompletion(completionId: String): PendingCompletionEntity?

    @Query("SELECT * FROM current_attempts WHERE lessonId = :lessonId LIMIT 1")
    suspend fun getCurrentAttempt(lessonId: String): CurrentAttemptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putCurrentAttempt(attempt: CurrentAttemptEntity)

    @Query("UPDATE current_attempts SET completedAtEpochMillis = :completedAt, lastUpdatedEpochMillis = :completedAt WHERE lessonId = :lessonId AND attemptId = :attemptId")
    suspend fun markAttemptCompleted(lessonId: String, attemptId: String, completedAt: Long): Int

    @Query("SELECT * FROM migration_state WHERE migrationKey = :key LIMIT 1")
    suspend fun getMigrationState(key: String): MigrationStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMigrationState(state: MigrationStateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPendingCompletion(completion: PendingCompletionEntity): Long

    @Query("SELECT * FROM pending_completions ORDER BY occurredAtEpochMillis")
    suspend fun pendingCompletions(): List<PendingCompletionEntity>

    @Query("UPDATE pending_completions SET preferencesSaved = 1 WHERE completionId = :completionId")
    suspend fun markPreferencesSaved(completionId: String): Int

    @Query("DELETE FROM pending_completions WHERE completionId = :completionId")
    suspend fun deletePendingCompletion(completionId: String)

    @Query("SELECT COALESCE(SUM(amount), 0) FROM xp_events WHERE eventId IN (:eventIds)")
    suspend fun xpForEvents(eventIds: List<String>): Long

    @Query("SELECT * FROM xp_events WHERE kind != 'LEGACY_MIGRATION' ORDER BY occurredAtEpochMillis DESC, eventId DESC LIMIT :limit")
    suspend fun recentXpEvents(limit: Int): List<XpEventEntity>

    @Query("SELECT * FROM xp_events WHERE kind = 'LEGACY_MIGRATION' ORDER BY eventId LIMIT 1")
    suspend fun legacyXpEvent(): XpEventEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLevelUpEvent(event: LevelUpEventEntity): Long

    @Query("SELECT * FROM level_up_events WHERE acknowledged = 0 ORDER BY occurredAtEpochMillis ASC, reachedLevel ASC, eventId ASC")
    suspend fun pendingLevelUps(): List<LevelUpEventEntity>

    @Query("SELECT * FROM level_up_events WHERE acknowledged = 0 ORDER BY occurredAtEpochMillis ASC, reachedLevel ASC, eventId ASC LIMIT 1")
    suspend fun nextPendingLevelUp(): LevelUpEventEntity?

    @Query("SELECT * FROM level_up_events ORDER BY occurredAtEpochMillis ASC, reachedLevel ASC, eventId ASC")
    suspend fun allLevelUpEvents(): List<LevelUpEventEntity>

    @Query("UPDATE level_up_events SET acknowledged = 1 WHERE eventId = :eventId AND acknowledged = 0")
    suspend fun acknowledgeLevelUp(eventId: String): Int
}

@Database(
    entities = [
        XpEventEntity::class,
        RewardClaimEntity::class,
        AnsweredQuestionEntity::class,
        AttemptQuestionHistoryEntity::class,
        CurrentAttemptEntity::class,
        MigrationStateEntity::class,
        PendingCompletionEntity::class,
        LevelUpEventEntity::class
    ],
    version = 2,
    exportSchema = false
)
@androidx.room.TypeConverters(GamificationConverters::class)
abstract class GamificationDatabase : RoomDatabase() {
    abstract fun gamificationDao(): GamificationDao

    companion object {
        @Volatile
        private var instance: GamificationDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `level_up_events` (" +
                        "`eventId` TEXT NOT NULL, " +
                        "`reachedLevel` INTEGER NOT NULL, " +
                        "`previousLevel` INTEGER NOT NULL, " +
                        "`triggeringXpEventId` TEXT NOT NULL, " +
                        "`lifetimeXpAtLevelUp` INTEGER NOT NULL, " +
                        "`occurredAtEpochMillis` INTEGER NOT NULL, " +
                        "`acknowledged` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`eventId`))"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_level_up_events_acknowledged_occurredAtEpochMillis_reachedLevel` " +
                        "ON `level_up_events` (`acknowledged`, `occurredAtEpochMillis`, `reachedLevel`)"
                )
            }
        }

        fun getInstance(context: Context): GamificationDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GamificationDatabase::class.java,
                    "gamification.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
