// Ported from fltk-rs `fltk/examples/popup_browser.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/popup_browser.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/PopupBrowser.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Ref, Resource}

import fltk.App
import fltk.effect.*
import harness.{Check, Logic}

/** fltk-rs examples/popup_browser.rs: a HoldBrowser with columns and a
  * right-click popup menu. The browser's callbacks are a stream; a right
  * click shows the menu as a (cancelable) modal call and prints the pick.
  */
object PopupBrowser extends harness.FpExample:
  def name    = "rs/popup_browser"
  def mirrors = Some("examples/upstream/src/main/scala/rs/PopupBrowser.scala")

  private val widths = Seq(50, 50, 50, 70, 70, 40, 40, 70, 70, 50)

  final case class Ui(win: Window, b: Widget[fltk.HoldBrowser], menu: fltk.MenuItem, handled: Ref[IO, Int], failed: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _      <- Resource.eval(gui.exec {
                  App.setScheme(Scheme.Gtk)
                  App.setBackground(211, 211, 211)
                })
      built  <- PortKit.built(gui) {
                  val win = fltk.Window().withSize(900, 300)
                  val b = fltk.HoldBrowser().withSize(900 - 10, 300 - 10).centerOf(win)
                  b.columnWidths = widths
                  b.columnChar = '\t'
                  b.add("USER\tPID\t%CPU\t%MEM\tVSZ\tRSS\tTTY\tSTAT\tSTART\tTIME\tCOMMAND")
                  b.add("root\t2888\t0.0\t0.0\t1352\t0\ttty3\tSW\tAug15\t0:00\t@b@f/sbin/mingetty tty3")
                  b.add("erco\t2889\t0.0\t13.0\t221352\t0\ttty3\tR\tAug15\t1:34\t@b@f/usr/local/bin/render a35 0004")
                  b.add("uucp\t2892\t0.0\t0.0\t1352\t0\tttyS0\tSW\tAug15\t0:00\t@b@f/sbin/agetty -h 19200 ttyS0 vt100")
                  b.add("root\t13115\t0.0\t0.0\t1352\t0\ttty2\tSW\tAug30\t0:00\t@b@f/sbin/mingetty tty2")
                  b.add("root\t13464\t0.0\t0.0\t1352\t0\ttty1\tSW\tAug30\t0:00\t@b@f/sbin/mingetty tty1 --noclear")
                  val menu = fltk.MenuItem("1st menu item\t", "2nd menu item\t", "3rd menu item\t")
                  b.select(2)
                  win.makeResizable(true)
                  win.end()
                  (win, (gui.wrap(b), menu))
                }
      (win, (b, menu)) = built
      _       <- Resource.eval(win.show)
      handled <- Resource.eval(Ref[IO].of(0))
      // snapshot: the button and the coordinates, when the callback runs
      rights  <- b.subscribeCallbacks(_ => Option.when(App.eventButton == 3)(App.eventCoords))
      failed  <- Logic(rights.foreach {
                   case Some((x, y)) =>
                     gui.modal(menu.popup(x, y).map(_.label.getOrElse(""))).flatMap {
                       case None    => IO.println("No value was chosen!")
                       case Some(l) => IO.println(l)
                     } >> handled.update(_ + 1)
                   case None => handled.update(_ + 1) // not a right click: no popup
                 }.compile.drain)
    yield Ui(win, b, menu, handled, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      s <- b.exec(b => (b.size, b.value, b.selected(2), b.columnWidths, b.columnChar, b.formatChar, b.selectedText))
      (size, value, sel2, cws, cc, fc, st) = s
      _ <- Check(size == 6, s"size $size")
      _ <- Check(value == 2 && sel2, s"value $value")
      _ <- Check(cws == widths, s"widths $cws")
      _ <- Check(cc == '\t' && fc == '@')
      _ <- Check(st.exists(_.startsWith("root\t2888")), s"selected $st")
      l <- gui.exec(menu.label)
      _ <- Check(l.contains("1st menu item\t"), s"label $l")
      _ <- b.trigger // not a right click: no popup
      _ <- Check.eventually(handled.get.flatMap(n => Check(n == 1, s"$n callbacks handled")))
    yield ()
