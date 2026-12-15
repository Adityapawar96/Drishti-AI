package com.example.drishtijava

import java.util.EnumMap

/** Pure-Kotlin arbitration for cooldowns and one-at-a-time haptic playback. */
class HapticAlertPolicy {
    private val lastAcceptedAt = EnumMap<HapticPattern, Long>(HapticPattern::class.java)
    private var activePattern: HapticPattern? = null
    private var activeUntilMs: Long = 0L

    fun request(pattern: HapticPattern, nowMs: Long): Decision {
        val lastAt = lastAcceptedAt[pattern]
        if (lastAt != null && nowMs - lastAt < pattern.cooldownMs()) {
            return Decision.REJECTED
        }

        var cancelActive = false
        val currentActive = activePattern
        if (currentActive != null && nowMs < activeUntilMs) {
            if (pattern.priority() <= currentActive.priority()) {
                return Decision.REJECTED
            }
            cancelActive = true
        }

        lastAcceptedAt[pattern] = nowMs
        activePattern = pattern
        activeUntilMs = nowMs + pattern.durationMs()
        return Decision(accepted = true, cancelExisting = cancelActive)
    }

    fun cancelActive() {
        activePattern = null
        activeUntilMs = 0L
    }

    data class Decision(
        @JvmField val accepted: Boolean,
        @JvmField val cancelExisting: Boolean
    ) {
        companion object {
            val REJECTED = Decision(accepted = false, cancelExisting = false)
        }
    }
}
