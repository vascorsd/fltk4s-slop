// Ported from fltkhs-demos `src/Examples/texteditor-simple.hs`
//   https://github.com/deech/fltkhs-demos/blob/64ed6dfd281d309535ea94d6396c0260395b37d0/src/Examples/texteditor-simple.hs
//   Copyright (c) 2015 Aditya Siram. MIT: examples/ports/licenses/fltkhs-demos-MIT.txt
// which was itself ported from FLTK `examples/texteditor-simple.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/texteditor-simple.cxx
//   Copyright 2010 Greg Ercolano; Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkhs

import fltk.*

/** fltkhs-demos src/Examples/texteditor-simple.hs: a text editor showing 24
  * lines of text.
  */
object TexteditorSimple:
  def main(args: Array[String]): Unit =
    val win  = DoubleWindow(640, 480, "Simple Fl_Text_Editor")
    val buff = TextBuffer()
    val edit = TextEditor(20, 20, 640 - 40, 480 - 40)
    edit.setBuffer(buff)
    win.end()
    win.show()
    buff.text = (0 to 23).map(i => s"line $i\n").mkString
    App.run()
