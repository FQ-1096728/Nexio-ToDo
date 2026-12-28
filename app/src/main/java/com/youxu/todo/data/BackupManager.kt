package com.youxu.todo.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 一次本地备份的落盘结果。 */
data class BackupWriteResult(val fileName: String, val location: String)

/** 备份文件夹中最近的一次备份。 */
data class LatestBackup(val fileName: String, val data: AppData)

/**
 * 本地备份管理：
 * - 未选择自定义文件夹时默认写入公共 Download 文件夹（Android 10+ 走 MediaStore，无需存储权限；
 *   Android 8–9 在获得存储权限时写入公共 Download，否则回退到应用专属 Download 目录）；
 * - 用户通过系统文件夹选择器（SAF）选定目录后，备份改写到该目录；
 * - 同时支持系统文件选择器的 JSON 导出 / 导入恢复。
 */
object BackupManager {
    const val BACKUP_PREFIX = "nexio-todo-backup-"
    const val BACKUP_SUFFIX = ".json"
    private const val MIME_JSON = "application/json"

    fun newBackupFileName(now: Long = System.currentTimeMillis()): String =
        BACKUP_PREFIX + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now)) + BACKUP_SUFFIX

    /** 当前备份目录的可读描述：未选择自定义目录时显示默认的 Download 文件夹。 */
    fun folderLabel(settings: AppSettings): String {
        val raw = settings.backupFolderUri
        if (raw.isBlank()) return "Download（默认）"
        val decoded = runCatching { Uri.decode(raw) }.getOrDefault(raw)
        val tree = decoded.substringAfter("tree/", decoded).substringBefore("/document/").trimEnd('/')
        return tree.ifBlank { "已选择的文件夹" }
    }

    /** Android 8–9 写公共 Download 文件夹需要的旧版存储权限；Android 10+ 始终返回 false。 */
    fun needsLegacyStoragePermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED

    /** 备份到当前设定的文件夹（自定义 SAF 目录或默认 Download），返回文件名与实际位置。 */
    suspend fun createBackup(context: Context, settings: AppSettings, data: AppData): BackupWriteResult =
        withContext(Dispatchers.IO) {
            val fileName = newBackupFileName()
            val bytes = BackupCodec.encode(data).toByteArray(Charsets.UTF_8)
            if (settings.backupFolderUri.isNotBlank()) {
                writeToTree(context, Uri.parse(settings.backupFolderUri), fileName, bytes)
                BackupWriteResult(fileName, folderLabel(settings))
            } else {
                writeToDefaultDownload(context, fileName, bytes)
            }
        }

    /** 「导出为 JSON 文件」：把备份写入用户通过系统文件选择器指定的 URI。 */
    suspend fun exportToUri(context: Context, uri: Uri, data: AppData): String = withContext(Dispatchers.IO) {
        val text = BackupCodec.encode(data)
        try {
            val out = openTruncatingOutput(context, uri) ?: throw IOException("无法写入所选文件")
            out.use {
                it.write(text.toByteArray(Charsets.UTF_8))
                it.flush()
            }
        } catch (t: Throwable) {
            if (t is IOException && t.message?.contains("无法写入") == true) throw t
            throw IOException("导出失败：${t.message ?: "无法写入所选文件"}")
        }
        displayNameOf(context, uri) ?: uri.lastPathSegment?.substringAfterLast('/') ?: "备份文件"
    }

    /** 读取指定的 JSON 备份文件（系统文件选择器选中的文件 / 云端下载的文本）。 */
    suspend fun readFromUri(context: Context, uri: Uri): AppData = withContext(Dispatchers.IO) {
        val raw = try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: throw IOException("无法读取所选文件")
        } catch (t: Throwable) {
            if (t is IOException && t.message?.contains("无法读取") == true) throw t
            throw IOException("读取失败：${t.message ?: "无法读取所选文件"}")
        }
        decodeOrThrow(raw)
    }

    /** 读取当前备份文件夹中最近一次备份（文件名按时间倒序取第一条）。没有备份时返回 null。 */
    suspend fun latestBackup(context: Context, settings: AppSettings): LatestBackup? = withContext(Dispatchers.IO) {
        if (settings.backupFolderUri.isNotBlank()) {
            readLatestFromTree(context, Uri.parse(settings.backupFolderUri))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            readLatestFromMediaStore(context)
        } else {
            readLatestFromLegacyDir(context)
        }
    }

    /** 把任意备份文本解析成 [AppData]；内容不是有效备份时抛出带说明的异常。 */
    fun decodeOrThrow(raw: String): AppData =
        BackupCodec.decode(raw) ?: throw IllegalStateException("文件内容不是有效的 Nexio待办备份")

    // ───────────────────────── 默认 Download 文件夹 ─────────────────────────

    private fun writeToDefaultDownload(context: Context, fileName: String, bytes: ByteArray): BackupWriteResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, MIME_JSON)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
                ?: throw IOException("无法在 Download 文件夹创建备份文件")
            try {
                resolver.openOutputStream(uri)?.use { it.write(bytes); it.flush() }
                    ?: throw IOException("无法写入备份文件")
                resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
            } catch (t: Throwable) {
                try {
                    resolver.delete(uri, null, null)
                } catch (_: Throwable) {
                    // 回滚清理失败不影响向上抛出原始错误
                }
                throw if (t is IOException) t else IOException("写入备份失败：${t.message ?: "未知错误"}")
            }
            return BackupWriteResult(fileName, "Download")
        }
        val publicDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "")
        val usePublic = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED && Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED
        val dir = if (usePublic) {
            publicDir
        } else {
            File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(context.filesDir, "downloads"), "")
        }
        if (!dir.exists() && !dir.mkdirs()) throw IOException("无法创建备份目录")
        val file = File(dir, fileName)
        file.writeBytes(bytes)
        return BackupWriteResult(fileName, if (usePublic) "Download" else "应用专属 Download 目录")
    }

    // ───────────────────────── SAF 自定义备份文件夹 ─────────────────────────

    private fun writeToTree(context: Context, treeUri: Uri, fileName: String, bytes: ByteArray) {
        val resolver = context.contentResolver
        val parentId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: throw IOException("备份文件夹授权已失效，请重新选择文件夹")
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentId)
        val docUri = try {
            DocumentsContract.createDocument(resolver, parentUri, MIME_JSON, fileName)
        } catch (t: Throwable) {
            throw IOException("无法在所选文件夹创建备份文件，请重新选择文件夹")
        } ?: throw IOException("无法在所选文件夹创建备份文件，请重新选择文件夹")
        try {
            val out = openTruncatingOutput(context, docUri) ?: throw IOException("无法写入备份文件")
            out.use {
                it.write(bytes)
                it.flush()
            }
        } catch (t: Throwable) {
            try {
                DocumentsContract.deleteDocument(resolver, docUri)
            } catch (_: Throwable) {
                // 回滚删除失败不影响向上抛出原始错误
            }
            throw if (t is IOException) t else IOException("写入备份失败：${t.message ?: "未知错误"}")
        }
    }

    private fun readLatestFromTree(context: Context, treeUri: Uri): LatestBackup? {
        val resolver = context.contentResolver
        val parentId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return null
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        )
        val candidates = ArrayList<Pair<String, String>>() // (name, documentId)
        try {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (idIndex < 0 || nameIndex < 0) continue
                    val name = cursor.getString(nameIndex) ?: continue
                    val id = cursor.getString(idIndex) ?: continue
                    if (isBackupFileName(name)) candidates.add(name to id)
                }
            }
        } catch (_: Throwable) {
            return null
        }
        val latest = candidates.sortedByDescending { it.first }.firstOrNull() ?: return null
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, latest.second)
        val raw = resolver.openInputStream(docUri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: throw IOException("无法读取最近一次备份")
        return LatestBackup(latest.first, decodeOrThrow(raw))
    }

    // ───────────────────────── MediaStore / 旧版文件目录 ─────────────────────────

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun readLatestFromMediaStore(context: Context): LatestBackup? {
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME,
            MediaStore.Downloads.RELATIVE_PATH,
        )
        val selection = "${MediaStore.Downloads.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("$BACKUP_PREFIX%$BACKUP_SUFFIX")
        var latestName: String? = null
        var latestUri: Uri? = null
        try {
            resolver.query(
                collection,
                projection,
                selection,
                args,
                "${MediaStore.Downloads.DISPLAY_NAME} DESC",
            )?.use { cursor ->
                val idIndex = cursor.getColumnIndex(MediaStore.Downloads._ID)
                val nameIndex = cursor.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
                val pathIndex = cursor.getColumnIndex(MediaStore.Downloads.RELATIVE_PATH)
                while (cursor.moveToNext()) {
                    if (idIndex < 0 || nameIndex < 0) continue
                    val name = cursor.getString(nameIndex) ?: continue
                    if (!isBackupFileName(name)) continue
                    val path = if (pathIndex >= 0) cursor.getString(pathIndex).orEmpty() else ""
                    // 只取 Download 根目录下的备份（自定义文件夹之外的备份）
                    val normalizedPath = path.trimEnd('/')
                    if (normalizedPath.isNotEmpty() && !normalizedPath.equals(Environment.DIRECTORY_DOWNLOADS, ignoreCase = true)) continue
                    latestName = name
                    latestUri = android.content.ContentUris.withAppendedId(collection, cursor.getLong(idIndex))
                    break
                }
            }
        } catch (_: Throwable) {
            return null
        }
        val uri = latestUri ?: return null
        val raw = resolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: throw IOException("无法读取最近一次备份")
        return LatestBackup(latestName ?: "备份文件", decodeOrThrow(raw))
    }

    private fun readLatestFromLegacyDir(context: Context): LatestBackup? {
        val usePublic = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED && Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED
        val dir = if (usePublic) {
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "")
        } else {
            File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(context.filesDir, "downloads"), "")
        }
        val file = dir.listFiles()
            ?.filter { it.isFile && isBackupFileName(it.name) }
            ?.maxByOrNull { it.name }
            ?: return null
        val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
            ?: throw IOException("无法读取最近一次备份")
        return LatestBackup(file.name, decodeOrThrow(raw))
    }

    private fun isBackupFileName(name: String): Boolean =
        name.startsWith(BACKUP_PREFIX) && name.endsWith(BACKUP_SUFFIX)

    /** 优先用 "wt" 截断写入；个别文档提供方不支持 "wt" 时退回 "w"。 */
    private fun openTruncatingOutput(
        context: Context,
        uri: Uri,
    ): java.io.OutputStream? {
        val resolver = context.contentResolver
        return try {
            resolver.openOutputStream(uri, "wt")
        } catch (_: Throwable) {
            resolver.openOutputStream(uri, "w")
        }
    }

    private fun displayNameOf(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }.getOrNull()
}
