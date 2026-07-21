package com.example.ictopms.data.model

data class ChecklistCategory(
    val name: String,
    val tasks: List<String>
)

object ChecklistTemplate {
    val categories = listOf(
        ChecklistCategory("System Boot", listOf("With Power", "With Display", "Normal boot")),
        ChecklistCategory("Hardware", listOf("Graphics Card/Video Card", "RAM", "CPU", "Storage (HDD/SSD)", "Laptop Battery", "Fan/Cooling system")),
        ChecklistCategory("BIOS", listOf("Settings")),
        ChecklistCategory("Network", listOf("TCP/IP Configuration", "Firewall settings", "Update Network Driver (if needed)")),
        ChecklistCategory("Virus & Malware", listOf("System Scan (Quick/Full)", "Update Antivirus applications (if needed)")),
        ChecklistCategory("Software", listOf("Check software licenses", "Software update (if needed)")),
        ChecklistCategory("Cleanup", listOf("Perform Disk Cleanup")),
        ChecklistCategory("Peripherals", listOf("UPS/AVR", "Monitor (desktop/laptop)", "Mouse", "Keyboard/Touchpad", "Cables properly connected")),
        ChecklistCategory("Clean", listOf("Dust removed"))
    )
}
