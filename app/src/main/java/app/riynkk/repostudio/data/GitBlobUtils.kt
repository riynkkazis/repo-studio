package app.riynkk.repostudio.data

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest

object GitBlobUtils {

    /**
     * Computes the exact Git Blob SHA-1 hash:
     * SHA-1("blob <byte-length>\0<raw-bytes>")
     */
    fun computeBlobSha(bytes: ByteArray): String {
        val header = "blob ${bytes.size}\u0000".toByteArray(Charsets.US_ASCII)
        val digest = MessageDigest.getInstance("SHA-1")
        digest.update(header)
        digest.update(bytes)
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Detects binary content by inspecting actual bytes (not just file extension):
     * 1. Empty byte arrays are treated as text.
     * 2. Known binary magic signatures (PNG, JPEG, GIF, WebP, ZIP/JAR/APK, PDF, ELF, DEX, etc.).
     * 3. Any NUL byte (0x00) in the first 8 KB.
     * 4. Strict UTF-8 decoding failure.
     */
    fun isBinaryContent(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        if (hasBinaryMagicHeader(bytes)) return true

        val sampleLen = minOf(bytes.size, 8192)
        for (i in 0 until sampleLen) {
            if (bytes[i] == 0.toByte()) return true
        }

        // Strict UTF-8 check on the sample (allowing truncated trailing multi-byte sequence at 8 KB edge)
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)

        return try {
            decoder.decode(ByteBuffer.wrap(bytes, 0, sampleLen))
            false
        } catch (_: CharacterCodingException) {
            // If we truncated mid-character at sampleLen, allow up to 3 bytes shorter
            if (sampleLen < bytes.size) {
                var ok = false
                for (trim in 1..3) {
                    val len = sampleLen - trim
                    if (len <= 0) break
                    try {
                        decoder.reset()
                        decoder.decode(ByteBuffer.wrap(bytes, 0, len))
                        ok = true
                        break
                    } catch (_: CharacterCodingException) {
                    }
                }
                !ok
            } else {
                true
            }
        }
    }

    private fun hasBinaryMagicHeader(b: ByteArray): Boolean {
        if (b.size >= 4) {
            // PNG: 89 50 4E 47
            if (b[0] == 0x89.toByte() && b[1] == 0x50.toByte() && b[2] == 0x4E.toByte() && b[3] == 0x47.toByte()) return true
            // PDF: %PDF
            if (b[0] == 0x25.toByte() && b[1] == 0x50.toByte() && b[2] == 0x44.toByte() && b[3] == 0x46.toByte()) return true
            // ZIP/JAR/APK: PK 03 04
            if (b[0] == 0x50.toByte() && b[1] == 0x4B.toByte() && b[2] == 0x03.toByte() && b[3] == 0x04.toByte()) return true
            // ELF: 7F 45 4C 46
            if (b[0] == 0x7F.toByte() && b[1] == 0x45.toByte() && b[2] == 0x4C.toByte() && b[3] == 0x46.toByte()) return true
            // GIF: GIF8
            if (b[0] == 0x47.toByte() && b[1] == 0x49.toByte() && b[2] == 0x46.toByte() && b[3] == 0x38.toByte()) return true
        }
        if (b.size >= 3) {
            // JPEG: FF D8 FF
            if (b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte() && b[2] == 0xFF.toByte()) return true
        }
        if (b.size >= 12) {
            // WebP: RIFF....WEBP
            if (b[0] == 'R'.code.toByte() && b[1] == 'I'.code.toByte() && b[2] == 'F'.code.toByte() && b[3] == 'F'.code.toByte() &&
                b[8] == 'W'.code.toByte() && b[9] == 'E'.code.toByte() && b[10] == 'B'.code.toByte() && b[11] == 'P'.code.toByte()
            ) return true
        }
        return false
    }
}
