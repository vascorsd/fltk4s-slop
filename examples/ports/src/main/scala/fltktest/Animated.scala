// Ported from FLTK `test/animated.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/animated.cxx
//   Copyright 1998-2022 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/animated.cxx: an alpha-blending benchmark. 48 RGBA frames (a
  * fading sphere and a moving translucent blob) drawn 24 times a second over
  * a dark red window, with clipping and a source offset.
  */
object Animated:
  // These constants define the image dimensions and
  // the number of frames of the animation
  val dim    = 256
  val frames = 48

  // Like the original's, the frames are never freed: they live as long as the program.
  private val img      = new Array[RgbImage](frames)
  private var curframe = 0
  private var win: DoubleWindow = null

  private def makeImages(): Unit =
    for i <- 0 until frames do
      val size = dim * dim * 4
      val data = new Array[Byte](size)

      // First a black box, 10x10 pixels in the top-left corner
      for x <- 0 until 10; y <- 0 until 10 do data(y * dim * 4 + x * 4 + 3) = 255.toByte

      // A fading sphere
      val alpha =
        if i < frames / 2 then (255 * (i / (frames.toFloat / 2))).toInt
        else (255 * (((frames / 2) - (i - frames / 2)) / (frames.toFloat / 2))).toInt
      val spherew = 60
      val spherex = (dim - spherew) / 2
      val maxdist = (spherew / 2) * (spherew / 2)
      for x <- spherex until spherex + spherew; y <- 20 until 20 + spherew do
        val distx = x - (spherex + spherew.toFloat / 2)
        val disty = y - (20 + spherew.toFloat / 2)
        val dist  = distx * distx + disty * disty
        if dist <= maxdist then
          val fill = dist / maxdist
          val grey = (fill * 255).toInt
          var myalpha = alpha
          if fill > 0.9 then myalpha = (myalpha * ((1.0f - fill) * 10).toInt) & 0xff // uchar arithmetic
          data(y * dim * 4 + x * 4 + 0) = grey.toByte
          data(y * dim * 4 + x * 4 + 1) = grey.toByte
          data(y * dim * 4 + x * 4 + 2) = grey.toByte
          data(y * dim * 4 + x * 4 + 3) = myalpha.toByte

      // A moving blob
      val pos     = (i / frames.toFloat) * 2 - 0.5f
      val xoffset = (pos * dim).toInt
      val yoffset = 2 * dim / 3
      val w       = dim / 4
      for x <- -w until w if x + xoffset >= 0 && x + xoffset < dim do
        for y <- yoffset - w until yoffset + w do
          val grey = math.abs(y - yoffset)
          data(y * dim * 4 + (x + xoffset) * 4 + 2) = grey.toByte
          data(y * dim * 4 + (x + xoffset) * 4 + 3) = 127.toByte

      img(i) = RgbImage(data, dim, dim, ColorDepth.Rgba8)

  private def cb(t: Timeout): Unit =
    win.redraw()
    t.repeat(1.0 / 24)
    curframe = (curframe + 1) % frames

  def main(args: Array[String]): Unit =
    win = DoubleWindow(256, 256, "Alpha rendering benchmark, watch CPU use")
    // Test both cx/cy offset and clipping. Both borders should have a 5-pixel edge,
    // and the upper-left black box should not be visible.
    win.draw { w =>
      Draw.clipped(5, 5, w.w - 5, w.h - 5) {
        img(curframe).drawExt(0, 0, dim, dim, 5, 5)
      }
    }
    win.color = Color.rgb(142, 0, 0)
    makeImages()
    win.end()
    win.show()
    App.addTimeout(1.0 / 24)(cb)
    App.run()
