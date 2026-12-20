// Ported from fltk-rs `fltk/examples/screens_info.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/screens_info.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/ScreensInfo.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.{App, Screen}
import fltk.effect.*
import harness.Check

/** fltk-rs examples/screens_info.rs: prints what FLTK knows about the
  * screens. The report is built from GUI-thread queries, printed, and (as in
  * the core version) also shown in a window.
  */
object ScreensInfo extends harness.FpExample:
  def name    = "rs/screens_info"
  def mirrors = Some("examples/upstream/src/main/scala/rs/ScreensInfo.scala")

  final case class Ui(win: Window, report: String)

  /** The report's lines. GUI thread (FLTK's screen queries). */
  private def lines(): List[String] =
    App.init()
    val screens = Screen.all
    assert(screens.length == Screen.count)
    val (cx, cy) = (100, 100)
    val rect = (100, 100, 100, 100)
    List(
      s"Number of detected screens = ${screens.length}\n",
      "Is scaling supported:",
      s"- at all = ${Screen.scalingSupported}",
      // raw: Screen.scalingSupported only says "not 0", and FLTK's 2 means per screen
      s"- separately = ${fltk.sys.fl.Fl_screen_scaling_supported() == 2}",
      "\nScreen found:",
      s"- at ($cx, $cy) = ${screens(Screen.num(cx, cy))}",
      s"- inside $rect = ${screens(Screen.numInside(100, 100, 100, 100))}",
      "\nWork area:",
      s"- at ($cx, $cy) = ${Screen.workAreaAt(cx, cy)}",
      s"- under the mouse = ${Screen.workAreaMouse}",
      "\nXYWH:",
      s"- at ($cx, $cy) = ${Screen.xywhAt(cx, cy)}",
      s"- inside $rect = ${Screen.xywhInside(100, 100, 100, 100)}",
      s"- under the mouse = ${Screen.xywhMouse}",
      "\nFor each screen:"
    ) ++ screens.toList.flatMap { s =>
      List(s"+ $s", s"  - work area = ${s.workArea}:", s"  - dpi = ${s.dpi}", s"  - scale = ${s.scale}")
    }

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      ls  <- Resource.eval(gui.exec(lines()))
      _   <- Resource.eval(IO.println(ls.mkString("\n")))
      report = ls.map(_ + "\n").mkString
      win <- gui.window(fltk.Window().withSize(500, 400).withLabel("screens_info"))
      out <- win.child(fltk.MultilineOutput(10, 10, 480, 380))
      _   <- Resource.eval(out.exec(_.value = report) >> win.show)
    yield Ui(win, report)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    for
      r <- gui.exec {
             val s0 = Screen.all.head
             (s0, s0.workArea, Screen.xywhAt(s0.x + 1, s0.y + 1))
           }
      (s0, area, xywh) = r
      _ <- Check(s0.w > 0 && s0.h > 0, s"screen 0 is $s0")
      (_, _, ww, wh) = area
      _ <- Check(ww > 0 && wh > 0 && ww <= s0.w && wh <= s0.h, s"work area $area of $s0")
      _ <- Check(xywh == (s0.x, s0.y, s0.w, s0.h))
      _ <- Check(ui.report.contains("For each screen:\n+ ScreenInfo(0,"), ui.report)
    yield ()
