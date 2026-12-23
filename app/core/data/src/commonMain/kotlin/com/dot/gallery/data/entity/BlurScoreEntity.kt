/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.data.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * Sharpness of one library photo, measured by the BLUR_INDEX phase of the smart scan.
 *
 * [score] is the laplacian variance divided by the contrast of the photo (the same measure the
 * iOS app uses), so it can be compared across different photos: below 0.08 the photo counts as
 * blurred. [resultRevision] says which version of the measure produced the number, so a change in
 * the formula re-measures instead of trusting old values.
 */
@Entity(tableName = "blur_scores")
data class BlurScoreEntity(
    @PrimaryKey
    val mediaId: Long,
    @ColumnInfo(defaultValue = "0.0")
    val score: Double = 0.0,
    @ColumnInfo(defaultValue = "''")
    val resultRevision: String = "",
    @ColumnInfo(defaultValue = "0")
    val analyzedAt: Long = 0L,
)
