package com.kevxngg.monitorroot

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/** Nothing on screen may be left in another language. */
class I18nTest {
    private val rows = File("src/main/assets/i18n.tsv").readLines().filter { it.isNotBlank() }.map { it.split('\t') }
    private val spec = Regex("""%(?:\d\$)?[-+,0-9.]*[a-zA-Z%]""")

    @Test fun everyLanguageHasItsColumn() = assertEquals(I18n.LANGS.map { it.first }, rows.first())

    @Test fun everyTextIsInEveryLanguage() {
        val bad = rows.drop(1).flatMap { r ->
            if (r.size != rows.first().size) return@flatMap listOf("${r[0]}: ${r.size} cells")
            r.indices.filter {
                r[it].isBlank() || spec.findAll(r[it]).map { m -> m.value }.sorted().toList() != spec.findAll(r[0]).map { m -> m.value }.sorted().toList()
            }.map { "${rows.first()[it]}: ${r[0]} -> ${r[it]}" }
        }
        assertEquals(emptyList<String>(), bad)
    }

    @Test fun everyTextInTheCodeHasARow() {
        val known = rows.map { it[0] }.toSet()
        val call = Regex("""\btr\(\s*"((?:[^"\\$]|\\.)*)"\s*[,)]""")
        val missing = File("src/main/java").walk().filter { it.extension == "kt" }.flatMap { f ->
            call.findAll(f.readText()).map { it.groupValues[1].replace("\\\"", "\"") }.filter { it !in known }.map { "${f.name}: $it" }
        }.toList()
        assertEquals(emptyList<String>(), missing)
    }

    /** Names of tours, themes and accents reach tr() through a variable. */
    @Test fun namesInListsHaveARow() {
        val known = rows.map { it[0].replace("\\n", "\n") }.toSet()
        val used = Themes.PLAIN + Themes.ALL.map { it.name } + Accents.PRESETS.map { it.name } + Tour.STEPS.flatMap { listOf(it.title, it.text) }
        assertEquals(emptyList<String>(), used.filter { it !in known })
    }
}
