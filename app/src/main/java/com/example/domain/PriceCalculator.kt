package com.example.domain

object PriceCalculator {

    fun calculateRefPrice(rate: Double, refQty: Double, refUnit: String): Double {
        return if (UnitType.isDirect(refUnit)) {
            rate
        } else {
            rate * refQty * UnitType.factorOf(refUnit)
        }
    }

    fun calculateRateFromRefPrice(refPrice: Double, refQty: Double, refUnit: String): Double {
        if (UnitType.isDirect(refUnit)) return refPrice
        val effectiveQty = refQty * UnitType.factorOf(refUnit)
        return if (effectiveQty > 0) refPrice / effectiveQty else 0.0
    }

    fun calculateEstimated(rate: Double, buyQty: Double, buyUnit: String): Double {
        return if (UnitType.isDirect(buyUnit)) {
            rate
        } else {
            rate * buyQty * UnitType.factorOf(buyUnit)
        }
    }

    fun calculateCost(actualPrice: Double?, estimated: Double): Double {
        return actualPrice ?: estimated
    }

    /**
     * Calculates the total monthly cost for an item by remembering all recorded purchases
     * in that month (at their respective prices) and estimating only the remaining quantity
     * using the latest currentRate.
     */
    fun calculateEffectiveMonthlyCost(
        currentRate: Double,
        buyQty: Double,
        buyUnit: String,
        purchases: List<Pair<Double, Double>>
    ): Double {
        if (purchases.isEmpty()) {
            return calculateEstimated(currentRate, buyQty, buyUnit)
        }
        val totalSpent = purchases.sumOf { it.second }
        if (UnitType.isDirect(buyUnit)) {
            return maxOf(currentRate, totalSpent)
        }
        val totalBoughtQty = purchases.sumOf { it.first }
        val remainingQty = maxOf(0.0, buyQty - totalBoughtQty)
        val remainingCost = calculateEstimated(currentRate, remainingQty, buyUnit)
        return totalSpent + remainingCost
    }

    data class UnitChangeResult(
        val newRate: Double,
        val newRefQty: Double,
        val newRefUnit: String,
        val newBuyQty: Double,
        val newBuyUnit: String
    )

    fun handleUnitChange(
        newUnit: String,
        currentRate: Double,
        currentRefQty: Double,
        currentRefUnit: String,
        currentBuyQty: Double,
        currentBuyUnit: String
    ): UnitChangeResult {
        val currentPrice = calculateRefPrice(currentRate, currentRefQty, currentRefUnit)

        return when {
            // Case 5: Change unit to DIRECT
            UnitType.isDirect(newUnit) -> {
                UnitChangeResult(
                    newRate = currentPrice,
                    newRefQty = 1.0,
                    newRefUnit = UnitType.DIRECT.label,
                    newBuyQty = 1.0,
                    newBuyUnit = UnitType.DIRECT.label
                )
            }
            // Transition from DIRECT to normal unit
            UnitType.isDirect(currentRefUnit) -> {
                val newRate = calculateRateFromRefPrice(currentPrice, 1.0, newUnit)
                UnitChangeResult(
                    newRate = newRate,
                    newRefQty = 1.0,
                    newRefUnit = newUnit,
                    newBuyQty = 1.0,
                    newBuyUnit = newUnit
                )
            }
            // Case 3: Within weight group (কেজি <-> গ্রাম)
            UnitType.isWeight(currentRefUnit) && UnitType.isWeight(newUnit) -> {
                val convertedRefQty = currentRefQty * UnitType.factorOf(currentRefUnit) / UnitType.factorOf(newUnit)
                val finalBuyUnit = if (UnitType.areCompatible(currentBuyUnit, newUnit)) currentBuyUnit else newUnit
                UnitChangeResult(
                    newRate = currentRate,
                    newRefQty = convertedRefQty,
                    newRefUnit = newUnit,
                    newBuyQty = currentBuyQty,
                    newBuyUnit = finalBuyUnit
                )
            }
            // Case 4: Change unit to another group
            else -> {
                val newRate = calculateRateFromRefPrice(currentPrice, currentRefQty, newUnit)
                UnitChangeResult(
                    newRate = newRate,
                    newRefQty = currentRefQty,
                    newRefUnit = newUnit,
                    newBuyQty = currentBuyQty,
                    newBuyUnit = newUnit // buy quantity kept, buy unit set to new unit
                )
            }
        }
    }
}
