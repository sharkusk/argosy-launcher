package com.nendo.argosy.data.local.migrations

import androidx.sqlite.db.SupportSQLiteDatabase
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test

class Migration244To245Test {

    private fun statements(): List<String> {
        val captured = mutableListOf<String>()
        val db = mockk<SupportSQLiteDatabase>(relaxed = true)
        every { db.execSQL(any<String>()) } answers { captured += firstArg<String>() }
        Migration_244_245.migrate(db)
        return captured
    }

    @Test
    fun `save config gains handler tokens`() {
        assertEquals(
            listOf(
                "ALTER TABLE emulator_save_config ADD COLUMN saveHandler TEXT",
                "ALTER TABLE emulator_save_config ADD COLUMN stateHandler TEXT"
            ),
            statements()
        )
    }

    @Test
    fun `the migration is registered and ends the chain`() {
        assertEquals(Migration_244_245, MigrationRegistry.byKey(244, 245))
        MigrationRegistry.assertContiguous(245)
    }
}
