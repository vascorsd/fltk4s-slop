// Ported from fltk-rs `fltk/examples/wizard.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/wizard.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/wizard.rs: a button opens a window with a three-page Wizard. */
object Wizard:
  // every wizard window made: each click opens a new one (as upstream), and
  // a closed window is only hidden, so they're deleted when the program ends
  private val windows = collection.mutable.ArrayBuffer.empty[Window]

  def showWizard(but: Button): Unit =
    val win = Window().withSize(400, 300).withLabel("Wizard")
    windows += win
    val wizard = fltk.Wizard().withSize(400, 300)
    val grp1 = Group().sizeOf(wizard)
    val but1 = Button().withSize(80, 40).centerOf(wizard).withLabel("next")
    grp1.end()
    val grp2 = Group().sizeOf(wizard)
    val pack = Pack().withSize(160, 40).centerOf(grp2)
    pack.packType = PackType.Horizontal
    val but2 = Button().withSize(80, 0).centerOf(wizard).withLabel("previous")
    val but3 = Button().withSize(80, 0).centerOf(wizard).withLabel("next")
    pack.end()
    grp2.end()
    val grp3 = Group().sizeOf(wizard)
    val but4 = Button().withSize(80, 40).centerOf(wizard).withLabel("previous")
    grp3.end()
    wizard.end()
    win.end()
    win.show()
    but1.setCallback(_ => wizard.next())
    but2.setCallback(_ => wizard.prev())
    but3.setCallback(_ => wizard.next())
    but4.setCallback(_ => wizard.prev())

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    val win = Window().withSize(400, 300)
    val showBut = Button().withSize(160, 40).withLabel("Show wizard").centerOf(win)
    showBut.setCallback(showWizard)
    win.end()
    win.show()
    App.run()
    windows.foreach(w => if !w.isDeleted then w.delete())
