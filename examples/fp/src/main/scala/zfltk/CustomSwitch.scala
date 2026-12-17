// Ported from zfltk `examples/customwidget.zig`
//   https://github.com/MoAlyousef/zfltk/blob/e73965b6ea4bfc41b8f216d3653358569eef4a52/examples/customwidget.zig
//   Copyright (c) 2021 Mohammed Alyousef. MIT: examples/upstream/licenses/zfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/zfltk/CustomSwitch.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package zfltk

import cats.effect.{IO, Ref, Resource}
import cats.syntax.all.*
import fs2.Stream
import scala.concurrent.duration.*
import scala.scalanative.unsafe.*

import fltk.effect.*
import fltk.{Draw, Event}
import harness.{Check, Mvu}

/** zfltk examples/customwidget.zig (MIT, (c) 2021 Mohammed Alyousef): a
  * sliding switch built from boxes, one of them using a custom box type
  * registered with `Fl::set_boxtype` (raw `fltk.sys` call with a static C
  * callback). (Named CustomSwitch: `CustomWidget` is the fltk type.)
  *
  * A push on any of a switch's boxes is a message (the handle hook emits it
  * and takes the event); the model is both switches' values. The knob slides
  * in a stream of its own per switch: a new target cancels the running slide
  * (`switchMap`), like the core version cancelling its timer.
  */
