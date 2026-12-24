package com.acropin.owner

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import com.acropin.owner.data.model.DiningTable
import com.acropin.owner.ui.screens.TableQrPdf
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

// PdfDocument requires Android's native PDF writer, unavailable in Robolectric.
class TableQrDocumentTest {
    @Test fun exportedPdfOpensAsOneA6Page() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val table = DiningTable("Table 12", "Garden", 4, "https://example.org/browse/cafe#t=demo")
        val file = File.createTempFile("menu", ".pdf", context.cacheDir)
        try {
            file.outputStream().use { TableQrPdf("Garden Café", table).write(it) }
            val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(fd)
            try {
                assertEquals(1, renderer.pageCount)
                val page = renderer.openPage(0)
                try {
                    assertEquals(298, page.width)
                    assertEquals(420, page.height)
                } finally {
                    page.close()
                }
            } finally {
                renderer.close()
            }
        } finally {
            file.delete()
        }
    }
}
