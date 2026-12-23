/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.core.smart

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.dot.gallery.app.notifications.BlurScanNotificationHelper
import com.dot.gallery.core.activeDataStore
import com.dot.gallery.core.logging.printWarn
import com.dot.gallery.data.InternalDatabase
import com.dot.gallery.data.entity.BlurScoreEntity
import com.dot.gallery.data.entity.MediaFeature
import com.dot.gallery.data.entity.MediaFeatureStateEntity
import com.dot.gallery.data.entity.MediaFeatureStatus
import com.dot.gallery.data.entity.SmartScanPhase
import com.dot.gallery.data.repository.MediaRepository
import com.dot.gallery.domain.model.UriMedia
import com.dot.gallery.domain.settings.DataStoreSettingsStore
import com.dot.gallery.domain.settings.SettingsKeys
import com.dot.gallery.domain.util.isEncrypted
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

object BlurSharpness {
    const val ANALYSIS_PX = 1024
    const val THRESHOLD = 0.05
    const val REVISION = "blur-v2"
    const val MIN_PIXELS = 1_000_000L
    const val MIN_MEAN_GRAY = 20.0

    suspend fun measure(context: Context, uri: Uri): Double? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            if (bounds.outWidth.toLong() * bounds.outHeight < MIN_PIXELS) return@runCatching null
            var sample = 1
            while (bounds.outWidth / sample > ANALYSIS_PX || bounds.outHeight / sample > ANALYSIS_PX) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
            }
            val bmp = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@runCatching null

            val w = bmp.width
            val h = bmp.height
            if (w < 8 || h < 8) return@runCatching null
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            bmp.recycle()

            val gray = FloatArray(w * h)
            for (i in pixels.indices) {
                val p = pixels[i]
                gray[i] = 0.299f * ((p shr 16) and 0xFF) + 0.587f * ((p shr 8) and 0xFF) + 0.114f * (p and 0xFF)
            }
            var sum = 0.0
            var sumSq = 0.0
            var count = 0
            for (y in 1 until h - 1) {
                val row = y * w
                for (x in 1 until w - 1) {
                    val i = row + x
                    val lap = 4f * gray[i] - gray[i - 1] - gray[i + 1] - gray[i - w] - gray[i + w]
                    sum += lap
                    sumSq += lap.toDouble() * lap
                    count++
                }
            }
            if (count == 0) return@runCatching null
            val mean = sum / count
            val lapVar = sumSq / count - mean * mean

            var grayMean = 0.0
            for (v in gray) grayMean += v
            grayMean /= gray.size
            if (grayMean < MIN_MEAN_GRAY) return@runCatching null
            var grayVar = 0.0
            for (v in gray) {
                val d = v - grayMean
                grayVar += d * d
            }
            grayVar /= gray.size
            lapVar / maxOf(grayVar, 1e-6)
        }.getOrNull()
    }
}

