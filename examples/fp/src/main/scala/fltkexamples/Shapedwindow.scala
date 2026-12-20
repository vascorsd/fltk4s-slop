// Ported from FLTK `examples/shapedwindow.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/shapedwindow.cxx
//   Copyright 1998-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/ports/src/main/scala/fltkexamples/Shapedwindow.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{Deferred, IO, Resource}
import scala.util.Using

import fltk.effect.*
import fltk.{App, Draw, Event, ImageSurface, RgbImage, TiledImage, XpmImage}
import harness.{Check, Mvu}

/** FLTK examples/shapedwindow.cxx: a borderless window shaped like a disc
  * with a hole, filled with a tiled pixmap, dragged with the mouse, with
  * Close, Shrink and Enlarge buttons (the shape scales with the window).
  *
  * The drag box's handle hook takes the mouse events (it must say so while
  * FLTK delivers them) and emits their positions; a stream folds them into
  * the window's position. Shrink and Enlarge are messages carrying the
  * window's width; the model is the window's size. The tile is FLTK's
  * test/pixmaps/tile.xpm.
  */
object Shapedwindow extends harness.FpExample:
  def name    = "fltkexamples/shapedwindow"
  def mirrors = Some("examples/ports/src/main/scala/fltkexamples/Shapedwindow.scala")

  private val factor = 1.3f
  private val dim    = 200

  def prepareShape(w: Int): RgbImage =
    // draw a white circle with a hole in it on black background
    Using.resource(ImageSurface(w, w)) { surf =>
      surf.drawing {
        Draw.setDrawColor(Color.Black)
        Draw.rectf(-1, -1, w + 2, w + 2)
        Draw.setDrawColor(Color.White)
        Draw.pie(2, 2, w - 4, w - 4, 0, 360)
        Draw.setDrawColor(Color.Black)
        Draw.pie((0.7 * w).toInt, w / 2, w / 4, w / 4, 0, 360)
      }
      surf.image() // return white image on black background
    }

  /** A mouse event on the drag box: root positions (and the window's, at a push). */
  enum Mouse:
    case Push(x: Int, y: Int, winx: Int, winy: Int)
    case Drag(x: Int, y: Int)

  /** Where a drag puts the window: from the last push. */
  def dragged(push: Option[Mouse.Push], m: Mouse): (Option[Mouse.Push], Option[(Int, Int)]) = m match
    case p: Mouse.Push    => (Some(p), None)
    case Mouse.Drag(x, y) => (push, push.map(p => (p.winx + x - p.x, p.winy + y - p.y)))

  enum Msg:
    case Shrink(width: Int)
    case Enlarge(width: Int)

  def update(size: Int, msg: Msg): Int = msg match
    case Msg.Shrink(w)  => (w / factor).toInt
    case Msg.Enlarge(w) => (w * factor).toInt

  final case class Ui(win: Widget[fltk.DoubleWindow], box: Frame, close: Button, bs: Button, be: Button,
                      mvu: Mvu[Int], closed: Deferred[IO, Unit], logic: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    // a group that keeps its button's size
    def fixedGroup(win: Widget[fltk.DoubleWindow], x: Int, y: Int, w: Int, h: Int, label: String = "") =
      win.child { val g = fltk.Group(x, y, w, h, label); g.box = BoxType.NoBox; g }
    for
      mouse  <- Emitter[Mouse]
      win    <- gui.window {
                  val w = fltk.DoubleWindow(100, 100, dim, dim, "Testing1")
                  Using.resource(prepareShape(dim))(img => w.shape = Some(img))
                  w
                }
      // dragbox: a box that moves its window when dragged
      box    <- win.child {
                  val b = fltk.Frame(0, 0, dim, dim)
                  b.handle { (b, event) =>
                    event match
                      case Event.Push =>
                        val w = b.window.get
                        mouse.emit(Mouse.Push(App.eventXRoot, App.eventYRoot, w.xRoot, w.yRoot)); true
                      case Event.Drag => mouse.emit(Mouse.Drag(App.eventXRoot, App.eventYRoot)); true
                      case _          => false
                  }
                  Using.resource(XpmImage.load(harness.Assets("tile.xpm"))) { pxm =>
                    Using.resource(TiledImage(pxm))(t => b.image = Some(t))
                  }
                  b
                }
      g1     <- fixedGroup(win, 10, 20, 80, 20)
      close  <- g1.button(10, 20, 80, 20, "Close")
      g2     <- fixedGroup(win, 60, 70, 80, 40, "Drag me")
      bs     <- g2.child { val b = fltk.Button(60, 70, 80, 20, "Shrink"); b.deactivate(); b }
      be     <- g2.button(60, 90, 80, 20, "Enlarge")
      _      <- Resource.eval(gui.exec {
                  g1.core.makeResizable(false)
                  g2.core.align = Align.Top
                  g2.core.makeResizable(false)
                  win.core.resizable(win.core)
                })
      _      <- Resource.eval(win.show)
      closes <- close.subscribeCallbacks(_ => ())
      shrink <- bs.subscribeCallbacks(b => Msg.Shrink(b.window.get.w))
      enlarg <- be.subscribeCallbacks(b => Msg.Enlarge(b.window.get.w))
      closed <- Resource.eval(Deferred[IO, Unit])
      logic  <- harness.Logic(
                  mouse.stream.mapAccumulate(Option.empty[Mouse.Push])(dragged).collect { case (_, Some(p)) => p }
                    .evalMap((x, y) => win.exec(_.setPos(x, y)))
                    .merge(closes.head.evalMap(_ => win.hide >> closed.complete(()).void))
                    .compile.drain
                )
      mvu    <- Mvu(dim, shrink.merge(enlarg))(update) {
                  case (None, _) => IO.unit
                  case (Some(_), size) =>
                    gui.exec {
                      win.core.setSize(size, size)
                      bs.core.active = win.core.w > dim
                    }
                }
    yield Ui(win, box, close, bs, be, mvu, closed, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.closed.get, IO.race(ui.logic, ui.mvu.failed)).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    val big = (200 * factor).toInt
    for
      _ <- gui.exec {
             val shape = win.core.shape.getOrElse(throw AssertionError("no shape"))
             assert(shape.w == 200 && shape.h == 200, s"shape ${shape.w}x${shape.h}")
             // the window's shape (its copy of the image): black corners, white disc,
             // black hole. Window coordinates, scaled to the image's pixel data.
             val px = shape.toRgbData
             val (sc, d) = (shape.dataW.toDouble / shape.w, shape.depth)
             def at(x: Int, y: Int) = px(((y * sc).toInt * shape.dataW + (x * sc).toInt) * d) & 0xff
             assert(at(0, 0) == 0 && at(40, 100) == 255 && at(165, 125) == 0, s"corner ${at(0, 0)}, disc ${at(40, 100)}, hole ${at(165, 125)}")
             shape.close()
             assert(box.core.image.exists(_.isInstanceOf[TiledImage]), s"box image ${box.core.image}")
             assert(!bs.core.active && be.core.active, "Shrink starts inactive")
           }
      _ <- mvu.after(be.click)
      _ <- gui.exec {
             val (w, b, s, c) = (win.core, box.core, bs.core, close.core)
             assert(w.w == big && w.h == big && s.active, s"enlarged to ${w.w}x${w.h}, shrink active ${s.active}")
             // the box fills the window; the buttons move but keep their size (their groups aren't resizable)
             assert(b.w == big && s.w == 80 && s.h == 20 && c.w == 80 && s.x > 60, s"box ${b.w}, shrink ${s.x},${s.y},${s.w}x${s.h}")
           }
      _ <- mvu.after(bs.click)
      _ <- gui.exec(assert(win.core.w == (big / factor).toInt && !bs.core.active, s"shrunk to ${win.core.w}, shrink active ${bs.core.active}"))
      // a drag moves the window by the mouse's travel
      _ <- Check(dragged(None, Mouse.Drag(5, 5)) == (None, None))
      _ <- Check(dragged(Some(Mouse.Push(10, 10, 100, 100)), Mouse.Drag(15, 30))._2.contains((105, 120)))
      _ <- close.click >> closed.get
      s <- win.exec(_.shown)
      _ <- Check(!s, "Close didn't hide the window")
    yield ()
