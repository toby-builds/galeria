/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.core.smart

import android.content.Context
import com.github.panpf.sketch.asBitmapOrNull
import com.github.panpf.sketch.request.ImageRequest
import com.github.panpf.sketch.sketch
import com.dot.gallery.BuildConfig
import com.dot.gallery.app.presentation.search.helpers.SearchHelper
import com.dot.gallery.core.Settings
import com.dot.gallery.core.logging.printWarn
import com.dot.gallery.data.InternalDatabase
import com.dot.gallery.data.entity.DetectedObjectEntity
import com.dot.gallery.data.entity.MediaFeature
import com.dot.gallery.data.entity.MediaFeatureStateEntity
import com.dot.gallery.data.entity.MediaFeatureStatus
import com.dot.gallery.data.entity.SmartScanPhase
import com.dot.gallery.data.repository.MediaRepository
import com.dot.gallery.domain.model.UriMedia
import com.dot.gallery.domain.util.isEncrypted
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import javax.inject.Inject
import kotlin.math.sqrt

object ClipObjectLabels {
    val labels: List<String> = listOf(
        "perro",
        "gato",
        "comida",
        "carro",
        "persona",
        "bicicleta",
        "moto",
        "avion",
        "flor",
        "arbol",
        "edificio",
        "pantalla",
        "ropa",
    )

    const val THRESHOLD: Float = 0.22f
    const val MAX_PER_MEDIA: Int = 3
    const val REVISION: String = "clip-objects-v1"
}

internal fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
    if (a.isEmpty() || a.size != b.size) return 0f
    var dot = 0.0
    var normA = 0.0
    var normB = 0.0
    for (i in a.indices) {
        val va = a[i].toDouble()
        val vb = b[i].toDouble()
        dot += va * vb
        normA += va * va
        normB += vb * vb
    }
    val denom = sqrt(normA) * sqrt(normB)
    return if (denom <= 1e-12) 0f else (dot / denom).toFloat()
}

internal fun rankObjectDetections(
    mediaId: Long,
    labelScores: Map<String, Float>,
    revision: String,
    detectedAt: Long,
    threshold: Float = ClipObjectLabels.THRESHOLD,
    maxPerMedia: Int = ClipObjectLabels.MAX_PER_MEDIA,
): List<DetectedObjectEntity> = labelScores.entries
    .asSequence()
    .filter { it.value.isFinite() && it.value >= threshold }
    .sortedByDescending { it.value }
    .take(maxPerMedia)
    .map { (label, score) ->
        DetectedObjectEntity(
            mediaId = mediaId,
            label = label,
            confidence = score.coerceIn(0f, 1f),
            resultRevision = revision,
            detectedAt = detectedAt,
        )
    }
    .toList()

