/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.data.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index

@Entity(
    tableName = "detected_objects",
    primaryKeys = ["mediaId", "label"],
    indices = [
        Index(value = ["label"]),
        Index(value = ["mediaId"]),
    ],
)
data class DetectedObjectEntity(
    val mediaId: Long,
    val label: String,
    @ColumnInfo(defaultValue = "0.0")
    val confidence: Float = 0f,
    @ColumnInfo(defaultValue = "''")
    val resultRevision: String = "",
    @ColumnInfo(defaultValue = "0")
    val detectedAt: Long = 0L,
)

