package app.wetty

import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private const val repository = "DoonyFreeman/Wetty"
private const val maxBytes = 256 * 1024

internal data class Release(val version: String, val code: Int) {
    val url get() = "https://github.com/$repository/releases/download/v$version/Wetty-$code.apk"
}

internal fun checkDue(consent: Boolean, last: Long, now: Long) =
    consent && (last == 0L || now < last || now - last >= 86_400_000L)

internal fun parseRelease(body: String, installed: Long): Release? {
    val json = JSONObject(body)
    require(!json.getBoolean("draft") && !json.getBoolean("prerelease"))
    val tag = json.getString("tag_name")
    require(tag.matches(Regex("""v[0-9]{1,6}\.[0-9]{1,6}\.[0-9]{1,6}""")))
    val assets = json.getJSONArray("assets")
    val name = Regex("""Wetty-([1-9][0-9]{0,9})\.apk""")
    val code = (0 until assets.length()).mapNotNull { index ->
        val asset = assets.getJSONObject(index)
        if (asset.optString("state") != "uploaded") null
        else name.matchEntire(asset.getString("name"))?.groupValues?.get(1)?.toIntOrNull()
    }.single()
    return if (code > installed) Release(tag.drop(1), code) else null
}

// The request is constant. Never send local data or follow links supplied in release metadata.
internal fun latestRelease(installed: Long): Release? {
    val connection = URL("https://api.github.com/repos/$repository/releases/latest")
        .openConnection() as HttpsURLConnection
    try {
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        connection.connectTimeout = 5000
        connection.readTimeout = 5000
        connection.setRequestProperty("User-Agent", "Wetty")
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        if (connection.responseCode == 404) return null // No published stable release yet.
        check(connection.responseCode == 200)
        val bytes = ByteArray(maxBytes + 1)
        var count = 0
        connection.inputStream.use { input ->
            while (count < bytes.size) {
                val n = input.read(bytes, count, bytes.size - count)
                if (n < 0) break
                count += n
            }
        }
        require(count <= maxBytes)
        return parseRelease(String(bytes, 0, count, Charsets.UTF_8), installed)
    } finally {
        connection.disconnect()
    }
}
