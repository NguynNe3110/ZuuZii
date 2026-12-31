package com.uzuu.shipgoal.data.remote

import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.logging.Logger
import javax.inject.Inject

private const val LIMIT = 5 * 1024 * 1024

data class DriveSnapshot(val id: String, val modified: String, val checksum: String?)
data class DrivePage(val files: List<DriveSnapshot>, val next: String?)

class DriveBackup @Inject constructor(private val http: DriveHttp) {
    private val name = "zuuzii.json"
    private val previousNames = listOf("shipgoal.json", "shipgoal-free.json", "shipgoal-premium.json")
    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    private fun digest(value: String) = java.security.MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

    suspend fun list(token: String, page: String? = null): DrivePage = withContext(Dispatchers.IO) {
        val names = (previousNames + name).joinToString(" or ") { "name = '$it'" }
        val query = encode("($names) and trashed = false")
        val cursor = page?.let { "&pageToken=" + encode(it) }.orEmpty()
        val response = JSONObject(http.request(token, "drive/v3/files?spaces=appDataFolder&q=$query" +
            "&orderBy=modifiedTime%20desc&pageSize=5&fields=nextPageToken,files(id,name,modifiedTime,appProperties)$cursor"))
        val files = response.getJSONArray("files")
        val versions = (0 until files.length()).mapNotNull { index ->
            val file = files.getJSONObject(index)
            val checksum = when (file.getString("name")) {
                "shipgoal.json" -> null
                name, "shipgoal-free.json", "shipgoal-premium.json" -> file.optJSONObject("appProperties")?.optString("sha256").orEmpty()
                else -> return@mapNotNull null
            }
            DriveSnapshot(file.getString("id"), file.getString("modifiedTime"), checksum)
        }
        DrivePage(versions, response.optString("nextPageToken").takeIf { it.isNotBlank() })
    }

    suspend fun download(token: String, version: DriveSnapshot): String = withContext(Dispatchers.IO) {
        val json = http.request(token, "drive/v3/files/${encode(version.id)}?alt=media")
        require(version.checksum == null || digest(json) == version.checksum) { "Drive integrity check failed" }
        json
    }

    suspend fun upload(token: String, json: String) = withContext(Dispatchers.IO) {
        require(json.toByteArray().size <= LIMIT)
        val boundary = UUID.randomUUID().toString()
        val checksum = digest(json)
        val metadata = JSONObject().put("name", name)
            .put("parents", org.json.JSONArray().put("appDataFolder"))
            .put("appProperties", JSONObject().put("sha256", checksum)
                .put("schema", JSONObject(json).getInt("schemaVersion").toString()))
        val body = listOf(metadata.toString(), json).joinToString("") {
            "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$it\r\n"
        } + "--$boundary--\r\n"
        val result = http.request(token, "upload/drive/v3/files?uploadType=multipart&fields=id,sha256Checksum",
            "POST", body, "multipart/related; boundary=$boundary")
        require(JSONObject(result).getString("sha256Checksum").equals(checksum, ignoreCase = true))
    }
}

open class DriveHttp @Inject constructor() {
    private val log = Logger.getLogger("DriveBackup")

    internal open fun request(
        token: String, path: String, method: String = "GET", body: String? = null,
        type: String = "application/json; charset=UTF-8"
    ): String {
        val connection = URL("https://www.googleapis.com/$path").openConnection() as HttpURLConnection
        val start = System.nanoTime()
        try {
            connection.apply {
                instanceFollowRedirects = false
                useCaches = false
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = method
                setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", type)
                    val bytes = body.toByteArray()
                    setFixedLengthStreamingMode(bytes.size)
                    outputStream.use { it.write(bytes) }
                }
            }
            val code = connection.responseCode
            val result = "Drive $method HTTP $code in ${(System.nanoTime() - start) / 1_000_000} ms"
            if (code !in 200..299) {
                log.warning(result)
                throw IOException()
            }
            log.fine(result)
            return connection.inputStream.use { input ->
                val bytes = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    require(bytes.size() + count <= LIMIT)
                    bytes.write(buffer, 0, count)
                }
                bytes.toString("UTF-8")
            }
        } finally {
            connection.disconnect()
        }
    }

}
