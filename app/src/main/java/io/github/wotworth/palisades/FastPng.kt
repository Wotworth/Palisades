package io.github.wotworth.palisades

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import kotlin.math.abs

/**
 * PH1-01, PH1-02: the tile's finished pictures as PNG, written quickly. Android's own PNG writer spends
 * about as long squeezing a picture as version 2 takes to paint a glide picture, and a glide is twenty
 * of them every quarter hour. These files live in the cache for one quarter hour, so they are packed
 * lightly instead: every pixel is kept exactly; the file is a little bigger.
 *
 * Opaque pictures only (the launcher's tiles are): 8-bit RGB, one row filter chosen per row.
 */
object FastPng {
    private val SIGNATURE = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10)

    /** Writes [bmp] to [out] and returns true, or writes nothing and returns false if any pixel is see-through. */
    fun write(bmp: Bitmap, out: OutputStream, effort: Int = PalisadesTokens.Launcher.PNG_EFFORT): Boolean {
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        return write(px, w, h, out, effort)
    }

    fun write(px: IntArray, w: Int, h: Int, out: OutputStream, effort: Int = PalisadesTokens.Launcher.PNG_EFFORT): Boolean {
        for (p in px) if (p ushr 24 != 0xFF) return false
        val stride = w * 3
        // Each row: one filter byte, then the row filtered. "Sub" takes the pixel to the left away, "Up" the
        // pixel above; the one that leaves the smaller numbers packs better.
        val raw = ByteArray((stride + 1) * h)
        val cur = ByteArray(stride); val prev = ByteArray(stride)
        var o = 0
        for (y in 0 until h) {
            var i = 0; val row = y * w
            for (x in 0 until w) {
                val p = px[row + x]
                cur[i++] = (p shr 16).toByte(); cur[i++] = (p shr 8).toByte(); cur[i++] = p.toByte()
            }
            var sub = 0L; var up = 0L
            for (k in 0 until stride) {
                val c = cur[k].toInt() and 0xFF
                val left = if (k >= 3) cur[k - 3].toInt() and 0xFF else 0
                sub += abs((c - left).toByte().toInt()); up += abs((c - (prev[k].toInt() and 0xFF)).toByte().toInt())
            }
            if (sub <= up) {
                raw[o++] = 1
                for (k in 0 until stride) raw[o++] = ((cur[k].toInt() and 0xFF) - (if (k >= 3) cur[k - 3].toInt() and 0xFF else 0)).toByte()
            } else {
                raw[o++] = 2
                for (k in 0 until stride) raw[o++] = ((cur[k].toInt() and 0xFF) - (prev[k].toInt() and 0xFF)).toByte()
            }
            System.arraycopy(cur, 0, prev, 0, stride)
        }
        val packed = ByteArrayOutputStream(raw.size / 2)
        val deflater = Deflater(effort)
        try {
            deflater.setInput(raw); deflater.finish()
            val buf = ByteArray(64 * 1024)
            while (!deflater.finished()) packed.write(buf, 0, deflater.deflate(buf))
        } finally { deflater.end() }

        val header = ByteArrayOutputStream(13)
        DataOutputStream(header).apply { writeInt(w); writeInt(h); writeByte(8); writeByte(2); writeByte(0); writeByte(0); writeByte(0) }
        out.write(SIGNATURE)
        chunk(out, "IHDR", header.toByteArray())
        chunk(out, "IDAT", packed.toByteArray())
        chunk(out, "IEND", ByteArray(0))
        return true
    }

    private fun chunk(out: OutputStream, type: String, data: ByteArray) {
        val name = type.toByteArray(Charsets.US_ASCII)
        val crc = CRC32().apply { update(name); update(data) }
        DataOutputStream(out).apply { writeInt(data.size); write(name); write(data); writeInt(crc.value.toInt()); flush() }
    }
}
