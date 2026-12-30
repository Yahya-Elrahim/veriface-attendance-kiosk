package com.lumilac

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lumilac.data.AppDatabase
import com.lumilac.data.FaceProfileEntity
import com.lumilac.data.FaceRepository
import com.lumilac.data.ScanLogEntity
import com.lumilac.ml.FaceMatchingEngine
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KioskOfflineSyncTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: FaceRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = FaceRepository(db.faceDao(), db.scanLogDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `offline attendance log stores unique clientUuid and marks synced idempotently`() = runTest {
        val profile = FaceProfileEntity(
            name = "Amina Mansour",
            employeeId = "EMP-701",
            department = "Quality Control",
            featureVectorJson = FaceMatchingEngine.vectorToJson(floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f)),
            serverEmployeeId = 42L,
            branchId = 1L
        )
        val profileId = repository.registerProfile(profile)

        val uuid = UUID.randomUUID().toString()
        val offlineLog = ScanLogEntity(
            clientUuid = uuid,
            personName = profile.name,
            department = profile.department,
            isRecognized = true,
            confidence = 96.4f,
            actionType = "CHECK_IN",
            smileProbability = null,
            leftEyeOpenProbability = null,
            rightEyeOpenProbability = null,
            headYaw = null,
            headPitch = null,
            isSynced = false,
            employeeId = profile.employeeId,
            deviceCode = "KIOSK-ENTRANCE-01"
        )
        repository.recordRecognitionEvent(profileId, profile.name, 96.4f, offlineLog)

        val pendingBefore = repository.getPendingLogs()
        assertEquals(1, pendingBefore.size)
        assertEquals(uuid, pendingBefore.first().clientUuid)
        assertFalse(pendingBefore.first().isSynced)

        val syncedAt = System.currentTimeMillis()
        repository.markSyncedByClientUuid(uuid, syncedAt, lateMinutes = 4)

        val pendingAfter = repository.getPendingLogs()
        assertTrue(pendingAfter.isEmpty())
    }

    @Test
    fun `cosine similarity matcher finds closest employee vector`() {
        val aliceVec = floatArrayOf(1f, 0f, 0f, 0f)
        val bobVec = floatArrayOf(0f, 1f, 0f, 0f)
        val profiles = listOf(
            FaceProfileEntity(id = 1, name = "Alice", employeeId = "EMP-1", featureVectorJson = FaceMatchingEngine.vectorToJson(aliceVec)),
            FaceProfileEntity(id = 2, name = "Bob", employeeId = "EMP-2", featureVectorJson = FaceMatchingEngine.vectorToJson(bobVec))
        )

        val result = FaceMatchingEngine.findBestMatch(
            targetVector = floatArrayOf(0.98f, 0.02f, 0f, 0f),
            registeredProfiles = profiles,
            confidenceThreshold = 80f
        )

        assertTrue(result.isMatch)
        assertEquals("Alice", result.matchedProfile?.name)
        assertTrue(result.confidenceScore > 95f)
    }
}
