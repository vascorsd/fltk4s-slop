// Ported from FLTK `test/help_dialog.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/help_dialog.cxx
//   Copyright 1999-2010 by Easy Software Products
//   Copyright 2011-2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.scalanative.unsafe.*

import fltk.*

/** FLTK test/help_dialog.cxx: `Fl_Help_Dialog` showing FLTK's HTML test page
  * (text, entities, lists, tables, images, an animated GIF), redrawn 10
  * times a second so the GIF animates.
  */
object HelpDialog extends harness.Example:
  def source = harness.Source.fltk("test/help_dialog.cxx")

  /** `Fl_GIF_Image::animate`, a static data member that neither cfltk nor
    * fltk-core exposes. A deliberate raw workaround: it binds the C++ symbol
    * by its C++ (Itanium ABI) mangled name.
    */
  @extern private object GifImageStatics:
    @name("_ZN12Fl_GIF_Image7animateE") var animate: CBool = extern

  private var help: fltk.HelpDialog = null
  private var refreshes             = 0

  private def cbRefresh(t: Timeout): Unit =
    // trigger a redraw of the window to see animated GIF's
    App.firstWindow.foreach(_.redraw())
    refreshes += 1
    t.repeat(1.0 / 10)

  def run(): Unit =
    GifImageStatics.animate = true // create animated shared .GIF images
    help = fltk.HelpDialog()
    // (Fl::args(argc, argv): no command line, so the default file)
    val fname = harness.Assets("help_dialog/help_dialog.html")
    help.load(fname) // TODO: add error check (when load() returns int instead of void)
    help.show()
    App.addTimeout(1.0 / 10)(cbRefresh) // to animate GIF's
    App.run()
    help.close()

  private def helpView(g: GroupExt): Option[HelpView] =
    g.children.collectFirst { case v: HelpView => v }
      .orElse(g.children.collect { case c: GroupExt => c }.flatMap(helpView).headOption)

  override def selfTest(): Unit =
    assert(GifImageStatics.animate, "Fl_GIF_Image::animate not set")
    assert(help.visible, "the dialog isn't shown")
    assert(help.value.exists(_.contains("<H1>Simple HTML Tests</H1>")), "help_dialog.html not loaded")
    val win = App.firstWindow.get
    assert(win.label == "Fl_Help_Dialog test - Fast Light Toolkit (FLTK)", s"title '${win.label}'")
    val view = helpView(win).getOrElse(throw AssertionError("no Fl_Help_View in the dialog"))
    // images are looked up relative to the file's directory
    assert(view.directory.exists(_.endsWith("help_dialog")), s"directory ${view.directory}")
    assert(view.find("Plain text paragraphs").isDefined, "text not found")

  override def finalCheck(): Unit =
    assert(refreshes > 0, "the refresh timer never ran")
