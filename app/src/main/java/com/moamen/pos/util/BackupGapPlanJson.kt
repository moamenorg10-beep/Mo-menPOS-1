package com.moamen.pos.util

import org.json.JSONArray
import org.json.JSONObject

internal fun <T> List<T>.toJsonArray(write: JSONObject.(T) -> Unit): JSONArray {
    val array = JSONArray()
    for (row in this) array.put(JSONObject().apply { write(row) })
    return array
}

internal fun JSONObject.putNullable(
    key: String,
    value: Any?,
): JSONObject = put(key, value ?: JSONObject.NULL)
