/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.data.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import com.dot.gallery.data.entity.BlurScoreEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BlurScoreDao {

    @Query("SELECT * FROM blur_scores")
    fun observeAll(): Flow<List<BlurScoreEntity>>

    @Query("SELECT * FROM blur_scores WHERE mediaId = :mediaId")
    suspend fun get(mediaId: Long): BlurScoreEntity?

    @Query("SELECT * FROM blur_scores")
    suspend fun getAll(): List<BlurScoreEntity>

    @Query("SELECT COUNT(*) FROM blur_scores")
    suspend fun count(): Int

    @Upsert
    suspend fun upsert(score: BlurScoreEntity)

    @Query("DELETE FROM blur_scores WHERE mediaId = :mediaId")
    suspend fun delete(mediaId: Long)

    @Query("DELETE FROM blur_scores")
    suspend fun clear()
}
