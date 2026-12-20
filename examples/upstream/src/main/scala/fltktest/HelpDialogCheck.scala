package fltktest

import scala.scalanative.unsafe.*

import fltk.*
import harness.Find

/** Checks [[HelpDialog]] from outside: GIF animation is on, and the dialog
  * shows FLTK's HTML test page, with images looked up next to it.
  */
object HelpDialogCheck extends harness.Example:
  def source = harness.Source.fltk("test/help_dialog.cxx")
  def run(): Unit = _root_.fltktest.HelpDialog.main(Array.empty)

  /** `Fl_GIF_Image::animate`, read by its C++ symbol as the program sets it. */
  @extern private object GifImageStatics:
    @name("_ZN12Fl_GIF_Image7animateE") var animate: CBool = extern

  override def selfTest(): Unit =
    assert(GifImageStatics.animate, "Fl_GIF_Image::animate not set")
    val title = "Fl_Help_Dialog test - Fast Light Toolkit (FLTK)"
    val win = App.windows.find(_.label == title)
      .getOrElse(throw AssertionError(s"no window '$title' in ${App.windows.map(_.label)}"))
    assert(win.visible, "the dialog isn't shown")
    val view = Find.all[HelpView].headOption.getOrElse(throw AssertionError("no Fl_Help_View in the dialog"))
    assert(view.value.exists(_.contains("<H1>Simple HTML Tests</H1>")), "help_dialog.html not loaded")
    // images are looked up relative to the file's directory
    assert(view.directory.exists(_.endsWith("help_dialog")), s"directory ${view.directory}")
    assert(view.find("Plain text paragraphs").isDefined, "text not found")
