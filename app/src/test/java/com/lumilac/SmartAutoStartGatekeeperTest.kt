package com.lumilac

import android.app.Application
import android.graphics.Rect
import androidx.test.core.app.ApplicationProvider
import com.lumilac.data.AppDatabase
import com.lumilac.data.FaceProfileEntity
import com.lumilac.ml.FaceMatchingEngine
import com.lumilac.ml.FrameConsensusTracker
import com.lumilac.ml.GatekeeperConfig
import com.lumilac.ml.GatekeeperFaceCandidate
import com.lumilac.ml.GatekeeperGuidance
import com.lumilac.ml.GatekeeperState
import com.lumilac.ml.KioskAttendancePolicy
import com.lumilac.ml.KioskDetectionMode
import com.lumilac.ml.KioskPunchDirection
import com.lumilac.ml.KioskScannerUiState
import com.lumilac.ml.SmartFaceGatekeeper
import com.lumilac.ui.viewmodel.FaceRecognitionViewModel
import com.lumilac.util.AppLanguage
import com.lumilac.util.KioskVoiceGreetingManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartAutoStartGatekeeperTest {

    private var fakeNowMs: Long = 10_000L
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun makeCenteredLargeFace(
        trackingId: Int? = 42,
        yaw: Float = 2f,
        pitch: Float = -3f,
        roll: Float = 1f
    ): GatekeeperFaceCandidate {
        // Frame 1000x1000, centered around (500, 460), box 340x380 => 34%-38% of frame
        return GatekeeperFaceCandidate(
            trackingId = trackingId,
            boundingBox = Rect(330, 270, 670, 650),
            headEulerAngleX = pitch,
            headEulerAngleY = yaw,
            headEulerAngleZ = roll
        )
    }

    @Test
    fun `gatekeeper ignores small background faces and off-center faces`() {
        val gatekeeper = SmartFaceGatekeeper(
            initialConfig = GatekeeperConfig(
                detectionMode = KioskDetectionMode.SMART_AUTO,
                minFaceSizeRatio = 0.28f,
                dwellTimeMs = 1000L
            ),
            clockMs = { fakeNowMs }
        )

        // Distant passer-by (12% of 1000x1000 frame)
        val distantFace = GatekeeperFaceCandidate(
            trackingId = 7,
            boundingBox = Rect(440, 400, 560, 520),
            headEulerAngleX = 0f,
            headEulerAngleY = 0f,
            headEulerAngleZ = 0f
        )
        val s1 = gatekeeper.evaluate(listOf(distantFace), 1000, 1000, fakeNowMs)
        assertTrue(s1 is GatekeeperState.Idle)
        assertEquals(GatekeeperGuidance.MOVE_CLOSER, (s1 as GatekeeperState.Idle).guidance)

        // Large face but off-center near far left edge
        val offCenterFace = GatekeeperFaceCandidate(
            trackingId = 7,
            boundingBox = Rect(20, 280, 340, 620),
            headEulerAngleX = 0f,
            headEulerAngleY = 0f,
            headEulerAngleZ = 0f
        )
        val s2 = gatekeeper.evaluate(listOf(offCenterFace), 1000, 1000, fakeNowMs + 500L)
        assertTrue(s2 is GatekeeperState.Idle)
        assertEquals(GatekeeperGuidance.CENTER_FACE, (s2 as GatekeeperState.Idle).guidance)
    }

    @Test
    fun `gatekeeper rejects tilted head pose and resets dwell timer immediately`() {
        val gatekeeper = SmartFaceGatekeeper(
            initialConfig = GatekeeperConfig(dwellTimeMs = 1000L),
            clockMs = { fakeNowMs }
        )

        // T=0: Good face starts timer
        val s1 = gatekeeper.evaluate(listOf(makeCenteredLargeFace(trackingId = 10)), 1000, 1000, 1000L)
        assertTrue(s1 is GatekeeperState.AligningHolding)
        assertEquals(0f, (s1 as GatekeeperState.AligningHolding).progress, 0.01f)

        // T=600ms: Still good -> 60% progress
        val s2 = gatekeeper.evaluate(listOf(makeCenteredLargeFace(trackingId = 10)), 1000, 1000, 1600L)
        assertTrue(s2 is GatekeeperState.AligningHolding)
        assertEquals(0.6f, (s2 as GatekeeperState.AligningHolding).progress, 0.01f)

        // T=750ms: Person turns head > 18 deg yaw -> resets timer immediately
        val turnedFace = makeCenteredLargeFace(trackingId = 10, yaw = 22f)
        val s3 = gatekeeper.evaluate(listOf(turnedFace), 1000, 1000, 1750L)
        assertTrue(s3 is GatekeeperState.Idle)
        assertEquals(GatekeeperGuidance.LOOK_DIRECTLY, (s3 as GatekeeperState.Idle).guidance)

        // T=900ms: Looks straight again -> timer restarted from 0, NOT 0.9!
        val s4 = gatekeeper.evaluate(listOf(makeCenteredLargeFace(trackingId = 10)), 1000, 1000, 1900L)
        assertTrue(s4 is GatekeeperState.AligningHolding)
        assertEquals(0f, (s4 as GatekeeperState.AligningHolding).progress, 0.01f)

        // T=1900ms: Full 1000ms continuous dwell completed -> ReadyToRecognize
        val s5 = gatekeeper.evaluate(listOf(makeCenteredLargeFace(trackingId = 10)), 1000, 1000, 2900L)
        assertTrue(s5 is GatekeeperState.ReadyToRecognize)
        assertEquals(10, (s5 as GatekeeperState.ReadyToRecognize).trackingId)
    }

    @Test
    fun `gatekeeper resets when trackingId changes and honors TAP_TO_START`() {
        val gatekeeper = SmartFaceGatekeeper(
            initialConfig = GatekeeperConfig(
                detectionMode = KioskDetectionMode.TAP_TO_START,
                dwellTimeMs = 1000L
            ),
            clockMs = { fakeNowMs }
        )

        // Unarmed TAP_TO_START stays Idle(AWAITING_TAP) even with a good face
        val s1 = gatekeeper.evaluate(listOf(makeCenteredLargeFace(trackingId = 1)), 1000, 1000, 1000L)
        assertTrue(s1 is GatekeeperState.Idle)
        assertEquals(GatekeeperGuidance.AWAITING_TAP, (s1 as GatekeeperState.Idle).guidance)

        // Arm scan
        gatekeeper.armTapToStart()
        val s2 = gatekeeper.evaluate(listOf(makeCenteredLargeFace(trackingId = 1)), 1000, 1000, 2000L)
        assertTrue(s2 is GatekeeperState.AligningHolding)

        // Different trackingId resets dwell back to 0
        val s3 = gatekeeper.evaluate(listOf(makeCenteredLargeFace(trackingId = 2)), 1000, 1000, 2700L)
        assertTrue(s3 is GatekeeperState.AligningHolding)
        assertEquals(0f, (s3 as GatekeeperState.AligningHolding).progress, 0.01f)
    }

    @Test
    fun `attendance policy blocks immediate accidental check-out within 30 minutes and enforces duplicate cooldown`() {
        val nineOhTwoAm = 1_735_290_120_000L

        // Scanned again 30s later -> blocked by 120s duplicate cooldown
        val dup = KioskAttendancePolicy.evaluatePunchGuard(
            isCurrentlyCheckedIn = true,
            lastPunchTimeMillis = nineOhTwoAm,
            todayCheckInTimeMillis = nineOhTwoAm,
            nowMillis = nineOhTwoAm + 30_000L,
            duplicateCooldownSeconds = 120,
            minCheckOutIntervalMinutes = 30,
            language = AppLanguage.ENGLISH
        )
        assertTrue(dup is KioskAttendancePolicy.GuardDecision.BlockedDuplicateScan)

        // Scanned 10 minutes after check-in (past 2-min dup cooldown, within 30-min check-out guard)
        val earlyOut = KioskAttendancePolicy.evaluatePunchGuard(
            isCurrentlyCheckedIn = true,
            lastPunchTimeMillis = nineOhTwoAm,
            todayCheckInTimeMillis = nineOhTwoAm,
            nowMillis = nineOhTwoAm + 10 * 60_000L,
            duplicateCooldownSeconds = 120,
            minCheckOutIntervalMinutes = 30,
            language = AppLanguage.ENGLISH
        )
        assertTrue(earlyOut is KioskAttendancePolicy.GuardDecision.BlockedEarlyCheckOut)
        val msg = (earlyOut as KioskAttendancePolicy.GuardDecision.BlockedEarlyCheckOut).message
        assertTrue(msg.startsWith("Already checked in at "))

        // Scanned 35 minutes after check-in -> allowed CHECK_OUT
        val validOut = KioskAttendancePolicy.evaluatePunchGuard(
            isCurrentlyCheckedIn = true,
            lastPunchTimeMillis = nineOhTwoAm,
            todayCheckInTimeMillis = nineOhTwoAm,
            nowMillis = nineOhTwoAm + 35 * 60_000L,
            duplicateCooldownSeconds = 120,
            minCheckOutIntervalMinutes = 30,
            language = AppLanguage.ENGLISH
        )
        assertTrue(validOut is KioskAttendancePolicy.GuardDecision.Allow)
        assertEquals("CHECK_OUT", (validOut as KioskAttendancePolicy.GuardDecision.Allow).actionType)
    }

    @Test
    fun `undo cancels pending attendance before commit to Room DB`() = runTest(testDispatcher) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(app)
        db.scanLogDao().clearLogs()

        val vm = FaceRecognitionViewModel(app)
        vm.setDetectionMode(KioskDetectionMode.SMART_AUTO)

        val profile = FaceProfileEntity(
            id = 99L,
            name = "Sara Al-Harbi",
            employeeId = "EMP-909",
            department = "Finance",
            featureVectorJson = FaceMatchingEngine.vectorToJson(floatArrayOf(1f, 0f, 0f, 0f))
        )

        vm.beginGuardedAttendanceWithUndo(
            profile = profile,
            confidenceScore = 96f,
            livenessVerified = true,
            nowMillis = System.currentTimeMillis()
        )

        assertTrue(vm.scannerUiState.value is KioskScannerUiState.ResultWithUndo)
        // Before 2.5s completes, nothing is committed yet
        assertTrue(db.scanLogDao().getPendingLogs().isEmpty())

        // User taps Cancel / Undo
        vm.cancelPendingAttendanceUndo()
        assertTrue(vm.scannerUiState.value is KioskScannerUiState.Cooldown)
        assertTrue((vm.scannerUiState.value as KioskScannerUiState.Cooldown).isWarning)

        // Advance time beyond 2.5s to ensure cancelled job never commits
        testDispatcher.scheduler.advanceTimeBy(3_000L)
        testDispatcher.scheduler.runCurrent()

        assertTrue(db.scanLogDao().getPendingLogs().isEmpty())
    }

    @Test
    fun `attendance policy enforces 1-minute check-out guard, blocks repeat check-in after check-out, and respects tablet direction`() {
        val base = 1_735_290_120_000L

        // Checked in 30s ago with 1-min guard & 0s dup cooldown -> blocked early CHECK_OUT
        val early1Min = KioskAttendancePolicy.evaluatePunchGuard(
            isCurrentlyCheckedIn = true,
            lastPunchTimeMillis = base,
            todayCheckInTimeMillis = base,
            nowMillis = base + 30_000L,
            duplicateCooldownSeconds = 0,
            minCheckOutIntervalMinutes = 1
        )
        assertTrue(early1Min is KioskAttendancePolicy.GuardDecision.BlockedEarlyCheckOut)

        // Checked in 65s ago -> allowed CHECK_OUT
        val after1Min = KioskAttendancePolicy.evaluatePunchGuard(
            isCurrentlyCheckedIn = true,
            lastPunchTimeMillis = base,
            todayCheckInTimeMillis = base,
            nowMillis = base + 65_000L,
            duplicateCooldownSeconds = 60,
            minCheckOutIntervalMinutes = 1
        )
        assertTrue(after1Min is KioskAttendancePolicy.GuardDecision.Allow)
        assertEquals("CHECK_OUT", (after1Min as KioskAttendancePolicy.GuardDecision.Allow).actionType)

        // Already checked out today -> blocked by default
        val repeatInBlocked = KioskAttendancePolicy.evaluatePunchGuard(
            isCurrentlyCheckedIn = false,
            lastPunchTimeMillis = base,
            todayCheckInTimeMillis = base - 3_600_000L,
            nowMillis = base + 120_000L,
            duplicateCooldownSeconds = 60,
            minCheckOutIntervalMinutes = 1,
            hasCheckedOutToday = true,
            todayCheckOutTimeMillis = base,
            allowReEntryAfterCheckOut = false
        )
        assertTrue(repeatInBlocked is KioskAttendancePolicy.GuardDecision.BlockedAlreadyCheckedOutToday)

        // Already checked out today with re-entry enabled -> allowed CHECK_IN
        val repeatInAllowed = KioskAttendancePolicy.evaluatePunchGuard(
            isCurrentlyCheckedIn = false,
            lastPunchTimeMillis = base,
            todayCheckInTimeMillis = base - 3_600_000L,
            nowMillis = base + 120_000L,
            duplicateCooldownSeconds = 60,
            minCheckOutIntervalMinutes = 1,
            hasCheckedOutToday = true,
            todayCheckOutTimeMillis = base,
            allowReEntryAfterCheckOut = true
        )
        assertTrue(repeatInAllowed is KioskAttendancePolicy.GuardDecision.Allow)
        assertEquals("CHECK_IN", (repeatInAllowed as KioskAttendancePolicy.GuardDecision.Allow).actionType)

        // CHECK_OUT_ONLY tablet rejects person who never checked in
        val outOnlyMismatch = KioskAttendancePolicy.evaluatePunchGuard(
            isCurrentlyCheckedIn = false,
            lastPunchTimeMillis = null,
            todayCheckInTimeMillis = null,
            nowMillis = base,
            duplicateCooldownSeconds = 60,
            minCheckOutIntervalMinutes = 1,
            punchDirection = KioskPunchDirection.CHECK_OUT_ONLY
        )
        assertTrue(outOnlyMismatch is KioskAttendancePolicy.GuardDecision.BlockedDirectionMismatch)
    }

    @Test
    fun `frame consensus requires matching frames for the same employee and resets on mismatch`() {
        val tracker = FrameConsensusTracker()

        val r1 = tracker.recordMatch(trackingId = 7, profileId = 10L, confidence = 78f, requiredFrames = 2, nowMs = 1000L)
        assertEquals(false, r1.isComplete)
        assertEquals(1, r1.currentCount)

        // Different matched employee resets count back to 1
        val r2 = tracker.recordMatch(trackingId = 7, profileId = 11L, confidence = 80f, requiredFrames = 2, nowMs = 1200L)
        assertEquals(false, r2.isComplete)
        assertEquals(1, r2.currentCount)

        // Second consecutive match for employee 11 completes consensus and preserves best confidence
        val r3 = tracker.recordMatch(trackingId = 7, profileId = 11L, confidence = 86f, requiredFrames = 2, nowMs = 1400L)
        assertEquals(true, r3.isComplete)
        assertEquals(86f, r3.bestConfidence, 0.01f)
    }

    @Test
    fun `borderline confidence triggers confirmation card instead of silent auto punch`() = runTest(testDispatcher) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(app)
        db.scanLogDao().clearLogs()

        val vm = FaceRecognitionViewModel(app)
        vm.setDirectAutoConfidenceThreshold(75f)
        val profile = FaceProfileEntity(
            id = 101L,
            name = "Omar Hassan",
            employeeId = "EMP-101",
            department = "Ops",
            featureVectorJson = FaceMatchingEngine.vectorToJson(floatArrayOf(1f, 0f, 0f, 0f))
        )

        vm.beginGuardedAttendanceWithUndo(
            profile = profile,
            confidenceScore = 64f, // below 75% direct threshold
            livenessVerified = true,
            nowMillis = System.currentTimeMillis()
        )

        assertTrue(vm.scannerUiState.value is KioskScannerUiState.ConfirmBorderline)
        assertTrue(db.scanLogDao().getPendingLogs().isEmpty())
    }

    @Test
    fun `voice greeting formats welcome and goodbye phrases in English and Arabic`() {
        assertEquals(
            "Welcome, Yahya Elrahim",
            KioskVoiceGreetingManager.formatSpokenGreeting("Yahya Elrahim Ahmed", "CHECK_IN", AppLanguage.ENGLISH)
        )
        assertEquals(
            "Goodbye, Sara",
            KioskVoiceGreetingManager.formatSpokenGreeting("  Sara  ", "CHECK_OUT", AppLanguage.ENGLISH)
        )
        assertEquals(
            "أهلاً وسهلاً، يحيى الرحيم",
            KioskVoiceGreetingManager.formatSpokenGreeting("يحيى الرحيم أحمد", "CHECK_IN", AppLanguage.ARABIC)
        )
        assertEquals(
            "مع السلامة، سارة",
            KioskVoiceGreetingManager.formatSpokenGreeting("سارة", "CHECK_OUT", AppLanguage.ARABIC)
        )
        assertEquals(
            "Good morning, Yahya",
            KioskVoiceGreetingManager.formatSpokenGreeting(
                "Yahya",
                "CHECK_IN",
                AppLanguage.ENGLISH,
                customWelcome = "Good morning,"
            )
        )
        assertEquals(
            "رافقتك السلامة، أحمد",
            KioskVoiceGreetingManager.formatSpokenGreeting(
                "أحمد",
                "CHECK_OUT",
                AppLanguage.ENGLISH,
                customGoodbye = "رافقتك السلامة"
            )
        )
    }

    @Test
    fun `completed punch shows success celebration and then requests immediate return to standby`() = runTest(testDispatcher) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(app)
        db.scanLogDao().clearLogs()

        val vm = FaceRecognitionViewModel(app)
        vm.setDetectionMode(KioskDetectionMode.SMART_AUTO)
        vm.setWaitReturnToMainSeconds(3)
        val initialNonce = vm.standbyReturnNonce.value

        val profile = FaceProfileEntity(
            id = 202L,
            name = "Nadia Mansour",
            employeeId = "EMP-202",
            department = "Operations",
            featureVectorJson = FaceMatchingEngine.vectorToJson(floatArrayOf(1f, 0f, 0f, 0f))
        )

        vm.beginGuardedAttendanceWithUndo(
            profile = profile,
            confidenceScore = 95f,
            livenessVerified = true,
            nowMillis = System.currentTimeMillis()
        )
        assertTrue(vm.scannerUiState.value is KioskScannerUiState.ResultWithUndo)

        // Advance past 2.5s undo countdown -> commits on Room IO and enters success celebration
        testDispatcher.scheduler.advanceTimeBy(2_700L)
        testDispatcher.scheduler.runCurrent()

        val waitDeadline = System.currentTimeMillis() + 3_000L
        while (vm.scannerUiState.value !is KioskScannerUiState.Cooldown &&
            System.currentTimeMillis() < waitDeadline
        ) {
            Thread.sleep(25L)
            testDispatcher.scheduler.runCurrent()
        }

        val celebration = vm.scannerUiState.value
        assertTrue(celebration is KioskScannerUiState.Cooldown)
        assertTrue((celebration as KioskScannerUiState.Cooldown).isSuccessCelebration)
        assertEquals("CHECK_IN", celebration.actionType)

        // Dismiss skips straight back to Idle and triggers standbyReturnNonce
        vm.dismissSuccessCelebrationToStandby()
        assertTrue(vm.scannerUiState.value is KioskScannerUiState.Idle)
        assertEquals(initialNonce + 1, vm.standbyReturnNonce.value)
    }
}
