// Ported from fltkhs-demos `src/Examples/texteditor-simple.hs`
//   https://github.com/deech/fltkhs-demos/blob/64ed6dfd281d309535ea94d6396c0260395b37d0/src/Examples/texteditor-simple.hs
//   Copyright (c) 2015 Aditya Siram. MIT: examples/upstream/licenses/fltkhs-demos-MIT.txt
// which was itself ported from FLTK `examples/texteditor-simple.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/texteditor-simple.cxx
//   Copyright 2010 Greg Ercolano; Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkhs/TexteditorSimple.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkhs

import cats.effect.{IO, Resource}

import fltk.effect.*

/** fltkhs-demos src/Examples/texteditor-simple.hs: a text editor showing 24
  * lines of text. The buffer is a resource, freed after the window.
  */
object TexteditorSimple extends harness.FpExample:
  def name    = "fltkhs/texteditor_simple"
  def mirrors = Some("examples/upstream/src/main/scala/fltkhs/TexteditorSimple.scala")

  final case class Ui(win: Widget[fltk.DoubleWindow], edit: Widget[fltk.TextEditor], buff: fltk.TextBuffer)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      buff <- gui.owned(fltk.TextBuffer())
      win  <- gui.window(fltk.DoubleWindow(640, 480, "Simple Fl_Text_Editor"))
      edit <- win.child { val e = fltk.TextEditor(20, 20, 640 - 40, 480 - 40); e.setBuffer(buff); e }
      _    <- Resource.eval(win.show)
      _    <- Resource.eval(gui.exec(buff.text = (0 to 23).map(i => s"line $i\n").mkString))
    yield Ui(win, edit, buff)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    gui.exec {
      assert(buff.countLines(0, buff.length) == 24)
      assert(buff.lineText(buff.lineStart(buff.length - 2)).contains("line 23"))
      // the editor edits the buffer: type at the end, undo it
      val e = edit.core
      e.insertPosition = buff.length
      e.insert("line 24\n")
      assert(buff.countLines(0, buff.length) == 25)
      assert(e.undo())
      assert(buff.countLines(0, buff.length) == 24)
    }
