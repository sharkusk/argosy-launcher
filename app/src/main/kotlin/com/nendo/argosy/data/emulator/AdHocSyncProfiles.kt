package com.nendo.argosy.data.emulator

import com.nendo.argosy.data.local.entity.EmulatorSaveConfigEntity
import com.nendo.argosy.data.platform.PlatformDefinitions
import java.util.concurrent.ConcurrentHashMap

enum class AdHocSaveHandler(
    val token: String,
    val sigilLayout: String? = null
) {
    NONE("none"),
    SRAM_FILE("sram_file"),
    WIIU_MLC("wiiu_mlc", sigilLayout = "cemu"),
    GC_GCI("gc_gci", sigilLayout = "dolphin_standalone"),
    WII_NAND("wii_nand", sigilLayout = "dolphin_standalone"),
    SWITCH_YUZU("switch_yuzu", sigilLayout = "yuzu"),
    SWITCH_RYUJINX("switch_ryujinx", sigilLayout = "ryujinx"),
    SWITCH_PEANUTS("switch_peanuts", sigilLayout = "peanuts"),
    N3DS_SDMC("3ds_sdmc", sigilLayout = "citra"),
    PS2_MEMCARD("ps2_memcard", sigilLayout = "pcsx2_standalone"),
    PSP_SAVEDATA("psp_savedata", sigilLayout = "ppsspp_standalone"),
    PS3_SAVEDATA("ps3_savedata", sigilLayout = "aps3e"),
    VITA_FOLDER("vita_folder", sigilLayout = "vita3k"),
    XBOX360_CONTENT("xbox360_content"),
    XBOX_UDATA("xbox_udata"),
    N64_GAMEDATA("n64_gamedata"),
    DREAMCAST_VMU("dreamcast_vmu", sigilLayout = "flycast_standalone");

    fun toConfig(emulatorId: String, userPath: String?): SavePathConfig? {
        val chosen = listOfNotNull(userPath?.takeIf { it.isNotBlank() })
        return when (this) {
            NONE -> null
            SRAM_FILE -> SavePathConfig(
                emulatorId = emulatorId,
                defaultPaths = chosen,
                saveExtensions = listOf("sav", "srm")
            )
            GC_GCI -> SavePathConfig(
                emulatorId = emulatorId,
                defaultPaths = chosen,
                saveExtensions = listOf("gci"),
                usesGciFormat = true
            )
            N64_GAMEDATA -> SavePathConfig(
                emulatorId = emulatorId,
                defaultPaths = chosen,
                saveExtensions = listOf("sra", "eep", "fla", "mpk"),
                usesGameIdSubfolder = true
            )
            DREAMCAST_VMU -> SavePathConfig(
                emulatorId = emulatorId,
                defaultPaths = chosen,
                saveExtensions = listOf("bin"),
                usesSharedMemoryCard = true
            )
            XBOX_UDATA -> SavePathConfig(
                emulatorId = emulatorId,
                defaultPaths = listOfNotNull(xboxUdataPath(emulatorId)),
                saveExtensions = listOf("*"),
                usesFolderBasedSaves = true,
                requiresRoot = true
            )
            WIIU_MLC,
            WII_NAND,
            SWITCH_YUZU,
            SWITCH_RYUJINX,
            SWITCH_PEANUTS,
            N3DS_SDMC,
            PS2_MEMCARD,
            PSP_SAVEDATA,
            PS3_SAVEDATA,
            VITA_FOLDER,
            XBOX360_CONTENT -> SavePathConfig(
                emulatorId = emulatorId,
                defaultPaths = chosen,
                saveExtensions = listOf("*"),
                usesFolderBasedSaves = true
            )
        }
    }

    companion object {
        fun fromToken(token: String?): AdHocSaveHandler? =
            token?.let { raw -> entries.firstOrNull { it.token.equals(raw, ignoreCase = true) } }

        fun optionsFor(platformSlug: String): List<AdHocSaveHandler> =
            when (PlatformDefinitions.getCanonicalSlug(platformSlug)) {
                "wiiu" -> listOf(NONE, WIIU_MLC)
                "gc" -> listOf(NONE, GC_GCI)
                "wii" -> listOf(NONE, WII_NAND)
                "switch", "switch2" -> listOf(NONE, SWITCH_YUZU, SWITCH_RYUJINX, SWITCH_PEANUTS)
                "3ds" -> listOf(NONE, N3DS_SDMC)
                "ps2" -> listOf(NONE, PS2_MEMCARD)
                "psp" -> listOf(NONE, PSP_SAVEDATA)
                "ps3" -> listOf(NONE, PS3_SAVEDATA)
                "vita" -> listOf(NONE, VITA_FOLDER)
                "xbox360" -> listOf(NONE, XBOX360_CONTENT)
                "xbox" -> listOf(NONE, XBOX_UDATA)
                "n64" -> listOf(NONE, N64_GAMEDATA, SRAM_FILE)
                "dreamcast" -> listOf(NONE, DREAMCAST_VMU, SRAM_FILE)
                else -> listOf(NONE, SRAM_FILE)
            }
    }
}

