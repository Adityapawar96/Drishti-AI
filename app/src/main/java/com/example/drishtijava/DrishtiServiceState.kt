package com.example.drishtijava

/** Small Android-independent service state machine used to guard duplicate starts and stops. */
class DrishtiServiceState {
    enum class State { STOPPED, STARTING, RUNNING, STOPPING, ERROR }

    private var state = State.STOPPED

    @Synchronized
    fun requestStart(): Boolean {
        if (state != State.STOPPED && state != State.ERROR) return false
        state = State.STARTING
        return true
    }

    @Synchronized
    fun markRunning(): Boolean {
        if (state != State.STARTING && state != State.RUNNING) return false
        state = State.RUNNING
        return true
    }

    @Synchronized
    fun requestStop(): Boolean {
        if (state == State.STOPPED || state == State.STOPPING) return false
        state = State.STOPPING
        return true
    }

    @Synchronized
    fun markError(): Boolean {
        if (state == State.STOPPED || state == State.STOPPING) return false
        state = State.ERROR
        return true
    }

    @Synchronized
    fun markStopped() {
        state = State.STOPPED
    }

    @Synchronized
    fun current(): State = state
}
