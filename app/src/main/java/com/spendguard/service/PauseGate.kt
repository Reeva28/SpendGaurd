package com.spendguard.service

/**
 * The 5-minute "pause before you order" for food apps. Pure and unit-tested.
 *
 * One gate is shared by all food apps, so hopping from Swiggy to Zomato doesn't dodge (or double) it.
 * - Opening a food app starts a [pauseMs] countdown, shown full-screen over the app.
 * - Leaving and coming back continues the same countdown; it doesn't restart, and it can't be reset.
 * - When it runs out (watched or not), or the user types "guests", food apps are free for [freeForMs].
 * - After that, the next opening starts a fresh pause.
 */
class PauseGate(
    private val pauseMs: Long = 5 * 60_000L,
    private val freeForMs: Long = 30 * 60_000L,
    state: State = State(),
) {
    /** Saved on the phone so restarting the service can't reset the timer. */
    data class State(val endsAt: Long? = null, val freeUntil: Long = 0L)

    sealed interface Decision {
        data class Pause(val endsAt: Long) : Decision
        data object Free : Decision
    }

    var state: State = state
        private set

    /** A food app just came to the front. */
    fun onFoodAppOpened(now: Long): Decision {
        expire(now)
        if (now < state.freeUntil) return Decision.Free
        state.endsAt?.let { return Decision.Pause(it) }
        val end = now + pauseMs
        state = state.copy(endsAt = end)
        return Decision.Pause(end)
    }

    /** True while a pause is counting down. */
    fun isPausing(now: Long): Boolean {
        expire(now)
        return state.endsAt != null
    }

    /** The user typed the guests code: ordering for others, so let them through now. */
    fun bypass(now: Long) {
        state = State(endsAt = null, freeUntil = now + freeForMs)
    }

    /** A countdown that has run out turns into a free window measured from when it ended. */
    private fun expire(now: Long) {
        val end = state.endsAt ?: return
        if (now >= end) state = State(endsAt = null, freeUntil = end + freeForMs)
    }

    companion object {
        private val GUEST_WORDS = setOf("guests", "guest")

        /** "guests" (any case, surrounding spaces ignored) unlocks the pause. */
        fun isGuestsCode(input: String): Boolean = input.trim().lowercase() in GUEST_WORDS
    }
}
