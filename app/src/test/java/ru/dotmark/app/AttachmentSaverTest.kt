package ru.dotmark.app

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.dotmark.app.data.AttachmentSaver

class AttachmentSaverTest {

    @Test
    fun sanitizeFileName_removesUnsafeCharactersAndPreservesCyrillicAndExtension() {
        assertEquals(
            "Домашнее_ задание_1_2.pdf",
            AttachmentSaver.sanitizeFileName("  Домашнее: задание/1*2.pdf  ")
        )
        assertEquals(
            "отчёт_2026_12.docx",
            AttachmentSaver.sanitizeFileName("отчёт?2026|12.docx")
        )
    }

    @Test
    fun sanitizeFileName_blankAndOnlyDotsFallBackToFile() {
        assertEquals("file", AttachmentSaver.sanitizeFileName(""))
        assertEquals("file", AttachmentSaver.sanitizeFileName("   "))
        assertEquals("file", AttachmentSaver.sanitizeFileName("..."))
    }

    @Test
    fun guessMimeType_handlesCommonAndUnknownExtensions() {
        assertEquals("application/pdf", AttachmentSaver.guessMimeType("task.pdf"))
        assertEquals(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            AttachmentSaver.guessMimeType("Домашка.DOCX")
        )
        assertEquals("image/png", AttachmentSaver.guessMimeType("diagram.png"))
        assertEquals("application/octet-stream", AttachmentSaver.guessMimeType("archive.unknownext123"))
        assertEquals("application/octet-stream", AttachmentSaver.guessMimeType("noext"))
    }
}
