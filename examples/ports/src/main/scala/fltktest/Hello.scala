// Ported from FLTK `test/hello.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/hello.cxx
//   Copyright 1998-2021 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/hello.cxx: "Hello, World!" in a raised box, in a big bold
  * italic font with a shadow label.
  */
object Hello:
  def main(args: Array[String]): Unit =
    val window = Window(340, 180, "hello") // show(argc, argv) titles it after the program
    val box = Frame(20, 40, 300, 100, "Hello, World!")
    box.box = BoxType.UpBox
    box.labelFont = Font.HelveticaBoldItalic // FL_BOLD + FL_ITALIC
    box.labelSize = 36
    box.labelType = LabelType.Shadow
    window.end()
    window.show()
    App.run()
