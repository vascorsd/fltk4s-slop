package fltkexamples

import fltk.*
import harness.Find

/** Checks [[Shapedwindow]] from outside: the window's shape (a disc with a
  * hole), the tiled backdrop, Enlarge and Shrink (which turns itself off at
  * the starting size) with the buttons keeping their size, and Close.
  */
object ShapedwindowCheck extends harness.Example:
  def source = harness.Source.fltk("examples/shapedwindow.cxx")
  def run(): Unit = _root_.fltkexamples.Shapedwindow.main(Array.empty)

  private val factor = 1.3f // the program's

  override def selfTest(): Unit =
    val win   = Find.window
    val box   = Find.all[Frame].head // the drag box, under everything
    val close = Find.labelled[Button]("Close")
    val bs    = Find.labelled[Button]("Shrink")
    val be    = Find.labelled[Button]("Enlarge")
    val shape = win.shape.getOrElse(throw AssertionError("no shape"))
    assert(shape.w == 200 && shape.h == 200, s"shape ${shape.w}x${shape.h}")
    // the window's shape (its copy of the image): black corners, white disc,
    // black hole. Window coordinates, scaled to the image's pixel data.
    val px = shape.toRgbData
    val (sc, d) = (shape.dataW.toDouble / shape.w, shape.depth)
    def at(x: Int, y: Int) = px(((y * sc).toInt * shape.dataW + (x * sc).toInt) * d) & 0xff
    assert(at(0, 0) == 0 && at(40, 100) == 255 && at(165, 125) == 0, s"corner ${at(0, 0)}, disc ${at(40, 100)}, hole ${at(165, 125)}")
    assert(shape.owned, "shape should be a copy of our own")
    shape.close()
    assert(box.w == 200 && box.h == 200 && box.image.exists(_.isInstanceOf[TiledImage]), s"box ${box.w}x${box.h}, image ${box.image}")
    assert(!bs.active && be.active, "Shrink starts inactive")
    be.doCallback()
    val big = (200 * factor).toInt
    assert(win.w == big && win.h == big && bs.active, s"enlarged to ${win.w}x${win.h}, shrink active ${bs.active}")
    // the box fills the window; the buttons move but keep their size (their groups aren't resizable)
    assert(box.w == big && bs.w == 80 && bs.h == 20 && close.w == 80 && bs.x > 60, s"box ${box.w}, shrink ${bs.x},${bs.y},${bs.w}x${bs.h}")
    bs.doCallback()
    assert(win.w == (big / factor).toInt && !bs.active, s"shrunk to ${win.w}, shrink active ${bs.active}")
    close.doCallback()
    assert(!win.shown, "Close didn't hide the window")
