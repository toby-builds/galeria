/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */
package com.dot.gallery.domain.util

import com.dot.gallery.domain.model.Album

/**
 * Folder names as they should read in the app. The phone names its folders in English
 * ("DCIM", "Screenshots", "Pictures"), so albums built from them get a Spanish name here
 * instead of showing the raw folder. The album's identity (id, relative path) never changes.
 */
object AlbumDisplayName {

    private val KNOWN = mapOf(
        "camera" to "Cámara",
        "dcim" to "Cámara",
        "screenshots" to "Capturas",
        "screenshot" to "Capturas",
        "screen recordings" to "Grabaciones",
        "screen recording" to "Grabaciones",
        "screen record" to "Grabaciones",
        "screenrecorder" to "Grabaciones",
        "recordings" to "Grabaciones",
        "pictures" to "Imágenes",
        "picture" to "Imágenes",
        "images" to "Imágenes",
        "image" to "Imágenes",
        "photos" to "Fotos",
        "photo" to "Fotos",
        "downloads" to "Descargas",
        "download" to "Descargas",
        "movies" to "Vídeos",
        "movie" to "Vídeos",
        "videos" to "Vídeos",
        "video" to "Vídeos",
        "bluetooth" to "Bluetooth",
        "whatsapp images" to "WhatsApp",
        "whatsapp video" to "WhatsApp",
        "telegram" to "Telegram",
        "instagram" to "Instagram",
        "restored" to "Restauradas",
        "recent" to "Recientes",
        "panoramas" to "Panorámicas",
        "raw" to "RAW",
    )

    fun of(label: String): String {
        val clean = label.trim()
        return KNOWN[clean.lowercase()] ?: clean
    }
}

/** The album's name for the screen: a Spanish name for the phone's own folders. */
fun Album.displayLabel(): String = AlbumDisplayName.of(label)