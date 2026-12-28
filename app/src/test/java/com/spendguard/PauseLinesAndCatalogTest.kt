package com.spendguard

import com.spendguard.data.AppCatalog
import com.spendguard.util.PauseLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PauseLinesAndCatalogTest {
    @Test fun hundredUniqueShortLines() {
        assertEquals(100, PauseLines.all.size)
        assertEquals(100, PauseLines.all.toSet().size)
        assertTrue(PauseLines.all.all { it.isNotBlank() && it.length <= 60 })
    }

    @Test fun noRepeatUntilAllShown() {
        val random = Random(42)
        var bag: PauseLines.Bag? = null
        val seen = mutableListOf<Int>()
        repeat(100) {
            val (i, b) = PauseLines.next(bag, random)
            seen += i; bag = b
        }
        assertEquals(100, seen.toSet().size)
        // Next round starts fresh and never begins with the line that just ended the last round.
        val (first, _) = PauseLines.next(bag, random)
        assertNotEquals(seen.last(), first)
    }

    @Test fun brokenSavedStateStartsANewRound() {
        val (i, bag) = PauseLines.next(PauseLines.Bag(listOf(1, 2, 3), 0), Random(1))
        assertTrue(i in PauseLines.all.indices)
        assertEquals(100, bag.order.size)
        assertEquals(1, bag.pos)
    }

    @Test fun newAppsAreTracked() {
        listOf("Toing", "Nykaa", "EatSure", "Flipkart", "Meesho").forEach { name ->
            assertTrue(name, AppCatalog.apps.any { it.name == name })
        }
        assertEquals("EatSure", AppCatalog.name("com.done.faasos"))
        assertEquals("Toing", AppCatalog.name("in.swiggy.android.toing"))
    }

    @Test fun resolveByPackageOrName() {
        assertEquals("in.swiggy.android", AppCatalog.resolve("in.swiggy.android", null))
        // Unknown package but the installed app is called "Nykaa Fashion" -> counted as Nykaa.
        assertEquals("com.fsn.nykaa", AppCatalog.resolve("com.example.unknown", "Nykaa Fashion"))
        // Name matching is only for apps that opt in: "Amazon Music" is not Amazon shopping.
        assertNull(AppCatalog.resolve("com.amazon.mp3", "Amazon Music"))
        assertNull(AppCatalog.resolve("com.whatsapp", "WhatsApp"))
    }
}
