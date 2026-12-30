package com.lumilac.ml

/**
 * Requires N consecutive/recent frames on the same tracked face to agree on the same matched
 * employee before committing a hands-free attendance punch.
 */
class FrameConsensusTracker {
    private val lock = Any()
    private var activeTrackingId: Int? = null
    private var activeProfileId: Long? = null
    private var matchCount: Int = 0
    private var bestConfidence: Float = 0f
    private var lastFrameAtMs: Long = 0L

    fun recordMatch(
        trackingId: Int?,
        profileId: Long,
        confidence: Float,
        requiredFrames: Int,
        nowMs: Long = System.currentTimeMillis(),
        windowTimeoutMs: Long = 3500L
    ): ConsensusResult {
        val target = requiredFrames.coerceIn(1, 5)
        synchronized(lock) {
            val isStale = lastFrameAtMs > 0L && (nowMs - lastFrameAtMs) > windowTimeoutMs
            if (isStale || activeTrackingId != trackingId || activeProfileId != profileId) {
                activeTrackingId = trackingId
                activeProfileId = profileId
                matchCount = 1
                bestConfidence = confidence
            } else {
                matchCount++
                bestConfidence = maxOf(bestConfidence, confidence)
            }
            lastFrameAtMs = nowMs
            return ConsensusResult(
                isComplete = matchCount >= target,
                currentCount = matchCount,
                requiredCount = target,
                bestConfidence = bestConfidence
            )
        }
    }

    fun reset() {
        synchronized(lock) {
            activeTrackingId = null
            activeProfileId = null
            matchCount = 0
            bestConfidence = 0f
            lastFrameAtMs = 0L
        }
    }

    data class ConsensusResult(
        val isComplete: Boolean,
        val currentCount: Int,
        val requiredCount: Int,
        val bestConfidence: Float
    )
}
