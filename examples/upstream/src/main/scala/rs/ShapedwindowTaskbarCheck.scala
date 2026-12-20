package rs

import fltk.*

/** Checks [[ShapedwindowTaskbar]] from outside: the main window is shaped by
  * a 900x500 image, black outside its rounded corners and white inside.
  */
object ShapedwindowTaskbarCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/shapedwindow_taskbar.rs")
  def run(): Unit = _root_.rs.ShapedwindowTaskbar.main(Array.empty)

  override def selfTest(): Unit =
    val win   = App.windows.find(_.w == 900).getOrElse(throw AssertionError(s"no 900 px window in ${App.windows.map(_.w)}"))
    val shape = win.shape.getOrElse(throw AssertionError("no shape"))
    assert(shape.w == 900 && shape.h == 500, s"shape is ${shape.w}x${shape.h}")
    val (dw, dh, d) = (shape.dataW, shape.dataH, shape.depth)
    val px          = shape.toRgbData
    def at(x: Int, y: Int) = px((y * dw + x) * d) & 0xff
    assert(at(0, 0) == 0 && at(dw / 2, dh / 2) == 255, s"corner ${at(0, 0)}, middle ${at(dw / 2, dh / 2)}")
    shape.close()
