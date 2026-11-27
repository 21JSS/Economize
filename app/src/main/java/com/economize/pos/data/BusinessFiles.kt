package com.economize.pos.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.economize.pos.domain.*
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.File
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream

private const val MAX_ARCHIVE_BYTES = 64L * 1024 * 1024

private fun InputStream.copyLimitedTo(out: OutputStream, limit: Long) {
    val buffer = ByteArray(32768)
    var total = 0L
    while (true) {
        val n = read(buffer)
        if (n < 0) break
        total += n
        require(total <= limit)
        out.write(buffer, 0, n)
    }
}

object Logo {
    fun decode(text: String): Bitmap {
        require(text.length <= 1_500_000)
        val bytes = Base64.decode(text, Base64.DEFAULT)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth in 1..512 && bounds.outHeight in 1..512)
        return requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
    }

    fun prepare(bytes: ByteArray): String {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0)
        val options = BitmapFactory.Options().apply { inSampleSize = 1 }
        while (
            maxOf(bounds.outWidth, bounds.outHeight).toLong() > 512L * options.inSampleSize
        ) options.inSampleSize *= 2
        val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options))
        val out = ByteArrayOutputStream()
        try {
            require(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
        } finally {
            bitmap.recycle()
        }
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}

@OptIn(ExperimentalSerializationApi::class)
class BusinessFiles @Inject constructor(@ApplicationContext context: Context) {
    private val resolver = context.contentResolver
    private val cache = context.cacheDir

    private fun <T> withStagingFile(block: (File) -> T): T {
        val staging = File.createTempFile("transfer-", ".tmp", cache)
        return try { block(staging) } finally { staging.delete() }
    }

    suspend fun logo(uri: Uri) =
        withContext(Dispatchers.IO) {
            val bytes = ByteArrayOutputStream()
            requireNotNull(resolver.openInputStream(uri)).use { it.copyLimitedTo(bytes, 20L * 1024 * 1024) }
            Logo.prepare(bytes.toByteArray())
        }

    suspend fun read(uri: Uri) =
        withContext(Dispatchers.IO) {
            withStagingFile { staging ->
                requireNotNull(resolver.openInputStream(uri)).use { input ->
                    staging.outputStream().use { output -> input.copyLimitedTo(output, MAX_ARCHIVE_BYTES) }
                }
                staging.inputStream().buffered().use { Json.decodeFromStream<Archive>(it) }.also {
                    validateArchive(it)
                    it.profile.logo?.let { encoded -> Logo.decode(encoded).recycle() }
                }
            }
        }

    suspend fun write(uri: Uri, archive: Archive, csv: Boolean) =
        withContext(Dispatchers.IO) {
            withStagingFile { staging ->
                if (csv) staging.bufferedWriter().use { it.write(historyCsv(archive)) }
                else {
                    staging.outputStream().buffered().use { Json.encodeToStream(archive, it) }
                    require(staging.length() <= MAX_ARCHIVE_BYTES)
                }
                requireNotNull(resolver.openOutputStream(uri, "wt")).use { out ->
                    staging.inputStream().use { it.copyTo(out) }
                }
            }
            Unit
        }
}

fun historyCsv(a: Archive): String {
    fun cell(s: String): String {
        val safe =
            if (
                s.trimStart().firstOrNull() in listOf('=', '+', '-', '@') ||
                    s.startsWith('\t') ||
                    s.startsWith('\r')
            )
                "'$s"
            else s
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }
    val rows =
        a.sales.map { s ->
            s.date to
                listOf(
                    s.id,
                    "Venta",
                    if (s.status == SaleStatus.VOID) "Anulada" else "Registrada",
                    "Venta",
                    Money.edit(s.total),
                    a.profile.currency,
                    "Catálogo",
                    s.note,
                )
        } +
            a.movements.map { m ->
                m.date to
                    listOf(
                        m.id,
                        m.type.name,
                        "Registrado",
                        m.concept,
                        Money.edit(m.amount),
                        a.profile.currency,
                        m.category,
                        m.note,
                    )
            }
    return buildString {
        append("\uFEFFFecha,ID,Tipo,Estado,Concepto,Importe,Moneda,Categoría,Nota\r\n")
        rows
            .sortedByDescending { it.first }
            .forEach { (time, fields) ->
                append(
                        (listOf(Instant.ofEpochMilli(time).toString()) + fields).joinToString(",") {
                            cell(it)
                        }
                    )
                    .append("\r\n")
            }
    }
}
