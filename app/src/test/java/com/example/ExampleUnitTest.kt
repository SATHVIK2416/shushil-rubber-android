package com.example

import com.example.data.ExcelInterop
import com.example.data.PlasticComboCodec
import com.example.data.PlasticComboItem
import com.example.data.ShushilInitialCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun shushilCatalogHasUniqueDrgNumbersAndMaterials() {
        val matNames = ShushilInitialCatalog.rawMaterials.map { it.name.lowercase() }
        assertEquals("Duplicate raw material names found", matNames.size, matNames.distinct().size)
        assertEquals(31, ShushilInitialCatalog.rawMaterials.size)

        val drgNumbers = ShushilInitialCatalog.bomComponents.map { it.drgNumber.lowercase() }
        assertEquals("Duplicate DRG numbers found", drgNumbers.size, drgNumbers.distinct().size)
        assertTrue(ShushilInitialCatalog.bomComponents.size >= 80)

        // Verify all plastic references exist in rawMaterials
        val validSet = matNames.toSet()
        for (comp in ShushilInitialCatalog.bomComponents) {
            for ((matName, ratio) in comp.plastics) {
                assertTrue("Missing material $matName for ${comp.drgNumber}", matName.lowercase() in validSet)
                assertTrue("Ratio must be positive", ratio > 0.0)
            }
        }
    }

    @Test
    fun plasticComboCodecRoundTrips() {
        val items = listOf(
            PlasticComboItem("mat_1", "PP Black 40", 33.33),
            PlasticComboItem("mat_2", "PP BLUE 43", 16.67),
            PlasticComboItem("mat_3", "PP Grey 43", 16.67),
            PlasticComboItem("mat_4", "PP BLUE 54", 33.33)
        )
        val encoded = PlasticComboCodec.encode(items)
        val decoded = PlasticComboCodec.decode(encoded)
        assertEquals(4, decoded.size)
        assertEquals("PP Black 40", decoded[0].plasticName)
    }

    @Test
    fun excelParserMergesMultiRowBomCombos() {
        val sampleBom = """
            Component,Component Weight (kg/pc),Raw Material,KG per Piece,Note
            PLASTIC BOX 2081,0.047000,PP Black 40,0.015667,Box batch
            PLASTIC BOX 2081,0.047000,PP BLUE 43,0.007833,
            PLASTIC BOX 2081,0.047000,PP Grey 43,0.007833,
            PLASTIC BOX 2081,0.047000,PP BLUE 54,0.015667,
            PLASTIC PLUG-G1/2,0.005000,PP CP NAT,0.002500,Plug
            PLASTIC PLUG-G1/2,0.005000,PP 15% GF,0.002500,
        """.trimIndent()

        val parsed = ExcelInterop.parseComponentsFromText(sampleBom).getOrThrow()
        assertEquals(2, parsed.size)
        assertEquals("PLASTIC BOX 2081", parsed[0].name)
        assertEquals(4, parsed[0].plastics.size)
        assertEquals(47.0, parsed[0].unitWeightGrams, 0.01)
        assertEquals("PLASTIC PLUG-G1/2", parsed[1].name)
        assertEquals(2, parsed[1].plastics.size)
        assertEquals(50.0, parsed[1].plastics[0].ratioPercent, 0.1)
    }
}
