// Ported from FLTK `test/flex_login.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/flex_login.cxx
//   Copyright 2020 by Karsten Pedersen
//   Copyright 2022-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/FlexLogin.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import fltk.{Flex, Frame as CFrame, Input as CInput}
import harness.Check

/** FLTK test/flex_login.cxx: a login form (image placeholder, title,
  * username and password fields, Register and Login buttons) laid out with
  * nested `Fl_Flex` rows and columns; it stays centered as the window
  * resizes. Compare with fltktest/grid_login. No program logic: the nested
  * layout is built by core code (begin/end reads like the widget tree), the
  * window is a resource.
  */
object FlexLogin extends harness.FpExample:
  def name    = "fltktest/flex_login"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/FlexLogin.scala")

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

  final case class Parts(col: Flex, mp: Flex, bp: Flex, image: CFrame, title: CFrame, username: CInput, password: CInput, reg: fltk.Button, login: fltk.Button)

  def createButton(caption: String): fltk.Button =
    val rtn = fltk.Button(0, 0, 100, 25, caption)
    rtn.color = Color.rgb(225, 225, 225)
    rtn

  // create widgets inside a column, i.e. parent is type(COLUMN)
  def buttonsPanel(parent: Flex): (CFrame, CInput, CInput, fltk.Button, fltk.Button) =
    CFrame(0, 0, 0, 0, "")
    val title = CFrame(0, 0, 0, 0, "Welcome to Fl_Flex")
    title.align = Align.Center
    title.labelFont = Font.HelveticaBoldItalic // FL_BOLD + FL_ITALIC
    title.labelSize = 16

    val urow = flex(row = true)
    val b1 = CFrame(0, 0, 0, 0, "Username:")
    b1.align = Align.Inside | Align.Right
    val username = CInput(0, 0, 0, 0, "")
    urow.fixed(username, 180)
    urow.end()

    val prow = flex(row = true)
    val b2 = CFrame(0, 0, 0, 0, "Password:")
    b2.align = Align.Inside | Align.Right
    val password = CInput(0, 0, 0, 0, "")
    prow.fixed(password, 180)
    prow.end()

    val pad = CFrame(0, 0, 0, 0, "")

    val brow = flex(row = true)
    CFrame(0, 0, 0, 0, "")
    val reg   = createButton("Register")
    val login = createButton("Login")
    brow.fixed(reg, 80)
    brow.fixed(login, 80)
    brow.pad = 20 // gap(20)
    brow.end()

    val b = CFrame(0, 0, 0, 0, "")

    parent.fixed(title, 60)
    parent.fixed(urow, 30)
    parent.fixed(prow, 30)
    parent.fixed(pad, 1)
    parent.fixed(brow, 30)
    parent.fixed(b, 30)
    (title, username, password, reg, login)

  // create widgets inside a row, i.e. parent is type(ROW)
  def middlePanel(parent: Flex): (CFrame, Flex, (CFrame, CInput, CInput, fltk.Button, fltk.Button)) =
    CFrame(0, 0, 0, 0, "")
    val image = CFrame(0, 0, 0, 0, "Image")
    image.box = BoxType.BorderBox
    image.color = Color.rgb(0, 200, 0)
    val spacer = CFrame(0, 0, 0, 0, "")
    val bp = flex(row = false)
    val form = buttonsPanel(bp)
    bp.end()
    CFrame(0, 0, 0, 0, "")
    parent.fixed(image, 150)
    parent.fixed(spacer, 10)
    parent.fixed(bp, 300)
    (image, bp, form)

  // The main panel consists of three "rows" inside a column, i.e. parent is
  // type(COLUMN). The middle panel has a fixed size (200) such that the two
  // boxes take the remaining space and middle_panel has all widgets.
  def mainPanel(parent: Flex, col: Flex): Parts =
    CFrame(0, 0, 0, 0, "") // flexible separator
    val mp = flex(row = true)
    val (image, bp, (title, username, password, reg, login)) = middlePanel(mp)
    mp.end()
    CFrame(0, 0, 0, 0, "") // flexible separator
    parent.fixed(mp, 200)
    Parts(col, mp, bp, image, title, username, password, reg, login)

  final case class Ui(win: Widget[fltk.DoubleWindow], parts: Parts)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      built <- Support.built(gui) {
                 val win = fltk.DoubleWindow(100, 100, "Fl_Flex \"Login\" Layout")
                 val col = flex(5, 5, 90, 90, row = false)
                 val parts = mainPanel(col, col)
                 col.end()
                 win.resizable(col)
                 win.color = Color.rgb(250, 250, 250)
                 win.end()
                 win.resize(0, 0, 600, 300) // same size as grid_login
                 win.sizeRange(550, 250)
                 (win, parts)
               }
      (win, parts) = built
      _ <- Resource.eval(win.show)
    yield Ui(win, parts)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*, parts.*
    def check(w: Int, h: Int): IO[Unit] =
      win.exec(x => x.resize(x.x, x.y, w, h)) >> gui.exec {
        List(
          Option.when(!(col.x == 5 && col.w == w - 10 && col.h == h - 10))(s"col ${col.w}x${col.h}"),
          // the middle row is 200 high and centered vertically
          Option.when(!(mp.h == 200 && mp.y == 5 + (h - 10 - 200) / 2))(s"middle row at ${mp.y}, ${mp.h} high"),
          // fixed sizes: image 150, form 300, inputs 180, buttons 80 with a 20 px gap
          Option.when(!(image.w == 150 && image.h == 200 && bp.w == 300))(s"image ${image.w}x${image.h}, form ${bp.w}"),
          Option.when(image.x != 5 + (w - 10 - 460) / 2)(s"image at ${image.x}"),
          Option.when(bp.x != image.x + 160)("form x"),
          Option.when(!(title.h == 60 && username.w == 180 && password.w == 180 && username.h == 30))("title/inputs"),
          Option.when(!(username.x + 180 == bp.x + 300 && password.y == username.y + 30))("inputs"),
          Option.when(!(reg.w == 80 && login.w == 80 && login.x == reg.x + 100 && login.x + 80 == bp.x + 300))(s"buttons at ${reg.x}, ${login.x}")
        ).flatten
      }.flatMap(bad => Check(bad.isEmpty, s"${w}x$h: ${bad.mkString("; ")}"))
    List((600, 300), (800, 450), (600, 300)).traverse_(check)
