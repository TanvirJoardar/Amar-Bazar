package com.example.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PriceCalculatorTest {

    @Test
    fun testCase1_DhoneGura() {
        // ধনে গুড়া: ref 100 গ্রাম = ৳৪০ -> rate 400/কেজি
        val rate = PriceCalculator.calculateRateFromRefPrice(40.0, 100.0, "গ্রাম")
        assertEquals(400.0, rate, 0.001)

        // buy 250 গ্রাম -> ৳১০০
        val est250g = PriceCalculator.calculateEstimated(rate, 250.0, "গ্রাম")
        assertEquals(100.0, est250g, 0.001)

        // buy 1 কেজি -> ৳৪০০
        val est1kg = PriceCalculator.calculateEstimated(rate, 1.0, "কেজি")
        assertEquals(400.0, est1kg, 0.001)
    }

    @Test
    fun testCase2_ChangeRefQty() {
        // Change ref qty to 200 গ্রাম -> price field shows ৳৮০, header still ৳৪০০/কেজি
        val rate = 400.0
        val price200g = PriceCalculator.calculateRefPrice(rate, 200.0, "গ্রাম")
        assertEquals(80.0, price200g, 0.001)
    }

    @Test
    fun testCase3_ChangeUnitFromGramToKg() {
        // Change unit from গ্রাম to কেজি -> ref becomes 0.1 কেজি, price field still ৳৪০
        val result = PriceCalculator.handleUnitChange(
            newUnit = "কেজি",
            currentRate = 400.0,
            currentRefQty = 100.0,
            currentRefUnit = "গ্রাম",
            currentBuyQty = 100.0,
            currentBuyUnit = "গ্রাম"
        )
        assertEquals(0.1, result.newRefQty, 0.001)
        assertEquals("কেজি", result.newRefUnit)
        assertEquals(400.0, result.newRate, 0.001)
        val price = PriceCalculator.calculateRefPrice(result.newRate, result.newRefQty, result.newRefUnit)
        assertEquals(40.0, price, 0.001)
    }

    @Test
    fun testCase4_Holud() {
        // হলুদ: 0.5 কেজি = ৳১৬০ -> rate 320/কেজি; list shows ৳১৬০ when buying 0.5 কেজি
        val rate = PriceCalculator.calculateRateFromRefPrice(160.0, 0.5, "কেজি")
        assertEquals(320.0, rate, 0.001)

        val est05kg = PriceCalculator.calculateEstimated(rate, 0.5, "কেজি")
        assertEquals(160.0, est05kg, 0.001)
    }

    @Test
    fun testCase5_DirectItem() {
        // DIRECT item (দারচিনি, এলাচ, তেজপাতা, ৳১৫০): shows only "সরাসরি টাকা" in list and no quantity input in unit tab
        val rate = 150.0
        val est = PriceCalculator.calculateEstimated(rate, 1.0, "সরাসরি টাকা")
        assertEquals(150.0, est, 0.001)
    }

    @Test
    fun testBengaliFormatter() {
        assertEquals("৳১,০৫০", BengaliFormatter.formatTaka(1050.0))
        assertEquals("-৳৫০", BengaliFormatter.formatTaka(-50.0))
        assertEquals("০.৫", BengaliFormatter.formatQuantity(0.5))
        assertEquals("১", BengaliFormatter.formatQuantity(1.0))
        assertEquals("২.২৫", BengaliFormatter.formatQuantity(2.25))
        assertEquals("অক্টোবর ২০২৬", BengaliFormatter.formatMonthLabel("2026-10"))
        assertEquals("2026-09", BengaliFormatter.previousMonthKey("2026-10"))
        assertEquals("2026-11", BengaliFormatter.nextMonthKey("2026-10"))
    }

    @Test
    fun testPartialPurchasesScenario() {
        val totalPlannedQty = 6.0 // ৬ কেজি পেয়াজ
        val purchases = mutableListOf<Pair<Double, Double>>() // qty to price

        // Day 1: bought 2 kg for 100 taka
        purchases.add(Pair(2.0, 100.0))
        var boughtQty = purchases.sumOf { it.first }
        var remainingQty = maxOf(0.0, totalPlannedQty - boughtQty)
        assertEquals(2.0, boughtQty, 0.001)
        assertEquals(4.0, remainingQty, 0.001)
        assertEquals("২/৬ কেজি কেনা · বাকি ৪ কেজি", "${BengaliFormatter.formatQuantity(boughtQty)}/${BengaliFormatter.formatQuantity(totalPlannedQty)} কেজি কেনা · বাকি ${BengaliFormatter.formatQuantity(remainingQty)} কেজি")

        // Day 2: bought another 2 kg for 110 taka
        purchases.add(Pair(2.0, 110.0))
        boughtQty = purchases.sumOf { it.first }
        remainingQty = maxOf(0.0, totalPlannedQty - boughtQty)
        val totalSpent = purchases.sumOf { it.second }
        assertEquals(4.0, boughtQty, 0.001)
        assertEquals(2.0, remainingQty, 0.001)
        assertEquals(210.0, totalSpent, 0.001)
        assertEquals("৪/৬ কেজি কেনা · বাকি ২ কেজি", "${BengaliFormatter.formatQuantity(boughtQty)}/${BengaliFormatter.formatQuantity(totalPlannedQty)} কেজি কেনা · বাকি ${BengaliFormatter.formatQuantity(remainingQty)} কেজি")

        // Day 3: bought last 2 kg
        purchases.add(Pair(2.0, 100.0))
        boughtQty = purchases.sumOf { it.first }
        remainingQty = maxOf(0.0, totalPlannedQty - boughtQty)
        assertEquals(6.0, boughtQty, 0.001)
        assertEquals(0.0, remainingQty, 0.001)
    }

    @Test
    fun testMonthlyPriceMemoryAcrossDifferentTimes() {
        val plannedQty = 2.0 // ২ কেজি রসুন
        val unit = "কেজি"
        val purchases = mutableListOf<Pair<Double, Double>>()

        // Time 1: Buy 1 kg at ৳120 (unit price updates to ৳120/kg)
        purchases.add(1.0 to 120.0)
        var currentRate = PriceCalculator.calculateRateFromRefPrice(120.0, 1.0, unit)
        assertEquals(120.0, currentRate, 0.001)
        var monthlyCost = PriceCalculator.calculateEffectiveMonthlyCost(currentRate, plannedQty, unit, purchases)
        assertEquals(240.0, monthlyCost, 0.001) // 120 spent + 1 * 120 remaining

        // Time 2: Price rises to ৳140/kg, buy 0.5 kg for ৳70
        purchases.add(0.5 to 70.0)
        currentRate = PriceCalculator.calculateRateFromRefPrice(70.0, 0.5, unit)
        assertEquals(140.0, currentRate, 0.001)
        monthlyCost = PriceCalculator.calculateEffectiveMonthlyCost(currentRate, plannedQty, unit, purchases)
        // Must remember 120 + 70 = 190 spent, plus 0.5 kg remaining @ 140 = 70 -> 260
        assertEquals(260.0, monthlyCost, 0.001)

        // Time 3: Price drops to ৳110/kg, buy last 0.5 kg for ৳55
        purchases.add(0.5 to 55.0)
        currentRate = PriceCalculator.calculateRateFromRefPrice(55.0, 0.5, unit)
        assertEquals(110.0, currentRate, 0.001)
        monthlyCost = PriceCalculator.calculateEffectiveMonthlyCost(currentRate, plannedQty, unit, purchases)
        // Must remember all 3 purchases: 120 + 70 + 55 = 245, remaining = 0
        assertEquals(245.0, monthlyCost, 0.001)
    }
}
