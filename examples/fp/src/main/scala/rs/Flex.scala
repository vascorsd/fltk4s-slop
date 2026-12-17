// Ported from fltk-rs `fltk/examples/flex.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/flex.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Flex.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.Check

/** fltk-rs examples/flex.rs: a login form built from nested Flex rows and
  * columns, centered by flexible spacer frames. Each panel is a function
  * giving the resources of its children (the original's functions add
  * children to the current group).
  */
object Flex extends harness.FpExample:
  def name    = "rs/flex"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Flex.scala")

  type FlexW = Widget[fltk.Flex]

  final case class Ui(win: Window, mp: FlexW, image: Frame, bp: FlexW, username: Input)

  private def fixed(parent: FlexW, child: Widget[fltk.Widget], size: Int): Resource[IO, Unit] =
    Resource.eval(parent.exec(_.fixed(child.core, size)))
  private def spacer(parent: FlexW): Resource[IO, Frame] = parent.child(fltk.Frame())

  /** Returns the username input. */
  private def buttonsPanel(parent: FlexW): Resource[IO, Input] =
    def labelled(label: String): Resource[IO, (FlexW, Input)] =
      for
        row   <- parent.child(fltk.Flex().row())
        _     <- row.child(fltk.Frame().withLabel(label).withAlign(Align.Inside | Align.Right))
        input <- row.child(fltk.Input())
        _     <- fixed(row, input, 180)
      yield (row, input)
    for
      _        <- spacer(parent)
      w        <- parent.child(fltk.Frame().withLabel("Welcome to Flex Login"))
      (urow, username) <- labelled("Username:")
      (prow, _)        <- labelled("Password:")
      pad      <- spacer(parent)
      brow     <- parent.child(fltk.Flex().row())
      _        <- spacer(brow)
      reg      <- brow.child(createButton("Register"))
      login    <- brow.child(createButton("Login"))
      _        <- fixed(brow, reg, 80)
      _        <- fixed(brow, login, 80)
      b        <- spacer(parent)
      _        <- spacer(parent)
      _        <- fixed(parent, w, 60)
      _        <- fixed(parent, urow, 30)
      _        <- fixed(parent, prow, 30)
      _        <- fixed(parent, pad, 1)
      _        <- fixed(parent, brow, 30)
      _        <- fixed(parent, b, 30)
    yield username

  private def middlePanel(parent: FlexW): Resource[IO, (Frame, FlexW, Input)] =
    for
      _        <- spacer(parent)
      image    <- parent.child {
                    val f = fltk.Frame().withLabel("Image")
                    f.box = BoxType.BorderBox
                    f.color = Color.rgb(0, 200, 0)
                    f
                  }
      spacer1  <- spacer(parent)
      bp       <- parent.child(fltk.Flex().column())
      username <- buttonsPanel(bp)
      _        <- spacer(parent)
      _        <- fixed(parent, image, 200)
      _        <- fixed(parent, spacer1, 10)
      _        <- fixed(parent, bp, 300)
    yield (image, bp, username)

  private def mainPanel(parent: FlexW): Resource[IO, (FlexW, Frame, FlexW, Input)] =
    for
      _  <- spacer(parent)
      mp <- parent.child(fltk.Flex().row())
      (image, bp, username) <- middlePanel(mp)
      _  <- spacer(parent)
      _  <- fixed(parent, mp, 200)
    yield (mp, image, bp, username)

  private def createButton(caption: String): fltk.Button =
    val btn = fltk.Button().withLabel(caption)
    btn.color = Color.rgb(225, 225, 225)
    btn

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _   <- Resource.eval(gui.setScheme(Scheme.Gtk))
      win <- gui.window(fltk.Window().withSize(640, 480))
      col <- win.child(fltk.Flex(0, 0, 640, 480).column()) // Flex.defaultFill()
      (mp, image, bp, username) <- mainPanel(col)
      _   <- Resource.eval(win.exec { w => w.resizable(col.core); w.color = Color.rgb(250, 250, 250) })
      _   <- Resource.eval(win.show >> win.exec(_.sizeRange(600, 400, 0, 0)))
    yield Ui(win, mp, image, bp, username)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  // Checked once Flex has laid everything out (it does when drawing).
  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def geo(w: Widget[fltk.Widget]) = { val c = w.core; (c.x, c.y, c.w, c.h) }
    Check.eventually(gui.exec((geo(mp), geo(image), geo(bp), geo(username))).flatMap { (mp, image, bp, username) =>
      Check(mp._4 == 200 && mp._3 == 640 && mp._2 == 140, s"main row $mp") >>
        Check(image._3 == 200 && bp._3 == 300, s"image w=${image._3}, panel w=${bp._3}") >>
        Check(bp._1 == image._1 + 200 + 5 + 10 + 5, s"panel x=${bp._1} image x=${image._1}") >>
        Check(username._3 == 180 && username._4 == 30, s"username ${username._3}x${username._4}")
    })
