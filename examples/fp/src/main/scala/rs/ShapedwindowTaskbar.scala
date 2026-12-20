// Ported from fltk-rs `fltk/examples/shapedwindow_taskbar.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/shapedwindow_taskbar.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/ports/src/main/scala/rs/ShapedwindowTaskbar.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{Deferred, IO, Ref, Resource}
import scala.util.Using

import fltk.{App, RgbImage}
import fltk.effect.*
import harness.{Check, Logic}

/** fltk-rs examples/shapedwindow_taskbar.rs: a borderless window shaped by an
  * image drawn on an ImageSurface, dragged by hand, with a 1x1 window acting
  * as its taskbar entry. The events both windows take are streams; the drag
  * origin and "quitting" are the program's state, and closing either window
  * ends the program (Rust: `app.quit()`).
  *
  * As in the core version: no re-showing once quitting, and the shape image
  * is closed after `shape = ...` (FLTK keeps a copy). The dock window takes
  * Focus even when quitting (a claim can't depend on program state); it is
  * just ignored then.
  */
object ShapedwindowTaskbar extends harness.FpExample:
  def name    = "rs/shapedwindow_taskbar"
  def mirrors = Some("examples/ports/src/main/scala/rs/ShapedwindowTaskbar.scala")

  /** GUI thread. */
  def prepShape(w: Int, h: Int): RgbImage =
    Using.resource(fltk.ImageSurface(w, h)) { surf =>
      surf.drawing {
        fltk.Draw.setDrawColor(Color.Black)
        fltk.Draw.rectf(-1, -1, w + 2, h + 2)
        fltk.Draw.setDrawColor(Color.White)
        fltk.Draw.roundedRectf(0, 0, w, h, 16)
      }
      surf.image()
    }

  /** GUI thread. */
  private def setShape(win: fltk.Window): Unit =
    Using.resource(prepShape(win.w, win.h))(img => win.shape = Some(img))

  enum Ev:
    case Press(x: Int, y: Int)
    case DragTo(xRoot: Int, yRoot: Int)
    case Focus, Hide, Quit

  final case class Ui(win: Window, done: IO[Unit], failed: IO[Nothing])

  private def react(gui: Gui, win: Widget[fltk.Window], dock: Widget[fltk.Window], quit: Deferred[IO, Unit], origin: Ref[IO, (Int, Int)])(ev: Ev): IO[Unit] =
    quit.tryGet.map(_.isDefined).flatMap { quitting =>
      ev match
        case Ev.Press(x, y) => origin.set((x, y))
        case Ev.DragTo(xr, yr) =>
          origin.get.flatMap { (x, y) =>
            gui.exec {
              val w = win.core
              w.setPos(xr - x, yr - y)
              // keep the dock window near the middle of the application (out of sight)
              dock.core.setPos(w.x + w.w / 2, w.y + w.w / 2)
            }
          }
        case Ev.Focus if !quitting => win.exec { w => w.show(); setShape(w) }
        case Ev.Focus              => IO.unit
        case Ev.Hide               => win.hide
        case Ev.Quit               => quit.complete(()).void
    }

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      // acts as the application in the taskbar (see the event handling)
      dock  <- PortKit.built(gui) {
                 val d = fltk.Window().withSize(1, 1).withLabel("TestApplication")
                 d.centerScreen()
                 d.sizeRange(0, 0, 0, 0)
                 d.makeResizable(false)
                 (d, ())
               }.map(_._1)
      _     <- Resource.eval(dock.show)
      built <- PortKit.built(gui) {
                 val win = fltk.Window().withSize(900, 500).withLabel("TestApplication")
                 win.centerScreen()
                 win.color = Color.rgb(26, 25, 55)
                 val but = fltk.Button().withLabel("Button").withSize(80, 80).centerOfParent()
                 but.box = BoxType.OFlatBox
                 but.color = Color.Cyan
                 but.visibleFocus = false
                 (win, gui.wrap(but))
               }
      (win, but) = built
      _     <- Resource.eval(win.show >> win.exec(setShape)) // after showing the window
      winEv <- win.subscribeHandledEvents { (_, e) =>
                 e.event match
                   case Event.Push                => Some(Ev.Press(e.x, e.y))
                   case Event.Drag                => Some(Ev.DragTo(App.eventXRoot, App.eventYRoot))
                   case Event.Close | Event.Hide => Some(Ev.Quit)
                   case _                         => None
               }(_ => true)
      // show the main window when "opened" via Alt+Tab or the taskbar
      dockEv <- dock.subscribeHandledEvents { (_, e) =>
                  e.event match
                    case Event.Focus => Some(Ev.Focus)
                    case Event.Hide  => Some(Ev.Hide)
                    case Event.Close => Some(Ev.Quit)
                    case _           => None
                }(_ => true)
      clicks <- but.subscribeCallbacks(_ => ())
      quit   <- Resource.eval(Deferred[IO, Unit])
      origin <- Resource.eval(Ref[IO].of((0, 0)))
      failed <- Logic(winEv.merge(dockEv).foreach(react(gui, win, dock, quit, origin)).merge(clicks.foreach(_ => IO.println("Clicked"))).compile.drain)
    yield Ui(win, quit.get, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.done, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    for
      s  <- ui.win.exec(_.shape.map(s => try (s.w, s.h) finally s.close()))
      _  <- Check(s.isDefined, "no shape")
      _  <- Check(s.contains((900, 500)), s"shape is $s")
      px <- gui.exec(Using.resource(prepShape(100, 50))(_.toRgbData))
      at  = (x: Int, y: Int) => px((y * 100 + x) * 3) & 0xff
      _  <- Check(at(0, 0) == 0 && at(50, 25) == 255, s"corner ${at(0, 0)}, middle ${at(50, 25)}")
    yield ()
