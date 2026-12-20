// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A form where Enter presses OK and Esc presses Cancel. OK is a
  * ReturnButton, which takes the Enter key; Cancel gets Esc as its shortcut,
  * so Esc no longer closes the window.
  */
object DefaultCancelButtons:
  def main(args: Array[String]): Unit =
    val window = Window(340, 150, "Rename")
    val name   = Input(90, 20, 230, 30, "New name")
    val status = Frame(20, 60, 300, 30, "Type a name, then Enter or Esc.")
    val cancel = Button(120, 100, 95, 34, "Cancel")
    val ok     = ReturnButton(225, 100, 95, 34, "OK")
    window.end()

    cancel.shortcut = Shortcut.key(Key.Escape)
    ok.setCallback(_ => status.label = s"Renamed to ${Labels.escape(name.value)}.")
    cancel.setCallback { _ =>
      name.value = ""
      status.label = "Cancelled."
    }

    window.show()
    App.run()