class BlurIndexPhaseProcessor @Inject constructor(
    repository: MediaRepository,
    database: InternalDatabase,
    private val appContext: Context,
) : MediaPhaseProcessor(repository, database) {

    private val settings by lazy { DataStoreSettingsStore(appContext.activeDataStore) }

    override val phase = SmartScanPhase.BLUR_INDEX
    override val revision: String = BlurSharpness.REVISION

    override suspend fun process(context: SmartScanPhaseContext): SmartScanPhaseResult {
        val enabled = settings.observe(SettingsKeys.blurIndexEnabled).first()
        if (!enabled) return SmartScanPhaseResult.Blocked("blur_off")

        val scanDao = database.getSmartScanDao()
        val blurDao = database.getBlurScoreDao()
        val now = System.currentTimeMillis()

        val pool = media().filter {
            it.mimeType.startsWith("image/") && it.duration == null && !it.isEncrypted
        }
        val poolIds = pool.mapTo(hashSetOf()) { it.id }

        val states = scanDao.getFeatureStates(MediaFeature.BLUR).associateBy { it.mediaId }
        val stored = blurDao.getAll().associateBy { it.mediaId }
        for (id in stored.keys.filterNot(poolIds::contains)) blurDao.delete(id)

        val pending = mutableListOf<MediaFeatureStateEntity>()
        val candidates = mutableListOf<UriMedia>()
        for (item in pool) {
            val decision = prepareFeatureWork(
                existing = states[item.id],
                mediaId = item.id,
                feature = MediaFeature.BLUR,
                sourceRevision = sourceRevision(item),
                resultRevision = revision,
                fullRefresh = context.fullRefresh,
                now = now,
                terminalOutputPresent = stored[item.id]?.resultRevision == revision,
            )
            decision.stateToPersist?.let(pending::add)
            if (decision.shouldProcess) candidates += item
        }
        if (pending.isNotEmpty()) scanDao.upsertFeatureStates(pending)

        var succeeded = 0
        var skipped = 0
        var failed = 0
        var blurryFoundInRun = 0
        progress(context, candidates.size, 0, 0, 0, 0)

        for ((index, item) in candidates.withIndex()) {
            currentCoroutineContext().ensureActive()
            if (!settings.observe(SettingsKeys.blurIndexEnabled).first()) {
                return SmartScanPhaseResult.Partial(
                    "blur_off",
                    SmartScanProgress(candidates.size, index, succeeded, skipped, failed),
                )
            }
            val owner = "${context.owner}:blur:${item.id}"
            val attemptAt = System.currentTimeMillis()
            if (scanDao.claimFeatureLease(
                    item.id,
                    MediaFeature.BLUR,
                    context.runId,
                    owner,
                    attemptAt,
                    attemptAt + ITEM_LEASE_MILLIS,
                ) != 1
            ) {
                skipped++
                progress(context, candidates.size, index + 1, succeeded, skipped, failed)
                continue
            }
            try {
                val score = BlurSharpness.measure(appContext, item.uri)
                if (score == null) {
                    scanDao.finishFeature(
                        item.id, MediaFeature.BLUR, owner, MediaFeatureStatus.SKIPPED,
                        revision, System.currentTimeMillis(), lastErrorCode = "blur_decode_unavailable",
                    )
                    skipped++
                } else {
                    blurDao.upsert(
                        BlurScoreEntity(
                            mediaId = item.id,
                            score = score,
                            resultRevision = revision,
                            analyzedAt = System.currentTimeMillis(),
                        )
                    )
                    if (score < BlurSharpness.THRESHOLD) blurryFoundInRun++
                    scanDao.finishFeature(
                        item.id, MediaFeature.BLUR, owner, MediaFeatureStatus.SUCCEEDED,
                        revision, System.currentTimeMillis(),
                    )
                    succeeded++
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                printWarn(
                    TAG,
                    "No se pudo medir una foto: $e",
                    mapOf("media" to item.id.toString(), "error" to e.toString()),
                )
                scanDao.finishFeature(
                    item.id, MediaFeature.BLUR, owner, MediaFeatureStatus.FAILED,
                    revision, System.currentTimeMillis(), lastErrorCode = "blur_failed",
                )
                failed++
            }
            progress(context, candidates.size, index + 1, succeeded, skipped, failed)
        }

        if (blurryFoundInRun > 0) {
            BlurScanNotificationHelper.notifyBlurryFound(appContext, blurryFoundInRun)
        }

        val summary = SmartScanProgress(candidates.size, candidates.size, succeeded, skipped, failed)
        return when {
            failed == candidates.size && candidates.isNotEmpty() ->
                SmartScanPhaseResult.Failed("blur_all_failed", retryable = true, progress = summary)
            failed > 0 -> SmartScanPhaseResult.Partial("blur_some_failed", summary)
            else -> SmartScanPhaseResult.Completed(summary)
        }
    }

    private companion object {
        const val TAG = "BlurIndex"
        const val ITEM_LEASE_MILLIS = 5 * 60 * 1000L
    }
}

