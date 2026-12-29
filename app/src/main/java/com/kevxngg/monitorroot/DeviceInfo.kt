package com.kevxngg.monitorroot

/**
 * Hardware data that does not change while the phone is on.
 * Read only once with root and kept in memory.
 */
object DeviceInfo {
    class Info(
        /** For example "6× Cortex-A55 + 2× Cortex-A76". */
        val coreTypes: String?,
        /** For example "L1d" to "32 KB", "L2" to "128 KB · 256 KB". */
        val caches: List<Pair<String, String>>,
        /** Manufacturer and model of the internal storage. */
        val storageModel: String?,
        /** "UFS 3.1", "eMMC 5.1"… */
        val storageType: String?,
        /** Disk that holds /data ("sda"), null if it can't be read. */
        val diskName: String?,
        /** "LPDDR5"… */
        val memoryType: String?,
        val wifiChip: String?,
        /** Kernel driver of the Wi-Fi chip. */
        val wifiDriver: String?,
        val modem: String?,
        val baseband: String?,
        /** Seconds Android took to boot (until the screen is shown). */
        val bootSeconds: Float?,
    )

    @Volatile private var cached: Info? = null

    /** What has already been read, without reading anything. */
    val known: Info? get() = cached

    // ARM cores: (vendor, part number) → commercial name
    private val PARTS = mapOf(
        "0x41:0xd03" to "Cortex-A53", "0x41:0xd04" to "Cortex-A35", "0x41:0xd05" to "Cortex-A55",
        "0x41:0xd07" to "Cortex-A57", "0x41:0xd08" to "Cortex-A72", "0x41:0xd09" to "Cortex-A73",
        "0x41:0xd0a" to "Cortex-A75", "0x41:0xd0b" to "Cortex-A76", "0x41:0xd0d" to "Cortex-A77",
        "0x41:0xd41" to "Cortex-A78", "0x41:0xd44" to "Cortex-X1", "0x41:0xd46" to "Cortex-A510",
        "0x41:0xd47" to "Cortex-A710", "0x41:0xd48" to "Cortex-X2", "0x41:0xd4d" to "Cortex-A715",
        "0x41:0xd4e" to "Cortex-X3", "0x41:0xd80" to "Cortex-A520", "0x41:0xd81" to "Cortex-A720",
        "0x41:0xd82" to "Cortex-X4", "0x41:0xd85" to "Cortex-X925", "0x41:0xd87" to "Cortex-A725",
        "0x41:0xd4b" to "Cortex-A78C", "0x41:0xd4c" to "Cortex-X1C", "0x41:0xd8f" to "Cortex-A320",
        "0x41:0xd8a" to "C1-Nano", "0x41:0xd8b" to "C1-Pro", "0x41:0xd8c" to "C1-Ultra", "0x41:0xd90" to "C1-Premium",
        // HiSilicon numbers its Cortex cores its own way
        "0x48:0xd40" to "Cortex-A76", "0x48:0xd41" to "Cortex-A77",
        "0x51:0x001" to "Oryon", "0x51:0x002" to "Oryon",
        // Qualcomm Kryo (Cortex-based)
        "0x51:0x800" to "Kryo Gold", "0x51:0x801" to "Kryo Silver", "0x51:0x802" to "Kryo Gold",
        "0x51:0x803" to "Kryo Silver", "0x51:0x804" to "Kryo Gold", "0x51:0x805" to "Kryo Silver",
    )

