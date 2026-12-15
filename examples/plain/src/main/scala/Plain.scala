import fltk.*

/** Classic GUI programming with the `fltk-core` layer: build widgets, attach
  * callbacks that mutate state, run the event loop. This is how most GUI
  * toolkits (and fltk-rs) are used.
  *
  * Everything runs on one thread; callbacks run in between events, so the
  * plain `var` is safe. Compare with examples/demo, which does the same kind
  * of thing with cats-effect and fs2.
  *
  *   sbt plain/run
  */
object Plain:
  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)

    val win   = Window(340, 200, "Plain FLTK: callbacks + mutable state")
    val name  = win.add(Input(110, 20, 200, 30, "Your name:"))
    val label = win.add(Frame(10, 60, 320, 60, "Nobody greeted yet"))
    val greet = win.add(Button(60, 140, 100, 40, "Greet"))
    val quit  = win.add(Button(180, 140, 100, 40, "Quit"))
    label.labelSize = 18

    var greetings = 0

    greet.setCallback { () =>
      greetings += 1
      val who = if name.value.isBlank then "stranger" else name.value.trim
      label.label = s"Hello, $who! (#$greetings)"
    }

    // Every keystroke (instead of only when focus leaves the field):
    name.when = When.Changed
    name.setCallback(() => greet.active = name.value.nonEmpty)
    greet.active = false

    quit.setCallback { () =>
      if Dialog.choice("Really quit?", "No", "Yes") == 1 then win.hide()
    }

    win.show()
    App.run() // returns when the last window is closed/hidden
