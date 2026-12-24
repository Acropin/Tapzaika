package com.acropin.owner

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.acropin.owner.data.model.DiningTable
import com.acropin.owner.ui.screens.TableQrActions
import com.acropin.owner.ui.screens.TableQrPdf
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.acropin.owner.data.model.QrCodeGenerator
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TableQrTest {
    @get:Rule val compose = createComposeRule()

    private val table = DiningTable("Table 12", "Garden", 4,
        "https://example.org/browse/cafe#t=demo_1234567890abcdef1234567890abcdef",
        tableToken = "demo_1234567890abcdef1234567890abcdef", serverId = "12")

    @Test fun savedTablesAreStaticAndCannotRotate() {
        compose.setContent { TableQrActions("Garden Café", table) }
        compose.onNodeWithTag("static_table_qr_notice").assertIsDisplayed()
        compose.onNodeWithText("Download PDF").assertIsEnabled()
        compose.onNodeWithText("Share PDF").assertIsEnabled()
        compose.onNodeWithText("Print").assertIsEnabled()
        compose.onNodeWithContentDescription("More QR options").assertDoesNotExist()
        compose.onNodeWithTag("rotate_table_qr_btn").assertDoesNotExist()
        compose.onNodeWithTag("confirm_rotate_table_qr_btn").assertDoesNotExist()
    }

    @Test fun previewTablesCannotExportOrRotate() {
        compose.setContent { TableQrActions("Demo", table.copy(serverId = null)) }
        compose.onNodeWithText("Download PDF").assertDoesNotExist()
        compose.onNodeWithContentDescription("More QR options").assertDoesNotExist()
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun printableCardMatchesTableIncludingTokenAndQuietZone() {
        val pdf = TableQrPdf("Garden Café", table.copy(tableNumber = "Table / 12"))
        assertEquals("Menu-Table-12.pdf", pdf.filename)
        val image = Bitmap.createBitmap(596, 840, Bitmap.Config.ARGB_8888)
        pdf.drawCard(Canvas(image).apply { scale(2f, 2f) })
        val qr = QrCodeGenerator.encode(table.qrPayload)
        val unit = 432f / (qr.size + 8)
        for (y in -4 until qr.size + 4) for (x in -4 until qr.size + 4) {
            val dark = x in 0 until qr.size && y in 0 until qr.size && qr[x, y]
            val pixel = image.getPixel(82 + ((x + 4.5f) * unit).toInt(), 184 + ((y + 4.5f) * unit).toInt())
            assertEquals("Module $x, $y", if (dark) Color.BLACK else Color.WHITE, pixel)
        }
    }
}
