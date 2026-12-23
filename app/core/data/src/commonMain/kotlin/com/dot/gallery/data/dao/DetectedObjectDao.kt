/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.data.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import com.dot.gallery.data.entity.DetectedObjectEntity
import kotlinx.coroutines.flow.Flow

data class ObjectLabelSummary(
    val label: String,
    val photoCount: Int,
    val coverMediaId: Long,
)

@Dao
interface DetectedObjectDao {

    @Query("SELECT * FROM detected_objects")
    fun observeAll(): Flow<List<DetectedObjectEntity>>

    @Query(
        """
        SELECT label,
               COUNT(DISTINCT mediaId) AS photoCount,
               MAX(mediaId) AS coverMediaId
        FROM detected_objects
        GROUP BY label
        ORDER BY photoCount DESC, label ASC
        """
    )
    fun observeLabelSummaries(): Flow<List<ObjectLabelSummary>>

    @Query("SELECT DISTINCT mediaId FROM detected_objects WHERE label = :label")
    fun observeMediaIdsForLabel(label: String): Flow<List<Long>>

    @Query(
        """
        SELECT DISTINCT mediaId FROM detected_objects
        WHERE LOWER(label) LIKE '%' || LOWER(:query) || '%'
        """
    )
    suspend fun findMediaIdsMatchingLabel(query: String): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<DetectedObjectEntity>)

    @Query("DELETE FROM detected_objects WHERE mediaId = :mediaId")
    suspend fun deleteByMedia(mediaId: Long)

    @Query("DELETE FROM detected_objects")
    suspend fun clear()
}

