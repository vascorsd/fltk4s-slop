// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A dialog window built by hand, with an input, OK and Cancel. It is modal
  * (the other windows ignore the mouse and keyboard while it is open) but it
  * doesn't block: `askName` returns at once, and `onDone` gets the answer
  * later, None for Cancel, Esc or the window's close button.
  */
object CustomDialog:
  def askName(current: String)(onDone: Option[String] => Unit): Unit =
    val dialog = Window(300, 110, "Rename")
    val input  = Input(70, 20, 210, 30, "Name")
    val cancel = Button(100, 65, 85, 30, "Cancel")
    val ok     = ReturnButton(195, 65, 85, 30, "OK") // Enter presses it
    dialog.end()
    input.value = current

    def close(answer: Option[String]): Unit =
      dialog.hide()
      dialog.delete() // in a callback, FLTK deletes it once the callback is over
      onDone(answer)
    ok.setCallback(_ => close(Some(input.value.trim).filter(_.nonEmpty)))
    cancel.setCallback(_ => close(None))
    dialog.setCallback(_ => close(None)) // Esc and the close button

    dialog.makeModal(true) // before show()
    dialog.show()

  def main(args: Array[String]): Unit =
    val window = Window(340, 150, "A dialog of my own")
    val label  = Frame(20, 25, 300, 40)
    val rename = Button(120, 85, 100, 34, "Rename...")
    window.end()

    var name = "Ada"
    def showName(): Unit = label.label = s"Name: $name"
    rename.setCallback { _ =>
      askName(name) {
        case Some(newName) => name = newName; showName()
        case None          => () // cancelled: nothing changes
      }
    }

    showName()
    window.show()
    App.run()
