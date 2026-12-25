package com.wa.beastclient.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files

class Mp4FastStartTest {
    private fun box(type: String, payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(ByteBuffer.allocate(4).putInt(8 + payload.size).array())
        out.write(type.toByteArray(Charsets.ISO_8859_1))
        out.write(payload)
        return out.toByteArray()
    }

    private fun fullBox(type: String, body: ByteArray): ByteArray {
        val payload = ByteArrayOutputStream()
        payload.write(byteArrayOf(0, 0, 0, 0))
        payload.write(body)
        return box(type, payload.toByteArray())
    }

    private fun stco(offsets: IntArray): ByteArray {
        val body = ByteArrayOutputStream()
        body.write(ByteBuffer.allocate(4).putInt(offsets.size).array())
        offsets.forEach { body.write(ByteBuffer.allocate(4).putInt(it).array()) }
        return fullBox("stco", body.toByteArray())
    }

    private fun moovWith(offsets: IntArray): ByteArray {
        val stbl = box("stbl", stco(offsets))
        val minf = box("minf", stbl)
        val mdia = box("mdia", minf)
        val trak = box("trak", mdia)
        return box("moov", trak)
    }

    private fun writeFile(bytes: ByteArray): File =
        Files.createTempFile("mp4-faststart", ".mp4").toFile().also { it.writeBytes(bytes) }

    private fun readBoxes(file: File): List<Pair<String, Int>> {
        val bytes = file.readBytes()
        val out = ArrayList<Pair<String, Int>>()
        var p = 0
        while (p + 8 <= bytes.size) {
            val size = ByteBuffer.wrap(bytes, p, 4).int
            val type = String(bytes, p + 4, 4, Charsets.ISO_8859_1)
            out += type to size
            p += size
        }
        return out
    }

    @Test
    fun ensureFastStart_movesMoovBeforeMdatAndPatchesChunkOffsets() {
        val ftyp = box("ftyp", "isom".toByteArray() + byteArrayOf(0, 0, 0, 0))
        val mdat = box("mdat", ByteArray(200) { 7 })
        // mdat payload starts at ftyp.size + 8.
        val oldPayload = ftyp.size + 8
        val moov = moovWith(intArrayOf(oldPayload, oldPayload + 50))
        val file = writeFile(ftyp + mdat + moov)
        try {
            assertFalse(Mp4FastStart.isFastStart(file))
            assertTrue(Mp4FastStart.ensureFastStart(file))
            assertTrue(Mp4FastStart.isFastStart(file))

            val boxes = readBoxes(file)
            assertEquals(listOf("ftyp", "moov", "mdat"), boxes.map { it.first })
            // Second call is a no-op that still reports success.
            assertTrue(Mp4FastStart.ensureFastStart(file))
            assertTrue(Mp4FastStart.isFastStart(file))

            val bytes = file.readBytes()
            val newMdatPayload = ftyp.size + moov.size + 8
            val moovStart = ftyp.size
            // moov(header) -> trak(header) -> mdia(header) -> minf(header) -> stbl(header) -> stco
            val stcoPayload = moovStart + 8 * 5 + 8
            val count = ByteBuffer.wrap(bytes, stcoPayload + 4, 4).int
            assertEquals(2, count)
            val first = ByteBuffer.wrap(bytes, stcoPayload + 8, 4).int
            val second = ByteBuffer.wrap(bytes, stcoPayload + 12, 4).int
            assertEquals(newMdatPayload, first)
            assertEquals(newMdatPayload + 50, second)
        } finally {
            file.delete()
        }
    }

    @Test
    fun ensureFastStart_leavesAlreadyFastStartFileAlone() {
        val ftyp = box("ftyp", "isom".toByteArray() + byteArrayOf(0, 0, 0, 0))
        val moov = moovWith(intArrayOf(ftyp.size + 8 + 8))
        val mdat = box("mdat", ByteArray(32) { 1 })
        val bytes = ftyp + moov + mdat
        val file = writeFile(bytes)
        try {
            assertTrue(Mp4FastStart.isFastStart(file))
            assertTrue(Mp4FastStart.ensureFastStart(file))
            assertTrue(bytes.contentEquals(file.readBytes()))
        } finally {
            file.delete()
        }
    }
}