enum class AdHocStateHandler(val token: String, val maxSlots: Int = 10) {
    NONE("none"),
    RETROARCH_STATE("retroarch_state"),
    DRASTIC_DSS("drastic_dss", maxSlots = -1),
    MELONDS_MLN("melonds_mln", maxSlots = 8),
    PIZZABOY_STATE("pizzaboy_state"),
    PPSSPP_PPST("ppsspp_ppst", maxSlots = 5),
    DUCKSTATION_SAV("duckstation_sav"),
    AZAHAR_CST("azahar_cst");

    fun toConfig(emulatorId: String, userPath: String?): StatePathConfig? {
        val pattern = slotPattern() ?: return null
        return StatePathConfig(
            emulatorId = emulatorId,
            defaultPaths = listOfNotNull(userPath?.takeIf { it.isNotBlank() }),
            slotPattern = pattern,
            maxSlots = maxSlots
        )
    }

    private fun slotPattern(): StateSlotPattern? = when (this) {
        NONE -> null
        RETROARCH_STATE -> StateSlotPattern.SuffixNumber(extension = "state", autoSlotSuffix = "auto")
        DRASTIC_DSS -> StateSlotPattern.NameAndSlot(separator = "_", extension = "dss")
        MELONDS_MLN -> StateSlotPattern.NameAndSlot(separator = ".", extension = "mln")
        PIZZABOY_STATE -> StateSlotPattern.NameAndSlot(separator = "_", extension = "state")
        PPSSPP_PPST -> StateSlotPattern.PpssppSerial
        DUCKSTATION_SAV -> StateSlotPattern.DuckStationSerial
        AZAHAR_CST -> StateSlotPattern.SerialAndSlot(separator = ".", extension = "cst", slotMinDigits = 2)
    }

    companion object {
        fun fromToken(token: String?): AdHocStateHandler? =
            token?.let { raw -> entries.firstOrNull { it.token.equals(raw, ignoreCase = true) } }

        fun optionsFor(platformSlug: String): List<AdHocStateHandler> =
            when (PlatformDefinitions.getCanonicalSlug(platformSlug)) {
                "nds" -> listOf(NONE, DRASTIC_DSS, MELONDS_MLN, RETROARCH_STATE)
                "gb", "gbc", "gba" -> listOf(NONE, PIZZABOY_STATE, RETROARCH_STATE)
                "psp" -> listOf(NONE, PPSSPP_PPST, RETROARCH_STATE)
                "psx" -> listOf(NONE, DUCKSTATION_SAV, RETROARCH_STATE)
                "3ds" -> listOf(NONE, AZAHAR_CST, RETROARCH_STATE)
                else -> listOf(NONE, RETROARCH_STATE)
            }
    }
}

object AdHocSyncProfiles {
    private val saves = ConcurrentHashMap<String, SavePathConfig>()
    private val saveHandlers = ConcurrentHashMap<String, AdHocSaveHandler>()
    private val states = ConcurrentHashMap<String, StatePathConfig>()

    fun saveConfig(emulatorId: String): SavePathConfig? = saves[emulatorId]

    fun stateConfig(emulatorId: String): StatePathConfig? = states[emulatorId]

    fun sigilLayout(emulatorId: String, platformSlug: String): String? {
        val handler = saveHandlers[emulatorId] ?: return null
        return handler.sigilLayout?.takeIf { handler in AdHocSaveHandler.optionsFor(platformSlug) }
    }

    fun emulatorIdForPackage(packageName: String): String? {
        val id = EmulatorRegistry.adHocIdFor(packageName)
        return id.takeIf { saves.containsKey(it) || states.containsKey(it) }
    }

    fun stateEmulatorIdForPackage(packageName: String): String? {
        val id = EmulatorRegistry.adHocIdFor(packageName)
        return id.takeIf { states.containsKey(it) }
    }

    fun publish(entity: EmulatorSaveConfigEntity) {
        val id = entity.emulatorId
        if (!EmulatorRegistry.isAdHocId(id)) {
            clear(id)
            return
        }
        val userSave = entity.savePathPattern.takeIf { entity.isUserOverride && it.isNotBlank() }
        val saveHandler = AdHocSaveHandler.fromToken(entity.saveHandler)
        val save = saveHandler?.toConfig(id, userSave)
        if (save == null || saveHandler == null) {
            saves.remove(id)
            saveHandlers.remove(id)
        } else {
            saves[id] = save
            saveHandlers[id] = saveHandler
        }
        val userState = entity.statePathPattern?.takeIf { entity.isUserStateOverride && it.isNotBlank() }
        val state = AdHocStateHandler.fromToken(entity.stateHandler)?.toConfig(id, userState)
        if (state == null) states.remove(id) else states[id] = state
    }

    fun publishAll(entities: List<EmulatorSaveConfigEntity>) {
        val ids = entities.mapTo(HashSet()) { it.emulatorId }
        saves.keys.retainAll(ids)
        saveHandlers.keys.retainAll(ids)
        states.keys.retainAll(ids)
        entities.forEach(::publish)
    }

    fun clear(emulatorId: String) {
        saves.remove(emulatorId)
        saveHandlers.remove(emulatorId)
        states.remove(emulatorId)
    }
}

private fun xboxUdataPath(emulatorId: String): String? {
    val pkg = EmulatorRegistry.adHocPackageName(emulatorId) ?: return null
    return "/data/data/$pkg/files/native/hdd/Partition1/UDATA"
}
