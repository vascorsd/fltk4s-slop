// Ported from go-fltk `examples/toggle/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/toggle/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package go

import fltk.*

/** go-fltk examples/toggle (MIT, Piotr Wieczorek): a switch-style toggle
  * button whose knob (an `@+9circle` symbol label) moves on click.
  */
object Toggle extends harness.Example:
  def source = harness.Source.goFltk("examples/toggle/main.go")

  final class MyToggleButton(x: Int, y: Int, w: Int, h: Int):
    val btn = ToggleButton(x, y, w, h, "@+9circle")
    btn.color = Color(0x58585800)
    btn.selectionColor = Color(0x00008b00)
    btn.box = BoxType.RFlatBox
    btn.downBox = BoxType.RFlatBox
    btn.visibleFocus = false
    btn.labelColor = Color.White
    btn.align = Align.Inside | Align.Left
    btn.setCallback { b =>
      b.align = if b.value then Align.Inside | Align.Right else Align.Inside | Align.Left
      b.parent.foreach(_.redraw())
    }

  private var t: MyToggleButton = null

  def run(): Unit =
    App.setBackgroundColor(0, 0, 0)
    val win = Window(200, 200, "")
    t = MyToggleButton(70, 90, 60, 15)
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    t.btn.value = true
    t.btn.doCallback()
    assert(t.btn.align == (Align.Inside | Align.Right), s"align ${t.btn.align.code}")
    t.btn.value = false
    t.btn.doCallback()
    assert(t.btn.align == (Align.Inside | Align.Left))
    assert(t.btn.color.toRgb == (0x58, 0x58, 0x58), t.btn.color.toHexString)
