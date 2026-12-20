// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** Buttons pressed from the keyboard. An `&` in a label underlines the next
  * letter, and that key presses the button; `shortcut` sets any other key,
  * with modifiers.
  */
object ButtonShortcuts:
  def main(args: Array[String]): Unit =
    val names  = Vector("Ada", "Grace", "Linus", "Margaret", "Dennis")
    val window = Window(360, 150, "Keyboard shortcuts")
    val shown  = Frame(20, 20, 320, 50)
    val prev   = Button(20, 90, 100, 34, "&Previous") // P
    val next   = Button(130, 90, 100, 34, "&Next")    // N
    val reset  = Button(240, 90, 100, 34, "Reset")
    window.end()
    shown.labelSize = 24
    reset.shortcut = Shortcut.Command | 'r' // Cmd-R on macOS, Ctrl-R elsewhere
    reset.tooltip = "Back to the first name"

    var i = 0
    def go(to: Int): Unit =
      i = (to + names.size) % names.size
      shown.label = s"${i + 1}. ${names(i)}"
    prev.setCallback(_ => go(i - 1))
    next.setCallback(_ => go(i + 1))
    reset.setCallback(_ => go(0))
    go(0)

    window.show()
    App.run()
