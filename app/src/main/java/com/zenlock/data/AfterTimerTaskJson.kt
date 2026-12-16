package com.zenlock.data

import com.zenlock.domain.AfterTimerTask
import org.json.JSONArray
import org.json.JSONObject

/** v1 wire keys intentionally retained so v1.0.0 local tasks migrate without data loss. */
object AfterTimerTaskJson {
    fun encode(tasks: List<AfterTimerTask>): String = JSONArray().apply {
        tasks.forEach { put(JSONObject().put("v", 1).put("id", it.id).put("text", it.text).put("done", it.done)) }
    }.toString()
    fun decode(json: String): List<AfterTimerTask> {
        val array = JSONArray(json)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            AfterTimerTask(o.getLong("id"), o.getString("text"), o.getBoolean("done"))
        }
    }
}
