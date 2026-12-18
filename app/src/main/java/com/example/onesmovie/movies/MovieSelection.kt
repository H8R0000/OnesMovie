package com.example.onesmovie.movies

internal class MovieSelection(clipUris: List<String> = emptyList()) {
    val clipUris = clipUris.toList()
    val canExport = this.clipUris.size >= 2

    fun toggle(clipUri: String): MovieSelection = if (clipUri in clipUris) {
        MovieSelection(clipUris - clipUri)
    } else {
        MovieSelection(clipUris + clipUri)
    }

    fun move(clipUri: String, toIndex: Int): MovieSelection {
        val fromIndex = clipUris.indexOf(clipUri)
        if ((fromIndex == -1) || (toIndex !in clipUris.indices)) return this

        val reordered = clipUris.toMutableList()
        val clip = reordered.removeAt(fromIndex)
        reordered.add(toIndex, clip)
        return MovieSelection(reordered)
    }
}
