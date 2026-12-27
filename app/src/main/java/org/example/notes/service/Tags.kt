package org.example.notes.service

import java.util.Locale

object Tags {
    private val pattern = Regex("(?<![\\w])#([A-Za-z][A-Za-z0-9_]{0,31})")

    fun extract(plainText: String?): Set<String> {
        if (plainText.isNullOrBlank()) return emptySet()
        return pattern.findAll(plainText)
            .map { it.groupValues[1].lowercase(Locale.ROOT) }
            .toCollection(linkedSetOf())
    }

    fun contains(plainText: String?, tag: String?): Boolean {
        if (tag.isNullOrBlank()) return true
        return extract(plainText).contains(tag.lowercase(Locale.ROOT))
    }
}
