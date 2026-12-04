package com.v2rayconnect.app.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * ذخیره‌سازی سبک پروفایل‌ها با SharedPreferences + JSON
 * (بدون Room تا پروژه مینیمال و ساده بماند).
 */
class ProfileStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("profiles", Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun load(): MutableList<Profile> {
        val raw = prefs.getString(KEY_LIST, "[]") ?: "[]"
        return runCatching { json.decodeFromString<MutableList<Profile>>(raw) }
            .getOrDefault(mutableListOf())
    }

    fun save(list: List<Profile>) {
        prefs.edit().putString(KEY_LIST, json.encodeToString(list)).apply()
    }

    /** سرور انتخاب‌شده برای اتصال */
    fun selectedId(): String = prefs.getString(KEY_SELECTED, null) ?: ""

    fun setSelectedId(id: String) {
        prefs.edit().putString(KEY_SELECTED, id).apply()
    }

    fun selectedProfile(): Profile? = load().firstOrNull { it.id == selectedId() }

    fun add(profile: Profile): Profile {
        val list = load()
        val p = profile.copy(id = profile.id.ifBlank { UUID.randomUUID().toString() })
        list.add(p)
        save(list)
        if (list.size == 1) setSelectedId(p.id)
        return p
    }

    fun update(profile: Profile) {
        val list = load()
        val idx = list.indexOfFirst { it.id == profile.id }
        if (idx >= 0) {
            list[idx] = profile
            save(list)
        }
    }

    fun remove(profile: Profile) {
        val list = load()
        list.removeAll { it.id == profile.id }
        save(list)
        if (selectedId() == profile.id) {
            setSelectedId(list.firstOrNull()?.id ?: "")
        }
    }

    companion object {
        private const val KEY_LIST = "profiles_json"
        private const val KEY_SELECTED = "selected_id"
    }
}
