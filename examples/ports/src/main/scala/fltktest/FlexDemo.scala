// Ported from FLTK `test/flex_demo.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/flex_demo.cxx
//   Copyright 2020 by Karsten Pedersen
//   Copyright 2022 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/flex_demo.cxx: nested `Fl_Flex` rows and columns with fixed and
  * flexible children, margins and gaps. The "hide OK button" button hides the
  * OK button and the box next to it in its row and adds a "Box3" to the top
  * row (pressed again, it shows them and deletes "Box3").
  */
object FlexDemo:
  /** `new Fl_Flex(x, y, w, h, direction)` with FLTK's defaults: no gap, no
    * margin (core's `Flex(...)` follows fltk-rs: a row with a 5 px gap).
    */
  private def flex(x: Int, y: Int, w: Int, h: Int, row: Boolean): Flex =
    val f = Flex(x, y, w, h)
    if row then f.row() else f.column()
    f.pad = 0
    f
  /** `new Fl_Flex(Fl_Flex::ROW / COLUMN)`: zero-sized, for nesting. */
  private def flex(row: Boolean): Flex = flex(0, 0, 0, 0, row)

  // DEBUG_GROUP is 0 in the C++: debug_group() prints nothing, so it isn't ported.

  def createButton(caption: String): fltk.Button =
    val rtn = fltk.Button(0, 0, 120, 30, caption)
    rtn.color = Color.rgb(225, 225, 225)
    rtn

  private var b: Frame = null // `static Fl_Box *b` in toggle_cb

  def toggleCb(w: Widget, o: Widget): Unit =
    var flex = o.parent.get.asInstanceOf[Flex]
    if o.visible then
      o.hide()
      w.label = "show OK button"
      flex.child(1).foreach(_.hide()) // hide Box
    else
      o.show()
      w.label = "hide OK button"
      flex.child(1).foreach(_.show()) // show Box
    flex.layout()

    // Yet another test: modify the first (top) Fl_Flex widget

    flex = flex.parent.get.child(0).get.asInstanceOf[Flex]
    Group.current = None
    if b == null then
      b = Frame(0, 0, 0, 0, "Box3")
      flex.insert(b, flex.childCount - 1)
    else
      b.delete()
      b = null
    flex.layout()

  def createRow(): Flex =
    val row = flex(row = true)
    locally {
      val toggle = createButton("hide OK button")
      toggle.tooltip = "hide() or show() OK button"
      val box2 = Frame(0, 0, 120, 10, "Box2")
      val okay = createButton("OK")
      Input(0, 0, 120, 10, "")

      toggle.setCallback(toggleCb(_, okay))

      val col2 = flex(row = false)
      locally {
        createButton("Top2")
        createButton("Bottom2")
        col2.end()
        col2.margin = 0; col2.pad = 5 // margin(0, 5)
        col2.box = BoxType.FlatBox
        col2.color = Color.rgb(255, 128, 128)
      }

      row.fixed(box2, 50)
      row.fixed(col2, 100)
      row.end()

      // TEST
      row.box = BoxType.DownBox
      row.color = Color.Green
    }
    row

  def main(args: Array[String]): Unit =
    val window = DoubleWindow(100, 100, "Simple GUI Example")
    val col = flex(5, 5, 90, 90, row = false)
    val row1 = flex(row = true)
    row1.color = Color.Yellow
    row1.box = BoxType.FlatBox
    createButton("Cancel")
    Frame(0, 0, 120, 10, "Box1")
    createButton("OK")
    Input(0, 0, 120, 10, "")

    val col1 = flex(row = false)
    createButton("Top1")
    createButton("Bottom1")
    col1.box = BoxType.FlatBox
    col1.color = Color.rgb(255, 128, 128)
    col1.margin = 5; col1.pad = 5 // margin(5, 5)
    col1.end()
    row1.end()

    col.fixed(createRow(), 90) // sets height of created (anonymous) row #2

    createButton("Something1") // "row" #3

    val row4 = flex(row = true)
    val cancel = createButton("Cancel")
    val ok = createButton("OK")
    Input(0, 0, 120, 10, "")
    row4.fixed(cancel, 100)
    row4.fixed(ok, 100)
    row4.end()

    createButton("Something2") // "row" #5

    col.fixed(row4, 30)
    col.setMargins(6, 10, 6, 10)
    col.pad = 6 // gap(6)
    col.end()

    window.resizable(col)
    window.color = Color.rgb(160, 180, 240)
    window.box = BoxType.FlatBox
    window.end()

    window.sizeRange(550, 330)
    window.resize(0, 0, 640, 480)
    window.show()

    App.run()
    window.delete() // not necessary but useful to test for memory leaks
