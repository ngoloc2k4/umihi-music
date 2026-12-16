package vn.lobie.universemusic.extensions

import vn.lobie.universemusic.core.helpers.UniverseHelper.safeObject
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

fun JsonObject.getClientName(): String {
    return this.safeObject()?.get("clientName")?.jsonPrimitive?.contentOrNull ?: ""
}