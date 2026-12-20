// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** Grey hint text ("placeholder") in empty text fields. FLTK has none, so a
  * draw hook paints the hint after the field draws itself, while it's empty.
  */
object PlaceholderText:
  def main(args: Array[String]): Unit =
    val window = Window(340, 120, "Placeholders")
    val search = Input(20, 20, 300, 30)
    val email  = Input(20, 65, 300, 30)
    window.end()
    placeholder(search, "Search")
    placeholder(email, "name@example.org")

    window.show()
    App.run()

  /** Draws `hint` in grey where `field`'s text would be, while it's empty. */
  def placeholder(field: Input, hint: String): Unit =
    field.draw { f =>
      if f.value.isEmpty then
        val b = f.box // the text goes inside the box's border, 1 pixel in
        Draw.clipped(f.x + b.dx, f.y + b.dy, f.w - b.dw, f.h - b.dh) {
          Draw.setFont(f.textFont, f.textSize)
          Draw.setDrawColor(Color.Dark2)
          val top = f.y + b.dy + (f.h - b.dh - Draw.height) / 2 // one line, centred
          Draw.drawText(hint, f.x + b.dx + 1, top + Draw.height - Draw.descent)
        }
    }
