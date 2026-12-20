// Ported from fltk-rs `fltk/examples/custom_dial.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/custom_dial.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/ports/src/main/scala/rs/CustomDial.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.{App, Draw}
import fltk.effect.*
import harness.Check

/** fltk-rs examples/custom_dial.rs: a custom widget made of a Group with a
  * draw hook. The widget (its drawing and the value it draws) is core code,
  * GUI thread only; the program sees it through `Dial`, whose operations are
  * IOs.
  */
object CustomDial extends harness.FpExample:
  def name    = "rs/custom_dial"
  def mirrors = Some("examples/ports/src/main/scala/rs/CustomDial.scala")

  /** The core widget (Rust's `MyDial`, `widget_extends!`). GUI thread only. */
  final class MyDial(x: Int, y: Int, w: Int, h: Int, label: String):
    private var value0 = 0
    val widget: fltk.Group = fltk.Group(x, y, w, h).withLabel(label).withAlign(Align.Top)
    val valueFrame         = fltk.Frame(widget.x, widget.y + 80, widget.w, 40, "0")
    valueFrame.labelSize = 26
    widget.end()
    widget.draw { w =>
      Draw.setDrawRgbColor(230, 230, 230)
      Draw.pie(w.x, w.y, w.w, w.h, 0, 180)
      Draw.setDrawHexColor(0xb0bf1a)
      Draw.pie(w.x, w.y, w.w, w.h, (100 - value0) * 1.8, 180)
      Draw.setDrawColor(Color.White)
      Draw.pie(w.x - 50 + w.w / 2, w.y - 50 + w.h / 2, 100, 100, 0, 360)
      w.drawChildren()
    }
    def value: Int = value0
    def setValue(v: Int): Unit =
      value0 = v
      valueFrame.label = v.toString
      widget.redraw()

  /** The dial for the program: its group, and IOs over the core widget. */
  final class Dial(val group: Widget[fltk.Group], d: MyDial):
    def value: IO[Int]             = group.gui.exec(d.value)
    def valueText: IO[String]      = group.gui.exec(d.valueFrame.label)
    def setValue(v: Int): IO[Unit] = group.gui.exec(d.setValue(v))

  final case class Ui(win: Window, dial: Dial)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _     <- Resource.eval(gui.exec(App.setBackground(255, 255, 255)))
      win   <- gui.window(fltk.Window().withSize(400, 300))
      d     <- Resource.eval(gui.exec(fltk.Group.unparented(MyDial(100, 100, 200, 200, "CPU Load %"))))
      group <- win.child(d.widget)
      dial   = Dial(group, d)
      _     <- Resource.eval(group.setLabelSize(22) >> group.setLabelColor(Color.fromHex(0x797979)))
      _     <- Resource.eval(win.show)
      // get the cpu load value from somewhere, then set it (here, once)
      _     <- Resource.eval(dial.setValue(10))
    yield Ui(win, dial)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  /** 10x10 pixels 75 px above the dial's centre: in the light gray half-disc,
    * and in the green arc only for values above about 52. None where the
    * screen can't be read back (e.g. Wayland).
    */
  private def topOfDial(gui: Gui, win: Window): IO[Option[Seq[Int]]] =
    gui.exec {
      win.core.redraw(); App.flush()
      Draw.captureWindowPart(win.core, 195, 120, 10, 10).map { img =>
        val px = try img.toRgbData finally img.close()
        px.grouped(3).map(p => (p(0) & 0xff) << 16 | (p(1) & 0xff) << 8 | (p(2) & 0xff)).toSeq
      }
    }

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      // the draw hook ran with value 10: no arc at the top yet
      before <- topOfDial(gui, win)
      _ <- Check(before.forall(_.forall(_ == 0xe6e6e6)), s"value 10: ${before.map(_.distinct.map(_.toHexString))}")
      _ <- dial.setValue(70)
      v <- dial.value
      t <- dial.valueText
      _ <- Check(v == 70 && t == "70", s"value $v / '$t'")
      // the wrapped Group, where a widget is expected (Rust's Deref)
      g <- dial.group.exec(g => (g.childCount, g.labelSize))
      _ <- Check(g == (1, 22), s"group: ${g._1} children, label size ${g._2}")
      // redrawn with value 70: the arc covers the top
      after <- topOfDial(gui, win)
      _ <- Check(after.forall(_.forall(_ == 0xb0bf1a)), s"value 70: ${after.map(_.distinct.map(_.toHexString))}")
      // back to 10, as the core check leaves it (it can't reach the program's
      // dial), so that both screenshots show the same thing
      _ <- dial.setValue(10)
    yield ()
