package com.ampbt.control.data

import android.content.Context
import com.ampbt.control.model.AmpBrand
import com.ampbt.control.model.EqPreset
import org.json.JSONArray
import org.json.JSONObject

class PresetRepository(context: Context) {

    private val prefs = context.getSharedPreferences("amp_bt_presets", Context.MODE_PRIVATE)

    fun loadCustomPresets(): List<EqPreset> {
        val raw = prefs.getString(KEY_CUSTOM_PRESETS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                val gainsArr = obj.getJSONArray("gains")
                val gains = List(10) { idx ->
                    if (idx < gainsArr.length()) gainsArr.getInt(idx) else 0
                }
                val brandStr = obj.optString("brand", "")
                val brand = AmpBrand.entries.firstOrNull { it.name == brandStr }
                EqPreset(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    gains = gains,
                    isCustom = true,
                    brandTag = brand
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomPreset(preset: EqPreset): List<EqPreset> {
        val current = loadCustomPresets().filterNot { it.id == preset.id } + preset
        persist(current)
        return current
    }

    fun deleteCustomPreset(id: String): List<EqPreset> {
        val updated = loadCustomPresets().filterNot { it.id == id }
        persist(updated)
        return updated
    }

    private fun persist(presets: List<EqPreset>) {
        val arr = JSONArray()
        presets.forEach { preset ->
            val obj = JSONObject().apply {
                put("id", preset.id)
                put("name", preset.name)
                put("brand", preset.brandTag?.name ?: "")
                put("gains", JSONArray(preset.gains))
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_CUSTOM_PRESETS, arr.toString()).apply()
    }

    companion object {
        private const val KEY_CUSTOM_PRESETS = "custom_eq_presets_v1"
    }
}