object CustomSwitch extends harness.FpExample:
  def name    = "zfltk/custom_switch"
  def mirrors = Some("examples/upstream/src/main/scala/zfltk/CustomSwitch.scala")

  // the custom box type: a down box inset into the free box area
  private val drawBox: CFuncPtr5[CInt, CInt, CInt, CInt, CUnsignedInt, Unit] =
    CFuncPtr5.fromScalaFunction { (x1: CInt, y1: CInt, x2: CInt, y2: CInt, col: CUnsignedInt) =>
      Draw.drawBox(BoxType.DownBox, x1 + 4, y1 + 4, x2 - 12, y2 - 8, Color(col.toInt))
    }
  private var boxTypeSet = false // GUI thread

  /** A switch's three boxes (the knob is box1), its position, and its knob
    * slide: targets in, `moving` while it slides.
    */
  final case class Switch(x: Int, y: Int, h: Int, box1: Frame, box2: Frame, labelBox: Frame,
                          targets: Emitter[(Int, Boolean)], moving: Ref[IO, Boolean]):
    /** Moves the knob to `on`'s side, sliding if `animated`. */
    def moveTo(on: Boolean, animated: Boolean): IO[Unit] =
      moving.set(animated) >> IO(targets.emit((if on then x + h else x, animated)))

    /** The knob's slide: one step every 1/60 s until it's there. */
    def slides: Stream[IO, Unit] =
      targets.stream.switchMap { (target, animated) =>
        val place = (nx: Int) => box1.exec { b => b.setPos(nx, y); b.parent.foreach(_.redraw()) }
        if !animated then Stream.eval(place(target))
        else
          val step = math.max(1, h / 6)
          Stream.fixedRate[IO]((1.0 / 60).seconds).evalMap { _ =>
            box1.exec(_.x).flatMap { x0 =>
              val nx = if x0 < target then math.min(target, x0 + step) else math.max(target, x0 - step)
              place(nx).as(nx == target)
            }
          }.takeThrough(!_).last.evalMap(_ => moving.set(false))
      }

  private def switch(win: Window, id: Int, x: Int, y: Int, w: Int = 64, h: Int = 32, label: String = "",
                     pushes: Emitter[Int]): Resource[IO, Switch] =
    def pushable(f: => fltk.Frame): Resource[IO, Frame] =
      win.child {
        val b = f
        b.handle((_, ev) => if ev == Event.Push then { pushes.emit(id); true } else false)
        b
      }
    for
      _        <- Resource.eval(win.gui.exec {
                    if !boxTypeSet then
                      fltk.sys.fl.Fl_set_box_type_cb(BoxType.FreeBoxType.code, drawBox, 4, 4, -8, -8)
                      boxTypeSet = true
                  })
      box2     <- pushable { val b = fltk.Frame(x, y, h * 2 + 4, h); b.box = BoxType.FreeBoxType; b }
      box1     <- pushable { val b = fltk.Frame(x, y, h, h); b.box = BoxType.UpBox; b }
      labelBox <- pushable { val b = fltk.Frame(x + h * 2 + 4, y, w - h * 2, h, label); b.align = Align.Left | Align.Inside; b }
      targets  <- Emitter[(Int, Boolean)]
      moving   <- Resource.eval(Ref[IO].of(false))
    yield Switch(x, y, h, box1, box2, labelBox, targets, moving)

  /** The values of switch 1 ("Very important feature") and 2 ("Enable
    * animation for the first switch").
    */
  final case class Model(sw1: Boolean, sw2: Boolean):
    def animated1: Boolean = sw2

  def update(m: Model, pushed: Int): Model =
    if pushed == 1 then m.copy(sw1 = !m.sw1) else m.copy(sw2 = !m.sw2)

  final case class Ui(win: Window, sw1: Switch, sw2: Switch, box: Frame, pushes: Emitter[Int], mvu: Mvu[Model], logic: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _      <- Resource.eval(gui.exec { fltk.App.setScheme(Scheme.Oxy); fltk.App.visibleFocus = false })
      pushes <- Emitter[Int]
      win    <- gui.window(fltk.Window(0, 0, 400, 284, "Custom widget example"))
      sw1    <- switch(win, 1, 10, 200, 380, label = "Very important feature", pushes = pushes)
      sw2    <- switch(win, 2, 10, 242, 380, 32, "Enable animation for the first switch", pushes)
      box    <- win.child {
                  val b = fltk.Frame(10, 10, 380, 180, "Off")
                  b.box = BoxType.UpBox
                  b.labelFont = Font.Courier
                  b.labelSize = 24
                  b
                }
      // switch 2 starts on, its knob on the right
      _      <- Resource.eval(gui.exec {
                  sw1.box1.core.color = Color.Cyan
                  sw2.box1.core.setPos(10 + 32, 242)
                })
      _      <- Resource.eval(win.show)
      logic  <- harness.Logic(sw1.slides.merge(sw2.slides).compile.drain)
      mvu    <- Mvu(Model(false, true), pushes.stream)(update) {
                  case (None, _) => IO.unit
                  case (Some(prev), m) =>
                    val one =
                      if m.sw1 == prev.sw1 then IO.unit
                      else box.setLabel(if m.sw1 then "On" else "Off") >> sw1.moveTo(m.sw1, m.animated1)
                    val two =
                      if m.sw2 == prev.sw2 then IO.unit
                      else sw1.box1.exec(_.color = if m.sw2 then Color.Cyan else Color.Background) >> sw2.moveTo(m.sw2, true)
                    one >> two
                }
    yield Ui(win, sw1, sw2, box, pushes, mvu, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, IO.race(ui.mvu.failed, ui.logic)).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    val push = (id: Int) => mvu.after(IO(pushes.emit(id)))
    for
      // with animation: the label flips at once, the knob slides
      m  <- push(1)
      l  <- box.label
      _  <- Check(l == "On" && m.sw1, s"label '$l'")
      mv <- sw1.moving.get
      x  <- sw1.box1.exec(_.x)
      _  <- Check(mv && x < 10 + 32, s"knob jumped to $x")
      // turning animation off: switch 2's reaction recolours switch 1
      m  <- push(2)
      c  <- sw1.box1.exec(_.color)
      _  <- Check(!m.sw2 && !m.animated1 && c == Color.Background, "switch 2 callback")
      // the custom box type draws through our C callback
      _  <- sw1.box2.exec { b =>
              scala.util.Using.resource(fltk.ImageSurface(68, 32)) { surf =>
                surf.draw(b)
                scala.util.Using.resource(surf.image())(img => assert(img.toRgbData.distinct.length > 2, "free box type drew nothing"))
              }
            }
      // the core version checks this in finalCheck, at the smoke deadline
      _  <- Check.eventually(
              (sw1.moving.get, sw1.box1.exec(_.x)).flatMapN((mv, x) => Check(!mv && x == 10 + 32, s"knob stopped at $x, expected 42"))
            )
    yield ()
