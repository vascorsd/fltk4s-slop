// Ported from MoonFLTK `examples/fltk/unittest_symbol.lua`
//   https://github.com/stetre/moonfltk/blob/8c63723dbbc85e41be97e3a4685ab66e4ea72e7b/examples/fltk/unittest_symbol.lua
//   Copyright (c) 2016 Stefano Trettel. MIT: examples/upstream/licenses/moonfltk-MIT.txt
// which was itself ported from FLTK `test/unittest_symbol.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_symbol.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package moonfltk

import scala.util.Using

import fltk.*

/** moonfltk examples/fltk/unittest_symbol.lua (MIT, (c) 2016 Stefano
  * Trettel; derived from FLTK's test/unittest_symbol.cxx): text with `@`
  * symbols, with `measure()` boxes. The selfTest also adds a symbol of its
  * own through `Draw.addSymbol`.
  */
object UnittestSymbol extends harness.Example:
  def source = harness.Source.moonFltk("examples/fltk/unittest_symbol.lua", harness.Source.fltk("test/unittest_symbol.cxx"))

  def drawTextAndBoxes(txt: String, x: Int, y: Int): Unit =
    val (wo, ho) = Draw.measure(txt, 0, drawSymbols = true)
    // draw the measure() rect
    Draw.setDrawColor(Color.Red)
    Draw.rect(x, y, wo, ho)
    // draw the text with symbols enabled
    Draw.setDrawColor(Color.Black)
    Draw.drawTextBox(txt, x, y, 10, 10, Align.Inside | Align.Top | Align.Left, drawSymbols = true)

  private var self: CustomWidget = null

  def run(): Unit =
    val win = Window(0, 0, 400, 600, "symbol text")
    self = CustomWidget(0, 0, 400, 600)
    self.draw({ w =>
      val (x0, y0, w0, h0) = (w.x, w.y, w.w, w.h)
      Draw.clipped(x0, y0, w0, h0) { // reset local clipping
        // slightly off-white background
        Draw.setDrawColor(Color.grayRamp(24 - 3))
        Draw.rectf(x0, y0, w0, h0)
        val fsize = 25
        Draw.setFont(Font.Helvetica, fsize)
        var (xx, yy) = (x0 + 10, y0 + 10)
        for t <- Seq("Text", "@->", "@-> ", "@-> Rt Arrow", "Lt Arrow @<-", "@-> Rt/Lt @<-", "@@ At/Lt @<-", "@-> Lt/At @@", "@@ At/At @@") do
          drawTextAndBoxes(t, xx, yy); yy += fsize + 10
        xx = x0 + 200; yy = y0 + 10
        for (t, lines) <- Seq("Line1\nLine2" -> 2, "@-> Line1\nLine2 @<-" -> 2, "@-> Line1\nLine2\nLine3 @<-" -> 3, "@@@@" -> 1, "@@ @@" -> 1) do
          drawTextAndBoxes(t, xx, yy); yy += (fsize + 10) * lines
        Draw.setFont(Font.Helvetica, 14)
        Draw.setDrawColor(Color.Red)
        Draw.drawText("fl.measure bounding box in RED", x0 + 10, y0 + h0 - 20)
      } // remove the local clip
    }, superDraw = false)
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    Draw.setFont(Font.Helvetica, 25)
    // a symbol is drawn, not measured as text: "@->" is about as wide as it's high
    val (sw, sh) = Draw.measure("@->", 0, drawSymbols = true)
    val (tw, _)  = Draw.measure("@->", 0, drawSymbols = false)
    assert(sw > 0 && sw <= sh + 2 && tw > sw, s"symbol ${sw}x$sh, as text $tw")
    // a symbol of our own, drawn in its label colour
    var calls = 0
    assert(Draw.addSymbol("regressbox") { c =>
      calls += 1
      Draw.setDrawColor(c)
      Draw.beginPolygon(); Draw.vertex(-1, -1); Draw.vertex(1, -1); Draw.vertex(1, 1); Draw.vertex(-1, 1); Draw.endPolygon()
    }, "symbol table full")
    val f = Frame(0, 0, 40, 40, "@regressbox")
    f.labelColor = Color.Green
    try
      Using.resource(ImageSurface(40, 40)) { surf =>
        surf.draw(f)
        Using.resource(surf.image()) { img =>
          val green = img.toRgbData.grouped(3).count(p => p(0) == 0 && (p(1) & 0xff) == 255 && p(2) == 0)
          assert(calls > 0 && green > 100, s"custom symbol: $calls calls, $green green pixels")
        }
      }
    finally f.delete()