class ObjectDetectionPhaseProcessor @Inject constructor(
    repository: MediaRepository,
    database: InternalDatabase,
    private val searchHelper: SearchHelper,
    private val appContext: Context,
) : MediaPhaseProcessor(repository, database) {

    override val phase = SmartScanPhase.OBJECT_DETECTION
    override val revision: String = ClipObjectLabels.REVISION

    override suspend fun process(context: SmartScanPhaseContext): SmartScanPhaseResult {
        if (!BuildConfig.ENABLE_INDEXING) return SmartScanPhaseResult.Blocked("indexing_disabled")
        if (!searchHelper.isAvailable) return SmartScanPhaseResult.Blocked("clip_model_unavailable")

        val scanDao = database.getSmartScanDao()
        val objectDao = database.getDetectedObjectDao()
        val now = System.currentTimeMillis()
        val indexableProviders = Settings.SmartFeatures.indexOnDeviceProviders(appContext).first()

        val pool = media().filter {
            it.mimeType.startsWith("image/") &&
                it.duration == null &&
                !it.isEncrypted &&
                cloudIndexingAllowed(it.uri.toString(), indexableProviders)
        }
        val poolIds = pool.mapTo(hashSetOf()) { it.id }

        val states = scanDao.getFeatureStates(MediaFeature.OBJECT_DETECTION).associateBy { it.mediaId }
        val existingRows = objectDao.observeAll().first().groupBy { it.mediaId }
        for (staleId in existingRows.keys.filterNot(poolIds::contains)) {
            objectDao.deleteByMedia(staleId)
        }

        val pendingStates = mutableListOf<MediaFeatureStateEntity>()
        val candidates = mutableListOf<UriMedia>()
        for (item in pool) {
            val rows = existingRows[item.id].orEmpty()
            val hasCurrent = rows.isNotEmpty() && rows.all { it.resultRevision == revision }
            val decision = prepareFeatureWork(
                existing = states[item.id],
                mediaId = item.id,
                feature = MediaFeature.OBJECT_DETECTION,
                sourceRevision = sourceRevision(item),
                resultRevision = revision,
                fullRefresh = context.fullRefresh,
                now = now,
                terminalOutputPresent = hasCurrent,
            )
            decision.stateToPersist?.let(pendingStates::add)
            if (decision.shouldProcess) candidates += item
        }
        if (pendingStates.isNotEmpty()) scanDao.upsertFeatureStates(pendingStates)
        if (candidates.isEmpty()) return SmartScanPhaseResult.Completed(SmartScanProgress.EMPTY)

        val labelEmbeddings = buildLabelEmbeddings()
        if (labelEmbeddings.isEmpty()) return SmartScanPhaseResult.Blocked("clip_text_unavailable")

        var succeeded = 0
        var skipped = 0
        var failed = 0
        progress(context, candidates.size, 0, 0, 0, 0)

        val batchBuffer = ArrayList<DetectedObjectEntity>(BATCH_SIZE)

        searchHelper.setupVisionSession().use { visionSession ->
            val inputSize = visionSession.model.visualSearchInputSize
            for ((index, item) in candidates.withIndex()) {
                currentCoroutineContext().ensureActive()
                val owner = "${context.owner}:objects:${item.id}"
                val attemptAt = System.currentTimeMillis()
                if (scanDao.claimFeatureLease(
                        item.id,
                        MediaFeature.OBJECT_DETECTION,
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
                    val entities = withTimeout(ITEM_TIMEOUT_MILLIS) {
                        val request = ImageRequest(appContext, item.uri.toString()) {
                            size(inputSize, inputSize)
                        }
                        val bitmap = appContext.sketch.execute(request).image?.asBitmapOrNull()
                            ?: return@withTimeout null
                        val imageEmbedding = try {
                            searchHelper.getImageEmbedding(visionSession, bitmap)
                        } finally {
                            bitmap.recycle()
                        }
                        val scores = labelEmbeddings.mapValues { (_, textVec) ->
                            cosineSimilarity(imageEmbedding, textVec)
                        }
                        rankObjectDetections(
                            mediaId = item.id,
                            labelScores = scores,
                            revision = revision,
                            detectedAt = System.currentTimeMillis(),
                        )
                    }

                    if (entities == null) {
                        scanDao.finishFeature(
                            item.id,
                            MediaFeature.OBJECT_DETECTION,
                            owner,
                            MediaFeatureStatus.SKIPPED,
                            revision,
                            System.currentTimeMillis(),
                            lastErrorCode = "object_decode_unavailable",
                        )
                        skipped++
                    } else {
                        objectDao.deleteByMedia(item.id)
                        batchBuffer.addAll(entities)
                        if (batchBuffer.size >= BATCH_SIZE) {
                            objectDao.upsertAll(batchBuffer.toList())
                            batchBuffer.clear()
                        }
                        scanDao.finishFeature(
                            item.id,
                            MediaFeature.OBJECT_DETECTION,
                            owner,
                            MediaFeatureStatus.SUCCEEDED,
                            revision,
                            System.currentTimeMillis(),
                        )
                        succeeded++
                    }
                } catch (e: CancellationException) {
                    if (e !is TimeoutCancellationException) throw e
                    scanDao.finishFeature(
                        item.id,
                        MediaFeature.OBJECT_DETECTION,
                        owner,
                        MediaFeatureStatus.FAILED,
                        revision,
                        System.currentTimeMillis(),
                        nextRetryAt = System.currentTimeMillis() + RETRY_DELAY_MILLIS,
                        lastErrorCode = "object_timeout",
                    )
                    failed++
                } catch (e: Exception) {
                    printWarn(
                        TAG,
                        "Error clasificando objetos con CLIP: $e",
                        mapOf("media" to item.id.toString(), "error" to e.toString()),
                    )
                    scanDao.finishFeature(
                        item.id,
                        MediaFeature.OBJECT_DETECTION,
                        owner,
                        MediaFeatureStatus.FAILED,
                        revision,
                        System.currentTimeMillis(),
                        nextRetryAt = System.currentTimeMillis() + RETRY_DELAY_MILLIS,
                        lastErrorCode = "object_detection_failed",
                    )
                    failed++
                }

                progress(context, candidates.size, index + 1, succeeded, skipped, failed)
                yield()
            }
        }

        if (batchBuffer.isNotEmpty()) {
            objectDao.upsertAll(batchBuffer.toList())
            batchBuffer.clear()
        }

        val summary = SmartScanProgress(candidates.size, candidates.size, succeeded, skipped, failed)
        return when {
            failed == candidates.size && candidates.isNotEmpty() ->
                SmartScanPhaseResult.Failed("object_detection_failed", retryable = true, summary)
            failed > 0 -> SmartScanPhaseResult.Partial("object_detection_partially_failed", summary)
            else -> SmartScanPhaseResult.Completed(summary)
        }
    }

    private suspend fun buildLabelEmbeddings(): Map<String, FloatArray> =
        runCatching {
            searchHelper.setupTextSession().use { textSession ->
                ClipObjectLabels.labels.associateWith { label ->
                    searchHelper.getTextEmbedding(textSession, "a photo of $label")
                }
            }
        }.getOrElse { emptyMap() }

    private companion object {
        const val TAG = "ObjectDetectionClip"
        const val BATCH_SIZE = 64
    }
}

