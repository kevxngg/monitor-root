package com.kevxngg.monitorroot

/**
 * Turns the identifiers the kernel and Android give into the name of each part.
 * Nothing is guessed from the phone's model: an unknown identifier gives null and is not shown.
 */
object HardwareId {
    // Qualcomm's bootloader writes it in the device tree (ddr_device_type)
    private val QCOM_DDR = mapOf(5 to "LPDDR3", 6 to "LPDDR4", 7 to "LPDDR4X", 8 to "LPDDR5", 9 to "LPDDR5X")

    // MediaTek's dramc driver (enum DRAM_TYPE)
    private val MTK_DDR = mapOf(3 to "LPDDR3", 5 to "LPDDR4", 6 to "LPDDR4X", 7 to "LPDDR4P", 8 to "LPDDR5", 9 to "LPDDR5X")

    private val LPDDR = Regex("LPDDR\\dX?", RegexOption.IGNORE_CASE)

    // JEDEC manufacturer of an eMMC chip (same numbers as the kernel's CID_MANFID_*)
    private val EMMC_MAKERS = mapOf(
        0x11 to "Toshiba", 0x13 to "Micron", 0x15 to "Samsung", 0x45 to "SanDisk", 0x70 to "Kingston", 0x90 to "SK hynix",
    )

    // PCI identifiers of phone Wi-Fi chips (pci.ids)
    private val WIFI_PCI = mapOf(
        "17cb:1101" to "Qualcomm QCA6390",
        "17cb:1103" to "Qualcomm WCN685x (FastConnect 6900)",
        "17cb:1107" to "Qualcomm WCN785x (FastConnect 7800)",
        "17cb:1112" to "Qualcomm QCC2072 (FastConnect C7700)",
        "14c3:7961" to "MediaTek MT7921", "14c3:7922" to "MediaTek MT7922",
        "14c3:7925" to "MediaTek MT7925", "14c3:7927" to "MediaTek MT7927",
        "14e4:43dc" to "Broadcom BCM4355", "14e4:43df" to "Broadcom BCM4354", "14e4:43e9" to "Broadcom BCM4358",
        "14e4:43ec" to "Broadcom BCM4356", "14e4:4415" to "Broadcom BCM4359", "14e4:441f" to "Broadcom BCM4361",
    )
    private val PCI_MAKERS = mapOf("17cb" to "Qualcomm", "168c" to "Qualcomm Atheros", "14c3" to "MediaTek", "14e4" to "Broadcom")

    /** "key=value" lines; empty values are left out and the first of each key wins. */
    fun values(lines: List<String>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        lines.forEach { l ->
            val v = l.substringAfter('=', "").trim()
            if (v.isNotEmpty()) out.putIfAbsent(l.substringBefore('=').trim(), v)
        }
        return out
    }

    /** A device tree number, as printed by `od -tx1`: "00 00 00 08" is 8. */
    fun cell(hex: String?): Int? = hex?.filterNot { it.isWhitespace() }?.takeIf { it.length == 8 }?.toLongOrNull(16)?.toInt()

    /** "LPDDR5", with its maker when the phone says it ("LPDDR5 · Micron"). */
    fun memoryType(v: Map<String, String>): String? {
        // Pixel: "8GB,Micron,LPDDR5"
        v["prop"]?.let { p ->
            LPDDR.find(p)?.let { t ->
                val maker = p.split(',').map { it.trim() }
                    .firstOrNull { it.isNotEmpty() && !LPDDR.containsMatchIn(it) && !it.first().isDigit() }
                return listOfNotNull(t.value.uppercase(), maker).joinToString(" · ")
            }
        }
        QCOM_DDR[cell(v["qcom"])]?.let { return it }
        MTK_DDR[cell(v["mtk"])]?.let { return it }
        // Any other property that names it, only if they all agree
        return v["any"]?.let { a -> LPDDR.findAll(a).map { it.value.uppercase() }.distinct().singleOrNull() }
    }

