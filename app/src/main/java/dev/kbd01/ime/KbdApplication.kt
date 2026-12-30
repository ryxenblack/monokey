package dev.kbd01.ime

import android.app.Application
import dev.kbd01.ime.data.db.KbdDatabase
import dev.kbd01.ime.data.prefs.KbdPreferences
import dev.kbd01.ime.engine.SnippetExpander
import dev.kbd01.ime.mods.ModRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class KbdApplication : Application() {
    lateinit var preferences: KbdPreferences
        private set
    lateinit var database: KbdDatabase
        private set
    lateinit var modRepository: ModRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        preferences = KbdPreferences(this)
        database = KbdDatabase.get(this)
        modRepository = ModRepository(this, database.modDao())

        // Seed built-in snippets and built-in layout/theme/macro presets on first launch.
        appScope.launch {
            val snippetDao = database.snippetDao()
            if (snippetDao.count() == 0) {
                SnippetExpander.defaultSnippets.forEach { snippetDao.upsert(it) }
            }
            modRepository.ensureBuiltInsSeeded()
        }
    }
}
