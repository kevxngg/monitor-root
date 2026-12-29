package com.kevxngg.monitorroot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareIdTest {
    private fun v(vararg lines: String) = HardwareId.values(lines.toList())

    @Test fun memoryTypeFromEachMaker() {
        assertEquals("LPDDR5", HardwareId.memoryType(v("prop=", "qcom= 00 00 00 08")))
        assertEquals("LPDDR4X", HardwareId.memoryType(v("mtk= 00 00 00 06")))
        assertEquals("LPDDR5X", HardwareId.memoryType(v("mtk=00000009")))
        assertEquals("LPDDR5 · Micron", HardwareId.memoryType(v("prop=8GB,Micron,LPDDR5")))
        assertEquals("LPDDR4X", HardwareId.memoryType(v("any=lpddr4x LPDDR4X ")))
    }

    @Test fun unknownMemoryIsNotInvented() {
        assertNull(HardwareId.memoryType(v("prop=", "qcom=", "mtk=", "any=")))
        assertNull(HardwareId.memoryType(v("qcom=00 00 00 00")))
        assertNull(HardwareId.memoryType(v("any=LPDDR4X LPDDR5")))
    }

    @Test fun storageTypeAndVersion() {
        assertEquals("UFS 3.1", HardwareId.storageType(v("disk=sda", "ufs=0x0310")))
        assertEquals("UFS 2.2", HardwareId.storageType(v("disk=sda", "ufs=0x0220")))
        assertEquals("eMMC 5.1", HardwareId.storageType(v("disk=mmcblk0", "rev=0x8")))
        assertEquals("eMMC", HardwareId.storageType(v("disk=mmcblk0", "rev=")))
        // Without root: only the controller is known
        assertEquals("UFS", HardwareId.storageType(v("boot=1d84000.ufshc soc/1d84000.ufshc")))
        assertEquals("eMMC", HardwareId.storageType(v("boot= bootdevice,11230000.msdc")))
        assertNull(HardwareId.storageType(v("boot= ")))
    }

    @Test fun storageModel() {
        assertEquals("SAMSUNG KLUDG4UHDC-B0E1", HardwareId.storageModel(v("vendor=SAMSUNG ", "model=KLUDG4UHDC-B0E1 ")))
        assertEquals("Samsung DUTA42", HardwareId.storageModel(v("vendor=", "name=DUTA42", "manfid=0x000015")))
        assertNull(HardwareId.storageModel(v("vendor=", "model=")))
    }

    @Test fun wifiChip() {
        assertEquals("Qualcomm WCN785x (FastConnect 7800)", HardwareId.wifiChip(v("vendor=0x17cb", "device=0x1107")))
        assertEquals("Broadcom (14e4:4441)", HardwareId.wifiChip(v("vendor=0x14e4", "device=0x4441")))
        assertEquals("Qualcomm WCN3990", HardwareId.wifiChip(v("compat=qcom,wcn3990-wifi ")))
        assertEquals("MediaTek MT6785", HardwareId.wifiChip(v("compat=mediatek,wifi", "connsys=0x6785")))
        assertNull(HardwareId.wifiChip(v("connsys=-1")))
        assertEquals("Qualcomm WCN3988", HardwareId.wifiChip(v("compat=qcom,icnss", "chip=wcn3988", "fw=FW:3.2 HW:WCN3990 STT:")))
        assertEquals("Qualcomm WCN3990", HardwareId.wifiChip(v("compat=qcom,icnss", "fw=FW:3.2 HW:WCN3990 STT:")))
        assertNull(HardwareId.wifiChip(v("compat=qcom,icnss", "fw=FW:3.2")))
    }

    @Test fun modem() {
        assertEquals("MediaTek", HardwareId.modem("MOLY.LR12A.R3.MP.V98", null))
        assertEquals("Samsung Exynos 5300", HardwareId.modem("g5300o-260604-260807-B-16036236", "Samsung S.LSI Vendor RIL"))
        assertEquals("Qualcomm", HardwareId.modem("MPSS.HI.4.3", null))
        assertEquals("Qualcomm", HardwareId.modem(null, "Qualcomm RIL 1.0"))
        assertNull(HardwareId.modem("G525FXXU1AUA1", null))
        assertEquals("MOLY.1", HardwareId.baseband("MOLY.1,MOLY.1"))
        assertNull(HardwareId.baseband("unknown"))
    }

    @Test fun batteryRestrictionsAreUndoneCompletely() {
        val on = BackgroundUse.script("a.b", true)
        val off = BackgroundUse.script("a.b", false)
        assertTrue("whitelist +a.b" in on && "RUN_ANY_IN_BACKGROUND allow" in on)
        assertTrue("whitelist -a.b" in off && "RUN_ANY_IN_BACKGROUND default" in off)
        assertFalse("allow" in off)
    }

    /** Opening Monitor must not touch Android's battery settings (issue 21). */
    @Test fun onlyTheSettingChangesTheRestrictions() {
        val used = java.io.File("src/main/java").walk().filter { it.extension == "kt" }
            .filter { "deviceidle whitelist" in it.readText() || "BackgroundUse.set(" in it.readText() }.map { it.name }.sorted().toList()
        assertEquals(listOf("BackgroundUse.kt", "SettingsPage.kt"), used)
    }
}
