package fltktest

import fltk.*
import harness.Find

/** Checks [[GridLogin]] from outside: at three window sizes, the image keeps
  * its size, the form fills its columns with the right gaps, and the inputs
  * stretch with the window.
  */
object GridLoginCheck extends harness.Example:
  def source = harness.Source.fltk("test/grid_login.cxx")
  def run(): Unit = _root_.fltktest.GridLogin.main(Array.empty)

  override def selfTest(): Unit =
    val win   = Find.window
    val grid  = Find.all[Grid].head
    val ibox  = Find.labelled[Frame]("Image")
    val title = Find.labelled[Frame]("Welcome to Fl_Grid")
    val i1    = Find.labelled[Input]("Username:")
    val i2    = Find.labelled[Input]("Password:")
    val btr   = Find.labelled[fltk.Button]("Register")
    val btl   = Find.labelled[fltk.Button]("Login")
    def check(w: Int, h: Int): Unit =
      win.resize(win.x, win.y, w, h)
      grid.layout()
      assert(grid.w == w - 10 && grid.h == h - 10, s"grid ${grid.w}x${grid.h}")
      // centered in its cells, the image keeps its size
      assert(ibox.w == 150 && ibox.h == 200, s"image ${ibox.w}x${ibox.h}")
      // title, inputs and buttons fill columns 3-4 horizontally, keeping their height
      assert(title.h == 60 && i1.h == 30 && i2.h == 30 && btr.h == 30)
      assert(title.x == i1.x && title.w == i1.w && i2.x == i1.x && i2.w == i1.w, s"title ${title.x},${title.w} input ${i1.x},${i1.w}")
      assert(btr.x == i1.x && btl.x + btl.w == i1.x + i1.w, s"buttons ${btr.x} ${btl.x + btl.w}")
      assert(btl.x - (btr.x + btr.w) == 20, s"gap between the buttons: ${btl.x - btr.x - btr.w}")
      assert(i2.y - (i1.y + i1.h) == 10 && btr.y - (i2.y + i2.h) == 10, "10 px row gaps")
      // the labels' column (2) is 90 wide: between the image and the inputs
      assert(i1.x - (ibox.x + 150) >= 90, s"label column: ${i1.x - ibox.x - 150}")
    check(600, 300)
    val wide = i1.w
    check(800, 400)
    assert(i1.w > wide, "inputs don't stretch with the window")
    check(600, 300)
