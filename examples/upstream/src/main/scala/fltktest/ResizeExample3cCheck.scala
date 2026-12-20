package fltktest

import fltk.*
import harness.Find

/** Checks [[ResizeExample3c]] from outside: at the size the program sets,
  * the message and the group under it take the extra size, where the "R"
  * box stretches and the button keeps its size; the arrows span the
  * message, and every widget is where FLTK's resize rule puts it at that
  * size, a bigger one and the original.
  */
object ResizeExample3cCheck extends harness.Example:
  def source = harness.Source.fltk("test/resize-example3c.cxx")
  def run(): Unit = _root_.fltktest.ResizeExample3c.main(Array.empty)

  override def selfTest(): Unit =
    import ResizeRule.{Rect, rectOf}
    import ResizeChecks.{child, group, groups}
    val P        = _root_.fltktest.ResizeExample3c
    val (ww, wh) = (P.ww, P.wh)
    val win      = Find.window
    val tr       = group("Horizontally Resized")
    val br       = group("Horizontally and Vertically Resized")
    val ra       = Find.labelled[Frame]("Resized\nwidth")
    val ba       = Find.labelled[Frame]("Resized\nheight")
    /** The group under a dialog's message, holding "R" and the button. */
    def buttons(dialog: Group): Group = groups(dialog).head
    // each dialog's resizable is its message; in the group under it, "R"
    val dialogs = Seq("Original Size", "Horizontally Resized", "Vertically Resized", "Horizontally and Vertically Resized").map(group)
    val inner = dialogs.flatMap { g =>
      Seq[(Widget, Option[Widget])](g -> Some(child(g, "Out of Memory")), buttons(g) -> Some(child(buttons(g), "R")))
    }.toMap
    val layout = ResizeChecks.layoutAt(win, (ww, wh), (ww + 50, wh + 35), ResizeChecks.fourExamples(win, inner))
    assert(rectOf(tr) == Rect(270, 35, 250, 90), s"TR ${rectOf(tr)}")
    assert(rectOf(br) == Rect(270, 160, 250, 125), s"BR ${rectOf(br)}")
    // the message takes the extra 50 pixels, and so does the group under it,
    // where the "R" box is the resizable: the button right of it moves.
    val (icon, message) = (child(tr, "!"), child(tr, "Out of Memory"))
    val (r, button)     = (child(buttons(tr), "R"), child(buttons(tr), "Darn!"))
    assert(rectOf(icon) == Rect(280, 45, 30, 30), s"icon ${rectOf(icon)}")
    assert(rectOf(message) == Rect(320, 45, 190, 30), s"message ${rectOf(message)}")
    assert(rectOf(r) == Rect(320, 85, 140, 30), s"R ${rectOf(r)}")
    assert(rectOf(button) == Rect(460, 85, 50, 30), s"button ${rectOf(button)}")
    val (brMessage, brButton) = (child(br, "Out of Memory"), child(buttons(br), "Darn!"))
    assert(ra.w == brMessage.w && ba.h == brMessage.h, s"arrows ${rectOf(ra)} ${rectOf(ba)}")
    ResizeRule.checkSizes(layout, (ww + 300, wh + 120), (ww, wh))
    assert(rectOf(brMessage) == Rect(320, 170, 140, 30) && rectOf(brButton) == Rect(410, 210, 50, 30), "not back to the original layout")
