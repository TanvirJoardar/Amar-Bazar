package com.example.domain

enum class UnitType(
    val label: String,
    val factor: Double,
    val isWeight: Boolean,
    val isDirect: Boolean = false
) {
    KG("কেজি", 1.0, isWeight = true),
    GRAM("গ্রাম", 0.001, isWeight = true),
    LITER("লিটার", 1.0, isWeight = false),
    PIECE("পিস", 1.0, isWeight = false),
    PACKET("প্যাকেট", 1.0, isWeight = false),
    KHACHI("খাচি", 1.0, isWeight = false),
    BOSTA("বস্তা", 1.0, isWeight = false),
    SET("সেট", 1.0, isWeight = false),
    DIRECT("সরাসরি টাকা", 1.0, isWeight = false, isDirect = true);

    companion object {
        val ALL_UNITS: List<String> = entries.map { it.label }

        fun fromLabel(label: String): UnitType {
            return entries.find { it.label == label } ?: KG
        }

        fun factorOf(label: String): Double {
            return fromLabel(label).factor
        }

        fun isWeight(label: String): Boolean {
            return fromLabel(label).isWeight
        }

        fun isDirect(label: String): Boolean {
            return fromLabel(label).isDirect
        }

        /**
         * Two units are compatible if they are equal or both in the weight group.
         */
        fun areCompatible(unitA: String, unitB: String): Boolean {
            if (unitA == unitB) return true
            return isWeight(unitA) && isWeight(unitB)
        }

        /**
         * Base unit: কেজি if in weight group, otherwise the unit itself.
         */
        fun baseUnitOf(unit: String): String {
            return if (isWeight(unit)) KG.label else unit
        }

        /**
         * Returns compatible dropdown options for a given buy/ref unit
         */
        fun getCompatibleUnits(unit: String): List<String> {
            return if (isWeight(unit)) {
                listOf(KG.label, GRAM.label)
            } else if (isDirect(unit)) {
                listOf(DIRECT.label)
            } else {
                listOf(unit)
            }
        }
    }
}
