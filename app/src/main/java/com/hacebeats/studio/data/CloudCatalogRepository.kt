package com.hacebeats.studio.data

import android.content.Context
import com.hacebeats.studio.data.db.CloudPackDao
import com.hacebeats.studio.data.db.CloudPackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Gestor de catálogo gratuito sin backend propio (catalog.json estático + caché local SHA-256).
 */
class CloudCatalogRepository(
    private val context: Context,
    private val dao: CloudPackDao
) {
    companion object {
        // URL estática gratuita en GitHub Raw (con fallback embebido si no hay red)
        private const val REMOTE_CATALOG_URL =
            "https://raw.githubusercontent.com/gab8mar/HaceBeats/main/catalog.json"

        private val EMBEDDED_CATALOG_JSON = """
            {
              "packs": [
                {
                  "id": "pack_808_free",
                  "name": "Trap & Reggaeton 808 Kit",
                  "format": "ZIP / WAV",
                  "category": "Baterías",
                  "sizeBytes": 6710886,
                  "sha256": "demo-local-808",
                  "url": "https://github.com/gab8mar/HaceBeats/releases/latest/download/trap_808_kit.zip"
                },
                {
                  "id": "sf_matrix_piano",
                  "name": "Matrix Grand & Rhodes",
                  "format": "SF2",
                  "category": "Pianos",
                  "sizeBytes": 11744051,
                  "sha256": "demo-local-sf2",
                  "url": "https://github.com/gab8mar/HaceBeats/releases/latest/download/matrix_grand.sf2"
                },
                {
                  "id": "sf_cyber_leads",
                  "name": "Cyber Leads & Pads",
                  "format": "SF3",
                  "category": "Sintetizadores",
                  "sizeBytes": 5033164,
                  "sha256": "demo-local-sf3",
                  "url": "https://github.com/gab8mar/HaceBeats/releases/latest/download/cyber_leads.sf3"
                },
                {
                  "id": "pack_vinyl_fx",
                  "name": "Risers, Chops & Vinyl FX",
                  "format": "ZIP / WAV",
                  "category": "Efectos",
                  "sizeBytes": 4089446,
                  "sha256": "demo-local-fx",
                  "url": "https://github.com/gab8mar/HaceBeats/releases/latest/download/vinyl_fx.zip"
                }
              ]
            }
        """.trimIndent()
    }

    private val cacheRoot = File(context.filesDir, "sound_cache").apply { mkdirs() }

    fun observePacks(): Flow<List<CloudPackEntity>> = dao.observePacks()

    suspend fun syncCatalog(): String = withContext(Dispatchers.IO) {
        val existing = dao.getAllPacks().associateBy { it.id }
        val (jsonText, sourceLabel) = fetchRemoteOrFallback()
        val parsed = parseCatalogJson(jsonText, existing)
        dao.upsertPacks(parsed)
        sourceLabel
    }

    suspend fun downloadPack(pack: CloudPackEntity): Result<CloudPackEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val packDir = File(cacheRoot, pack.id).apply { mkdirs() }
            val ext = when {
                pack.format.contains("SF2", ignoreCase = true) -> "sf2"
                pack.format.contains("SF3", ignoreCase = true) -> "sf3"
                else -> "zip"
            }
            val targetFile = File(packDir, "${pack.id}.$ext")

            val conn = (URL(pack.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 15000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("HTTP $code en catálogo estático (${pack.url})")
            }

            val digest = MessageDigest.getInstance("SHA-256")
            conn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        digest.update(buf, 0, read)
                        output.write(buf, 0, read)
                    }
                }
            }
            conn.disconnect()

            val computedSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (pack.sha256.length == 64 && !pack.sha256.equals(computedSha, ignoreCase = true)) {
                targetFile.delete()
                throw SecurityException("Suma SHA-256 inválida para ${pack.name}")
            }

            if (ext == "zip") {
                unzipInto(targetFile, packDir)
            }

            val updated = pack.copy(
                localPath = targetFile.absolutePath,
                isDownloaded = true,
                sha256 = computedSha
            )
            dao.updatePack(updated)
            updated
        }
    }

    suspend fun deletePackCache(pack: CloudPackEntity): CloudPackEntity = withContext(Dispatchers.IO) {
        val dir = File(cacheRoot, pack.id)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
        val updated = pack.copy(localPath = "", isDownloaded = false)
        dao.updatePack(updated)
        updated
    }

    private fun fetchRemoteOrFallback(): Pair<String, String> {
        return try {
            val conn = (URL(REMOTE_CATALOG_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 5000
            }
            if (conn.responseCode in 200..299) {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                Pair(text, "Catálogo sincronizado desde repositorio remoto")
            } else {
                conn.disconnect()
                Pair(EMBEDDED_CATALOG_JSON, "Catálogo offline cargado (sin release remoto aún)")
            }
        } catch (_: Exception) {
            Pair(EMBEDDED_CATALOG_JSON, "Catálogo local cargado (modo offline)")
        }
    }

    private fun parseCatalogJson(
        jsonText: String,
        existing: Map<String, CloudPackEntity>
    ): List<CloudPackEntity> {
        val root = JSONObject(jsonText)
        val arr: JSONArray = root.optJSONArray("packs") ?: JSONArray()
        val result = ArrayList<CloudPackEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val id = obj.getString("id")
            val prev = existing[id]
            val localExists = prev != null && prev.isDownloaded && File(prev.localPath).exists()
            result.add(
                CloudPackEntity(
                    id = id,
                    name = obj.getString("name"),
                    format = obj.getString("format"),
                    category = obj.getString("category"),
                    sizeBytes = obj.optLong("sizeBytes", 0L),
                    sha256 = obj.optString("sha256", ""),
                    url = obj.getString("url"),
                    localPath = if (localExists) prev!!.localPath else "",
                    isDownloaded = localExists
                )
            )
        }
        return result
    }

    private fun unzipInto(zipFile: File, destDir: File) {
        ZipInputStream(zipFile.inputStream()).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) continue
                val outFile = File(destDir, File(entry.name).name)
                FileOutputStream(outFile).use { fos ->
                    zis.copyTo(fos)
                }
                zis.closeEntry()
            }
        }
    }
}
