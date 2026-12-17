// Ported from FLTK `examples/nativefilechooser-simple.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/nativefilechooser-simple.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/NativefilechooserSimple.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{Deferred, IO, Ref, Resource}
import cats.effect.std.Mutex

import fltk.effect.*
import fltk.{FileDialogType, MenuButtonType, NativeFileChooser}
import harness.Check

/** FLTK examples/nativefilechooser-simple.cxx: a window with a right-click
  * popup menu whose "Open File Chooser.." item shows the platform's file
  * dialog (Fl_Native_File_Chooser) and reports the picked file.
  *
  * Menu picks are a stream of messages. The chooser is created and
  * configured on first use, as in the C++ (`chooser`, a resource of the UI:
  * freed on release if it was made); the test checks it without showing the
  * native dialog, as the core version does (it isn't an FLTK window, so it
  * would block the test). "Quit" ends the program.
  */
object NativefilechooserSimple extends harness.FpExample:
  def name    = "fltkexamples/nativefilechooser_simple"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/NativefilechooserSimple.scala")

  enum Msg:
    case Open, Quit

  final case class Ui(win: Window, menu: Widget[fltk.MenuButton], chooser: IO[NativeFileChooser],
                      made: Ref[IO, Option[NativeFileChooser]], quit: Deferred[IO, Unit], logic: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    // Create an instance of file chooser we can reuse..
    def make: NativeFileChooser =
      val c = NativeFileChooser()
      c.directory = "."                             // directory to start browsing with
      c.presetFile = "nativefilechooser-simple.cxx" // file to start with
      c.filter = "C++\t*.{cxx,cpp,h,H}\n"
      c.kind = FileDialogType.BrowseFile            // only picks files that exist
      c.title = "Pick a file please.."              // custom title for chooser window
      c
    def open(chooser: IO[NativeFileChooser]): IO[Unit] =
      chooser.flatMap { c =>
        // Show the chooser. This blocks while chooser is open.
        gui.modal(c.show()).attempt.flatMap {
          case Right(NativeFileChooser.Result.Picked) => // Choice
            gui.exec { val f = c.filename.getOrElse(""); c.presetFile = f; f }.flatMap(f => gui.message(s"You chose: $f"))
          case Right(_)                         => IO.unit // Cancel
          case Left(_: IllegalStateException)   => IO.unit // Error
          case Left(e)                          => IO.raiseError(e)
        }
      }
    for
      _       <- Resource.eval(gui.setScheme(Scheme.Gtk))
      made    <- Resource.make(Ref[IO].of(Option.empty[NativeFileChooser]))(_.get.flatMap(_.fold(IO.unit)(c => gui.exec(c.close()))))
      lock    <- Resource.eval(Mutex[IO])
      chooser  = lock.lock.surround(made.get.flatMap {
                   case Some(c) => IO.pure(c)
                   case None    => gui.exec(make).flatTap(c => made.set(Some(c)))
                 })
      picks   <- Emitter[Msg]
      quit    <- Resource.eval(Deferred[IO, Unit])
      win     <- gui.window(640, 480, "Test Native File Chooser")
      _       <- Resource.eval(win.setTooltip("Use right-click for popup menu.."))
      // Setup right-click menu for window..
      menu    <- win.child {
                   val m = fltk.MenuButton(0, 20, 640, 480, "Popup Menu")
                   m.typeCode = MenuButtonType.Popup3.code
                   m.add("Open File Chooser..")(_ => picks.emit(Msg.Open))
                   m.add("Quit")(_ => picks.emit(Msg.Quit))
                   m
                 }
      _       <- Resource.eval(win.show)
      // Handle the popup menu item the user picked..
      logic   <- harness.Logic(picks.stream.evalMap {
                   case Msg.Open => open(chooser)
                   case Msg.Quit => quit.complete(()).void
                 }.compile.drain)
    yield Ui(win, menu, chooser, made, quit, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(IO.race(ui.win.closeRequested, ui.quit.get), ui.logic).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- gui.exec {
             val m = menu.core
             assert(win.core.tooltip == "Use right-click for popup menu..")
             assert(m.typeCode == MenuButtonType.Popup3.code, s"menu type ${m.typeCode}")
             assert(m.text(0).contains("Open File Chooser..") && m.text(1).contains("Quit"), s"items ${m.items.map(_.label)}")
           }
      // the chooser's setup (showing it would open the native dialog)
      m <- made.get
      _ <- Check(m.isEmpty, "chooser created before first use")
      c <- chooser
      _ <- gui.exec(assert(c.filter.contains("C++\t*.{cxx,cpp,h,H}\n") && c.directory.contains("."), s"filter ${c.filter}, dir ${c.directory}"))
      d <- chooser
      _ <- Check(d eq c, "the chooser isn't reused")
    yield ()
