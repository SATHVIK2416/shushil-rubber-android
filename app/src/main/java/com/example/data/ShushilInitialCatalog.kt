package com.example.data

/**
 * Real Shushil Rubber Raw Material Stock & Material BOM catalog (Sheet 4401)
 * provided by the user.
 */
object ShushilInitialCatalog {

    data class RawMaterialSeed(
        val name: String,
        val code: String,
        val category: String,
        val colorName: String,
        val openingKg: Double,
        val minThresholdKg: Double = 25.0
    )

    data class BomComponentSeed(
        val name: String,
        val drgNumber: String,
        val sizeSpec: String,
        val weightKgPerPiece: Double,
        val plastics: List<Pair<String, Double>>, // Material name -> ratio %
        val notes: String = ""
    )

    private val ppBoxFourCombo = listOf(
        "PP Black 40" to 33.33,
        "PP BLUE 43" to 16.67,
        "PP Grey 43" to 16.67,
        "PP BLUE 54" to 33.33
    )

    private val ppPlugTwoCombo = listOf(
        "PP CP NAT" to 50.0,
        "PP 15% GF" to 50.0
    )

    val rawMaterials: List<RawMaterialSeed> = listOf(
        RawMaterialSeed("ABS GRI", "ABS-GRI", "ABS / GPPS", "Grind", 53.000, 20.0),
        RawMaterialSeed("ABS NAT", "ABS-NAT", "ABS / GPPS", "Natural", 150.000, 50.0),
        RawMaterialSeed("ABS TRANSPARENT", "ABS-TRN", "ABS / GPPS", "Transparent", 15.000, 10.0),
        RawMaterialSeed("DELRIN 100P", "DEL-100P", "Delrin / POM", "Natural", 0.000, 10.0),
        RawMaterialSeed("DELRIN 500P", "DEL-500P", "Delrin / POM", "Natural", 0.000, 10.0),
        RawMaterialSeed("GPPS", "GPPS", "ABS / GPPS", "Clear Blue", 0.000, 10.0),
        RawMaterialSeed("HDPE", "HDPE", "HDPE / LDPE", "Natural", 0.000, 20.0),
        RawMaterialSeed("LDPE", "LDPE", "HDPE / LDPE", "Natural", 25.000, 15.0),
        RawMaterialSeed("Nylon 12 30%GF", "NY12-30GF", "Nylon / Polyamide", "Natural", 14.000, 10.0),
        RawMaterialSeed("Nylon 6 30% GF", "NY6-30GF", "Nylon / Polyamide", "Natural", 55.000, 20.0),
        RawMaterialSeed("Nylon 66", "NY66", "Nylon / Polyamide", "Natural", 0.000, 15.0),
        RawMaterialSeed("Nylon 66 30% GF", "NY66-30GF", "Nylon / Polyamide", "Natural", 9.000, 15.0),
        RawMaterialSeed("Nylon 6 BLACK", "NY6-BLK", "Nylon / Polyamide", "Black", 0.000, 15.0),
        RawMaterialSeed("Nylon 6 NAT", "NY6-NAT", "Nylon / Polyamide", "Natural", 0.000, 20.0),
        RawMaterialSeed("Nylon 6 YELLOW", "NY6-YLW", "Nylon / Polyamide", "Yellow", 52.000, 20.0),
        RawMaterialSeed("Nylon 6 Yellow Grind", "NY6-YGR", "Nylon / Polyamide", "Yellow Grind", 120.000, 25.0),
        RawMaterialSeed("Nylon GRI", "NY-GRI", "Nylon / Polyamide", "Grind", 55.000, 20.0),
        RawMaterialSeed("PP 15% GF", "PP-15GF", "Polypropylene (PP)", "Natural", 478.000, 50.0),
        RawMaterialSeed("PP 47 Black", "PP-47BLK", "Polypropylene (PP)", "Black", 0.000, 25.0),
        RawMaterialSeed("PP 58 SANWA", "PP-58SNW", "Polypropylene (PP)", "Natural", 475.000, 50.0),
        RawMaterialSeed("PP BLUE 43", "PP-BLU43", "Polypropylene (PP)", "Blue 43", 1750.000, 100.0),
        RawMaterialSeed("PP BLUE 48", "PP-BLU48", "Polypropylene (PP)", "Blue 48", 0.000, 25.0),
        RawMaterialSeed("PP BLUE 54", "PP-BLU54", "Polypropylene (PP)", "Blue 54", 850.000, 100.0),
        RawMaterialSeed("PP Grey 43", "PP-GRY43", "Polypropylene (PP)", "Grey 43", 875.000, 100.0),
        RawMaterialSeed("PP Black 40", "PP-BLK40", "Polypropylene (PP)", "Black 40", 2650.000, 150.0),
        RawMaterialSeed("PP CP NAT", "PP-CPNAT", "Polypropylene (PP)", "Natural", 123.000, 40.0),
        RawMaterialSeed("PP GRIN", "PP-GRIN", "Polypropylene (PP)", "Grind", 390.000, 50.0),
        RawMaterialSeed("PP NAT", "PP-NAT", "Polypropylene (PP)", "Natural", 200.000, 50.0),
        RawMaterialSeed("PTFE SHEET", "PTFE-SHT", "PU / PTFE / Elastomer", "White", 0.000, 10.0),
        RawMaterialSeed("PU", "PU-STD", "PU / PTFE / Elastomer", "Natural", 140.000, 25.0),
        RawMaterialSeed("PU GRIND", "PU-GRD", "PU / PTFE / Elastomer", "Grind", 30.000, 15.0)
    )

