/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.data.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.async.executeSQL

/**
 * Adds `detected_objects`, the table behind the Objects scan phase and its screen.
 *
 * Written by hand, not as an AutoMigration: the exported schema for version 61 was never
 * committed (the propuesta build that created it did not save it), so Room has no `61.json`
 * to diff against. The statement below is the exact DDL Room derives from
 * [com.dot.gallery.data.entity.DetectedObjectEntity].
 */
val MIGRATION_61_62 = object : Migration(61, 62) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.executeSQL(
            """
            CREATE TABLE IF NOT EXISTS `detected_objects` (
                `mediaId` INTEGER NOT NULL,
                `label` TEXT NOT NULL,
                `confidence` REAL NOT NULL DEFAULT 0.0,
                `resultRevision` TEXT NOT NULL DEFAULT '',
                `detectedAt` INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY(`mediaId`, `label`)
            )
            """.trimIndent()
        )
        connection.executeSQL(
            "CREATE INDEX IF NOT EXISTS `index_detected_objects_label` " +
                "ON `detected_objects` (`label`)"
        )
        connection.executeSQL(
            "CREATE INDEX IF NOT EXISTS `index_detected_objects_mediaId` " +
                "ON `detected_objects` (`mediaId`)"
        )
    }
}
