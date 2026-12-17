// Ported from fltk-rs `fltk/examples/paint.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/paint.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Paint.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import scala.util.Using

import fltk.effect.*
import harness.{Check, Mvu}

/** fltk-rs examples/paint.rs: drawing with the mouse into an ImageSurface
  * that a frame shows. The mouse presses and drags the frame takes are a
  * stream of strokes; the model is the pen position and the latest stroke,
  * which the view paints into the surface.
  *
  * Differences (as in the core version): mouse coordinates are made relative
  * to the frame; the image taken from the surface on each draw is closed;
  * the surface is closed with the frame.
  */
object Paint extends harness.FpExample:
  def name    = "rs/paint"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Paint.scala")

  val Width  = 800
  val Height = 600

  // ---- model / update ------------------------------------------------------------
  enum Msg:
    case Press(x: Int, y: Int) // a red dot
    case DragTo(x: Int, y: Int) // a red line from the pen

  enum Stroke:
    case Dot(x: Int, y: Int)
    case Line(x0: Int, y0: Int, x1: Int, y1: Int)

  final case class Model(pen: (Int, Int), stroke: Option[Stroke])

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.Press(x, y)  => Model((x, y), Some(Stroke.Dot(x, y)))
    case Msg.DragTo(x, y) => Model((x, y), Some(Stroke.Line(m.pen._1, m.pen._2, x, y)))

  // ---- view ------------------------------------------------------------------------
  /** Paints the new stroke into the surface (frame coordinates). GUI thread. */
  private def paint(surf: fltk.ImageSurface, s: Stroke): Unit =
    surf.drawing {
      Draw.setDrawColor(Color.Red)
      Draw.setLineStyle(fltk.LineStyle.Solid, 3)
      s match
        case Stroke.Dot(x, y)             => Draw.point(x, y)
        case Stroke.Line(x0, y0, x1, y1) => Draw.line(x0, y0, x1, y1)
      Draw.setLineStyle(fltk.LineStyle.Solid, 0)
    }

  private val Draw = fltk.Draw

  final case class Ui(win: Window, canvas: Frame, surf: fltk.ImageSurface, inbox: PortKit.Inbox[Msg], mvu: Mvu[Model])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _      <- Resource.eval(gui.setScheme(Scheme.Gtk))
      built  <- PortKit.built(gui) {
                  val wind = fltk.Window().withSize(Width, Height).withLabel("RustyPainter")
                  val (w, h) = (Width - 10, Height - 10)
                  val frame = fltk.Frame().withSize(w, h).centerOfParent()
                  frame.color = Color.White
                  frame.box = BoxType.DownBox
                  val surf = fltk.ImageSurface(frame.w, frame.h)
                  surf.drawing(Draw.rectfWithColor(0, 0, w, h, Color.White))
                  frame.onDelete(() => surf.close())
                  frame.draw(f => Using.resource(surf.image())(_.draw(f.x, f.y, f.w, f.h)))
                  wind.end()
                  (wind, (gui.wrap(frame), surf))
                }
      (win, (canvas, surf)) = built
      _      <- Resource.eval(win.show)
      events <- canvas.subscribeClaimedEvents(e => e.event == Event.Push || e.event == Event.Drag)
      inbox  <- PortKit.Inbox[Msg]
      mouse   = events.evalMap { e =>
                  canvas.exec { f =>
                    val (x, y) = (e.x - f.x, e.y - f.y)
                    if e.event == Event.Push then Msg.Press(x, y) else Msg.DragTo(x, y)
                  }
                }
      mvu    <- Mvu(Model((0, 0), None), mouse.merge(inbox.stream))(update) { (_, m) =>
                  gui.exec(m.stroke.foreach { s => paint(surf, s); canvas.core.redraw() })
                }
    yield Ui(win, canvas, surf, inbox, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- mvu.after(inbox.send(Msg.Press(10, 10)))
      _ <- mvu.after(inbox.send(Msg.DragTo(100, 10)))
      r <- gui.exec(Using.resource(surf.image())(img => (img.w, img.h, img.toRgbData)))
      (w, h, px) = r
      _ <- Check(w == Width - 10 && h == Height - 10, s"surface image is ${w}x$h")
      _ <- Check(PortKit.at(px, w, 50, 10) == (255, 0, 0), s"line pixel is ${PortKit.at(px, w, 50, 10)}")
      _ <- Check(PortKit.at(px, w, 50, 50) == (255, 255, 255), s"background pixel is ${PortKit.at(px, w, 50, 50)}")
    yield ()
