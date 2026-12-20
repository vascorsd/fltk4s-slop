// Ported from FLTK `test/cursor.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/cursor.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.util.Using

import fltk.*

/** FLTK test/cursor.cxx: pick the mouse cursor from a menu of every
  * `Fl_Cursor` (or a custom one made from an XPM), or by number with a slider.
  */
object Cursor extends harness.Example:
  def source = harness.Source.fltk("test/cursor.cxx")

  private var cursor: fltk.Cursor             = fltk.Cursor.Default
  private var cursorSlider: HorValueSlider    = null
  private var choice: Choice                  = null
  private var customSet                       = false

  def choiceCb(c: fltk.Cursor): Unit =
    cursor = c
    cursorSlider.value = cursor.code
    Draw.setCursor(cursor) // fl_cursor: the cursor of Fl::first_window()

  def customCb(widget: Widget): Unit =
    Using.resource(XpmImage.load(harness.Assets("compressed.xpm"))) { pxm =>
      Using.resource(RgbImage.fromPixmap(pxm)) { rgb =>
        rgb.scale(16, 16, proportional = true, canExpand = false)
        widget.topWindow.foreach(_.setCursorImage(rgb, rgb.w / 2, rgb.h / 2))
        customSet = true
      }
    }

  val choices: Seq[(String, Option[fltk.Cursor])] = Seq(
    "FL_CURSOR_DEFAULT" -> Some(fltk.Cursor.Default),
    "FL_CURSOR_ARROW"   -> Some(fltk.Cursor.Arrow),
    "FL_CURSOR_CROSS"   -> Some(fltk.Cursor.Cross),
    "FL_CURSOR_WAIT"    -> Some(fltk.Cursor.Wait),
    "FL_CURSOR_INSERT"  -> Some(fltk.Cursor.Insert),
    "FL_CURSOR_HAND"    -> Some(fltk.Cursor.Hand),
    "FL_CURSOR_HELP"    -> Some(fltk.Cursor.Help),
    "FL_CURSOR_MOVE"    -> Some(fltk.Cursor.Move),
    "FL_CURSOR_NS"      -> Some(fltk.Cursor.NS),
    "FL_CURSOR_WE"      -> Some(fltk.Cursor.WE),
    "FL_CURSOR_NWSE"    -> Some(fltk.Cursor.NWSE),
    "FL_CURSOR_NESW"    -> Some(fltk.Cursor.NESW),
    "FL_CURSOR_N"       -> Some(fltk.Cursor.N),
    "FL_CURSOR_NE"      -> Some(fltk.Cursor.NE),
    "FL_CURSOR_E"       -> Some(fltk.Cursor.E),
    "FL_CURSOR_SE"      -> Some(fltk.Cursor.SE),
    "FL_CURSOR_S"       -> Some(fltk.Cursor.S),
    "FL_CURSOR_SW"      -> Some(fltk.Cursor.SW),
    "FL_CURSOR_W"       -> Some(fltk.Cursor.W),
    "FL_CURSOR_NW"      -> Some(fltk.Cursor.NW),
    "FL_CURSOR_NONE"    -> Some(fltk.Cursor.None),
    "custom cursor"     -> None
  )

  def setcursor(slider: HorValueSlider): Unit =
    cursor = fltk.Cursor(slider.value.toInt)
    Draw.setCursor(cursor)

  def run(): Unit =
    val window = DoubleWindow(400, 300, "cursor")
    choice = Choice(80, 100, 200, 25, "Cursor:")
    for (label, c) <- choices do
      c match
        case Some(cur) => choice.add(label)(_ => choiceCb(cur))
        case None      => choice.add(label)(m => customCb(m))
    choice.when = CallbackTrigger.Release | CallbackTrigger.NotChanged

    val slider1 = HorValueSlider(80, 180, 310, 30, "Cursor:")
    cursorSlider = slider1
    slider1.align = Align.Left
    slider1.setStep(1)
    slider1.setPrecision(0)
    slider1.setBounds(0, 255)
    slider1.value = 0
    slider1.setCallback(setcursor)
    slider1.value = cursor.code
    // (the `#if 0` block drawing the manual's cursor diagram is left out)
    window.resizable(window)
    window.end()
    window.show()
    App.run()

  /** Picks menu item `i` as a click would: value, then the item's callback. */
  private def pick(i: Int): Unit =
    choice.value = i
    choice.at(i).foreach(_.doCallback(choice))

  override def selfTest(): Unit =
    assert(choice.size == choices.size + 1, s"${choice.size} menu entries") // + the end marker
    pick(5) // FL_CURSOR_HAND
    assert(cursor == fltk.Cursor.Hand && cursorSlider.value == 31.0, s"cursor $cursor, slider ${cursorSlider.value}")
    pick(20) // FL_CURSOR_NONE
    assert(cursorSlider.value == 255.0)
    cursorSlider.value = 66
    cursorSlider.doCallback()
    assert(cursor == fltk.Cursor.Cross)
    pick(21) // custom cursor: an XPM scaled to 16x16
    // only shows that the callback ran and setCursorImage didn't throw: the
    // window's cursor can't be read back
    assert(customSet, "custom cursor not set")
    pick(0)
    assert(cursor == fltk.Cursor.Default && cursorSlider.value == 0.0)
