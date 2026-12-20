// Ported from FLTK `test/help_dialog.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/help_dialog.cxx
//   Copyright 1999-2010 by Easy Software Products
//   Copyright 2011-2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/help_dialog.cxx: `Fl_Help_Dialog` showing FLTK's HTML test page
  * (text, entities, lists, tables, images, a GIF), redrawn 10 times a
  * second as in the C++, which does that so the GIF animates.
  *
  * Not ported: `Fl_GIF_Image::animate = true`, which makes FLTK load GIFs
  * as animated images. It is a C++ static member that cfltk doesn't wrap, so
  * the GIF shows its first frame.
  */
object HelpDialog:
  private def cbRefresh(t: Timeout): Unit =
    // trigger a redraw of the window to see animated GIF's
    App.firstWindow.foreach(_.redraw())
    t.repeat(1.0 / 10)

  def main(args: Array[String]): Unit =
    val help = fltk.HelpDialog()
    // (Fl::args(argc, argv): no command line, so the default file)
    val fname = "assets/help_dialog/help_dialog.html"
    help.load(fname) // TODO: add error check (when load() returns int instead of void)
    help.show()
    App.addTimeout(1.0 / 10)(cbRefresh) // to animate GIF's
    App.run()
    help.close()
