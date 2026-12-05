package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.IsoFormat
import com.example.model.SelectedGameIso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.zip.Inflater

/**
 * Parses real PSP ISO9660 and compressed CSO (CISO) images via Storage Access Framework
 * to extract authentic Disc ID, Title, and Region metadata from PSP_GAME/PARAM.SFO.
 */
object IsoMetadataParser {

    private const val SECTOR_SIZE = 2048
    private val BLOODLINES_IDS = mapOf(
        "ULUS10455" to "USA (NTSC-U)",
        "ULES01367" to "Europe (PAL)",
        "ULES01368" to "Europe / Multi (PAL)",
        "ULJM05571" to "Japan (NTSC-J)",
        "UCUS98744" to "USA Promo"
    )

    suspend fun parse(context: Context, uri: Uri): Result<SelectedGameIso> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = "Selected Game.iso"
            var sizeBytes = 0L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                        if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                    }
                }

            val lowerName = displayName.lowercase()
            val pfd = resolver.openFileDescriptor(uri, "r")
                ?: error("Unable to open selected file from storage.")

            pfd.use { descriptor ->
                val channel = FileInputChannelAdapter(descriptor.fileDescriptor)
                if (sizeBytes <= 0L) {
                    sizeBytes = descriptor.statSize.coerceAtLeast(0L)
                }

                val header = ByteArray(16)
                channel.readAt(0L, header)

                val isCso = header[0] == 'C'.code.toByte() &&
                    header[1] == 'I'.code.toByte() &&
                    header[2] == 'S'.code.toByte() &&
                    header[3] == 'O'.code.toByte()

                val format = when {
                    isCso -> IsoFormat.CSO
                    lowerName.endsWith(".iso") -> IsoFormat.ISO
                    lowerName.endsWith(".cso") -> IsoFormat.CSO
                    else -> IsoFormat.ISO
                }

                val sectorReader: SectorReader = if (isCso) {
                    CsoSectorReader(channel)
                } else {
                    RawIsoSectorReader(channel)
                }

                val sfoMap = runCatching { readParamSfo(sectorReader) }.getOrNull().orEmpty()
                val rawDiscId = sfoMap["DISC_ID"]?.trim().orEmpty().replace("-", "")
                val rawTitle = sfoMap["TITLE"]?.trim().orEmpty()

                val detectedBloodlines = BLOODLINES_IDS.containsKey(rawDiscId) ||
                    rawTitle.contains("Bloodlines", ignoreCase = true)

                val finalDiscId = rawDiscId.ifEmpty { "UNKNOWN" }
                val finalTitle = rawTitle.ifEmpty { displayName.substringBeforeLast('.') }
                val region = BLOODLINES_IDS[finalDiscId] ?: inferRegionFromId(finalDiscId)

                SelectedGameIso(
                    uriString = uri.toString(),
                    displayName = displayName,
                    discId = finalDiscId,
                    title = finalTitle,
                    region = region,
                    sizeBytes = sizeBytes,
                    format = format,
                    isBloodlinesDetected = detectedBloodlines,
                    lastPlayedEpochMs = System.currentTimeMillis()
                )
            }
        }
    }

    private fun inferRegionFromId(discId: String): String = when {
        discId.startsWith("ULUS") || discId.startsWith("UCUS") -> "USA (NTSC-U)"
        discId.startsWith("ULES") || discId.startsWith("UCES") -> "Europe (PAL)"
        discId.startsWith("ULJM") || discId.startsWith("UCJS") -> "Japan (NTSC-J)"
        discId.startsWith("ULAS") || discId.startsWith("UCAS") -> "Asia"
        else -> "PSP UMD"
    }

    private fun readParamSfo(reader: SectorReader): Map<String, String> {
        val pvd = reader.readSector(16)
        // Verify ISO9660 Primary Volume Descriptor: type=1, id="CD001"
        if (pvd.size < 200 || pvd[0].toInt() != 1 ||
            String(pvd, 1, 5, Charsets.US_ASCII) != "CD001"
        ) {
            return emptyMap()
        }

        val rootRecordOffset = 156
        val rootLba = readLeInt(pvd, rootRecordOffset + 2)
        val rootLen = readLeInt(pvd, rootRecordOffset + 10)
        val rootBytes = reader.readExtent(rootLba, rootLen)

        val pspGameEntry = findDirectoryEntry(rootBytes, "PSP_GAME") ?: return emptyMap()
        val pspGameBytes = reader.readExtent(pspGameEntry.lba, pspGameEntry.size)

        val paramSfoEntry = findDirectoryEntry(pspGameBytes, "PARAM.SFO") ?: return emptyMap()
        val sfoBytes = reader.readExtent(paramSfoEntry.lba, paramSfoEntry.size)
        return parseSfoBytes(sfoBytes)
    }

    private data class IsoDirEntry(val lba: Int, val size: Int)

    private fun findDirectoryEntry(dirBytes: ByteArray, targetName: String): IsoDirEntry? {
        var pos = 0
        while (pos < dirBytes.size) {
            val recordLen = dirBytes[pos].toInt() and 0xFF
            if (recordLen == 0) {
                val nextSector = ((pos / SECTOR_SIZE) + 1) * SECTOR_SIZE
                pos = nextSector
                continue
            }
            if (pos + recordLen > dirBytes.size) break
            val nameLen = dirBytes[pos + 32].toInt() and 0xFF
            if (pos + 33 + nameLen <= dirBytes.size && nameLen > 0) {
                val rawName = String(dirBytes, pos + 33, nameLen, Charsets.US_ASCII)
                    .substringBefore(';')
                if (rawName.equals(targetName, ignoreCase = true)) {
                    val lba = readLeInt(dirBytes, pos + 2)
                    val size = readLeInt(dirBytes, pos + 10)
                    return IsoDirEntry(lba, size)
                }
            }
            pos += recordLen
        }
        return null
    }

    private fun parseSfoBytes(bytes: ByteArray): Map<String, String> {
        if (bytes.size < 20) return emptyMap()
        if (bytes[0] != 0x00.toByte() || bytes[1] != 'P'.code.toByte() ||
            bytes[2] != 'S'.code.toByte() || bytes[3] != 'F'.code.toByte()
        ) {
            return emptyMap()
        }
        val keyTableStart = readLeInt(bytes, 8)
        val dataTableStart = readLeInt(bytes, 12)
        val entryCount = readLeInt(bytes, 16)
        val result = mutableMapOf<String, String>()

        for (i in 0 until entryCount) {
            val idxOffset = 20 + i * 16
            if (idxOffset + 16 > bytes.size) break
            val keyOffset = readLeShort(bytes, idxOffset)
            val dataFmt = readLeShort(bytes, idxOffset + 2)
            val dataLen = readLeInt(bytes, idxOffset + 4)
            val dataOffset = readLeInt(bytes, idxOffset + 12)

            val absKeyStart = keyTableStart + keyOffset
            if (absKeyStart >= bytes.size) continue
            var keyEnd = absKeyStart
            while (keyEnd < bytes.size && bytes[keyEnd].toInt() != 0) keyEnd++
            val key = String(bytes, absKeyStart, keyEnd - absKeyStart, Charsets.UTF_8)

            // UTF-8 string entry (0x0204)
            if (dataFmt == 0x0204 && dataLen > 0) {
                val absDataStart = dataTableStart + dataOffset
                val safeLen = dataLen.coerceAtMost((bytes.size - absDataStart).coerceAtLeast(0))
                if (safeLen > 0) {
                    val rawVal = String(bytes, absDataStart, safeLen, Charsets.UTF_8)
                    result[key] = rawVal.trimEnd('\u0000')
                }
            }
        }
        return result
    }

    private fun readLeInt(buf: ByteArray, offset: Int): Int {
        return (buf[offset].toInt() and 0xFF) or
            ((buf[offset + 1].toInt() and 0xFF) shl 8) or
            ((buf[offset + 2].toInt() and 0xFF) shl 16) or
            ((buf[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun readLeShort(buf: ByteArray, offset: Int): Int {
        return (buf[offset].toInt() and 0xFF) or
            ((buf[offset + 1].toInt() and 0xFF) shl 8)
    }

    private interface SectorReader {
        fun readSector(lba: Int): ByteArray
        fun readExtent(lba: Int, lengthBytes: Int): ByteArray {
            val safeLen = lengthBytes.coerceIn(0, 1024 * 1024)
            val sectorsNeeded = (safeLen + SECTOR_SIZE - 1) / SECTOR_SIZE
            val out = ByteArray(safeLen)
            var copied = 0
            for (i in 0 until sectorsNeeded) {
                val sec = readSector(lba + i)
                val toCopy = (safeLen - copied).coerceAtMost(sec.size)
                System.arraycopy(sec, 0, out, copied, toCopy)
                copied += toCopy
            }
            return out
        }
    }

    private class RawIsoSectorReader(private val channel: FileInputChannelAdapter) : SectorReader {
        override fun readSector(lba: Int): ByteArray {
            val out = ByteArray(SECTOR_SIZE)
            channel.readAt(lba.toLong() * SECTOR_SIZE, out)
            return out
        }
    }

    private class CsoSectorReader(private val channel: FileInputChannelAdapter) : SectorReader {
        private val header = ByteArray(24).also { channel.readAt(0L, it) }
        private val blockSize: Int
        private val align: Int
        private val totalBlocks: Int

        init {
            val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            bb.position(8)
            val totalBytes = bb.long
            blockSize = bb.int.coerceAtLeast(SECTOR_SIZE)
            val versionAndAlign = bb.int
            align = (versionAndAlign ushr 8) and 0xFF
            totalBlocks = ((totalBytes + blockSize - 1) / blockSize).toInt().coerceAtLeast(1)
        }

        override fun readSector(lba: Int): ByteArray {
            if (lba < 0 || lba >= totalBlocks) return ByteArray(SECTOR_SIZE)
            val indexBuf = ByteArray(8)
            channel.readAt(24L + lba.toLong() * 4L, indexBuf)
            val bb = ByteBuffer.wrap(indexBuf).order(ByteOrder.LITTLE_ENDIAN)
            val rawCurr = bb.int
            val rawNext = bb.int
            val uncompressed = (rawCurr and 0x80000000.toInt()) != 0
            val offset = (rawCurr.toLong() and 0x7FFFFFFFL) shl align
            val nextOffset = (rawNext.toLong() and 0x7FFFFFFFL) shl align
            val readLen = (nextOffset - offset).toInt().coerceIn(1, blockSize * 2)
            val compressed = ByteArray(readLen)
            channel.readAt(offset, compressed)

            if (uncompressed) {
                return compressed.copyOf(SECTOR_SIZE)
            }
            val inflater = Inflater(true)
            return try {
                inflater.setInput(compressed)
                val out = ByteArray(blockSize)
                inflater.inflate(out)
                out.copyOf(SECTOR_SIZE)
            } finally {
                inflater.end()
            }
        }
    }

    private class FileInputChannelAdapter(fd: java.io.FileDescriptor) {
        private val stream = java.io.FileInputStream(fd)
        private val fileChannel: FileChannel = stream.channel

        fun readAt(position: Long, destination: ByteArray) {
            val buffer = ByteBuffer.wrap(destination)
            var currentPos = position
            while (buffer.hasRemaining()) {
                val read = fileChannel.read(buffer, currentPos)
                if (read <= 0) break
                currentPos += read
            }
        }
    }
}
