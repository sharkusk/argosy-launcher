package com.nendo.argosy.data.emulator

import com.nendo.argosy.data.local.entity.EmulatorSaveConfigEntity
import com.nendo.argosy.data.sync.platform.SigilSaveHandler
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdHocSyncProfilesTest {

    private val pkg = "com.example.custom"
    private val emulatorId = EmulatorRegistry.adHocIdFor(pkg)

    @After
    fun clearOverlay() {
        AdHocSyncProfiles.clear(emulatorId)
    }

    @Test
    fun `a cartridge handler publishes sav and srm for the custom app`() {
        AdHocSyncProfiles.publish(row(saveHandler = "sram_file", savePath = "/sdcard/saves"))
        val config = SavePathRegistry.getConfig(emulatorId)
        assertEquals(listOf("sav", "srm"), config?.saveExtensions)
        assertEquals(listOf("/sdcard/saves"), config?.defaultPaths)
        assertEquals(config, SavePathRegistry.getConfigForPlatform(emulatorId, "gba"))
        assertEquals("dolphin", SavePathRegistry.getConfig("dolphin")?.emulatorId)
        assertEquals(emulatorId, AdHocSyncProfiles.emulatorIdForPackage(pkg))
    }

    @Test
    fun `off and an unknown token publish nothing`() {
        AdHocSyncProfiles.publish(row(saveHandler = "sram_file"))
        AdHocSyncProfiles.publish(row(saveHandler = "none"))
        assertNull(SavePathRegistry.getConfig(emulatorId))
        assertNull(AdHocSyncProfiles.emulatorIdForPackage(pkg))
        AdHocSyncProfiles.publish(row(saveHandler = "not-a-handler"))
        assertNull(SavePathRegistry.getConfig(emulatorId))
    }

    @Test
    fun `sigil routes configured ad-hoc save handlers on matching platforms only`() {
        AdHocSyncProfiles.publish(row(saveHandler = "wiiu_mlc", savePath = "/sdcard/Fractal"))
        assertEquals("cemu", SigilSaveHandler.layoutFor(emulatorId, "wiiu"))
        assertNull(SigilSaveHandler.layoutFor(emulatorId, "gba"))
    }

    @Test
    fun `platform options filter save and state formats to matching layouts`() {
        assertEquals(listOf(AdHocSaveHandler.NONE, AdHocSaveHandler.WIIU_MLC), AdHocSaveHandler.optionsFor("wiiu"))
        assertEquals(
            listOf(
                AdHocSaveHandler.NONE,
                AdHocSaveHandler.SWITCH_YUZU,
                AdHocSaveHandler.SWITCH_RYUJINX,
                AdHocSaveHandler.SWITCH_PEANUTS
            ),
            AdHocSaveHandler.optionsFor("switch")
        )
        assertEquals(listOf(AdHocSaveHandler.NONE, AdHocSaveHandler.N3DS_SDMC), AdHocSaveHandler.optionsFor("n3ds"))
        assertEquals(listOf(AdHocSaveHandler.NONE, AdHocSaveHandler.XBOX_UDATA), AdHocSaveHandler.optionsFor("xbox"))
        assertEquals(listOf(AdHocSaveHandler.NONE, AdHocSaveHandler.SRAM_FILE), AdHocSaveHandler.optionsFor("gba"))
        assertEquals(
            listOf(AdHocStateHandler.NONE, AdHocStateHandler.AZAHAR_CST, AdHocStateHandler.RETROARCH_STATE),
            AdHocStateHandler.optionsFor("3ds")
        )
    }

    @Test
    fun `xbox udata stays on the custom app UDATA folder and needs root`() {
        val config = AdHocSaveHandler.XBOX_UDATA.toConfig(emulatorId, "/sdcard/elsewhere")
        assertTrue(config!!.requiresRoot)
        assertTrue(config.usesFolderBasedSaves)
        assertEquals(
            "/data/data/com.example.custom/files/native/hdd/Partition1/UDATA",
            config.defaultPaths.single()
        )
    }

    @Test
    fun `azahar states name the title id and a two digit slot`() {
        val config = AdHocStateHandler.AZAHAR_CST.toConfig(emulatorId, "/states")!!
        val key = StateNameKey("game", setOf("0004000000113200"))
        assertEquals(3, config.slotPattern.parseSlotNumber("0004000000113200.03.cst", key))
        assertNull(config.slotPattern.parseSlotNumber("0004000000999999.03.cst", key))
        assertEquals("0004000000113200.05.cst", config.slotPattern.targetFileName(key, 5, null))
    }

    @Test
    fun `a chosen state handler is visible to state sync and package lookup`() {
        AdHocSyncProfiles.publish(
            row(stateHandler = "drastic_dss", statePath = "/sdcard/states")
        )
        val config = StatePathRegistry.getConfig(emulatorId)
        assertEquals(listOf("/sdcard/states"), config?.defaultPaths)
        assertEquals("dss", config?.slotPattern?.extension)
        assertEquals(emulatorId, AdHocSyncProfiles.emulatorIdForPackage(pkg))
        assertEquals(emulatorId, AdHocSyncProfiles.stateEmulatorIdForPackage(pkg))
    }

    private fun row(
        saveHandler: String? = null,
        savePath: String = "",
        stateHandler: String? = null,
        statePath: String? = null
    ) = EmulatorSaveConfigEntity(
        emulatorId = emulatorId,
        savePathPattern = savePath,
        isAutoDetected = savePath.isEmpty(),
        isUserOverride = savePath.isNotEmpty(),
        saveHandler = saveHandler,
        statePathPattern = statePath,
        isUserStateOverride = statePath != null,
        stateHandler = stateHandler
    )
}
