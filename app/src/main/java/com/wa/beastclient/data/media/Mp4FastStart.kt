package com.wa.beastclient.data.media

import java.io.File
import java.io.RandomAccessFile

/**
 * Puts the MP4 `moov` box before `mdat`, so a player can start playing before the whole file is
 * downloaded (fast-start). Media3's in-app muxer usually does this already, but not always: when
 * the reserved space is too small it writes `moov` at the end, like Android's stock MediaMuxer.
 *
 * Only the box order changes. Every `stco` / `co64` chunk offset inside `moov` is moved by the
 * same delta, so the media bytes themselves stay untouched. No FFmpeg, no native code.
 */
object Mp4FastStart {
    private data class Box(val type: String, val start: Long, val size: Long, val headerSize: Int) {
        val end: Long get() = start + size
        val payloadStart: Long get() = start + headerSize
        val payloadSize: Long get() = size - headerSize
    }

    /** True when `moov` comes before `mdat` (already fast-start). */
    fun isFastStart(file: File): Boolean {
        val top = runCatching { topLevelBoxes(file) }.getOrNull() ?: return false
        val moov = top.firstOrNull { it.type == "moov" } ?: return false
        val mdat = top.firstOrNull { it.type == "mdat" } ?: return true
        return moov.start < mdat.start
    }

    /**
     * Rewrites [file] in place when its `moov` box sits after `mdat`. Returns true when the file
     * is fast-start afterwards (including when it already was).
     */
    fun ensureFastStart(file: File): Boolean {
        if (!file.exists() || file.length() < 16L) return false
        val top = runCatching { topLevelBoxes(file) }.getOrNull() ?: return false
        val moov = top.firstOrNull { it.type == "moov" } ?: return false
        val mdat = top.firstOrNull { it.type == "mdat" } ?: return isFastStart(file)
        if (moov.start < mdat.start) return true
        // Fragmented files (moof) are already streamable; never rewrite them.
        if (top.any { it.type == "moof" }) return isFastStart(file)

        val newOrder = ArrayList<Box>(top.size)
        for (box in top) {
            if (box.type == "moov") continue
            if (box === mdat) newOrder += moov
            newOrder += box
        }
        val newMdatStart = newOrder.takeWhile { it !== mdat }.sumOf { it.size }
        val delta = newMdatStart - mdat.start

        val moovBytes = ByteArray(moov.size.toInt())
        RandomAccessFile(file, "r").use { raf ->
            raf.seek(moov.start)
            raf.readFully(moovBytes)
        }
        val patched = runCatching { patchChunkOffsets(moovBytes, moov.headerSize, delta) }.getOrNull()
            ?: return false

        val tmp = File(file.parentFile, "${file.name}.faststart.tmp")
        try {
            RandomAccessFile(file, "r").use { src ->
                RandomAccessFile(tmp, "rw").use { dst ->
                    dst.setLength(0L)
                    val buf = ByteArray(64 * 1024)
                    for (box in newOrder) {
                        if (box === moov) {
                            dst.write(patched)
                        } else {
                            src.seek(box.start)
                            var left = box.size
                            while (left > 0L) {
                                val n = src.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                                if (n <= 0) error("truncated mp4 box ${box.type}")
                                dst.write(buf, 0, n)
                                left -= n
                            }
                        }
                    }
                }
            }
            if (!tmp.renameTo(file)) {
                // Some file systems refuse rename over an existing file.
                java.nio.file.Files.move(
                    tmp.toPath(),
                    file.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING
                )
            }
            return isFastStart(file)
        } catch (_: Throwable) {
            runCatching { tmp.delete() }
            return false
        }
    }

