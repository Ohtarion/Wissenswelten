package de.wissenswelten.app.data.progress

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.test.core.app.ApplicationProvider
import de.wissenswelten.app.domain.progress.XpEventKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GamificationDatabaseMigrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun migrationFromInstalledV13SchemaPreservesGamificationData() = runBlocking {
        val databaseName = "v13-${UUID.randomUUID()}.db"
        val oldDatabase = Room.databaseBuilder(
            context,
            InstalledV13GamificationDatabase::class.java,
            databaseName
        ).allowMainThreadQueries().build()
        try {
            val dao = oldDatabase.legacyDao()
            dao.insertXpEvent(
                XpEventEntity(
                    eventId = "existing-xp",
                    kind = XpEventKind.CORRECT_ANSWER,
                    amount = 120L,
                    occurredAtEpochMillis = 1_000L,
                    localDate = "2026-12-11",
                    timezoneId = "Europe/Berlin",
                    lessonId = "lesson-v13",
                    questionId = "question-v13",
                    moduleId = null,
                    attemptId = "attempt-v13",
                    contentVersion = "1.3.0",
                    schemaVersion = 1
                )
            )
            dao.insertClaim(
                RewardClaimEntity(
                    claimKey = "first_answer:lesson-v13:question-v13",
                    kind = XpEventKind.CORRECT_ANSWER.name,
                    source = "v1.3",
                    lessonId = "lesson-v13",
                    questionId = "question-v13",
                    moduleId = null,
                    attemptId = "attempt-v13",
                    recordedAtEpochMillis = 1_000L,
                    isHistorical = false,
                    contentVersion = "1.3.0"
                )
            )
            dao.insertAnsweredQuestion(
                AnsweredQuestionEntity(
                    attemptId = "attempt-v13",
                    lessonId = "lesson-v13",
                    questionId = "question-v13",
                    contentVersion = "1.3.0",
                    processedAtEpochMillis = 1_000L
                )
            )
            dao.insertAttemptHistory(
                AttemptQuestionHistoryEntity(
                    attemptId = "attempt-v13",
                    lessonId = "lesson-v13",
                    questionId = "question-v13",
                    hadIncorrectAnswer = true,
                    updatedAtEpochMillis = 1_000L
                )
            )
            dao.insertCurrentAttempt(
                CurrentAttemptEntity(
                    lessonId = "lesson-v13",
                    attemptId = "attempt-v13",
                    contentVersion = "1.3.0",
                    startedAtEpochMillis = 1_000L,
                    completedAtEpochMillis = null,
                    lastUpdatedEpochMillis = 1_000L
                )
            )
            dao.insertMigrationState(
                MigrationStateEntity(
                    migrationKey = "legacy-v1.2",
                    status = "COMPLETED",
                    schemaVersion = 1,
                    legacyXp = 120L,
                    appliedAtEpochMillis = 1_000L
                )
            )
            dao.insertPendingCompletion(
                PendingCompletionEntity(
                    completionId = "completion-v13",
                    lessonId = "lesson-v13",
                    correctAnswers = 1,
                    attemptId = "attempt-v13",
                    isPerfect = false,
                    moduleIdsJson = "[]",
                    contentVersion = "1.3.0",
                    occurredAtEpochMillis = 1_000L,
                    localDate = "2026-12-11",
                    timezoneId = "Europe/Berlin",
                    preferencesSaved = false
                )
            )
        } finally {
            oldDatabase.close()
        }

        val upgradedDatabase = Room.databaseBuilder(
            context,
            GamificationDatabase::class.java,
            databaseName
        ).addMigrations(GamificationDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = upgradedDatabase.gamificationDao()
            assertEquals(120L, dao.lifetimeXp())
            assertNotNull(dao.getEvent("existing-xp"))
            assertNotNull(dao.getClaim("first_answer:lesson-v13:question-v13"))
            assertTrue(dao.hasAnsweredQuestion("attempt-v13", "lesson-v13", "question-v13"))
            assertTrue(dao.hadIncorrectAnswer("attempt-v13", "lesson-v13", "question-v13"))
            assertEquals("attempt-v13", dao.getCurrentAttempt("lesson-v13")?.attemptId)
            assertEquals("COMPLETED", dao.getMigrationState("legacy-v1.2")?.status)
            assertNotNull(dao.getPendingCompletion("completion-v13"))
            assertTrue(dao.allLevelUpEvents().isEmpty())
            assertNull(dao.nextPendingLevelUp())
        } finally {
            upgradedDatabase.close()
            context.deleteDatabase(databaseName)
        }
    }
}

@Database(
    entities = [
        XpEventEntity::class,
        RewardClaimEntity::class,
        AnsweredQuestionEntity::class,
        AttemptQuestionHistoryEntity::class,
        CurrentAttemptEntity::class,
        MigrationStateEntity::class,
        PendingCompletionEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(GamificationConverters::class)
abstract class InstalledV13GamificationDatabase : RoomDatabase() {
    abstract fun legacyDao(): InstalledV13GamificationDao
}

@Dao
interface InstalledV13GamificationDao {
    @Insert
    suspend fun insertXpEvent(event: XpEventEntity)

    @Insert
    suspend fun insertClaim(claim: RewardClaimEntity)

    @Insert
    suspend fun insertAnsweredQuestion(answer: AnsweredQuestionEntity)

    @Insert
    suspend fun insertAttemptHistory(history: AttemptQuestionHistoryEntity)

    @Insert
    suspend fun insertCurrentAttempt(attempt: CurrentAttemptEntity)

    @Insert
    suspend fun insertMigrationState(state: MigrationStateEntity)

    @Insert
    suspend fun insertPendingCompletion(completion: PendingCompletionEntity)
}
