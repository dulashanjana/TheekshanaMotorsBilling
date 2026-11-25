package com.example.theekshanamotorsbilling.model

object GarageConstants {
    // 58mm Thermal Bill & A4 Quotation PDF Header Details
    const val GARAGE_NAME = "THEEKSHANA MOTORS"
    const val GARAGE_TAGLINE = "Motorcycle Repair, Service & Genuine Parts"
    const val GARAGE_ADDRESS = "117 Piliyandala Rd, Maharagama"
    const val GARAGE_PHONE = "0777248564"
    // Popular Indian Motorcycles in Sri Lanka (Quick-Select Chips)
    val POPULAR_BIKE_MODELS = listOf(
        "Bajaj Pulsar 150",
        "Bajaj Pulsar NS200",
        "Bajaj CT 100",
        "Bajaj Platina",
        "Bajaj Discover 125",
        "TVS Apache RTR 160",
        "TVS Ntorq 125",
        "TVS Metro / Star",
        "Hero Honda Splendor",
        "Hero Hunk / Xtreme",
        "Honda Dio",
        "Honda Hornet 160R",
        "Yamaha FZ-S V2/V3",
        "Other / Universal"
    )

    // Common Bike Intake Reasons / Complaints (Multi-Select Quick Chips)
    val COMMON_COMPLAINTS = listOf(
        "Full Service",
        "Engine Oil Change",
        "Brake Repair (F/R)",
        "Engine Miss / Tune-up",
        "Carburetor Clean",
        "Clutch Problem",
        "Chain & Sprocket",
        "Starting Problem",
        "Electrical / Wiring",
        "Fork Oil Seal",
        "Tyre / Puncture",
        "General Checkup"
    )

    // Common Garage Services (Quick-Select Chips with Default Labor Charge)
    val DEFAULT_SERVICES = listOf(
        ServiceTemplate("Full Service & Wash", 2500.0),
        ServiceTemplate("Engine Oil Change", 500.0),
        ServiceTemplate("Brake Pad Replacement (F/R)", 600.0),
        ServiceTemplate("Chain & Sprocket Kit Fit", 1200.0),
        ServiceTemplate("Carburetor Cleaning & Tune", 1500.0),
        ServiceTemplate("Clutch Plate Replacement", 2500.0),
        ServiceTemplate("Fork Oil Seal & Service", 2200.0),
        ServiceTemplate("Battery Charging / Check", 400.0),
        ServiceTemplate("Wiring & Electrical Repair", 1000.0),
        ServiceTemplate("Puncture / Tyre Change", 500.0),
        ServiceTemplate("General Checkup & Tune-up", 1000.0)
    )

    // Technicians List
    val TECHNICIANS = listOf(
        "Amith",
        "Supun",
        "Samantha",
        "Harsha",
        "Lakshitha",
        "Ajith",
        "Ravindu"
    )}

data class ServiceTemplate(
    val name: String,
    val defaultPrice: Double
)