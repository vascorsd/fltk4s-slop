package learn.recipes

import fltk.*
import harness.Find

/** A toolbar at the top, a status bar at the bottom and the main area taking
  * all the space between (a Flex column with two fixed children). Checks the
  * layout at two sizes, the buttons, and the status line following the text.
  */
object ToolbarAndStatusBar extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/ToolbarAndStatusBar.scala",
    "I want a toolbar and a status bar around the main area",
    harness.Ref("Erco's FLTK cheat page: a toolbar", "https://www.seriss.com/people/erco/fltk/"),
    harness.Ref("Qt: main window examples", "https://doc.qt.io/qt-6/examples-widgets.html"),
  )
  def run(): Unit = _root_.recipes.ToolbarAndStatusBar.main(Array.empty)

  override def selfTest(): Unit =
    val window                = Find.window
    val List(column, toolbar) = Find.all[Flex]: @unchecked
    val editor                = Find.all[MultilineInput].head
    val status                = Find.all[Frame].find(_.label.contains("words")).get
    assert(status.label == "2 words, 10 characters, text size 14", status.label)

    // The toolbar and the status bar keep their heights; the editor takes the rest.
    def checkLayout(h: Int): Unit =
      assert(toolbar.y == 0 && toolbar.h == 40, s"toolbar at y ${toolbar.y}, ${toolbar.h} high")
      assert(status.h == 24 && status.y + status.h == h, s"status at y ${status.y}, ${status.h} high, window $h")
      assert(editor.y == 40 && editor.y + editor.h == status.y, s"editor from ${editor.y} to ${editor.y + editor.h}")
      assert(editor.w == column.w && status.w == column.w, s"editor ${editor.w}, status ${status.w}, column ${column.w}")
    checkLayout(window.h)
    column.resize(0, 0, 640, 500) // what making the window bigger does to it
    checkLayout(500)
    column.resize(0, 0, window.w, window.h)
    checkLayout(window.h)

    // The buttons keep their width and sit on the left; the spacer takes the rest.
    val clear   = Find.labelled[Button]("@filenew")
    val smaller = Find.labelled[Button]("A-")
    val bigger  = Find.labelled[Button]("A+")
    assert(List(clear, smaller, bigger).forall(_.w == 32), "tool button widths")
    assert(clear.x == toolbar.x + toolbar.box.dx + 4 && smaller.x > clear.x && bigger.x > smaller.x, s"clear at ${clear.x}")

    bigger.doCallback()
    assert(editor.textSize == 16 && status.label.endsWith("text size 16"), status.label)
    for _ <- 1 to 20 do smaller.doCallback()
    assert(editor.textSize == 8, s"text size ${editor.textSize} after 20 x A-")
    clear.doCallback()
    assert(editor.value == "" && status.label == "0 words, 0 characters, text size 8", status.label)

    // Typing runs the editor's callback on every change (CallbackTrigger.Changed).
    editor.value = "A toolbar, a status bar and room to type in between."
    editor.doCallback()
    for _ <- 1 to 4 do bigger.doCallback()
    assert(status.label == "11 words, 52 characters, text size 16", status.label)
