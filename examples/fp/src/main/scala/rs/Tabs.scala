// Ported from fltk-rs `fltk/examples/tabs.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/tabs.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Tabs.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.App
import fltk.effect.*
import harness.Check

/** fltk-rs examples/tabs.rs: a widget gallery in a Tabs, laid out with Flex
  * and `Tabs.autoLayout`. A static gallery: the tree is built by core code
  * (it relies on FLTK's begin/end nesting), the program is a resource.
  */
object Tabs extends harness.FpExample:
  def name    = "rs/tabs"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Tabs.scala")

  final case class Gallery(tab: fltk.Tabs, grp1: fltk.Flex, grp2: fltk.Flex, col: fltk.Flex, menu: fltk.MenuButton)
  final case class Ui(win: Window, g: Gallery)

  /** GUI thread, inside the window. */
  private def drawGallery(): Gallery =
    import fltk.*
    val tab = fltk.Tabs.defaultFill()

    val grp1 = fltk.Flex.defaultFill().withLabel("Tab1\t\t").row()
    val col  = fltk.Flex().column()
    grp1.fixed(col, 160)
    col.setPad(10)
    col.setMargin(10)
    Button().withLabel("Button")
    RoundButton().withLabel("Round")
    CheckButton().withLabel("Check")
    LightButton().withLabel("Light")
    val menu = fltk.MenuButton().withLabel("Menu")
    menu.addChoice("Hello|World|From|Rust")
    ReturnButton().withLabel("Return")
    val chce = Choice()
    chce.addChoice("Hello")
    Input()
    val out = Output()
    out.value = "output"
    col.end()
    grp1.end()

    val grp2 = fltk.Flex.defaultFill().withLabel("Tab2\t\t").row()
    grp2.end()
    tab.end()
    tab.autoLayout()
    Gallery(tab, grp1, grp2, col, menu)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _     <- Resource.eval(gui.exec { App.setScheme(Scheme.Gtk); App.background(221, 221, 221) })
      built <- PortKit.built(gui) {
                 val wind = fltk.Window().withSize(500, 450).withLabel("Tabs")
                 wind.centerScreen()
                 val g = drawGallery()
                 wind.makeResizable(true)
                 wind.end()
                 (wind, g)
               }
      (win, g) = built
      _     <- Resource.eval(win.show)
    yield Ui(win, g)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.g.*
    for
      r <- gui.exec((tab.value.contains(grp1), grp1.y, grp1.h, grp2.h, col.w, col.childCount, menu.size))
      (first, y1, h1, h2, cw, cn, msize) = r
      _ <- Check(first, "first tab not selected")
      _ <- Check(y1 == 30 && h1 == 420 && h2 == 420, s"tab groups at y=$y1 h=$h1/$h2")
      _ <- Check(cw == 160 && cn == 9, s"column w=$cw children=$cn")
      _ <- Check(msize == 5, "menu items (4 + terminator)")
      s <- gui.exec { tab.value = grp2; tab.value.contains(grp2) && grp2.visible && !grp1.visible }
      _ <- Check(s, "switching tabs")
      // Resizing the window re-runs the auto layout.
      _ <- ui.win.exec(w => w.resize(w.x, w.y, 600, 500))
      _ <- Check.eventually(gui.exec((grp2.w, grp2.h)).flatMap((w, h) => Check(h == 470 && w == 600, s"after resize ${w}x$h")))
    yield ()
