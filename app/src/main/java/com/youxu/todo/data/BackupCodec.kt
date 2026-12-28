package com.youxu.todo.data

import com.google.gson.GsonBuilder
import com.google.gson.JsonParser

/** 备份文件外层信息；[data] 保存完整应用数据。 */
data class BackupEnvelope(
    val format: String = "nexio-todo-backup",
    val schemaVersion: Int = 1,
    val exportedAt: Long = 0L,
    val data: AppData? = null,
)

/** 备份 JSON 编解码：既支持新版带外层信息的备份，也兼容直接导出的 AppData JSON。 */
object BackupCodec {
    private val gson = GsonBuilder().setPrettyPrinting().create()

    fun encode(data: AppData, now: Long = System.currentTimeMillis()): String {
        return gson.toJson(
            BackupEnvelope(
                exportedAt = now,
                data = data,
            )
        )
    }

    fun decode(raw: String): AppData? {
        return runCatching {
            val root = JsonParser.parseString(raw)
            if (!root.isJsonObject) return null
            val obj = root.asJsonObject
            val dataObj = obj.get("data")?.takeIf { it.isJsonObject }?.asJsonObject ?: obj
            // 至少包含一项可识别的数据字段，避免把任意 JSON 误当成空备份覆盖现有数据
            if (!dataObj.has("tasks") && !dataObj.has("habits") && !dataObj.has("tags") && !dataObj.has("settings")) {
                return null
            }
            gson.fromJson(dataObj, AppData::class.java)
        }.getOrNull()
    }
}
