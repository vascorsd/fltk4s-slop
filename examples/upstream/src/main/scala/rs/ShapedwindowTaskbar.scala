// Ported from fltk-rs `fltk/examples/shapedwindow_taskbar.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/shapedwindow_taskbar.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import scala.util.Using

import fltk.*

/** fltk-rs examples/shapedwindow_taskbar.rs: a borderless window shaped by an
  * image drawn on an ImageSurface, dragged by hand, with a 1x1 window acting
  * as its taskbar entry. The shape image is closed after `shape = ...`
  * (FLTK keeps a copy).
  */
object ShapedwindowTaskbar extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/shapedwindow_taskbar.rs")

  def prepShape(w: Int, h: Int): RgbImage =
    Using.resource(ImageSurface(w, h)) { surf =>
      surf.drawing {
        Draw.setDrawColor(Color.Black)
        Draw.rectf(-1, -1, w + 2, h + 2)
        Draw.setDrawColor(Color.White)
        Draw.roundedRectf(0, 0, w, h, 16)
      }
      surf.image()
    }

  private def setShape(win: Window): Unit =
    Using.resource(prepShape(win.w, win.h))(img => win.shape = Some(img))

  private var win: Window = null
  // Rust's app.quit() ends the loop at once; here events still arrive while
  // the windows close, and re-showing the main window on the dock window's
  // Focus (which hiding the main window gives it) ping-pongs until the stack
  // overflows (seen on macOS). So: no re-showing once quitting.
  private var quitting = false

  def run(): Unit =
    // acts as the application in the taskbar (see the event handling)
    val dockWin = Window().withSize(1, 1).withLabel("TestApplication")
    dockWin.centerScreen()
    dockWin.sizeRange(0, 0, 0, 0)
    dockWin.makeResizable(false)
    dockWin.show()
    dockWin.end()

    win = Window().withSize(900, 500).withLabel("TestApplication")
    win.centerScreen()
    win.color = Color.rgb(26, 25, 55)

    val but = Button().withLabel("Button").withSize(80, 80).centerOfParent()
    but.box = BoxType.OFlatBox
    but.color = Color.Cyan
    but.visibleFocus = false
    but.setCallback(_ => println("Clicked"))

    win.show()
    win.end()

    setShape(win) // after showing the window

    var (x, y) = (0, 0)
    win.handle { (w, ev) =>
      ev match
        case Event.Push =>
          x = App.eventX; y = App.eventY
          true
        case Event.Drag =>
          w.setPos(App.eventXRoot - x, App.eventYRoot - y)
          // keep the dock window near the middle of the application (out of sight)
          dockWin.setPos(w.x + w.w / 2, w.y + w.w / 2)
          true
        case Event.Close | Event.Hide =>
          quitting = true; App.quit()
          true
        case _ => false
    }

    // show the main window when "opened" via Alt+Tab or the taskbar
    dockWin.handle { (_, ev) =>
      ev match
        case Event.Focus if !quitting =>
          win.show()
          setShape(win)
          true
        case Event.Hide =>
          win.hide()
          true
        case Event.Close =>
          quitting = true; App.quit()
          true
        case _ => false
    }
    App.run()

  override def selfTest(): Unit =
    val shape = win.shape.getOrElse(throw AssertionError("no shape"))
    assert(shape.w == 900 && shape.h == 500, s"shape is ${shape.w}x${shape.h}")
    Using.resource(prepShape(100, 50)) { img =>
      val px = img.toRgbData
      def at(x: Int, y: Int) = { val i = (y * 100 + x) * 3; px(i) & 0xff }
      assert(at(0, 0) == 0 && at(50, 25) == 255, s"corner ${at(0, 0)}, middle ${at(50, 25)}")
    }
