// Ported from FLTK `test/help_dialog.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/help_dialog.cxx
//   Copyright 1999-2010 by Easy Software Products
//   Copyright 2011-2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/HelpDialog.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Ref, Resource}
import fs2.Stream
import scala.concurrent.duration.*
import scala.scalanative.unsafe.*

import fltk.effect.*
import fltk.{App, HelpView}
import harness.{Check, Logic}

/** FLTK test/help_dialog.cxx: `Fl_Help_Dialog` showing FLTK's HTML test page
  * (text, entities, lists, tables, images, an animated GIF), redrawn 10
  * times a second so the GIF animates. The dialog is a resource; the
  * refresh is a fixed-rate stream.
  */
object HelpDialog extends harness.FpExample:
  def name    = "fltktest/help_dialog"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/HelpDialog.scala")

  /** `Fl_GIF_Image::animate`, a static data member that neither cfltk nor
    * fltk-core exposes. A deliberate raw workaround: it binds the C++ symbol
    * by its C++ (Itanium ABI) mangled name.
    */
  @extern private object GifImageStatics:
    @name("_ZN12Fl_GIF_Image7animateE") var animate: CBool = extern

  final case class Ui(gui: Gui, help: fltk.HelpDialog, refreshes: Ref[IO, Int], logic: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      help <- Resource.make(gui.exec {
                GifImageStatics.animate = true // create animated shared .GIF images
                val help = fltk.HelpDialog()
                // (Fl::args(argc, argv): no command line, so the default file)
                val fname = Support.Assets("help_dialog/help_dialog.html")
                help.load(fname) // TODO: add error check (when load() returns int instead of void)
                help.show()
                help
              })(h => gui.exec(h.close()))
      refreshes <- Resource.eval(Ref[IO].of(0))
      // trigger a redraw of the window to see animated GIF's
      logic <- Logic(Stream.fixedRate[IO](100.millis)
                 .foreach(_ => gui.exec(App.firstWindow.foreach(_.redraw())) >> refreshes.update(_ + 1))
                 .compile.drain)
    yield Ui(gui, help, refreshes, logic)

  /** Until the dialog is closed (core: App.run() returns once it's hidden). */
  def awaitDone(ui: Ui): IO[Unit] =
    val hidden = Stream.fixedRate[IO](100.millis).evalMap(_ => ui.gui.exec(ui.help.visible)).exists(!_).compile.drain
    IO.race(hidden, ui.logic).void

  private def helpView(g: fltk.GroupExt): Option[HelpView] =
    g.children.collectFirst { case v: HelpView => v }
      .orElse(g.children.collect { case c: fltk.GroupExt => c }.flatMap(helpView).headOption)

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.{help, refreshes}
    for
      a <- gui.exec(GifImageStatics.animate)
      _ <- Check(a, "Fl_GIF_Image::animate not set")
      v <- gui.exec(help.visible)
      _ <- Check(v, "the dialog isn't shown")
      html <- gui.exec(help.value)
      _ <- Check(html.exists(_.contains("<H1>Simple HTML Tests</H1>")), "help_dialog.html not loaded")
      r <- gui.exec {
             val win  = App.firstWindow.get
             val view = helpView(win)
             (win.label, view.isDefined, view.flatMap(_.directory), view.flatMap(_.find("Plain text paragraphs")).isDefined)
           }
      _ <- Check(r._1 == "Fl_Help_Dialog test - Fast Light Toolkit (FLTK)", s"title '${r._1}'")
      _ <- Check(r._2, "no Fl_Help_View in the dialog")
      // images are looked up relative to the file's directory
      _ <- Check(r._3.exists(_.endsWith("help_dialog")), s"directory ${r._3}")
      _ <- Check(r._4, "text not found")
      // (core: in finalCheck)
      _ <- Check.eventually(refreshes.get.flatMap(n => Check(n > 0, "the refresh timer never ran")))
    yield ()
