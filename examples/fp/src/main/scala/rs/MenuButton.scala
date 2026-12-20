// Ported from fltk-rs `fltk/examples/menubutton.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/menubutton.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/MenuButton.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Ref, Resource}

import fltk.effect.*
import harness.{Check, Logic}

/** fltk-rs examples/menubutton.rs: a right-click popup menu over a frame. The
  * menu's picks are a stream; each one is printed and recorded.
  */
object MenuButton extends harness.FpExample:
  def name    = "rs/menu_button"
  def mirrors = Some("examples/upstream/src/main/scala/rs/MenuButton.scala")

  final case class Ui(win: Window, menu: Widget[fltk.MenuButton], picked: Ref[IO, List[Option[String]]], failed: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      built  <- PortKit.built(gui) {
                  val win   = fltk.Window().withSize(400, 300)
                  val frame = fltk.Frame().withSize(200, 100).withLabel("Right click me!").centerOfParent()
                  frame.box = BoxType.BorderFrame
                  frame.color = Color.Red
                  val menu = fltk.MenuButton()
                    .sizeOf(frame)
                    .centerOf(frame)
                    .withType(fltk.MenuButtonType.Popup3.code)
                  menu.addChoice("1st menu item\t|2nd menu item\t|3rd menu item\t")
                  win.end()
                  (win, gui.wrap(menu))
                }
      (win, menu) = built
      _      <- Resource.eval(win.show)
      picked <- Resource.eval(Ref[IO].of(List.empty[Option[String]]))
      picks  <- menu.subscribeCallbacks(_.choice)
      // upstream prints the Option with `{:?}`; this prints the label itself
      failed <- Logic(picks.foreach(c => picked.update(_ :+ c) >> c.fold(IO.unit)(IO.println)).compile.drain)
    yield Ui(win, menu, picked, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      s <- menu.exec(m => (m.size, m.typeCode, m.text(1)))
      // 3 items plus the array terminator
      _ <- Check(s._1 == 4, s"size ${s._1}")
      _ <- Check(s._2 == fltk.MenuButtonType.Popup3.code)
      // add() takes what follows a tab as the shortcut: the labels lose the "\t"
      _ <- Check(s._3.contains("2nd menu item"), s"text(1) = ${s._3}")
      // what picking the 2nd item does: value set, then the menu's callback
      ok <- menu.exec(_.setValue(1))
      _ <- Check(ok)
      _ <- menu.trigger
      _ <- Check.eventually(picked.get.flatMap(p => Check(p == List(Some("2nd menu item")), s"picked $p")))
      i <- menu.exec(_.findIndex("3rd menu item"))
      _ <- Check(i == 2)
    yield ()
