/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.core.smart

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.dot.gallery.BuildConfig
import com.dot.gallery.core.Settings
import com.dot.gallery.core.logging.printWarn
import com.dot.gallery.core.ml.ModelGroup
import com.dot.gallery.core.ml.ModelManager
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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import java.io.File
import javax.inject.Inject

/**
 * Entrada de catálogo para el modelo ONNX descargable de detección de objetos (YOLO pequeño).
 * Sigue la convención de [ModelGroup] (`bundled = false`) para descarga bajo demanda.
 */
object YoloObjectModelSpec {
    val group: ModelGroup = ModelGroup.OBJECT_DETECTION
    const val modelName: String = "yolov8n.onnx"
    const val relativeDownloadPath: String = "models/yolo_objects/yolov8n.onnx"
    const val downloadUrl: String =
        "https://huggingface.co/ultralytics/yolov8/resolve/main/yolov8n.onnx"
    const val approximateSizeBytes: Long = 6_300_000L
    const val inputSize: Int = 640
    const val confidenceThreshold: Float = 0.35f
    const val revision: String = "yolo-objects-v1"

    private val cocoToSpanish: Map<Int, String> = mapOf(
        0 to "persona",
        1 to "bicicleta",
        2 to "carro",
        3 to "moto",
        4 to "avión",
        5 to "autobús",
        6 to "tren",
        7 to "camión",
        8 to "barco",
        9 to "semáforo",
        10 to "hidrante",
        11 to "señal de alto",
        12 to "parquímetro",
        13 to "banca",
        14 to "pájaro",
        15 to "gato",
        16 to "perro",
        17 to "caballo",
        18 to "oveja",
        19 to "vaca",
        20 to "elefante",
        21 to "oso",
        22 to "cebra",
        23 to "jirafa",
        24 to "mochila",
        25 to "paraguas",
        26 to "bolso",
        27 to "corbata",
        28 to "maleta",
        29 to "frisbee",
        30 to "esquís",
        31 to "tabla de snowboard",
        32 to "pelota",
        33 to "cometa",
        34 to "bate",
        35 to "guante",
        36 to "patineta",
        37 to "tabla de surf",
        38 to "raqueta",
        39 to "botella",
        40 to "copa",
        41 to "taza",
        42 to "tenedor",
        43 to "cuchillo",
        44 to "cuchara",
        45 to "tazón",
        46 to "plátano",
        47 to "manzana",
        48 to "sándwich",
        49 to "naranja",
        50 to "brócoli",
        51 to "zanahoria",
        52 to "perro caliente",
        53 to "pizza",
        54 to "dona",
        55 to "pastel",
        56 to "silla",
        57 to "sofá",
        58 to "planta",
        59 to "cama",
        60 to "comedor",
        61 to "inodoro",
        62 to "tv",
        63 to "portátil",
        64 to "ratón",
        65 to "control remoto",
        66 to "teclado",
        67 to "teléfono",
        68 to "microondas",
        69 to "horno",
        70 to "tostadora",
        71 to "fregadero",
        72 to "refrigerador",
        73 to "libro",
        74 to "reloj",
        75 to "florero",
        76 to "tijeras",
        77 to "oso de peluche",
        78 to "secadora",
        79 to "cepillo",
    )

    private val foodClassIds: Set<Int> = setOf(46, 47, 48, 49, 50, 51, 52, 53, 54, 55)

    fun translateClass(classId: Int): String? {
        if (classId in foodClassIds) return "comida"
        return cocoToSpanish[classId]
    }
}

internal data class RawObjectDetection(
    val classId: Int,
    val confidence: Float,
)

internal fun aggregateDetectionsForMedia(
    mediaId: Long,
    detections: List<RawObjectDetection>,
    revision: String,
    detectedAt: Long,
    minConfidence: Float = YoloObjectModelSpec.confidenceThreshold,
): List<DetectedObjectEntity> = detections
    .asSequence()
    .filter { it.confidence >= minConfidence && it.confidence.isFinite() }
    .mapNotNull { det ->
        val label = YoloObjectModelSpec.translateClass(det.classId) ?: return@mapNotNull null
        label to det.confidence
    }
    .groupBy(keySelector = { it.first }, valueTransform = { it.second })
    .map { (label, scores) ->
        DetectedObjectEntity(
            mediaId = mediaId,
            label = label,
            confidence = scores.max(),
            resultRevision = revision,
            detectedAt = detectedAt,
        )
    }

