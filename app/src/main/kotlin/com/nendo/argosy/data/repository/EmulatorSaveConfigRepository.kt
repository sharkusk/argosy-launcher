package com.nendo.argosy.data.repository

import com.nendo.argosy.data.emulator.AdHocSaveHandler
import com.nendo.argosy.data.emulator.AdHocStateHandler
import com.nendo.argosy.data.emulator.AdHocSyncProfiles
import com.nendo.argosy.data.emulator.EmulatorRegistry
import com.nendo.argosy.data.emulator.SavePathConfig
import com.nendo.argosy.data.emulator.SavePathRegistry
import com.nendo.argosy.data.local.dao.EmulatorSaveConfigDao
import com.nendo.argosy.data.local.entity.EmulatorSaveConfigEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EmulatorSaveConfigRepository @Inject constructor(
    private val emulatorSaveConfigDao: EmulatorSaveConfigDao
) {
    private val adHocLoadMutex = Mutex()
    @Volatile
    private var adHocProfilesLoaded = false
    suspend fun getByEmulator(emulatorId: String): EmulatorSaveConfigEntity? =
        emulatorSaveConfigDao.getByEmulator(emulatorId)

    /**
     * The ROM's folder when [config]'s saves live beside the ROM: the user switched that on, or
     * the emulator saves there by default and the user has chosen no folder of their own.
     */
    suspend fun besideRomDir(config: SavePathConfig, platformSlug: String?, romPath: String?): String? {
        if (romPath == null || !savesBesideRom(config, platformSlug)) return null
        return File(romPath).parent
    }

    suspend fun savesBesideRom(config: SavePathConfig, platformSlug: String?): Boolean {
        if (emulatorSaveConfigDao.getByEmulator(config.emulatorId)?.savesBesideRom == true) return true
        return config.savesBesideRom &&
            (config.emulatorId == EmulatorRegistry.BUILTIN_ID ||
                storedUserSavePath(config.emulatorId, platformSlug) == null)
    }

    /**
     * The save path a user set for [emulatorId], falling back to one they set for a sibling
     * emulator on the same platform.
     *
     * Emulator selection already degrades from a per-game pin to the platform default, so a game
     * pinned to one 3DS build resolves happily while asking for its save path by exact id finds
     * nothing and silently takes the packaged default.
     *
     * Only builds forked from the same base are treated as siblings, matched on an id prefix.
     * Note what that does and does not mean: it groups `ppsspp` with `ppsspp_gold`, and `citra`
     * with `citra_mmj`, which are separate packages with separate data directories. The
     * justification is not a shared directory, it is that a user who pointed one build of an
     * emulator somewhere meant that place for that emulator, and forks are close enough that the
     * guess beats the packaged default. Unrelated emulators are not: borrowing across them points
     * a game at somewhere its emulator never writes.
     *
     * Returns null when no sibling has one, leaving the packaged default in charge.
     *
     * The fallback runs only for a genuine emulator id. A platform-qualified save-config id such
     * as `dolphin_wii` names a layout rather than an installed app, and feeding one to
     * sibling-family logic resolves it to the base emulator, which is how a GameCube override
     * became the Wii save base (#380). Siblings are other builds of the same emulator, never other
     * platforms of the same build.
     */
    suspend fun resolveUserSavePath(emulatorId: String, platformSlug: String?, emulatorPackage: String?): String? =
        storedUserSavePath(emulatorId, platformSlug)?.let { SavePathRegistry.pathForPackage(it, emulatorPackage) }

    private suspend fun storedUserSavePath(emulatorId: String, platformSlug: String?): String? {
        emulatorSaveConfigDao.getByEmulator(emulatorId)
            ?.takeIf { it.isUserOverride }
            ?.savePathPattern
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }

        if (EmulatorRegistry.getById(emulatorId) == null) return null

        val slug = platformSlug?.takeIf { it.isNotBlank() } ?: return null
        val base = EmulatorRegistry.familyBaseIdFor(emulatorId)
        val siblings = EmulatorRegistry.getForPlatform(slug)
            .map { it.id }
            .filter { it != emulatorId && EmulatorRegistry.familyBaseIdFor(it) == base }
            .toSet()
        if (siblings.isEmpty()) return null

        return emulatorSaveConfigDao.getAll()
            .firstOrNull {
                it.emulatorId in siblings && it.isUserOverride && it.savePathPattern.isNotBlank()
            }
            ?.savePathPattern
    }

    /**
     * The packaged folder Argosy settled on for [emulatorId] when no user choice exists. Written
     * once by [setEvaluatedSavePath] and cleared only by [resetSavePath], so the answer holds
     * across sessions instead of following whichever folder happens to be readable today.
     */
    suspend fun resolveEvaluatedSavePath(emulatorId: String, emulatorPackage: String?): String? =
        emulatorSaveConfigDao.getByEmulator(emulatorId)
            ?.takeIf { it.isAutoDetected && !it.isUserOverride }
            ?.savePathPattern
            ?.takeIf { it.isNotBlank() }
            ?.let { SavePathRegistry.pathForPackage(it, emulatorPackage) }

    /**
     * The base folder every save-path consumer should use: the user's choice first, then the
     * evaluated default, each moved to [emulatorPackage]'s own data folder when it names another
     * build of the same emulator. Null means the packaged candidates still decide.
     */
    suspend fun resolveEffectiveSavePath(emulatorId: String, platformSlug: String?, emulatorPackage: String?): String? =
        resolveUserSavePath(emulatorId, platformSlug, emulatorPackage)
            ?: resolveEvaluatedSavePath(emulatorId, emulatorPackage)

    suspend fun setEvaluatedSavePath(emulatorId: String, path: String) {
        val existing = emulatorSaveConfigDao.getByEmulator(emulatorId)
        if (existing?.isUserOverride == true) return
        val base = existing ?: EmulatorSaveConfigEntity(
            emulatorId = emulatorId,
            savePathPattern = path,
            isAutoDetected = true
        )
        store(
            base.copy(
                savePathPattern = path,
                isAutoDetected = true,
                isUserOverride = false,
                lastVerifiedAt = Instant.now()
            )
        )
    }

    suspend fun getAll(): List<EmulatorSaveConfigEntity> =
        emulatorSaveConfigDao.getAll()

    suspend fun setSavePath(emulatorId: String, path: String) {
        val existing = emulatorSaveConfigDao.getByEmulator(emulatorId)
        val base = existing ?: EmulatorSaveConfigEntity(
            emulatorId = emulatorId,
            savePathPattern = path,
            isAutoDetected = false
        )
        store(
            base.copy(
                savePathPattern = path,
                isAutoDetected = false,
                isUserOverride = true,
                lastVerifiedAt = Instant.now()
            )
        )
    }

    suspend fun setSavesBesideRom(emulatorId: String, enabled: Boolean) {
        val existing = emulatorSaveConfigDao.getByEmulator(emulatorId)
        val base = existing ?: EmulatorSaveConfigEntity(
            emulatorId = emulatorId,
            savePathPattern = "",
            isAutoDetected = true
        )
        store(
            base.copy(
                savesBesideRom = enabled,
                lastVerifiedAt = Instant.now()
            )
        )
    }

    suspend fun resetSavePath(emulatorId: String) {
        val existing = emulatorSaveConfigDao.getByEmulator(emulatorId) ?: return
        val keepsRow = (existing.isUserStateOverride && existing.statePathPattern != null) ||
            existing.saveHandler != null ||
            existing.stateHandler != null
        if (keepsRow) {
            store(
                existing.copy(
                    savePathPattern = "",
                    isAutoDetected = true,
                    isUserOverride = false
                )
            )
        } else {
            remove(emulatorId)
        }
    }

    suspend fun setStatePath(emulatorId: String, path: String) {
        val existing = emulatorSaveConfigDao.getByEmulator(emulatorId)
        val base = existing ?: EmulatorSaveConfigEntity(
            emulatorId = emulatorId,
            savePathPattern = "",
            isAutoDetected = true
        )
        store(
            base.copy(
                statePathPattern = path,
                isUserStateOverride = true,
                lastVerifiedAt = Instant.now()
            )
        )
    }

    suspend fun resetStatePath(emulatorId: String) {
        val existing = emulatorSaveConfigDao.getByEmulator(emulatorId) ?: return
        val keepsRow = existing.savePathPattern.isNotEmpty() ||
            existing.saveHandler != null ||
            existing.stateHandler != null
        if (keepsRow) {
            store(
                existing.copy(
                    statePathPattern = null,
                    isUserStateOverride = false
                )
            )
        } else {
            remove(emulatorId)
        }
    }

    suspend fun setMemcardPath(emulatorId: String, cardPath: String) {
        val existing = emulatorSaveConfigDao.getByEmulator(emulatorId)
        val base = existing ?: EmulatorSaveConfigEntity(
            emulatorId = emulatorId,
            savePathPattern = "",
            isAutoDetected = true
        )
        store(
            base.copy(
                selectedMemcardPath = cardPath,
                lastVerifiedAt = Instant.now()
            )
        )
    }

    suspend fun clearMemcardPath(emulatorId: String) {
        val existing = emulatorSaveConfigDao.getByEmulator(emulatorId) ?: return
        val hasOtherState = existing.isUserOverride ||
            existing.savePathPattern.isNotEmpty() ||
            existing.isUserStateOverride ||
            existing.statePathPattern != null ||
            existing.saveHandler != null ||
            existing.stateHandler != null
        if (hasOtherState) {
            store(existing.copy(selectedMemcardPath = null))
        } else {
            remove(emulatorId)
        }
    }

    suspend fun setSaveHandler(emulatorId: String, token: String) {
        val handler = AdHocSaveHandler.fromToken(token) ?: return
        val existing = emulatorSaveConfigDao.getByEmulator(emulatorId)
        val base = existing ?: EmulatorSaveConfigEntity(
            emulatorId = emulatorId,
            savePathPattern = "",
            isAutoDetected = true
        )
        val persisted = handler.token.takeUnless { handler == AdHocSaveHandler.NONE }
        store(base.copy(saveHandler = persisted))
    }

    suspend fun setStateHandler(emulatorId: String, token: String) {
        val handler = AdHocStateHandler.fromToken(token) ?: return
        val existing = emulatorSaveConfigDao.getByEmulator(emulatorId)
        val base = existing ?: EmulatorSaveConfigEntity(
            emulatorId = emulatorId,
            savePathPattern = "",
            isAutoDetected = true
        )
        val persisted = handler.token.takeUnless { handler == AdHocStateHandler.NONE }
        store(base.copy(stateHandler = persisted))
    }

    suspend fun ensureAdHocProfilesLoaded() {
        if (adHocProfilesLoaded) return
        reloadAdHocProfiles()
    }

    suspend fun reloadAdHocProfiles() {
        adHocLoadMutex.withLock {
            AdHocSyncProfiles.publishAll(emulatorSaveConfigDao.getAll())
            adHocProfilesLoaded = true
        }
    }

    private suspend fun store(entity: EmulatorSaveConfigEntity) {
        emulatorSaveConfigDao.upsert(entity)
        AdHocSyncProfiles.publish(entity)
    }

    private suspend fun remove(emulatorId: String) {
        emulatorSaveConfigDao.delete(emulatorId)
        AdHocSyncProfiles.clear(emulatorId)
    }
}
