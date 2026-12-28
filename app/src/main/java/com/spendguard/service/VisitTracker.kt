package com.spendguard.service

sealed interface VisitAction {
    /** A tracked app came to the foreground (every time, unlike [ShowCard]). */
    data class Entered(val packageName: String) : VisitAction

    /** A tracked app just came to the foreground: show the spend card. */
    data class ShowCard(val packageName: String) : VisitAction

    /** The user closed a tracked app: ask whether they ordered. */
    data class AskToLog(val packageName: String) : VisitAction

    /** A tracked app left the foreground: hide any pop-up so it never covers other apps. */
    data object HidePopup : VisitAction
}

/**
 * Pure, testable state machine fed with "app X is now in the foreground" signals.
 *
 * - Opening a tracked app shows the spend card, at most once per [cardCooldownMs] (5 min) per app,
 *   so coming back to the same app soon after does not show it again.
 * - Closing a tracked app asks "did you order?" **every time**, [askDelayMs] after you land somewhere else.
 * - Hopping to a payment app ([holdApps], e.g. GPay to pay) is not "closing": nothing is shown on top
 *   of the payment app. If you go back to the shopping app it's the same visit; if you go elsewhere
 *   from the payment app, you're asked then.
 * - Moving straight to another tracked app waits until you leave that one too (one pop-up at a time).
 */
class VisitTracker(
    private val tracked: () -> Set<String>,
    private val ignored: Set<String> = emptySet(),
    private val holdApps: Set<String> = PAYMENT_APPS,
    private val cardCooldownMs: Long = 5 * 60_000L,
    private val askDelayMs: Long = 3_000L,
) {
    private data class Pending(val packageName: String, val visitStart: Long)

    private var current: String? = null
    private var currentSince = 0L
    private var visitStart = 0L
    private var pending: Pending? = null
    private val lastCardAt = HashMap<String, Long>()
    private var lastTracked: String? = null
    /** When the user left [lastTracked]; null while it is still in front. */
    private var lastTrackedLeftAt: Long? = null

    fun onForeground(pkg: String, now: Long): List<VisitAction> {
        if (pkg in ignored || pkg == current) return emptyList()
        val actions = mutableListOf<VisitAction>()
        val trackedNow = tracked()
        val prev = current
        current = pkg
        currentSince = now

        if (prev != null && prev in trackedNow) {
            lastTrackedLeftAt = now
            actions += VisitAction.HidePopup
            pending = Pending(prev, visitStart)
        }

        if (pkg in trackedNow) {
            actions += VisitAction.Entered(pkg)
            lastTracked = pkg
            lastTrackedLeftAt = null
            val p = pending
            if (p != null && p.packageName == pkg) {
                visitStart = p.visitStart // came back (e.g. after paying): same visit, no question yet
                pending = null
            } else {
                visitStart = now
            }
            val last = lastCardAt[pkg]
            if (last == null || now - last >= cardCooldownMs) {
                lastCardAt[pkg] = now
                actions += VisitAction.ShowCard(pkg)
            }
        }
        return actions
    }

    /** Call periodically; returns the "did you order?" prompt once it is due. */
    fun onTick(now: Long): List<VisitAction> {
        val p = pending ?: return emptyList()
        val here = current
        if (here != null && (here in tracked() || here in holdApps)) return emptyList()
        if (now - currentSince < askDelayMs) return emptyList()
        pending = null
        return if (p.packageName in tracked()) listOf(VisitAction.AskToLog(p.packageName)) else emptyList()
    }

    /**
     * The tracked app a screenshot taken [now] belongs to: the one in front, or the one the user
     * left within [windowMs] (some phones open a screenshot editor on top). Null otherwise, so
     * screenshots of unrelated apps are never read.
     */
    fun recentTrackedApp(now: Long, windowMs: Long): String? {
        val pkg = lastTracked ?: return null
        val left = lastTrackedLeftAt
        return if ((left == null && current == pkg) || (left != null && now - left <= windowMs)) pkg else null
    }

    /** The order is being captured another way (e.g. from a screenshot): don't ask "did you order?". */
    fun cancelPending(pkg: String) {
        if (pending?.packageName == pkg) pending = null
    }

    companion object {
        /** UPI / wallet / bank apps people pay in mid-checkout. Pop-ups are never drawn over these. */
        val PAYMENT_APPS: Set<String> = setOf(
            "com.google.android.apps.nbu.paisa.user", // Google Pay
            "com.phonepe.app",                        // PhonePe
            "net.one97.paytm",                        // Paytm
            "in.org.npci.upiapp",                     // BHIM
            "com.dreamplug.androidapp",               // CRED
            "com.mobikwik_new",                       // MobiKwik
            "com.sbi.lotusintouch",                   // SBI YONO
            "com.csam.icici.bank.imobile",            // ICICI iMobile
            "com.snapwork.hdfc",                      // HDFC
            "com.axis.mobile",                        // Axis
            "com.msf.kbank.mobile",                   // Kotak
        )
    }
}
