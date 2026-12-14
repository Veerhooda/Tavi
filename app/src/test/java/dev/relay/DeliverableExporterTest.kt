package dev.relay

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class DeliverableExporterTest {
    @Test fun markdownIncludesHeadingAndContent() {
        assertEquals("# Meeting notes\n\nFollow up tomorrow.\n",
            DeliverableExporter.markdown("Meeting notes", "  Follow up tomorrow.  "))
    }

    @Test fun blankTitleUsesSafeFallback() {
        assertEquals("# Tavi draft\n\nReady.\n",
            DeliverableExporter.markdown(" ", "Ready."))
    }

    @Test fun fileNamesAreSafeAndBounded() {
        assertEquals("meeting-follow-up", DeliverableExporter.safeFileName("Meeting / Follow-up!"))
        assertEquals("tavi-draft", DeliverableExporter.safeFileName("💙"))
        assertEquals(48, DeliverableExporter.safeFileName("A".repeat(80)).length)
    }

    @Test fun plainTextIsTrimmedAndEndsWithNewline() {
        assertEquals("A useful checklist\n", DeliverableExporter.plainText("  A useful checklist  "))
    }
}
