// Ported from FLTK `test/resizebox.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resizebox.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/ResizeBox.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import harness.Check
import Support.Machine

/** FLTK test/resizebox.cxx: a ring of boxes around a hole, and radio
  * buttons that make a zero-width or zero-height box along one side of the
  * hole the window's resizable (or none: "off"). Resizing the window shows
  * how the boxes on either side of that line move or stretch. The radio
  * buttons are a stream of picks; the state is the window's resizable.
  */
object ResizeBox extends harness.FpExample:
  def name    = "fltktest/resize_box"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/ResizeBox.scala")

  val big = false
  def w1: Int = if big then 60 else 40
  val B       = 0
  def w3: Int = 5 * w1 + 6 * B

  final case class Ui(window: Widget[fltk.DoubleWindow], box: Frame, buttons: Map[Int, Widget[fltk.RadioButton]],
      resizable: Machine[Option[fltk.Widget]])

  /** b_cb: makes the box along side `w` (8, 2, 4, 6: up, down, left, right;
    * 0: none) the window's resizable. Gives the window's resizable, or None
    * if the window isn't at its minimum size (then it only says so).
    */
  def bCb(gui: Gui, window: fltk.DoubleWindow, box: fltk.Frame, w: Int, current: Option[fltk.Widget]): IO[Option[fltk.Widget]] =
    gui.exec(window.w != w3 || window.h != w3).flatMap {
      case true => gui.message("Put window back to minimum size before changing").as(current)
      case false =>
        gui.exec {
          window.initSizes()
          if w == 0 then
            box.hide(); window.box = BoxType.FlatBox; window.makeResizable(false); None
          else
            w match
              case 8 => box.resize(w1 + B, w1, 2 * w1, B)
              case 2 => box.resize(w1 + B, w1 + B + 2 * w1, 2 * w1, B)
              case 4 => box.resize(w1 + B, w1, B, 2 * w1)
              case 6 => box.resize(w1 + B + 2 * w1, w1 + B, B, 2 * w1)
              case _ => ()
            window.box = BoxType.NoBox
            if w == 6 || w == 4 then box.label = "re\nsiz\nab\nle"
            else box.label = "resizable"
            box.show()
            window.resizable(box)
            window.redraw()
            Some(box)
        }
    }

  def ui(gui: Gui): Resource[IO, Ui] =
    def frame(window: Widget[fltk.DoubleWindow], x: Int, y: Int, w: Int, h: Int, c: Int) =
      window.child { val n = fltk.Frame(x, y, w, h); n.box = BoxType.EngravedBox; n.color = Color.byIndex(c); n } // FL_FRAME_BOX
    for
      window <- gui.window { val w = fltk.DoubleWindow(w3, w3, ""); w.box = BoxType.NoBox; w }
      _ <- (for x <- 0 until 4; y <- 0 until 4 if !((x == 1 || x == 2) && (y == 1 || y == 2)) yield (x, y)).toList
             .traverse_((x, y) => frame(window, x * (B + w1) + B, y * (B + w1) + B, w1, w1, x + y + 8))
      _ <- frame(window, B, 4 * w1 + 5 * B, 4 * w1 + 3 * B, w1, 12)
      _ <- frame(window, 4 * w1 + 5 * B, B, w1, 5 * w1 + 4 * B, 13)
      _ <- frame(window, w1 + B + B, w1 + B + B, 2 * w1 + B, 2 * w1 + B, 8)
      radios <- List((w1 + B + 50, w1 + B + 30, "@6>", 6), (w1 + B + 30, w1 + B + 10, "@8>", 8),
                     (w1 + B + 10, w1 + B + 30, "@4>", 4), (w1 + B + 30, w1 + B + 50, "@2>", 2),
                     (w1 + B + 30, w1 + B + 30, "off", 0))
                  .traverse((x, y, l, v) => window.child(fltk.RadioButton(x, y, 20, 20, l)).map(v -> _))
      box    <- window.child { val b = fltk.Frame(0, 0, 0, 0, "resizable"); b.box = BoxType.FlatBox; b.color = Color.Dark2; b }
      picks  <- radios.traverse((v, r) => r.subscribeCallbacks(_ => v)).map(_.reduce(_ merge _))
      state  <- Machine(Option.empty[fltk.Widget], picks)((cur, v) => bCb(gui, window.core, box.core, v, cur))
      buttons = radios.toMap
      // the "@6>" button starts pressed
      _      <- Resource.eval(state.after(buttons(6).exec { b => b.value = true; b.doCallback() }))
      _      <- Resource.eval(window.exec(_.sizeRange(w3, w3)) >> window.show)
    yield Ui(window, box, buttons, state)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.window.closeRequested, ui.resizable.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    import ResizeRule.{Rect, rectOf}
    def snapshot(r: Option[fltk.Widget]) = window.exec(w => ResizeRule.snapshot(w, Map(w -> r)))
    /** Picks a radio button (as a click would) and gives the layout FLTK
      * gives a bigger window from then on.
      */
    def pick(v: Int) =
      resizable.after(gui.exec {
        buttons.values.foreach(_.core.value = false)
        buttons(v).core.value = true
        buttons(v).core.doCallback()
      }).flatMap(snapshot)
    def resize(w: Int, h: Int) = Support.resizeWindow(window, w, h)
    def check(layout: ResizeRule.Node) = gui.exec(ResizeRule.check(layout))
    def checkGui(cond: => Boolean, msg: => String) = gui.exec((cond, msg)).flatMap((ok, m) => Check(ok, m))
    for
      parts <- window.exec { w =>
                 (w.children.find(c => c.color == Color.byIndex(8) && c.w == 2 * w1).get,
                  w.children.find(c => c.color == Color.byIndex(13) && c.h == w3).get)
               }
      (center, right) = parts
      _ <- checkGui(rectOf(box.core) == Rect(120, 40, 0, 80) && box.core.label.startsWith("re\n"), s"@6> box at ${rectOf(box.core)}")

      // "@6>": the resizable is a vertical line on the hole's right side.
      layout <- resizable.get.flatMap(snapshot)
      _ <- resize(300, 250) >> check(layout)
      // the hole's box stretches to the line; the right column moves
      _ <- checkGui(rectOf(center) == Rect(40, 40, 180, 130), s"center ${rectOf(center)}")
      _ <- checkGui(rectOf(right) == Rect(260, 0, 40, 250), s"right column ${rectOf(right)}")
      _ <- resize(w3, w3) >> check(layout)

      // "@8>": a horizontal line on the hole's top side
      layout <- pick(8)
      _ <- checkGui(rectOf(box.core) == Rect(40, 40, 80, 0) && box.core.label == "resizable", s"@8> box at ${rectOf(box.core)}")
      _ <- resize(300, 250) >> check(layout)
      _ <- checkGui(rectOf(center) == Rect(40, 90, 180, 80), s"center ${rectOf(center)}")
      _ <- resize(w3, w3)

      // "@2>" and "@4>": the other two sides
      _ <- List(2, 4).traverse_ { v =>
             pick(v).flatMap(layout => resize(290, 260) >> check(layout) >> resize(w3, w3))
           }

      // "off": no resizable, the boxes stay put
      layout <- pick(0)
      _ <- checkGui(!box.core.visible && window.core.box == BoxType.FlatBox, "off")
      _ <- resize(300, 250) >> check(layout)
      _ <- checkGui(rectOf(center) == Rect(40, 40, 80, 80), s"center ${rectOf(center)}")
      _ <- resize(w3, w3)
    yield ()
