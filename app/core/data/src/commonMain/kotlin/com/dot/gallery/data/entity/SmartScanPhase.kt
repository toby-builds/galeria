/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.data.entity

enum class SmartScanPhase(val storedValue: String) {
    SOURCE_SYNC("source_sync"),
    METADATA("metadata"),
    SEARCH_INDEX("search_index"),
    CATEGORY_CLASSIFICATION("category_classification"),
    FACE_INDEX("face_index"),
    FACE_CLUSTER("face_cluster"),
    OCR_INDEX("ocr_index"),
    BLUR_INDEX("blur_index"),
    OBJECT_DETECTION("object_detection"),
}