    private fun topLevelBoxes(file: File): List<Box> {
        val boxes = ArrayList<Box>()
        RandomAccessFile(file, "r").use { raf ->
            val length = raf.length()
            var pos = 0L
            while (pos + 8L <= length) {
                raf.seek(pos)
                val size32 = raf.readInt().toLong() and 0xFFFFFFFFL
                val typeBytes = ByteArray(4)
                raf.readFully(typeBytes)
                val type = String(typeBytes, Charsets.ISO_8859_1)
                var header = 8
                val size = when (size32) {
                    1L -> {
                        val large = raf.readLong()
                        header = 16
                        large
                    }
                    0L -> length - pos
                    else -> size32
                }
                if (size < header || pos + size > length) break
                boxes += Box(type, pos, size, header)
                pos += size
            }
        }
        return boxes
    }

    /**
     * Walks the box tree inside `moov` and adds [delta] to every chunk offset. Copies the whole
     * `moov` box; the input bytes are not modified.
     */
    private fun patchChunkOffsets(moov: ByteArray, moovHeader: Int, delta: Long): ByteArray {
        val out = moov.copyOf()
        var entries = 0
        fun walk(start: Int, end: Int) {
            var p = start
            while (p + 8 <= end) {
                val size = readU32(out, p).toLong()
                if (size < 8L) return
                val type = String(out, p + 4, 4, Charsets.ISO_8859_1)
                val header = if (size == 1L) {
                    if (p + 16 > end) return
                    readU64(out, p + 8)
                } else 8
                val boxSize = if (size == 1L) header else size
                if (boxSize < header || p + boxSize > end) return
                val payload = p + header.toInt()
                val boxEnd = p + boxSize.toInt()
                when (type) {
                    "stco" -> {
                        if (payload + 8 <= boxEnd) {
                            val count = readU32(out, payload + 4)
                            val first = payload + 8
                            if (first + count * 4 <= boxEnd) {
                                for (i in 0 until count) {
                                    val at = first + i * 4
                                    val old = readU32(out, at).toLong() and 0xFFFFFFFFL
                                    val moved = old + delta
                                    if (moved !in 0..0xFFFFFFFFL) error("stco offset out of range")
                                    writeU32(out, at, moved.toInt())
                                    entries++
                                }
                            }
                        }
                    }
                    "co64" -> {
                        if (payload + 8 <= boxEnd) {
                            val count = readU32(out, payload + 4)
                            val first = payload + 8
                            if (first + count * 8 <= boxEnd) {
                                for (i in 0 until count) {
                                    val at = first + i * 8
                                    val moved = readU64(out, at) + delta
                                    if (moved < 0) error("co64 offset out of range")
                                    writeU64(out, at, moved)
                                    entries++
                                }
                            }
                        }
                    }
                    "moov", "trak", "mdia", "minf", "stbl", "edts", "udta", "mvex" ->
                        walk(payload, boxEnd)
                    "meta" ->
                        // meta is a full box: 4 bytes of version/flags before its children.
                        walk(payload + 4, boxEnd)
                }
                p = boxEnd
            }
        }
        walk(moovHeader, out.size)
        if (entries == 0) error("moov has no chunk offsets")
        return out
    }

    private fun readU32(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0xFF) shl 24) or
            ((b[at + 1].toInt() and 0xFF) shl 16) or
            ((b[at + 2].toInt() and 0xFF) shl 8) or
            (b[at + 3].toInt() and 0xFF)

    private fun writeU32(b: ByteArray, at: Int, value: Int) {
        b[at] = (value ushr 24).toByte()
        b[at + 1] = (value ushr 16).toByte()
        b[at + 2] = (value ushr 8).toByte()
        b[at + 3] = value.toByte()
    }

    private fun readU64(b: ByteArray, at: Int): Long =
        (readU32(b, at).toLong() shl 32) or (readU32(b, at + 4).toLong() and 0xFFFFFFFFL)

    private fun writeU64(b: ByteArray, at: Int, value: Long) {
        writeU32(b, at, (value ushr 32).toInt())
        writeU32(b, at + 4, (value and 0xFFFFFFFFL).toInt())
    }
}
