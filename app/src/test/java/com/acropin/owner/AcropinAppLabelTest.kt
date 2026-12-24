package com.acropin.owner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.LayerDrawable
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AcropinAppLabelTest {

  @Test
  fun `read app_name from context matches Tapzaika`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Tapzaika", appName)
  }

  private fun hasWhiteAndOrangeLogoPixels(bitmap: Bitmap): Boolean {
    var whitePixels = 0
    var orangePixels = 0
    for (y in 0 until bitmap.height step 2) {
      for (x in 0 until bitmap.width step 2) {
        val pixel = bitmap.getPixel(x, y)
        if (Color.alpha(pixel) < 128) continue
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        if (r > 220 && g > 220 && b > 220) whitePixels++
        if (r > 200 && g in 90..170 && b < 40) orangePixels++
      }
    }
    return whitePixels > 50 && orangePixels > 10
  }

  private fun extractBitmapFromForeground(fg: android.graphics.drawable.Drawable): Bitmap? {
    if (fg is BitmapDrawable) return fg.bitmap
    if (fg is LayerDrawable) {
      for (i in 0 until fg.numberOfLayers) {
        val layerBitmap = extractBitmapFromForeground(fg.getDrawable(i))
        if (layerBitmap != null) return layerBitmap
      }
    }
    return null
  }

  @Test
  fun `adaptive launcher icons render Acropin chef-hat A logo with matching 108dp bounds`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val resources = context.resources

    val fg = BitmapFactory.decodeResource(resources, R.drawable.acropin_launcher_icon_1024)
    assertNotNull("Launcher foreground image should decode", fg)
    assertEquals("Uploaded icon corner must be solid #090F1B", Color.rgb(0x09, 0x0F, 0x1B), fg.getPixel(0, 0))
    assertTrue("Foreground drawable must show Acropin white A and orange band", hasWhiteAndOrangeLogoPixels(fg))

    fun assertAdaptiveContainsLogo(resId: Int) {
      val drawable = ContextCompat.getDrawable(context, resId)
      assertNotNull("Drawable $resId must load", drawable)
      assertTrue("API 26+ mipmap $resId should resolve to AdaptiveIconDrawable", drawable is AdaptiveIconDrawable)
      val adaptive = drawable as AdaptiveIconDrawable
      assertNotNull("Adaptive background layer must be present", adaptive.background)
      assertNotNull("Adaptive foreground layer must be present", adaptive.foreground)
      assertTrue("Adaptive background must have positive intrinsic width", adaptive.background.intrinsicWidth > 0)
      assertEquals(
        "Adaptive background and foreground intrinsic widths should match 108dp",
        adaptive.background.intrinsicWidth,
        adaptive.foreground.intrinsicWidth
      )
      assertEquals(
        "Adaptive background and foreground intrinsic heights should match 108dp",
        adaptive.background.intrinsicHeight,
        adaptive.foreground.intrinsicHeight
      )
      val fgBitmap = extractBitmapFromForeground(adaptive.foreground)
      assertNotNull("Adaptive foreground must resolve to logo bitmap", fgBitmap)
      assertTrue("Adaptive launcher foreground must show Acropin white A and orange band", hasWhiteAndOrangeLogoPixels(fgBitmap!!))
    }

    assertAdaptiveContainsLogo(R.mipmap.ic_launcher)
    assertAdaptiveContainsLogo(R.mipmap.ic_launcher_round)
  }

  @Test
  @Config(sdk = [24])
  fun `legacy raster mipmap launcher icons render dark navy Acropin logo without any yellow ring`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val resources = context.resources

    val sq = BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)
    val rnd = BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher_round)
    assertNotNull("Square raster mipmap should decode", sq)
    assertNotNull("Round raster mipmap should decode", rnd)
    assertTrue("Square raster mipmap must show Acropin white A and orange band", hasWhiteAndOrangeLogoPixels(sq))
    assertTrue("Round raster mipmap must show Acropin white A and orange band", hasWhiteAndOrangeLogoPixels(rnd))
    assertEquals("Square mipmap corner must be solid #090F1B", Color.rgb(0x09, 0x0F, 0x1B), sq.getPixel(0, 0))
    assertEquals("Round raster launcher corners should be transparent", 0, Color.alpha(rnd.getPixel(0, 0)))
    assertEquals(
      "Round mipmap outer ring must be dark navy #090F1B with zero yellow ring",
      Color.rgb(0x09, 0x0F, 0x1B),
      rnd.getPixel(rnd.width / 2, 2)
    )
  }
}
