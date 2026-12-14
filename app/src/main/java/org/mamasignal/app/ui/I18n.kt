package org.mamasignal.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.mamasignal.core.Language
import org.mamasignal.core.Ui
import org.mamasignal.core.UiBook

/**
 * Language of the health worker's screens. Reading [lang] inside a composable subscribes it,
 * so every screen redraws when the language changes. [t] also works inside click handlers.
 */
object Tr {
    var lang by mutableStateOf(Language.ENGLISH)
    var book: UiBook = UiBook()
}

fun t(key: Ui, vararg args: Any?): String = Tr.book.get(key, Tr.lang, *args)
