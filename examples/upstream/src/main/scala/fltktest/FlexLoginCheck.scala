package fltktest

import fltk.*
import harness.Find

/** Checks [[FlexLogin]] from outside: at three window sizes, the form keeps
  * its fixed sizes and stays centered.
  */
object FlexLoginCheck extends harness.Example:
  def source = harness.Source.fltk("test/flex_login.cxx")
  def run(): Unit = _root_.fltktest.FlexLogin.main(Array.empty)

  override def selfTest(): Unit =
    val win = Find.window
    // in creation order: the column, the middle row, the form, its three rows
    val List(col, mp, bp, _, _, _) = Find.all[Flex]: @unchecked
    val image    = Find.labelled[Frame]("Image")
    val title    = Find.labelled[Frame]("Welcome to Fl_Flex")
    val List(username, password) = Find.all[Input]: @unchecked
    val reg      = Find.labelled[fltk.Button]("Register")
    val login    = Find.labelled[fltk.Button]("Login")
    def check(w: Int, h: Int): Unit =
      win.resize(win.x, win.y, w, h)
      assert(col.x == 5 && col.w == w - 10 && col.h == h - 10, s"col ${col.w}x${col.h}")
      // the middle row is 200 high and centered vertically
      assert(mp.h == 200 && mp.y == 5 + (h - 10 - 200) / 2, s"middle row at ${mp.y}, ${mp.h} high")
      // fixed sizes: image 150, form 300, inputs 180, buttons 80 with a 20 px gap
      assert(image.w == 150 && image.h == 200 && bp.w == 300, s"image ${image.w}x${image.h}, form ${bp.w}")
      assert(image.x == 5 + (w - 10 - 460) / 2, s"image at ${image.x}")
      assert(bp.x == image.x + 160)
      assert(title.h == 60 && username.w == 180 && password.w == 180 && username.h == 30)
      assert(username.x + 180 == bp.x + 300 && password.y == username.y + 30)
      assert(reg.w == 80 && login.w == 80 && login.x == reg.x + 100 && login.x + 80 == bp.x + 300,
        s"buttons at ${reg.x}, ${login.x}")
    check(600, 300)
    check(800, 450)
    check(600, 300)
