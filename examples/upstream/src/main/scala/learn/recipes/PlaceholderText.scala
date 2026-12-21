package learn.recipes

import fltk.*
import harness.Find

/** Grey hint text in empty fields, drawn by a draw hook. Checked on the
  * screen's pixels: the hint is there while the field is empty, lighter than
  * typed text, and gone once something is typed.
  */
object PlaceholderText extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/PlaceholderText.scala",
    "I want grey hint text in an empty field",
    harness.Ref("Qt: QLineEdit::placeholderText", "https://doc.qt.io/qt-6/qlineedit.html#placeholderText-prop"),
    harness.Ref("Fl_Input_::drawtext: where an input draws its text (FLTK 1.4)",
      "https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/src/Fl_Input_.cxx"),
  )
  def run(): Unit = _root_.recipes.PlaceholderText.main(Array.empty)

  /** Brightness (0-255) of each pixel inside `field`'s border, read back from
    * the window after a full redraw. None where the screen can't be read.
    */
  private def brightness(field: Input): Option[Array[Int]] =
    val win = Find.window
    win.redraw(); App.flush()
    val b = field.box
    Draw.captureWindowPart(win, field.x + b.dx, field.y + b.dy, field.w - b.dw, field.h - b.dh).map { img =>
      val px = try img.toRgbData finally img.close()
      px.grouped(3).map(p => ((p(0) & 0xff) + (p(1) & 0xff) + (p(2) & 0xff)) / 3).toArray
    }

  override def selfTest(): Unit =
    val List(search, email) = Find.all[Input]: @unchecked
    search.takeFocus() // no text cursor in the email field
    def inked(px: Array[Int]) = px.count(_ < 200)

    // macOS can always read the screen back: there, a failed read-back must not skip the checks
    assert(brightness(email).isDefined || !scala.scalanative.meta.LinktimeInfo.isMac, "can't read the window back")
    brightness(email).foreach { hint =>
      assert(inked(hint) > 40, s"no hint drawn: ${inked(hint)} dark pixels")
      // The same text as a value is drawn in the text colour, darker.
      email.value = "name@example.org"
      val typed = brightness(email).get
      assert(typed.min + 40 < hint.min, s"the hint isn't lighter than text: darkest ${hint.min} vs ${typed.min}")
      // With any text, the hint is gone.
      email.value = "."
      val dot = brightness(email).get
      assert(inked(dot) * 4 < inked(hint), s"hint drawn under text: ${inked(dot)} vs ${inked(hint)} dark pixels")
      email.value = ""
      assert(inked(brightness(email).get) == inked(hint), "the hint didn't come back")
    }

    // For the screenshot: one field with text, one with its hint.
    search.value = "scala native fltk"
    assert(email.value == "", email.value)
