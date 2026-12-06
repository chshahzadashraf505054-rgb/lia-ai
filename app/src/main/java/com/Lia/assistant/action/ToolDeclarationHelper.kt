package com.Lia.assistant.action

import org.json.JSONArray
import org.json.JSONObject

fun functionDecl(
  name: String,
  description: String,
  params: Map<String, String>,
  required: List<String> = emptyList(),
): JSONObject {
  val properties = JSONObject()
  for ((paramName, paramDesc) in params) {
    properties.put(
      paramName,
      JSONObject().apply {
        put("type", "STRING")
        put("description", paramDesc)
      },
    )
  }

  val parameters = JSONObject().apply {
    put("type", "OBJECT")
    put("properties", properties)
    if (required.isNotEmpty()) {
      put("required", JSONArray(required))
    }
  }

  return JSONObject().apply {
    put("name", name)
    put("description", description)
    put("parameters", parameters)
  }
}
