package com.spendguard

import com.spendguard.service.VisitAction
import com.spendguard.service.VisitTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisitTrackerTest {
    private val swiggy = "in.swiggy.android"
    private val zomato = "com.application.zomato"
    private val gpay = "com.google.android.apps.nbu.paisa.user"
    private val launcher = "com.android.launcher"
    private val whatsapp = "com.whatsapp"
    private val self = "com.spendguard"
    private val s = 1_000L

    private fun tracker() = VisitTracker(tracked = { setOf(swiggy, zomato) }, ignored = setOf(self))
    private fun ask(pkg: String) = listOf(VisitAction.AskToLog(pkg))

    @Test
    fun openingTrackedAppShowsCard() {
        assertEquals(listOf(VisitAction.Entered(swiggy), VisitAction.ShowCard(swiggy)), tracker().onForeground(swiggy, 0))
    }

    @Test
    fun untrackedAppsDoNothing() {
        val t = tracker()
        assertTrue(t.onForeground(gpay, 0).isEmpty())
        assertTrue(t.onForeground(launcher, 1 * s).isEmpty())
        assertTrue(t.onTick(60 * s).isEmpty())
    }

    @Test
    fun cardNotRepeatedWithinFiveMinutes() {
        val t = tracker()
        t.onForeground(swiggy, 0)
        t.onForeground(launcher, 10 * s)
        assertTrue(t.onForeground(swiggy, 4 * 60 * s).none { it is VisitAction.ShowCard })
        t.onForeground(launcher, 4 * 60 * s + 10 * s)
        assertEquals(listOf(VisitAction.Entered(swiggy), VisitAction.ShowCard(swiggy)), t.onForeground(swiggy, 5 * 60 * s))
    }

    @Test
    fun closingAppAlwaysAsks_evenAfterShortVisit() {
        val t = tracker()
        t.onForeground(swiggy, 0)
        assertEquals(listOf(VisitAction.HidePopup), t.onForeground(launcher, 5 * s))
        assertTrue(t.onTick(6 * s).isEmpty()) // short pause so it appears after the app closes
        assertEquals(ask(swiggy), t.onTick(8 * s))
        assertTrue(t.onTick(20 * s).isEmpty()) // once per close
    }

    @Test
    fun asksEveryTimeYouClose_evenWhenCardWasOnCooldown() {
        val t = tracker()
        t.onForeground(swiggy, 0)
        t.onForeground(launcher, 10 * s)
        assertEquals(ask(swiggy), t.onTick(14 * s))
        t.onForeground(swiggy, 30 * s) // no card (cooldown)...
        t.onForeground(launcher, 40 * s)
        assertEquals(ask(swiggy), t.onTick(44 * s)) // ...but still asked on close
    }

    @Test
    fun goingToPaymentAppIsNotClosing() {
        val t = tracker()
        t.onForeground(swiggy, 0)
        t.onForeground(gpay, 60 * s)
        assertTrue(t.onTick(120 * s).isEmpty()) // never over GPay
        t.onForeground(swiggy, 130 * s)          // back to "order placed"
        t.onForeground(launcher, 140 * s)
        assertEquals(ask(swiggy), t.onTick(143 * s))
    }

    @Test
    fun leavingPaymentAppForElsewhereAsks() {
        val t = tracker()
        t.onForeground(swiggy, 0)
        t.onForeground(gpay, 60 * s)
        t.onForeground(launcher, 90 * s)
        assertTrue(t.onTick(91 * s).isEmpty())
        assertEquals(ask(swiggy), t.onTick(93 * s))
    }

    @Test
    fun otherUntrackedAppsCountAsClosing() {
        val t = tracker()
        t.onForeground(swiggy, 0)
        t.onForeground(whatsapp, 20 * s)
        assertEquals(ask(swiggy), t.onTick(23 * s))
    }

    @Test
    fun enteredFiresOnEveryReturnEvenWithoutCard() {
        val t = tracker()
        t.onForeground(swiggy, 0)
        t.onForeground(launcher, 10 * s)
        assertEquals(listOf(VisitAction.Entered(swiggy)), t.onForeground(swiggy, 20 * s))
    }

    @Test
    fun ownAppIsIgnored() {
        val t = tracker()
        t.onForeground(swiggy, 0)
        assertTrue(t.onForeground(self, 60 * s).isEmpty())
        assertTrue(t.onForeground(swiggy, 61 * s).isEmpty()) // still the same visit
    }

    @Test
    fun switchingBetweenTrackedAppsAsksWhenYouLeaveTheLastOne() {
        val t = tracker()
        t.onForeground(swiggy, 0)
        assertEquals(
            listOf(VisitAction.HidePopup, VisitAction.Entered(zomato), VisitAction.ShowCard(zomato)),
            t.onForeground(zomato, 60 * s),
        )
        assertTrue(t.onTick(120 * s).isEmpty()) // not on top of Zomato
        t.onForeground(launcher, 130 * s)
        assertEquals(ask(zomato), t.onTick(133 * s))
    }

    @Test
    fun screenshotBelongsToAppInFront() {
        val t = tracker()
        assertEquals(null, t.recentTrackedApp(0, 120 * s))
        t.onForeground(swiggy, 0)
        assertEquals(swiggy, t.recentTrackedApp(30 * s, 120 * s))
    }

    @Test
    fun screenshotJustAfterLeavingStillCounts() {
        val t = tracker()
        t.onForeground(swiggy, 0)
        t.onForeground("com.samsung.screenshot.editor", 40 * s)
        assertEquals(swiggy, t.recentTrackedApp(60 * s, 120 * s))
        assertEquals(null, t.recentTrackedApp(200 * s, 120 * s))
    }

    @Test
    fun screenshotInUnrelatedAppIsIgnored() {
        val t = tracker()
        t.onForeground(gpay, 0)
        assertEquals(null, t.recentTrackedApp(10 * s, 120 * s))
    }

    @Test
    fun screenshotCancelsPendingQuestion() {
        val t = tracker()
        t.onForeground(swiggy, 0)
        t.onForeground(launcher, 60 * s)
        t.cancelPending(swiggy)
        assertTrue(t.onTick(200 * s).isEmpty())
    }
}
