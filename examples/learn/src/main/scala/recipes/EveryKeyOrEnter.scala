// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** When a text field calls back: on every keystroke, only on Enter, or (the
  * default) when the field loses the focus after a change. Each field counts
  * its calls and shows the text it last saw.
  */
object EveryKeyOrEnter:
  def main(args: Array[String]): Unit =
    val window = Window(400, 230, "When inputs call back")
    def field(y: Int, caption: String, trigger: CallbackTrigger): Unit =
      val input = Input(130, y, 250, 30, caption)
      val seen  = Frame(130, y + 32, 250, 24, "no calls yet")
      seen.align = Align.Left | Align.Inside
      input.when = trigger
      var calls = 0
      input.setCallback { in =>
        calls += 1
        seen.label = s"$calls call${if calls == 1 then "" else "s"}: ${Labels.escape(in.value)}"
      }

    field(20, "Every key", CallbackTrigger.Changed)
    field(90, "Only Enter", CallbackTrigger.EnterKey)       // and only if the text changed
    field(160, "Default", CallbackTrigger.Release)          // on leaving the field, if changed
    window.end()

    window.show()
    App.run()
