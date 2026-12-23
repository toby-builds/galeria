/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.feature.classifier.ui.search

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.dot.gallery.domain.model.MediaState
import com.dot.gallery.domain.model.UriMedia

@Immutable
data class PersonSearchMatch(
    val personId: String,
    val name: String,
    val media: List<UriMedia>,
)

@Stable
data class SearchResultsState(
    val hasSearched: Boolean = false,
    val isSearching: Boolean = false,
    val isRelevanceSearch: Boolean = false,
    val progress: Float = 0f,
    val results: MediaState<UriMedia> = MediaState(isLoading = false),
    val dateResults: MediaState<UriMedia>? = null,
    val peopleMatches: List<PersonSearchMatch> = emptyList(),
    val textMatches: List<TextPhotoMatch> = emptyList(),
) {
    val viewerResults: MediaState<UriMedia>
        get() {
            val peopleMedia = peopleMatches.flatMap { it.media }.distinctBy { it.id }
            val textMedia = textMatches.map { it.media }
            val prefix = (peopleMedia + textMedia).distinctBy { it.id }
            if (prefix.isEmpty()) return results
            val prefixIds = prefix.mapTo(HashSet()) { it.id }
            return results.copy(
                media = prefix + results.media.filterNot { it.id in prefixIds },
                pagerMedia = if (results.pagerMedia.isEmpty()) emptyList()
                else prefix + results.pagerMedia.filterNot { it.id in prefixIds },
            )
        }
}

