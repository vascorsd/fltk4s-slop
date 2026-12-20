// Ported from FLTK `test/flex_login.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/flex_login.cxx
//   Copyright 2020 by Karsten Pedersen
//   Copyright 2022-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/flex_login.cxx: a login form (image placeholder, title,
  * username and password fields, Register and Login buttons) laid out with
  * nested `Fl_Flex` rows and columns; it stays centered as the window
  * resizes. Compare with fltktest/grid_login.
  */
object FlexLogin:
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

  def createButton(caption: String): fltk.Button =
    val rtn = fltk.Button(0, 0, 100, 25, caption)
    rtn.color = Color.rgb(225, 225, 225)
    rtn

  // create widgets inside a column, i.e. parent is type(COLUMN)
  def buttonsPanel(parent: Flex): Unit =
    Frame(0, 0, 0, 0, "")
    val title = Frame(0, 0, 0, 0, "Welcome to Fl_Flex")
    title.align = Align.Center
    title.labelFont = Font.HelveticaBoldItalic // FL_BOLD + FL_ITALIC
    title.labelSize = 16

    val urow = flex(row = true)
    locally {
      val b = Frame(0, 0, 0, 0, "Username:")
      b.align = Align.Inside | Align.Right
      val username = Input(0, 0, 0, 0, "")
      urow.fixed(username, 180)
      urow.end()
    }

    val prow = flex(row = true)
    locally {
      val b = Frame(0, 0, 0, 0, "Password:")
      b.align = Align.Inside | Align.Right
      val password = Input(0, 0, 0, 0, "")
      prow.fixed(password, 180)
      prow.end()
    }

    val pad = Frame(0, 0, 0, 0, "")

    val brow = flex(row = true)
    locally {
      Frame(0, 0, 0, 0, "")
      val reg = createButton("Register")
      val login = createButton("Login")
      brow.fixed(reg, 80)
      brow.fixed(login, 80)
      brow.pad = 20 // gap(20)
      brow.end()
    }

    val b = Frame(0, 0, 0, 0, "")

    parent.fixed(title, 60)
    parent.fixed(urow, 30)
    parent.fixed(prow, 30)
    parent.fixed(pad, 1)
    parent.fixed(brow, 30)
    parent.fixed(b, 30)

  // create widgets inside a row, i.e. parent is type(ROW)
  def middlePanel(parent: Flex): Unit =
    Frame(0, 0, 0, 0, "")
    val image = Frame(0, 0, 0, 0, "Image")
    image.box = BoxType.BorderBox
    image.color = Color.rgb(0, 200, 0)
    val spacer = Frame(0, 0, 0, 0, "")
    val bp = flex(row = false)
    buttonsPanel(bp)
    bp.end()
    Frame(0, 0, 0, 0, "")
    parent.fixed(image, 150)
    parent.fixed(spacer, 10)
    parent.fixed(bp, 300)

  // The main panel consists of three "rows" inside a column, i.e. parent is
  // type(COLUMN). The middle panel has a fixed size (200) such that the two
  // boxes take the remaining space and middle_panel has all widgets.
  def mainPanel(parent: Flex): Unit =
    Frame(0, 0, 0, 0, "") // flexible separator
    val mp = flex(row = true)
    middlePanel(mp)
    mp.end()
    Frame(0, 0, 0, 0, "") // flexible separator
    parent.fixed(mp, 200)

  def main(args: Array[String]): Unit =
    val win = DoubleWindow(100, 100, "Fl_Flex \"Login\" Layout")
    val col = flex(5, 5, 90, 90, row = false)
    mainPanel(col)
    col.end()
    win.resizable(col)
    win.color = Color.rgb(250, 250, 250)
    win.end()
    win.resize(0, 0, 600, 300) // same size as grid_login
    win.sizeRange(550, 250)
    win.show()
    App.run()
    win.delete() // not necessary but useful to test for memory leaks
