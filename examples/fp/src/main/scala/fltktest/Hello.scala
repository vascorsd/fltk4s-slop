// Ported from FLTK `test/hello.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/hello.cxx
//   Copyright 1998-2021 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Hello.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.Check

/** FLTK test/hello.cxx: "Hello, World!" in a raised box, in a big bold
  * italic font with a shadow label. No logic: one window resource.
  */
object Hello extends harness.FpExample:
  def name    = "fltktest/hello"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Hello.scala")

  final case class Ui(window: Window, box: Frame)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window <- gui.window(340, 180, "hello") // show(argc, argv) titles it after the program
      box    <- window.frame(20, 40, 300, 100, "Hello, World!")
      _      <- Resource.eval(box.exec { b =>
                  b.box = BoxType.UpBox
                  b.labelFont = Font.HelveticaBoldItalic // FL_BOLD + FL_ITALIC
                  b.labelSize = 36
                  b.labelType = fltk.LabelType.Shadow
                })
      _      <- Resource.eval(window.show)
    yield Ui(window, box)

  def awaitDone(ui: Ui): IO[Unit] = ui.window.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    for
      s <- ui.box.exec(b => (b.label, b.labelSize, b.labelFont, b.labelType))
      _ <- Check(s == ("Hello, World!", 36, Font.HelveticaBoldItalic, fltk.LabelType.Shadow), s.toString)
      // the label is drawn twice: the text in black and its shadow (FL_SHADOW_LABEL,
      // dark gray) offset by 2 px, so both colors appear in the middle of the box
      colors <- ui.box.exec { b =>
                  val (px, w, _) = Support.rgb(b)
                  (for y <- 30 until 70; x <- 20 until 280 yield
                    val i = (y * w + x) * 3
                    (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)).toSet
                }
      _ <- Check(colors.contains((0, 0, 0)), "no black text")
      _ <- Check(colors.exists((r, g, b) => r == g && g == b && r > 40 && r < 160), s"no gray shadow in $colors")
    yield ()
