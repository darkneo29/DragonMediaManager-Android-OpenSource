package com.example.mediamanager.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Grid of posters or list of cards (iOS `LibraryLayout`). */
enum class LibraryLayout { GRID, LIST }

/** Library screens whose view options are remembered separately. */
enum class LibraryKind(internal val key: String) { MOVIES("movies"), TV_SHOWS("tvShows") }

/** Persisted per-library layout and sort choices (iOS `@AppStorage("movies.layout")` etc.). */
data class LibraryViewOptions(
    val layout: LibraryLayout = LibraryLayout.GRID,
    /** Name of the screen's sort enum entry, or null for the default. */
    val sortName: String? = null
)

private val Context.libraryViewDataStore: DataStore<Preferences> by preferencesDataStore(name = "library_view_options")

@Singleton
class LibraryViewPreferences internal constructor(
    private val dataStore: DataStore<Preferences>
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(context.libraryViewDataStore)

    fun options(kind: LibraryKind): Flow<LibraryViewOptions> = dataStore.data
        .map { prefs ->
            LibraryViewOptions(
                layout = prefs[layoutKey(kind)]?.let { name -> LibraryLayout.entries.firstOrNull { it.name == name } }
                    ?: LibraryLayout.GRID,
                sortName = prefs[sortKey(kind)]
            )
        }
        .distinctUntilChanged()

    suspend fun setLayout(kind: LibraryKind, layout: LibraryLayout) {
        dataStore.edit { it[layoutKey(kind)] = layout.name }
    }

    suspend fun setSort(kind: LibraryKind, sortName: String) {
        dataStore.edit { it[sortKey(kind)] = sortName }
    }

    private fun layoutKey(kind: LibraryKind) = stringPreferencesKey("${kind.key}.layout")
    private fun sortKey(kind: LibraryKind) = stringPreferencesKey("${kind.key}.sortOption")

    companion object {
        /** In-memory instance for previews and tests. */
        fun inMemory(store: DataStore<Preferences>): LibraryViewPreferences = LibraryViewPreferences(store)
    }
}
