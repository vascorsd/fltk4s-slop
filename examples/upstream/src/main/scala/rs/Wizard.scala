// Ported from fltk-rs `fltk/examples/wizard.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/wizard.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/wizard.rs: a button opens a window with a three-page Wizard. */
object Wizard extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/wizard.rs")

  private var wizard: fltk.Wizard = null
  private var pages: List[Group]  = Nil
  private var nav: List[Button]   = Nil
  private var showBut: Button     = null
  // every wizard window made: each click opens a new one (as upstream), and
  // a closed window is only hidden, so they're deleted when the program ends
  private val windows = collection.mutable.ArrayBuffer.empty[Window]

  def showWizard(but: Button): Unit =
    val win = Window().withSize(400, 300).withLabel("Wizard")
    windows += win
    wizard = fltk.Wizard().withSize(400, 300)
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
    val wiz = wizard
    but1.setCallback(_ => wiz.next())
    but2.setCallback(_ => wiz.prev())
    but3.setCallback(_ => wiz.next())
    but4.setCallback(_ => wiz.prev())
    pages = List(grp1, grp2, grp3)
    nav = List(but1, but2, but3, but4)

  def run(): Unit =
    App.setScheme(Scheme.Gtk)
    val win = Window().withSize(400, 300)
    showBut = Button().withSize(160, 40).withLabel("Show wizard").centerOf(win)
    showBut.setCallback(showWizard)
    win.end()
    win.show()
    App.run()
    windows.foreach(w => if !w.isDeleted then w.delete())

  override def selfTest(): Unit =
    showBut.doCallback()
    val List(b1, b2, b3, b4) = nav: @unchecked
    def page = wizard.index
    assert(page == Some(0), s"page $page")
    b1.doCallback(); assert(page == Some(1) && pages(1).visible && !pages(0).visible, s"page $page")
    b3.doCallback(); assert(page == Some(2), s"page $page")
    b4.doCallback(); b2.doCallback(); assert(page == Some(0), s"page $page")
    wizard.prev(); assert(page == Some(0), "prev on the first page stays")
    wizard.setIndex(2); assert(wizard.currentWidget.contains(pages(2)))
