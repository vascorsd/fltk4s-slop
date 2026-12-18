// Written for this repository's manual (docs/manual/recipes.md). CC0-1.0 (LICENSE). See NOTICE.md.

package recipes

import fltk.*

/** A window with a button that counts its clicks: the smallest program that
  * reacts to the user.
  */
object ClickCounter extends harness.Example:
  def source = harness.Source.recipe("I want a button that does something when it's clicked")

  private var button: Button = null // test-only
  private var status: Frame  = null // test-only

  def run(): Unit =
    // ANCHOR: ui
    val window = Window(300, 140, "A button")
    val status = Frame(20, 20, 260, 40, "Not clicked yet")
    val button = Button(100, 80, 100, 34, "Click me")
    window.end()

    var clicks = 0
    button.setCallback { _ =>
      clicks += 1
      status.label = s"Clicked $clicks time${if clicks == 1 then "" else "s"}"
    }

    this.button = button; this.status = status // test-only
    window.show()
    App.run()
    // ANCHOR_END: ui

  override def selfTest(): Unit =
    assert(status.label == "Not clicked yet", status.label)
    button.doCallback()
    assert(status.label == "Clicked 1 time", status.label)
    button.doCallback(); button.doCallback()
    assert(status.label == "Clicked 3 times", status.label)
    // The window was created first, so it contains the other two.
    assert(button.parent == status.parent && button.parent.exists(_.isWindow), "parent")
