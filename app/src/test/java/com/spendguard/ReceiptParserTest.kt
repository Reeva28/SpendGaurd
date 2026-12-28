package com.spendguard

import com.spendguard.scan.LineBox
import com.spendguard.scan.ReceiptParser
import com.spendguard.scan.RowGrouper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic OCR output for typical order screens. Add a case here whenever a real screenshot is misread. */
class ReceiptParserTest {

    @Test
    fun swiggyCartToPay() {
        val rows = listOf(
            "Meghana Foods", "Chicken Biryani  ₹329", "Item Total  ₹329", "Delivery Fee | 4.2 kms  ₹45",
            "Platform fee  ₹10", "GST and Restaurant Charges  ₹75", "TO PAY  ₹459", "Proceed To Pay",
        )
        val r = ReceiptParser.parse(rows)!!
        assertEquals(45900L, r.amountPaise)
        assertEquals("to pay", r.label)
        assertFalse(r.looksConfirmed)
    }

    @Test
    fun swiggyOrderPlacedScreen() {
        val rows = listOf("Order placed!", "Arriving in 32 mins", "Bill Details", "Paid via UPI", "Grand Total  ₹459.00")
        val r = ReceiptParser.parse(rows)!!
        assertEquals(45900L, r.amountPaise)
        assertTrue(r.looksConfirmed)
    }

    @Test
    fun amountOnNextRow() {
        val rows = listOf("Order Total", "₹1,239.00", "Delivered by Tuesday")
        assertEquals(123900L, ReceiptParser.parse(rows)!!.amountPaise)
    }

    @Test
    fun ocrReadsRupeeAsPercent() {
        assertEquals(59600L, ReceiptParser.parse(listOf("Grand Total  %596"))!!.amountPaise)
    }

    @Test
    fun bareNumberNextToLabel() {
        assertEquals(199800L, ReceiptParser.parse(listOf("Total Amount  1,998"))!!.amountPaise)
    }

    @Test
    fun genericTotalSkipsItemTotalAndSavings() {
        val rows = listOf("Item total  ₹520", "Total savings  ₹120", "Total  ₹546")
        assertEquals(54600L, ReceiptParser.parse(rows)!!.amountPaise)
    }

    @Test
    fun higherPriorityLabelWins() {
        val rows = listOf("Total  ₹999", "Order Total  ₹1,049")
        assertEquals(104900L, ReceiptParser.parse(rows)!!.amountPaise)
    }

    @Test
    fun amountBeforeLabel() {
        assertEquals(45900L, ReceiptParser.parse(listOf("₹459  TO PAY"))!!.amountPaise)
    }

    @Test
    fun timesAndCountsAreNotAmounts() {
        assertNull(ReceiptParser.parse(listOf("Order Total", "12:45 PM", "Delivered")))
        assertNull(ReceiptParser.parse(listOf("Total  3 items")))
    }

    @Test
    fun noLabelMeansNoGuess() {
        assertNull(ReceiptParser.parse(listOf("Chicken Biryani ₹329", "Paneer Tikka ₹249")))
    }

    @Test
    fun rowGrouperJoinsLabelAndAmountOnSameLine() {
        val lines = listOf(
            LineBox("₹459", 900, 1000, 1000, 1040),
            LineBox("TO PAY", 40, 1002, 200, 1042),
            LineBox("Item Total", 40, 900, 220, 940),
            LineBox("₹329", 900, 898, 1000, 938),
        )
        assertEquals(listOf("Item Total  ₹329", "TO PAY  ₹459"), RowGrouper.group(lines))
    }
}