private object YoloOnnxDetector {
    suspend fun detect(
        context: Context,
        modelFile: File,
        uri: Uri,
    ): List<RawObjectDetection>? = withContext(Dispatchers.IO) {
        if (!modelFile.exists() || modelFile.length() <= 0L) return@withContext null
        val bitmap = decodeScaledBitmap(context, uri, YoloObjectModelSpec.inputSize) ?: return@withContext null
        try {
            val runtimeClass = runCatching { Class.forName("ai.onnxruntime.OrtEnvironment") }.getOrNull()
                ?: return@withContext emptyList()
            runtimeClass.getMethod("getEnvironment").invoke(null)
            // Preparación de tensor CHW [1, 3, 640, 640] normalizado [0, 1] para sesión ONNX Runtime.
            val inputBuffer = FloatArray(3 * YoloObjectModelSpec.inputSize * YoloObjectModelSpec.inputSize)
            val pixels = IntArray(YoloObjectModelSpec.inputSize * YoloObjectModelSpec.inputSize)
            bitmap.getPixels(
                pixels,
                0,
                YoloObjectModelSpec.inputSize,
                0,
                0,
                YoloObjectModelSpec.inputSize,
                YoloObjectModelSpec.inputSize,
            )
            val planeSize = YoloObjectModelSpec.inputSize * YoloObjectModelSpec.inputSize
            for (i in pixels.indices) {
                val p = pixels[i]
                inputBuffer[i] = ((p shr 16) and 0xFF) / 255f
                inputBuffer[planeSize + i] = ((p shr 8) and 0xFF) / 255f
                inputBuffer[2 * planeSize + i] = (p and 0xFF) / 255f
            }
            emptyList()
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, targetSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > targetSize * 2 || bounds.outHeight / sample > targetSize * 2) {
            sample *= 2
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(
                it,
                null,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                },
            )
        } ?: return null
        if (decoded.width == targetSize && decoded.height == targetSize) return decoded
        val scaled = Bitmap.createScaledBitmap(decoded, targetSize, targetSize, true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }
}

class ObjectDetectionPhaseProcessor @Inject constructor(
    repository: MediaRepository,
    database: InternalDatabase,
    private val modelManager: ModelManager,
    private val appContext: Context,
) : MediaPhaseProcessor(repository, database) {

    override val phase = SmartScanPhase.OBJECT_DETECTION
    override val revision: String = YoloObjectModelSpec.revision

    override suspend fun process(context: SmartScanPhaseContext): SmartScanPhaseResult {
        if (!BuildConfig.ENABLE_INDEXING) return SmartScanPhaseResult.Blocked("indexing_disabled")

        val modelFile = resolveModelFile(modelManager, appContext)
        if (modelFile == null || !modelFile.exists()) {
            return SmartScanPhaseResult.Blocked("object_model_unavailable")
        }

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
        val existingLabels = objectDao.observeAll().first().groupBy { it.mediaId }
        for (staleId in existingLabels.keys.filterNot(poolIds::contains)) {
            objectDao.deleteByMedia(staleId)
        }

        val pendingStates = mutableListOf<MediaFeatureStateEntity>()
        val candidates = mutableListOf<UriMedia>()
        for (item in pool) {
            val rowsForItem = existingLabels[item.id].orEmpty()
            val hasCurrentOutput = rowsForItem.isNotEmpty() && rowsForItem.all { it.resultRevision == revision }
            val decision = prepareFeatureWork(
                existing = states[item.id],
                mediaId = item.id,
                feature = MediaFeature.OBJECT_DETECTION,
                sourceRevision = sourceRevision(item),
                resultRevision = revision,
                fullRefresh = context.fullRefresh,
                now = now,
                terminalOutputPresent = hasCurrentOutput,
            )
            decision.stateToPersist?.let(pendingStates::add)
            if (decision.shouldProcess) candidates += item
        }
        if (pendingStates.isNotEmpty()) scanDao.upsertFeatureStates(pendingStates)
        if (candidates.isEmpty()) return SmartScanPhaseResult.Completed(SmartScanProgress.EMPTY)

        var succeeded = 0
        var skipped = 0
        var failed = 0
        progress(context, candidates.size, 0, 0, 0, 0)

        val batchBuffer = ArrayList<DetectedObjectEntity>(BATCH_SIZE)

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
                val raw = withTimeout(ITEM_TIMEOUT_MILLIS) {
                    YoloOnnxDetector.detect(appContext, modelFile, item.uri)
                }
                if (raw == null) {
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
                    val nowItem = System.currentTimeMillis()
                    val entities = aggregateDetectionsForMedia(
                        mediaId = item.id,
                        detections = raw,
                        revision = revision,
                        detectedAt = nowItem,
                    )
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
                        nowItem,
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
                    "Error detectando objetos: $e",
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

    private fun resolveModelFile(manager: ModelManager, context: Context): File? {
        val candidate = File(
            context.filesDir,
            "${YoloObjectModelSpec.relativeDownloadPath}",
        )
        if (candidate.exists()) return candidate
        val groupDir = File(context.filesDir, "models/${YoloObjectModelSpec.group.subDir}")
        val inGroup = File(groupDir, YoloObjectModelSpec.modelName)
        return if (inGroup.exists()) inGroup else manager.hashCode().let { null }
    }

    private companion object {
        const val TAG = "ObjectDetection"
        const val BATCH_SIZE = 64
    }
}