    val bomComponents: List<BomComponentSeed> = listOf(
        BomComponentSeed("4TH HOLE CAP", "DRG-4401-01", "Standard (0.05g)", 0.000050, listOf("HDPE" to 100.0)),
        BomComponentSeed("ANELLO CENTRAGGIO LEVER", "DRG-4401-02", "Standard (1.72g)", 0.001720, listOf("DELRIN 500P" to 100.0)),
        BomComponentSeed("Anello Di Centraggio (Centring Ring)", "DRG-4401-03", "Standard (0.32g)", 0.000320, listOf("Nylon 12 30%GF" to 100.0)),
        BomComponentSeed("AUX FUNCTION", "DRG-4401-04", "Standard (12.0g)", 0.012000, listOf("ABS TRANSPARENT" to 100.0)),
        BomComponentSeed("BLUE LENS", "DRG-4401-05", "Standard (5.8g)", 0.005800, listOf("GPPS" to 100.0)),
        BomComponentSeed("BOCCOLA ANTERIORE", "DRG-4401-06", "Standard (2.0g)", 0.002000, listOf("DELRIN 500P" to 100.0)),
        BomComponentSeed("CAN PLASTIC", "DRG-4401-07", "Standard", 0.0, listOf("PP NAT" to 100.0)),
        BomComponentSeed("CAP FOR 1107 SHAFT", "DRG-4401-08", "1107 Shaft (1.66g)", 0.001660, listOf("PP BLUE 54" to 100.0)),
        BomComponentSeed("CAP FOR 1108 SHAFT THREAD", "DRG-4401-09", "1108 Shaft Thread (1.75g)", 0.001750, listOf("PP BLUE 54" to 100.0)),
        BomComponentSeed("CAPP PLAST", "DRG-4401-10", "Standard (14.0g)", 0.014000, listOf("ABS NAT" to 100.0)),
        BomComponentSeed("COMP DVS14", "DRG-4401-11A", "Variant A", 0.0, emptyList()),
        BomComponentSeed("COMP DVS14", "DRG-4401-11B", "Variant B", 0.0, emptyList()),
        BomComponentSeed("Distanz. 22.5x17.5 Spess", "DRG-4401-12", "22.5 x 17.5 mm (0.97g)", 0.000970, listOf("DELRIN 500P" to 100.0)),
        BomComponentSeed("FLAN PROTECTION", "DRG-4401-13", "Standard (24.0g)", 0.024000, listOf("ABS NAT" to 100.0)),
        BomComponentSeed("Front Tube Insert", "DRG-4401-14A", "Standard (22.5g)", 0.022500, listOf("Nylon 6 NAT" to 100.0)),
        BomComponentSeed("Front Tube Insert", "DRG-4401-14B", "VI Variant (27.0g)", 0.027000, listOf("Nylon 6 NAT" to 100.0)),
        BomComponentSeed("Front Tube Spacer", "DRG-4401-15", "Standard (15.5g)", 0.015500, listOf("Nylon 66" to 100.0)),
        BomComponentSeed("MEDIUM CONTAINER", "DRG-4401-16A", "Large (16.0g)", 0.016000, listOf("PP 58 SANWA" to 100.0)),
        BomComponentSeed("MEDIUM CONTAINER", "DRG-4401-16B", "Small (4.15g)", 0.004150, listOf("PP 58 SANWA" to 100.0)),
        BomComponentSeed("Nylon Pad", "DRG-4401-17", "Standard (9.0g)", 0.009000, listOf("Nylon 6 NAT" to 100.0)),
        BomComponentSeed("NYLON PLASTIC", "DRG-4401-18", "Standard", 0.0, listOf("Nylon 6 YELLOW" to 100.0)),
        BomComponentSeed("OP855 Gear HDPE", "DRG-4401-19", "OP855 Gear (10.0g)", 0.010000, listOf("HDPE" to 100.0)),
        BomComponentSeed("PACKER", "DRG-4401-20", "Standard (7.5g)", 0.007500, listOf("PU" to 100.0)),
        BomComponentSeed("Packing Plate", "DRG-4401-21", "Standard", 0.0, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PALL RING", "DRG-4401-22", "Standard (6.0g)", 0.006000, listOf("PP Black 40" to 100.0)),

        // 4-Plastic Combo Boxes
        BomComponentSeed("PLASTIC BOX", "DRG-4401-23", "112 x 110 mm", 0.0, ppBoxFourCombo, "4-plastic PP blend"),
        BomComponentSeed("PLASTIC BOX", "DRG-4401-24", "2081 (47.0g)", 0.047000, ppBoxFourCombo, "PP Black 40 / Blue 43 / Grey 43 / Blue 54"),
        BomComponentSeed("PLASTIC BOX", "DRG-4401-25", "3004 (37.0g)", 0.037000, ppBoxFourCombo, "PP Black 40 / Blue 43 / Grey 43 / Blue 54"),
        BomComponentSeed("PLASTIC BOX", "DRG-4401-26", "3005 (59.0g)", 0.059000, ppBoxFourCombo, "PP Black 40 / Blue 43 / Grey 43 / Blue 54"),
        BomComponentSeed("PLASTIC BOX", "DRG-4401-27", "680 (50.0g)", 0.050000, ppBoxFourCombo, "PP Black 40 / Blue 43 / Grey 43 / Blue 54"),

        BomComponentSeed("PLASTIC FINGER", "DRG-4401-28", "Standard", 0.0, listOf("Nylon 66 30% GF" to 100.0)),
        BomComponentSeed("PLASTIC PART", "DRG-4401-29A", "90.0g ABS", 0.090000, listOf("ABS NAT" to 100.0)),
        BomComponentSeed("PLASTIC PART", "DRG-4401-29B", "18.0g PP", 0.018000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PLASTIC PART", "DRG-4401-29C", "15.0g PP", 0.015000, listOf("PP NAT" to 100.0)),

        // 2-Plastic Combo & Single-Plastic Plugs
        BomComponentSeed("PLASTIC PLUG", "DRG-4401-30A", "G1/2 (5.0g)", 0.005000, ppPlugTwoCombo, "50% PP CP NAT + 50% PP 15% GF"),
        BomComponentSeed("PLASTIC PLUG", "DRG-4401-30B", "G 1/4 Red (2.7g)", 0.002700, ppPlugTwoCombo, "50% PP CP NAT + 50% PP 15% GF"),
        BomComponentSeed("PLASTIC PLUG", "DRG-4401-30C", "1/4 Yellow (2.7g)", 0.002700, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PLASTIC PLUG", "DRG-4401-30D", "G3/8 (3.3g)", 0.003300, ppPlugTwoCombo, "50% PP CP NAT + 50% PP 15% GF"),
        BomComponentSeed("PLASTIC PLUG", "DRG-4401-30E", "M18x1.5 (4.0g)", 0.004000, ppPlugTwoCombo, "50% PP CP NAT + 50% PP 15% GF"),
        BomComponentSeed("PLASTIC PLUG", "DRG-4401-30F", "2.0g Yellow", 0.002000, listOf("Nylon 6 YELLOW" to 100.0)),
        BomComponentSeed("PLASTIC PLUG", "DRG-4401-30G", "2.4g Yellow", 0.002400, listOf("Nylon 6 YELLOW" to 100.0)),
        BomComponentSeed("PLASTIC PROTECTION", "DRG-4401-31", "Standard (13.0g)", 0.013000, listOf("PP NAT" to 100.0)),

        // PP Motor Fan — 15 Size / DRG Variants
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32A", "KH-112 (92.0g)", 0.092000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32B", "KH-100 (68.0g)", 0.068000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32C", "KH-90S (48.0g)", 0.048000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32D", "KH-132S (119.0g)", 0.119000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32E", "KH-112L (100.0g)", 0.100000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32F", "KH-160 (236.0g)", 0.236000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32G", "KH-132L (152.0g)", 0.152000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32H", "KH-63 (20.0g)", 0.020000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32I", "KH-71 (27.0g)", 0.027000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32J", "KH-80 (40.0g)", 0.040000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32K", "KH-90L (52.0g)", 0.052000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32L", "KH-80B (40.0g)", 0.040000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32M", "ABS 275g", 0.275000, listOf("ABS NAT" to 100.0)),
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32N", "ABS 350g", 0.350000, listOf("ABS NAT" to 100.0)),
        BomComponentSeed("PP MOTOR FAN", "DRG-4401-32O", "ABS 510g", 0.510000, listOf("ABS NAT" to 100.0)),

        BomComponentSeed("PROTECTION FLANGE", "DRG-4401-33", "Standard (16.0g)", 0.016000, listOf("LDPE" to 100.0)),
        BomComponentSeed("PROTECTION", "DRG-4401-34A", "Small (1.6g)", 0.001600, listOf("PP NAT" to 100.0)),
        BomComponentSeed("PROTECTION", "DRG-4401-34B", "Medium (2.4g)", 0.002400, listOf("PP NAT" to 100.0)),
        BomComponentSeed("SAE 10", "DRG-4401-35", "SAE 10 (4.5g)", 0.004500, listOf("PP CP NAT" to 100.0)),
        BomComponentSeed("SAE 16", "DRG-4401-36", "SAE 16 (8.0g)", 0.008000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("SDS 180", "DRG-4401-37", "SDS 180 (30.0g)", 0.030000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("SHROUD", "DRG-4401-38", "Standard (7.5g)", 0.007500, listOf("DELRIN 500P" to 100.0)),
        BomComponentSeed("SMALL", "DRG-4401-39A", "10.0g", 0.010000, listOf("PP 58 SANWA" to 100.0)),
        BomComponentSeed("SMALL", "DRG-4401-39B", "3.0g", 0.003000, listOf("PP 58 SANWA" to 100.0)),
        BomComponentSeed("SPRING", "DRG-4401-40A", "PTFE (10.0g)", 0.010000, listOf("PTFE SHEET" to 100.0)),
        BomComponentSeed("SPRING", "DRG-4401-40B", "Nylon 9.0g", 0.009000, listOf("Nylon 6 NAT" to 100.0)),
        BomComponentSeed("SPRING", "DRG-4401-40C", "Nylon 6.0g", 0.006000, listOf("Nylon 6 NAT" to 100.0)),
        BomComponentSeed("STRAINER", "DRG-4401-41A", "20.0g", 0.020000, listOf("PP NAT" to 100.0)),
        BomComponentSeed("STRAINER", "DRG-4401-41B", "1.8g", 0.001800, listOf("PP NAT" to 100.0)),
        BomComponentSeed("TABLE LEG", "DRG-4401-42", "Standard (11.0g)", 0.011000, listOf("ABS NAT" to 100.0)),
        BomComponentSeed("TP WHITE SEAL", "DRG-4401-43", "Standard (1.5g)", 0.001500, listOf("Nylon 66" to 100.0)),
        BomComponentSeed("VALVE KNOB", "DRG-4401-44", "Standard (10.0g)", 0.010000, listOf("Nylon 6 30% GF" to 100.0)),
        BomComponentSeed("Wheel Retainer", "DRG-4401-45", "Standard (13.0g)", 0.013000, listOf("Nylon 6 30% GF" to 100.0)),
        BomComponentSeed("Wing Knob", "DRG-4401-46A", "M10x20 (13.0g)", 0.013000, listOf("Nylon 6 30% GF" to 100.0)),
        BomComponentSeed("Wing Knob", "DRG-4401-46B", "M10x40 (13.0g)", 0.013000, listOf("Nylon 6 30% GF" to 100.0)),
        BomComponentSeed("Wing Knob", "DRG-4401-46C", "Standard (13.0g)", 0.013000, listOf("Nylon 6 30% GF" to 100.0)),

        // 4-Plastic Combo Caps
        BomComponentSeed("Plastic Cap", "DRG-4401-47A", "3005 (19.0g)", 0.019000, ppBoxFourCombo, "PP Black 40 / Blue 43 / Grey 43 / Blue 54"),
        BomComponentSeed("Plastic Cap", "DRG-4401-47B", "3004 (8.0g)", 0.008000, ppBoxFourCombo, "PP Black 40 / Blue 43 / Grey 43 / Blue 54"),
        BomComponentSeed("Plastic Cap", "DRG-4401-47C", "2081 (12.0g)", 0.012000, ppBoxFourCombo, "PP Black 40 / Blue 43 / Grey 43 / Blue 54"),
        BomComponentSeed("Plastic Cap", "DRG-4401-47D", "110 (1.6g)", 0.001600, ppBoxFourCombo, "PP Black 40 / Blue 43 / Grey 43 / Blue 54")
    )
}