    /** "UFS 3.1", "eMMC 5.1"… or without the version if it can't be read. */
    fun storageType(v: Map<String, String>): String? {
        val disk = v["disk"].orEmpty()
        val boot = v["boot"].orEmpty().lowercase()
        return when {
            disk.startsWith("mmcblk") -> "eMMC" + (emmcVersion(v["rev"])?.let { " $it" } ?: "")
            disk.startsWith("nvme") -> "NVMe"
            v["ufs"] != null -> "UFS" + (ufsVersion(v["ufs"])?.let { " $it" } ?: "")
            // Without root the disk itself is hidden, but not the controller the phone started from
            "ufs" in boot -> "UFS"
            "mmc" in boot || "sdhci" in boot || "msdc" in boot -> "eMMC"
            else -> null
        }
    }

    /** wSpecVersion in BCD: "0x0310" is 3.1. */
    fun ufsVersion(raw: String?): String? {
        val n = raw?.trim()?.removePrefix("0x")?.toIntOrNull(16) ?: return null
        val major = n shr 8
        return if (major in 1..9) "$major.${(n shr 4) and 0xF}" else null
    }

    /** EXT_CSD revision of the eMMC standard. */
    private fun emmcVersion(raw: String?): String? = when (raw?.trim()?.removePrefix("0x")?.toIntOrNull(16)) {
        5 -> "4.41"
        6 -> "4.5"
        7 -> "5.0"
        8 -> "5.1"
        else -> null
    }

    fun storageModel(v: Map<String, String>): String? {
        val maker = v["vendor"] ?: v["manfid"]?.removePrefix("0x")?.toIntOrNull(16)?.let { EMMC_MAKERS[it] }
        return listOfNotNull(maker, v["model"] ?: v["name"]).joinToString(" ").ifBlank { null }
    }

    private val CHIP = Regex("(wcn|qca|mt|bcm)\\d{4,5}[a-z]?", RegexOption.IGNORE_CASE)
    private val CHIP_MAKERS = mapOf("WCN" to "Qualcomm", "QCA" to "Qualcomm", "MT" to "MediaTek", "BCM" to "Broadcom")

    private fun named(raw: String?): String? = CHIP.find(raw.orEmpty())?.let {
        val chip = it.value.uppercase()
        "${CHIP_MAKERS[it.groupValues[1].uppercase()]} $chip"
    }

    /** Wi-Fi chip from the manufacturer's property, the PCI bus, the device tree, the driver or MediaTek's property. */
    fun wifiChip(v: Map<String, String>): String? {
        // The exact chip ("wcn3988"); the driver may only give its family (WCN3990)
        named(v["chip"])?.let { return it }
        val vendor = v["vendor"]?.lowercase()?.removePrefix("0x")
        val device = v["device"]?.lowercase()?.removePrefix("0x")
        if (vendor != null && device != null) {
            WIFI_PCI["$vendor:$device"]?.let { return it }
            // Known maker, chip not in the list: its identifier lets anyone look it up
            PCI_MAKERS[vendor]?.let { return "$it ($vendor:$device)" }
        }
        // Built into the processor: "qcom,wcn3990"
        named(v["compat"])?.let { return it }
        // "FW:3.2.4.0 HW:WCN3990"
        named(v["fw"]?.substringAfter("HW:", ""))?.let { return it }
        // "0x6785"; "-1" until the driver has started
        Regex("^0x([0-9a-fA-F]{4})$").find(v["connsys"].orEmpty())?.let { return "MediaTek MT${it.groupValues[1].uppercase()}" }
        return null
    }

    /** Modem maker (and model on Exynos modems) from the baseband version and the radio library. */
    fun modem(baseband: String?, ril: String?): String? {
        val b = baseband.orEmpty()
        // Pixel with Tensor: "g5300o-260604-…"
        Regex("^g(5\\d{3})[a-z]?-").find(b)?.let { return "Samsung Exynos ${it.groupValues[1]}" }
        return when {
            b.startsWith("MOLY") -> "MediaTek"
            "MPSS" in b.uppercase() || ril.orEmpty().contains("qualcomm", ignoreCase = true) -> "Qualcomm"
            ril.orEmpty().contains("mtk", ignoreCase = true) || ril.orEmpty().contains("mediatek", ignoreCase = true) -> "MediaTek"
            else -> null
        }
    }

    /** With two SIMs the version comes twice, separated by a comma. */
    fun baseband(raw: String?): String? =
        raw?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() && !it.equals("unknown", ignoreCase = true) }
            ?.distinct()?.joinToString(", ")?.ifEmpty { null }
}
