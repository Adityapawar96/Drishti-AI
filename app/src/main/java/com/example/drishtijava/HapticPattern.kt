package com.example.drishtijava

/** Vibration shapes and arbitration metadata; contains no Android dependencies. */
enum class HapticPattern(
    timingsMs: LongArray,
    amplitudes: IntArray,
    private val priority: Int,
    private val cooldownMs: Long
) {
    URGENT_OBSTACLE(
        longArrayOf(0, 110, 80, 110, 80, 140),
        intArrayOf(0, 255, 0, 255, 0, 255),
        100,
        1_500L
    ),
    OBSTACLE_NEAR(longArrayOf(0, 240), intArrayOf(0, 190), 80, 1_500L),
    POTHOLE(longArrayOf(0, 65, 75, 65), intArrayOf(0, 245, 0, 245), 90, 2_000L),
    KNOWN_PERSON(
        longArrayOf(0, 85, 100, 85, 100, 280),
        intArrayOf(0, 80, 0, 80, 0, 80),
        55,
        3_500L
    ),
    GEMINI_STARTED(longArrayOf(0, 45), intArrayOf(0, 150), 20, 400L),
    GEMINI_DONE(longArrayOf(0, 45, 70, 45), intArrayOf(0, 145, 0, 145), 20, 500L),
    GEMINI_ERROR(longArrayOf(0, 500), intArrayOf(0, 210), 60, 1_500L),
    MODE_OBJECT(longArrayOf(0, 65), intArrayOf(0, 125), 10, 300L),
    MODE_ROAD(longArrayOf(0, 65, 70, 65), intArrayOf(0, 125, 0, 125), 10, 300L);

    private val timings: LongArray
    private val patternAmplitudes: IntArray
    private val totalDurationMs: Long

    init {
        require(timingsMs.size == amplitudes.size) {
            "Waveform timing and amplitude arrays must match"
        }
        timings = timingsMs.clone()
        patternAmplitudes = amplitudes.clone()
        totalDurationMs = timings.sum()
    }

    fun timingsMs(): LongArray = timings.clone()
    fun amplitudes(): IntArray = patternAmplitudes.clone()
    fun priority(): Int = priority
    fun cooldownMs(): Long = cooldownMs
    fun durationMs(): Long = totalDurationMs
}
