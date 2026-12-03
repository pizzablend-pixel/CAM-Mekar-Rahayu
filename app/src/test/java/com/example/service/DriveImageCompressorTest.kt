package com.example.service

import com.example.data.model.DriveCompressionMode
import org.junit.Assert.assertEquals
import org.junit.Test

class DriveImageCompressorTest {

    @Test
    fun calculateTargetDimensions_downscalesLandscapeKeepingAspectRatio() {
        val (w, h) = DriveImageCompressor.calculateTargetDimensions(
            srcWidth = 4000,
            srcHeight = 3000,
            maxLongSidePx = DriveCompressionMode.STANDARD.maxLongSidePx
        )
        assertEquals(1600, w)
        assertEquals(1200, h)
    }

    @Test
    fun calculateTargetDimensions_downscalesPortraitKeepingAspectRatio() {
        val (w, h) = DriveImageCompressor.calculateTargetDimensions(
            srcWidth = 3000,
            srcHeight = 6000,
            maxLongSidePx = DriveCompressionMode.HD.maxLongSidePx
        )
        assertEquals(2048, w)
        assertEquals(4096, h)
    }

    @Test
    fun calculateTargetDimensions_neverUpscalesSmallerImage() {
        val (w, h) = DriveImageCompressor.calculateTargetDimensions(
            srcWidth = 1080,
            srcHeight = 1440,
            maxLongSidePx = DriveCompressionMode.STANDARD.maxLongSidePx
        )
        assertEquals(1080, w)
        assertEquals(1440, h)
    }

    @Test
    fun normalizeToJpegFileName_convertsNonJpgExtensionsAndPreservesName() {
        assertEquals("Proyek_Before_20261120.jpg", DriveImageCompressor.normalizeToJpegFileName("Proyek_Before_20261120.png"))
        assertEquals("Proyek_After_20261120.jpg", DriveImageCompressor.normalizeToJpegFileName("Proyek_After_20261120.webp"))
        assertEquals("Proyek_BA_20261120.jpg", DriveImageCompressor.normalizeToJpegFileName("Proyek_BA_20261120.jpeg"))
        assertEquals("Proyek_Umum.jpg", DriveImageCompressor.normalizeToJpegFileName("Proyek_Umum.jpg"))
        assertEquals("Proyek_NoExt.jpg", DriveImageCompressor.normalizeToJpegFileName("Proyek_NoExt"))
    }

    @Test
    fun formatFileSize_formatsKilobytesAndMegabytesCleanly() {
        assertEquals("240 KB", DriveImageCompressor.formatFileSize(240L * 1024L))
        assertEquals("3.8 MB", DriveImageCompressor.formatFileSize((3.8 * 1024 * 1024).toLong()))
    }

    @Test
    fun compressionModeSpecs_matchWhatsAppStandards() {
        assertEquals(1600, DriveCompressionMode.STANDARD.maxLongSidePx)
        assertEquals(78, DriveCompressionMode.STANDARD.jpegQuality)
        assertEquals(4096, DriveCompressionMode.HD.maxLongSidePx)
        assertEquals(85, DriveCompressionMode.HD.jpegQuality)
        assertEquals(DriveCompressionMode.STANDARD, DriveCompressionMode.fromStorageKey(null))
        assertEquals(DriveCompressionMode.HD, DriveCompressionMode.fromStorageKey("hd"))
    }

    @Test
    fun buildDirectUploadPayload_preservesOriginalFileWithoutTempCopyOrRecompression() {
        val tempFile = java.io.File.createTempFile("precompressed_test_", ".jpg")
        try {
            val payloadBytes = ByteArray(150 * 1024) { 1 }
            tempFile.writeBytes(payloadBytes)

            val payload = DriveImageCompressor.buildDirectUploadPayload(
                sourceFile = tempFile,
                originalFileName = "Proyek01_Before_20261121.jpg",
                mode = DriveCompressionMode.STANDARD
            )

            assertEquals(tempFile, payload.uploadFile)
            assertEquals("Proyek01_Before_20261121.jpg", payload.uploadFileName)
            assertEquals(payloadBytes.size.toLong(), payload.originalSizeBytes)
            assertEquals(payloadBytes.size.toLong(), payload.outputSizeBytes)
            assertEquals(false, payload.isTempFile)
            assertEquals(false, payload.usedFallback)
            assertEquals(true, payload.skippedRecompression)
            assertEquals("150 KB (Langsung)", payload.formatSavingsLabel())

            // cleanupTempFile must NOT delete the original pre-compressed file
            payload.cleanupTempFile()
            assertEquals(true, tempFile.exists())
        } finally {
            tempFile.delete()
        }
    }
}
