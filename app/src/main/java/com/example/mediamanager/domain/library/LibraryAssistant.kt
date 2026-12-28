package com.example.mediamanager.domain.library

import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.Series
import java.text.Normalizer
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal data class LibraryHit(
    val id: Int,
    val movie: Boolean,
    val title: String,
    val year: Int,
    val poster: String?,
    val availability: String,
    val bytes: Long,
    val added: String?
)

internal data class LibraryAnswer(
    val hits: List<LibraryHit>,
    val movieCount: Int,
    val showCount: Int,
    val totalBytes: Long
)

/** On-device matching. No paths, server details or credentials are used for ranking. */
internal object LibraryAssistant {
    private val accents = Regex("\\p{M}+")
    private val punctuation = Regex("[^\\p{L}\\p{N}]+")
    private val filler = setOf("show", "me", "list", "my", "all", "a", "the", "which", "what", "are", "is",
        "how", "many", "do", "i", "have", "about", "from", "in", "of", "library", "with", "find", "please",
        "much", "space", "disk", "use", "using", "take", "up", "does", "and", "on", "there", "any")
    private val movies = setOf("movie", "movies", "film", "films")
    private val shows = setOf("tv", "series", "shows", "episodes")
    private val filters = setOf("missing", "available", "downloaded", "complete", "monitored", "unmonitored",
        "largest", "biggest", "recently", "added", "ended", "continuing")

    private fun normalize(text: String) = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        .replace(accents, "").replace(punctuation, " ").trim()

    suspend fun search(query: String, films: List<Movie>, series: List<Series>): LibraryAnswer {
        val context = currentCoroutineContext()
        val phrase = normalize(query.take(500))
        val words = phrase.split(' ').filter(String::isNotEmpty).toSet()
        val onlyMovies = words.any { it in movies } && words.none { it in shows }
        val onlyShows = words.any { it in shows } && words.none { it in movies }
        val structured = onlyMovies || onlyShows || words.any { it in filters } ||
            phrase.startsWith("how many ") || phrase.startsWith("how much ")
        val terms = if (structured) words - movies - shows - filters - filler else words
        val matches = ArrayList<Pair<Int, LibraryHit>>()
        fun consider(hit: LibraryHit, monitored: Boolean, available: Boolean, complete: Boolean,
                     missing: Boolean, status: String, description: () -> String) {
            context.ensureActive()
            val name = normalize(hit.title)
            if (phrase.isNotBlank() && phrase == name) {
                matches.add(5 to hit)
                return
            }
            if (onlyMovies && !hit.movie || onlyShows && hit.movie) return
            if ("missing" in words && !missing || "complete" in words && !complete ||
                ("available" in words || "downloaded" in words) && !available ||
                "unmonitored" in words && monitored || "monitored" in words && !monitored ||
                "ended" in words && !status.equals("ended", true) ||
                "continuing" in words && !status.equals("continuing", true)) return
            val score = when {
                terms.isEmpty() -> 0
                phrase.isNotBlank() && name.startsWith(phrase) -> 4
                name.contains(phrase) -> 3
                terms.all { name.contains(it) } -> 2
                else -> {
                    val text = "$name ${hit.year} " + normalize(description())
                    if (!terms.all { text.contains(it) }) return
                    1
                }
            }
            matches.add(score to hit)
        }

        films.forEach { film ->
            val hit = LibraryHit(film.id, true, film.title, film.year, film.posterUrl,
                if (film.hasFile) "Available" else if (film.monitored) "Missing" else "Unmonitored",
                film.sizeOnDisk, film.added)
            consider(hit, film.monitored, film.hasFile, film.hasFile, film.monitored && !film.hasFile, film.status) {
                "${film.originalTitle} ${film.genres.joinToString(" ")} ${film.studio} ${film.overview.take(4096)}"
            }
        }
        series.forEach { show ->
            val hit = LibraryHit(show.id, false, show.title, show.year, show.posterUrl,
                "${show.episodeFileCount}/${show.episodeCount} episodes", show.sizeOnDisk, show.added)
            consider(hit, show.monitored, show.episodeFileCount > 0,
                show.episodeCount > 0 && show.episodeFileCount >= show.episodeCount,
                show.monitored && show.episodeFileCount < show.episodeCount, show.status) {
                "${show.network} ${show.overview.take(4096)}"
            }
        }
        val order = when {
            "largest" in words || "biggest" in words -> compareByDescending<Pair<Int, LibraryHit>> { it.second.bytes }
            "recently" in words && "added" in words -> compareByDescending { it.second.added }
            else -> compareByDescending { it.first }
        }
        matches.sortWith(order.thenBy(String.CASE_INSENSITIVE_ORDER) { it.second.title })
        val movieCount = matches.count { it.second.movie }
        return LibraryAnswer(matches.take(200).map { it.second }, movieCount,
            matches.size - movieCount, matches.sumOf { it.second.bytes.coerceAtLeast(0) })
    }

    /** Prefer a complete library title over a large marketing tagline. */
    fun posterQuery(lines: List<Pair<String, Int>>, titles: Sequence<String>): String? {
        val readable = lines.filter { it.first.count(Char::isLetterOrDigit) >= 2 }.take(100)
        if (readable.isEmpty()) return null
        val text = " " + normalize(readable.joinToString(" ") { it.first.take(160) }) + " "
        val exact = readable.map { normalize(it.first) }.toSet()
        return titles.map { it to normalize(it) }
            .filter { (_, name) -> name.length >= 2 && (name in exact || name.length >= 5 && " $name " in text) }
            .maxByOrNull { (_, name) -> name.length + if (name in exact) 5 else 0 }?.first
            ?: readable.maxByOrNull { it.second }?.first?.trim()?.take(160)
    }
}
