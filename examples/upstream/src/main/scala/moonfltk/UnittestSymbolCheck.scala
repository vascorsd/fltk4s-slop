package moonfltk

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[UnittestSymbol]] from outside: it draws its legend, a symbol
  * measures as a symbol, not as text, and a symbol of the check's own, added
  * through `Draw.addSymbol`, draws in its label colour.
  */
object UnittestSymbolCheck extends harness.Example:
  def source = harness.Source.moonFltk("examples/fltk/unittest_symbol.lua", harness.Source.fltk("test/unittest_symbol.cxx"))
  def run(): Unit = _root_.moonfltk.UnittestSymbol.main(Array.empty)

  override def selfTest(): Unit =
    val texts = Find.drawnTexts(Find.all[CustomWidget].head)
    assert(texts.contains("fl.measure bounding box in RED"), s"drawn: $texts")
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