    fun get(diskName: String?): Info {
        cached?.let { return it }
        val disk = diskName ?: "sda"
        val script = """
            echo @@CPUINFO; cat /proc/cpuinfo
            echo @@CACHE
            for d in /sys/devices/system/cpu/cpu*/cache/index*; do echo "§(cat §d/level)|§(cat §d/type)|§(cat §d/size)"; done
            echo @@DISK
            b=§(basename "§(readlink -f "§(grep ' /data ' /proc/mounts | head -n 1 | cut -d' ' -f1)")")
            while s=§(ls /sys/class/block/§b/slaves | head -n 1); [ -n "§s" ]; do b=§s; done
            [ -e /sys/class/block/§b/partition ] && b=§(basename "§(dirname "§(readlink -f /sys/class/block/§b)")")
            [ -e /sys/block/§b/device ] || b=$disk
            [ -e /sys/block/§b/device ] && echo "disk=§b"
            for k in vendor model name manfid rev; do echo "§k=§(cat /sys/block/§b/device/§k)"; done
            p=§(readlink -f /sys/block/§b/device)
            while [ -n "§p" ] && [ ! -e "§p/device_descriptor" ]; do p=§{p%/*}; done
            [ -n "§p" ] && echo "ufs=§(cat "§p/device_descriptor/specification_version")"
            echo "boot=§(getprop ro.boot.bootdevice) §(getprop ro.boot.boot_devices)"
            echo @@RAM
            echo "prop=§(getprop ro.boot.hardware.ddr)"
            for f in /proc/device-tree/memory*/ddr_device_type; do echo "qcom=§(od -An -tx1 §f)"; done
            for f in /sys/bus/platform/drivers/dramc_drv/*/of_node/dram_type; do echo "mtk=§(od -An -tx1 §f)"; done
            echo "any=§(getprop | grep -iE '^[^:]*(ddr|dram)' | grep -ioE 'lpddr[0-9]x?' | tr '\n' ' ')"
            echo @@WIFI
            w=/sys/class/net/wlan0/device
            echo "vendor=§(cat §w/vendor)"; echo "device=§(cat §w/device)"
            echo "compat=§(tr '\0' ' ' < §w/of_node/compatible)"
            [ -e §w/driver ] && echo "driver=§(basename "§(readlink -f §w/driver)")"
            echo "chip=§(getprop ro.hardware.wlan.chip)"; echo "fw=§(getprop vendor.wlan.firmware.version)"
            echo "connsys=§(getprop persist.vendor.connsys.chipid)"
            echo @@MODEM
            echo "base=§(getprop gsm.version.baseband)"; echo "ril=§(getprop gsm.version.ril-impl)"
            echo @@BOOT; logcat -b events -d | grep -m 1 boot_progress_enable_screen
        """.trimIndent().replace("§", "$")
        val sec = HashMap<String, MutableList<String>>()
        var cur: MutableList<String>? = null
        for (l in RootShell.run(script)) {
            if (l.startsWith("@@")) {
                val list = ArrayList<String>()
                sec[l.removePrefix("@@").trim()] = list
                cur = list
            } else cur?.add(l)
        }
        val dsk = HardwareId.values(sec["DISK"].orEmpty())
        val wifi = HardwareId.values(sec["WIFI"].orEmpty())
        val modem = HardwareId.values(sec["MODEM"].orEmpty())
        val baseband = HardwareId.baseband(modem["base"]) ?: HardwareId.baseband(android.os.Build.getRadioVersion())
        val info = Info(
            coreTypes = coreTypes(sec["CPUINFO"].orEmpty()),
            caches = caches(sec["CACHE"].orEmpty()),
            storageModel = HardwareId.storageModel(dsk),
            storageType = HardwareId.storageType(dsk),
            diskName = dsk["disk"],
            memoryType = HardwareId.memoryType(HardwareId.values(sec["RAM"].orEmpty())),
            wifiChip = HardwareId.wifiChip(wifi),
            wifiDriver = wifi["driver"],
            modem = HardwareId.modem(baseband, modem["ril"]),
            baseband = baseband,
            bootSeconds = sec["BOOT"]?.firstOrNull()
                ?.let { Regex("boot_progress_enable_screen:\\s*(\\d+)").find(it)?.groupValues?.get(1)?.toLongOrNull() }
                ?.let { it / 1000f },
        )
        // Only stored if something could be read (if root wasn't ready yet, it retries)
        if (info.coreTypes != null || info.storageModel != null) cached = info
        return info
    }

    private fun coreTypes(lines: List<String>): String? {
        val names = ArrayList<String>()
        var implementer: String? = null
        for (l in lines) {
            val key = l.substringBefore(':').trim()
            val value = l.substringAfter(':', "").trim().lowercase()
            when (key) {
                "CPU implementer" -> implementer = value
                "CPU part" -> {
                    names.add(PARTS["${implementer ?: "0x41"}:$value"] ?: "CPU $value")
                    implementer = null
                }
            }
        }
        if (names.isEmpty()) return null
        // Grouped in order of appearance: "6× Cortex-A55 + 2× Cortex-A76"
        return names.groupingBy { it }.eachCount().entries.joinToString(" + ") { (name, n) -> "$n× $name" }
    }

    private fun caches(lines: List<String>): List<Pair<String, String>> {
        val byLevel = LinkedHashMap<String, LinkedHashSet<String>>()
        lines.mapNotNull { l ->
            val p = l.split('|')
            if (p.size < 3 || p[0].isBlank() || p[2].isBlank()) null else Triple(p[0].trim(), p[1].trim(), p[2].trim())
        }.sortedBy { it.first }.forEach { (level, type, size) ->
            val name = when (type) {
                "Data" -> "L${level}d"
                "Instruction" -> "L${level}i"
                else -> "L$level"
            }
            byLevel.getOrPut(name) { LinkedHashSet() }.add(size.replace("K", " KB").replace("M", " MB"))
        }
        return byLevel.map { (name, sizes) -> name to sizes.joinToString(" · ") }
    }
}
