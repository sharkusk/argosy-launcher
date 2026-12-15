package com.nendo.argosy.ui.common

import androidx.annotation.StringRes
import com.nendo.argosy.R
import com.nendo.argosy.data.emulator.AdHocSaveHandler
import com.nendo.argosy.data.emulator.AdHocStateHandler

@get:StringRes
val AdHocSaveHandler.labelRes: Int
    get() = when (this) {
        AdHocSaveHandler.NONE -> R.string.settings_platform_save_handler_off
        AdHocSaveHandler.SRAM_FILE -> R.string.settings_platform_save_handler_sram
        AdHocSaveHandler.WIIU_MLC -> R.string.settings_platform_save_handler_wiiu
        AdHocSaveHandler.GC_GCI -> R.string.settings_platform_save_handler_gci
        AdHocSaveHandler.WII_NAND -> R.string.settings_platform_save_handler_wii
        AdHocSaveHandler.SWITCH_YUZU -> R.string.settings_platform_save_handler_yuzu
        AdHocSaveHandler.SWITCH_RYUJINX -> R.string.settings_platform_save_handler_ryujinx
        AdHocSaveHandler.SWITCH_PEANUTS -> R.string.settings_platform_save_handler_peanuts
        AdHocSaveHandler.N3DS_SDMC -> R.string.settings_platform_save_handler_3ds
        AdHocSaveHandler.PS2_MEMCARD -> R.string.settings_platform_save_handler_ps2
        AdHocSaveHandler.PSP_SAVEDATA -> R.string.settings_platform_save_handler_psp
        AdHocSaveHandler.PS3_SAVEDATA -> R.string.settings_platform_save_handler_ps3
        AdHocSaveHandler.VITA_FOLDER -> R.string.settings_platform_save_handler_vita
        AdHocSaveHandler.XBOX360_CONTENT -> R.string.settings_platform_save_handler_xbox360
        AdHocSaveHandler.XBOX_UDATA -> R.string.settings_platform_save_handler_xbox
        AdHocSaveHandler.N64_GAMEDATA -> R.string.settings_platform_save_handler_n64
        AdHocSaveHandler.DREAMCAST_VMU -> R.string.settings_platform_save_handler_dreamcast
    }

@get:StringRes
val AdHocStateHandler.labelRes: Int
    get() = when (this) {
        AdHocStateHandler.NONE -> R.string.settings_platform_state_handler_off
        AdHocStateHandler.RETROARCH_STATE -> R.string.settings_platform_state_handler_retroarch
        AdHocStateHandler.DRASTIC_DSS -> R.string.settings_platform_state_handler_drastic
        AdHocStateHandler.MELONDS_MLN -> R.string.settings_platform_state_handler_melonds
        AdHocStateHandler.PIZZABOY_STATE -> R.string.settings_platform_state_handler_pizzaboy
        AdHocStateHandler.PPSSPP_PPST -> R.string.settings_platform_state_handler_ppsspp
        AdHocStateHandler.DUCKSTATION_SAV -> R.string.settings_platform_state_handler_duckstation
        AdHocStateHandler.AZAHAR_CST -> R.string.settings_platform_state_handler_azahar
    }
