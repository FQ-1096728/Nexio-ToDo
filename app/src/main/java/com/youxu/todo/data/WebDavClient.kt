package com.youxu.todo.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * 轻量 WebDAV 客户端（无第三方依赖）：
 * - PUT / GET 走 [HttpURLConnection]；
 * - Android 的 [HttpURLConnection] 不接受 MKCOL 这类非标准方法，因此创建远程目录时用原始 HTTP/1.1 请求；
 * - 云端只保留一份最新备份（[REMOTE_LATEST_FILE]），每次上传覆盖，恢复时下载同一文件；
 * - 账号密码只存在本机应用数据中，使用 HTTP Basic 认证。
 */
object WebDavClient {
    const val REMOTE_LATEST_FILE = "nexio-todo-latest.json"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000

    fun isConfigured(settings: AppSettings): Boolean =
        settings.webDavUrl.isNotBlank() &&
            settings.webDavUser.isNotBlank() &&
            settings.webDavPassword.isNotBlank()

    /** 云端备份文件的完整地址（用于界面展示）。 */
    fun remoteFileLabel(settings: AppSettings): String = dirUrl(settings) + REMOTE_LATEST_FILE

    /** 测试连接与认证：会顺带确保远程目录存在。 */
    suspend fun test(settings: AppSettings): String = withContext(Dispatchers.IO) {
        requireConfigured(settings)
        ensureDirectory(settings)
        val code = request("OPTIONS", dirUrl(settings), settings).first
        if (code in 200..299) {
            "连接成功，远程目录可用"
        } else {
            throw httpError(code, "测试连接")
        }
    }

    /** 上传当前数据到云端（覆盖云端最新备份）。返回云端文件路径描述。 */
    suspend fun upload(settings: AppSettings, data: AppData): String = withContext(Dispatchers.IO) {
        requireConfigured(settings)
        ensureDirectory(settings)
        val bytes = BackupCodec.encode(data).toByteArray(Charsets.UTF_8)
        val (code, message) = put(dirUrl(settings) + REMOTE_LATEST_FILE, settings, bytes)
        if (code !in 200..299) {
            throw httpError(code, "上传到云端", message)
        }
        remoteFileLabel(settings)
    }

    /** 从云端下载最新备份并解析；云端没有备份或内容无效时抛出带说明的异常。 */
    suspend fun download(settings: AppSettings): AppData = withContext(Dispatchers.IO) {
        requireConfigured(settings)
        val (code, bytes) = get(dirUrl(settings) + REMOTE_LATEST_FILE, settings)
        if (code == 404) throw IOException("云端还没有备份文件，请先上传一次备份")
        if (code !in 200..299) throw httpError(code, "从云端恢复")
        BackupCodec.decode(bytes.toString(Charsets.UTF_8))
            ?: throw IllegalStateException("云端备份内容不是有效的 Nexio待办备份")
    }

    /** 验证账号能访问云端目录（不创建目录），用于保存配置前提示。 */
    suspend fun probe(settings: AppSettings): Int = withContext(Dispatchers.IO) {
        requireConfigured(settings)
        request("OPTIONS", dirUrl(settings), settings).first
    }

    // ───────────────────────── 地址与认证 ─────────────────────────

    private fun requireConfigured(settings: AppSettings) {
        if (settings.webDavUrl.isBlank()) throw IllegalStateException("请先填写 WebDAV 服务器地址")
        if (settings.webDavUser.isBlank()) throw IllegalStateException("请先填写 WebDAV 用户名")
        if (settings.webDavPassword.isBlank()) throw IllegalStateException("请先填写 WebDAV 密码")
    }

