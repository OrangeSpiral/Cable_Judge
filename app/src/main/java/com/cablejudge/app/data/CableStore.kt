package com.cablejudge.app.data

import android.content.Context
import com.cablejudge.app.judge.Grade
import org.json.JSONArray
import org.json.JSONObject

data class SavedCable(
    val id: Long,
    val name: String,
    val watts: Double,
    val grade: Grade,
    val testedAt: Long,   // epoch millis
)

/**
 * Saves the cable list on the phone as a small JSON string in SharedPreferences.
 * Plenty for a few dozen cables. (A database like Room would be overkill here.)
 */
class CableStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("cables", Context.MODE_PRIVATE)

    fun load(): List<SavedCable> {
        val json = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                SavedCable(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    watts = o.getDouble("watts"),
                    grade = Grade.valueOf(o.getString("grade")),
                    testedAt = o.getLong("testedAt"),
                )
            }
        } catch (e: Exception) {
            emptyList()   // corrupted data: start fresh rather than crash
        }
    }

    fun save(cables: List<SavedCable>) {
        val array = JSONArray()
        cables.forEach { c ->
            array.put(
                JSONObject()
                    .put("id", c.id)
                    .put("name", c.name)
                    .put("watts", c.watts)
                    .put("grade", c.grade.name)
                    .put("testedAt", c.testedAt)
            )
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    private companion object {
        const val KEY = "cables_json"
    }
}
