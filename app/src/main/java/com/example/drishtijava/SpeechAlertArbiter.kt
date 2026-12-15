package com.example.drishtijava

/** Pure speech-preemption policy. Callers own all state and invoke it on the TTS thread. */
object SpeechAlertArbiter {
    enum class Kind {
        SCENE_SUMMARY,
        URGENT_HAZARD,
        KNOWN_PERSON,
        ROUTINE_OBJECT,
        UNKNOWN_PERSON,
        OPERATIONAL_STATUS
    }

    enum class Decision { START, PREEMPT, WAIT }

    @JvmStatic
    fun decide(current: Kind?, incoming: Kind?): Decision = when {
        incoming == null -> Decision.WAIT
        current == null -> Decision.START
        incoming == Kind.SCENE_SUMMARY -> Decision.PREEMPT
        current == Kind.SCENE_SUMMARY -> Decision.WAIT
        incoming == Kind.URGENT_HAZARD ->
            if (current == Kind.URGENT_HAZARD) Decision.WAIT else Decision.PREEMPT
        incoming == Kind.KNOWN_PERSON ->
            if (current == Kind.ROUTINE_OBJECT ||
                current == Kind.UNKNOWN_PERSON ||
                current == Kind.OPERATIONAL_STATUS
            ) {
                Decision.PREEMPT
            } else {
                Decision.WAIT
            }
        else -> Decision.WAIT
    }
}
