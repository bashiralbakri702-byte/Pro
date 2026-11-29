package com.example.ui.editor

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class CustomPackSnippet(
    val prefix: String,
    val title: String,
    val body: String,
)

data class CustomLanguagePack(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val language: CodeLanguage,
    val description: String,
    val symbols: List<String>,
    val snippets: List<CustomPackSnippet> = emptyList(),
    val enabled: Boolean = true,
)

/**
 * Persistent registry for user-created language packs & extensions ("إضافة حزمة / إضافة لغة").
 * Feeds directly into [CodeIntelligenceEngine] autocomplete and the Extensions panel.
 */
object CustomLanguagePackStore {

    private const val PREFS_NAME = "php_studio_custom_lang_packs"
    private const val KEY_PACKS_JSON = "custom_packs_v1"

    private val _packs = MutableStateFlow<List<CustomLanguagePack>>(emptyList())
    val packs: StateFlow<List<CustomLanguagePack>> = _packs.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            _packs.value = loadFromPrefs(context.applicationContext)
            initialized = true
        }
    }

    fun addPack(
        context: Context,
        name: String,
        language: CodeLanguage,
        description: String,
        symbolsRaw: String,
        snippetPrefix: String = "",
        snippetBody: String = "",
    ): CustomLanguagePack {
        ensureInitialized(context)
        val parsedSymbols = symbolsRaw
            .split(',', '\n', '؛')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val parsedSnippets = if (snippetPrefix.isNotBlank() && snippetBody.isNotBlank()) {
            listOf(
                CustomPackSnippet(
                    prefix = snippetPrefix.trim(),
                    title = name.trim(),
                    body = snippetBody,
                ),
            )
        } else {
            emptyList()
        }
        val newPack = CustomLanguagePack(
            name = name.trim().ifEmpty { "حزمة ${language.name} مخصصة" },
            language = language,
            description = description.trim().ifEmpty { "حزمة دوال واختصارات مخصصة للغة ${language.name}" },
            symbols = parsedSymbols,
            snippets = parsedSnippets,
            enabled = true,
        )
        val updated = _packs.value + newPack
        _packs.value = updated
        saveToPrefs(context.applicationContext, updated)
        return newPack
    }

    fun togglePack(context: Context, packId: String) {
        ensureInitialized(context)
        val updated = _packs.value.map { pack ->
            if (pack.id == packId) pack.copy(enabled = !pack.enabled) else pack
        }
        _packs.value = updated
        saveToPrefs(context.applicationContext, updated)
    }

    fun deletePack(context: Context, packId: String) {
        ensureInitialized(context)
        val updated = _packs.value.filterNot { it.id == packId }
        _packs.value = updated
        saveToPrefs(context.applicationContext, updated)
    }

    fun enabledPacksFor(language: CodeLanguage): List<CustomLanguagePack> {
        return _packs.value.filter { it.enabled && it.language == language }
    }

    private fun loadFromPrefs(context: Context): List<CustomLanguagePack> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PACKS_JSON, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val lang = runCatching { CodeLanguage.valueOf(obj.optString("language", "PHP")) }
                        .getOrDefault(CodeLanguage.PHP)
                    val symArr = obj.optJSONArray("symbols") ?: JSONArray()
                    val symbols = (0 until symArr.length()).mapNotNull { symArr.optString(it).takeIf(String::isNotBlank) }
                    val snipArr = obj.optJSONArray("snippets") ?: JSONArray()
                    val snippets = (0 until snipArr.length()).mapNotNull { idx ->
                        val sObj = snipArr.optJSONObject(idx) ?: return@mapNotNull null
                        val prefix = sObj.optString("prefix").trim()
                        val body = sObj.optString("body")
                        if (prefix.isBlank() || body.isBlank()) null
                        else CustomPackSnippet(prefix, sObj.optString("title", prefix), body)
                    }
                    add(
                        CustomLanguagePack(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            name = obj.optString("name", "Custom Pack"),
                            language = lang,
                            description = obj.optString("description", ""),
                            symbols = symbols,
                            snippets = snippets,
                            enabled = obj.optBoolean("enabled", true),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveToPrefs(context: Context, packs: List<CustomLanguagePack>) {
        val arr = JSONArray()
        packs.forEach { pack ->
            val obj = JSONObject()
                .put("id", pack.id)
                .put("name", pack.name)
                .put("language", pack.language.name)
                .put("description", pack.description)
                .put("enabled", pack.enabled)
                .put("symbols", JSONArray(pack.symbols))
            val snipArr = JSONArray()
            pack.snippets.forEach { s ->
                snipArr.put(
                    JSONObject()
                        .put("prefix", s.prefix)
                        .put("title", s.title)
                        .put("body", s.body),
                )
            }
            obj.put("snippets", snipArr)
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PACKS_JSON, arr.toString())
            .apply()
    }
}