    private fun baseUrl(raw: String): String {
        val trimmed = raw.trim().let {
            if (it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)) it else "https://$it"
        }
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }

    private fun encodePath(dir: String): String = dir.trim().trim('/')
        .split('/')
        .filter { it.isNotBlank() }
        .joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

    private fun dirUrl(settings: AppSettings): String {
        val dir = encodePath(settings.webDavDir)
        return baseUrl(settings.webDavUrl) + if (dir.isEmpty()) "" else "$dir/"
    }

    private fun authHeader(settings: AppSettings): String {
        val token = "${settings.webDavUser}:${settings.webDavPassword}".toByteArray(Charsets.UTF_8)
        return "Basic " + Base64.encodeToString(token, Base64.NO_WRAP)
    }

    private fun open(method: String, url: String, settings: AppSettings): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            useCaches = false
            setRequestProperty("Authorization", authHeader(settings))
            setRequestProperty("Accept", "*/*")
        }

    private fun request(method: String, url: String, settings: AppSettings): Pair<Int, String> {
        val conn = open(method, url, settings)
        return try {
            val code = conn.responseCode
            val text = runCatching {
                (if (code in 200..299) conn.inputStream else conn.errorStream)?.use { input ->
                    input.readBytes().toString(Charsets.UTF_8).take(2048)
                }.orEmpty()
            }.getOrDefault("")
            code to text
        } catch (t: Throwable) {
            throw friendlyNetworkError(t)
        } finally {
            conn.disconnect()
        }
    }

    private fun put(url: String, settings: AppSettings, body: ByteArray): Pair<Int, String> {
        val conn = open("PUT", url, settings)
        return try {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setFixedLengthStreamingMode(body.size)
            conn.outputStream.use { it.write(body); it.flush() }
            val code = conn.responseCode
            val text = runCatching {
                (if (code in 200..299) conn.inputStream else conn.errorStream)?.use { input ->
                    input.readBytes().toString(Charsets.UTF_8).take(2048)
                }.orEmpty()
            }.getOrDefault("")
            code to text
        } catch (t: Throwable) {
            throw friendlyNetworkError(t)
        } finally {
            conn.disconnect()
        }
    }

    private fun get(url: String, settings: AppSettings): Pair<Int, ByteArray> {
        val conn = open("GET", url, settings)
        return try {
            val code = conn.responseCode
            val bytes = if (code in 200..299) {
                conn.inputStream.use { it.readBytes() }
            } else {
                runCatching { conn.errorStream?.use { it.readBytes() } }.getOrNull() ?: ByteArray(0)
            }
            code to bytes
        } catch (t: Throwable) {
            throw friendlyNetworkError(t)
        } finally {
            conn.disconnect()
        }
    }

    /** 确保远程目录存在：MKCOL 返回 2xx / 405（已存在）/ 3xx（已存在并重定向）都算成功。 */
    private fun ensureDirectory(settings: AppSettings) {
        val dir = encodePath(settings.webDavDir)
        if (dir.isEmpty()) return
        val url = dirUrl(settings)
        val code = rawMethod("MKCOL", url, settings)
        if (code in 200..299 || code == 405 || code in 300..399) return
        // 少数服务端对已存在目录返回 403 等状态，用 OPTIONS 再确认一次目录是否可用
        val check = runCatching { request("OPTIONS", url, settings).first }.getOrDefault(-1)
        if (check in 200..299) return
        throw httpError(if (code == 404) 409 else code, "创建远程目录")
    }

    /**
     * 用原始 HTTP/1.1 请求发送自定义 WebDAV 方法（如 MKCOL），只读取响应状态码。
     * Android 的 HttpURLConnection 会拒绝非标准方法名，因此这里直接通过 Socket / SSLSocket 发送。
     */
    private fun rawMethod(method: String, urlString: String, settings: AppSettings): Int {
        val url = try {
            URL(urlString)
        } catch (t: Throwable) {
            throw IOException("WebDAV 地址格式不正确")
        }
        val isHttps = url.protocol.equals("https", ignoreCase = true)
        val port = if (url.port != -1) url.port else if (isHttps) 443 else 80
        val host = url.host
        val socket: Socket = try {
            if (isHttps) {
                val ssl = SSLSocketFactory.getDefault().createSocket() as SSLSocket
                ssl.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
                ssl.soTimeout = READ_TIMEOUT_MS
                ssl.sslParameters = ssl.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
                ssl.startHandshake()
                ssl
            } else {
                Socket().apply {
                    connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
                    soTimeout = READ_TIMEOUT_MS
                }
            }
        } catch (t: Throwable) {
            throw friendlyNetworkError(t)
        }
        return try {
            socket.use { s ->
                val defaultPort = if (isHttps) 443 else 80
                val hostHeader = if (port == defaultPort) host else "$host:$port"
                val path = url.file.ifBlank { "/" }
                val head = buildString {
                    append(method).append(' ').append(path).append(" HTTP/1.1\r\n")
                    append("Host: ").append(hostHeader).append("\r\n")
                    append("Authorization: ").append(authHeader(settings)).append("\r\n")
                    append("Content-Length: 0\r\n")
                    append("Connection: close\r\n\r\n")
                }
                val out = s.getOutputStream()
                out.write(head.toByteArray(Charsets.UTF_8))
                out.flush()
                val reader = s.getInputStream().bufferedReader(Charsets.UTF_8)
                val statusLine = reader.readLine() ?: throw IOException("WebDAV 服务器没有响应")
                statusLine.split(' ').getOrNull(1)?.toIntOrNull()
                    ?: throw IOException("WebDAV 响应异常：$statusLine")
            }
        } catch (t: Throwable) {
            throw friendlyNetworkError(t)
        }
    }

    private fun friendlyNetworkError(t: Throwable): IOException = when (t) {
        is javax.net.ssl.SSLException -> IOException("HTTPS 安全连接失败：${t.message ?: "证书或协议不受信任"}")
        is java.net.UnknownHostException -> IOException("无法解析服务器地址，请检查网络与地址拼写")
        is java.net.SocketTimeoutException -> IOException("连接超时，请检查网络或服务器地址")
        is java.net.ConnectException -> IOException("无法连接到服务器，请检查地址与端口")
        is IOException -> t
        else -> IOException(t.message ?: "网络请求失败")
    }

    private fun httpError(code: Int, action: String, serverMessage: String = ""): IOException {
        val detail = if (serverMessage.isNotBlank()) "：${serverMessage.take(80)}" else ""
        return when (code) {
            401, 403 -> IOException("WebDAV 认证失败（HTTP $code），请检查账号、密码与目录权限")
            404 -> IOException("WebDAV 地址或远程目录不存在（HTTP 404），请检查服务器地址")
            405 -> IOException("WebDAV 服务器不允许该操作（HTTP 405）")
            409 -> IOException("WebDAV 远程目录不存在（HTTP 409），请检查远程目录名称")
            507 -> IOException("WebDAV 服务器存储空间不足（HTTP 507）")
            else -> IOException("$action 失败（HTTP $code$detail）")
        }
    }
}
