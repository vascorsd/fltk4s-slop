// A first program from the scala-native-fltk manual (docs/manual/introduction.md). CC0-1.0: copy freely.

package hello

import cats.effect.{IO, Resource}
import fltk.effect.*

/** The same program with the fp layer: the widgets are Resources (deleted
  * when `use` ends) and the button's clicks are a Stream that sets the label.
  */
object HelloButtonFp extends FltkApp.Simple:
  def run(gui: Gui): IO[Unit] =
    val ui = for
      window <- gui.window(fltk.Window(100, 100, 400, 300, "Hello"))
      frame  <- window.frame(0, 0, 400, 200)
      button <- window.button(160, 210, 80, 40, "Click me!")
      _      <- Resource.eval(window.show)
      clicks <- button.subscribeCallbacks(_ => "Hello World!")
    yield (window, frame, clicks)
    ui.use { (window, frame, clicks) =>
      // Until the window is closed, every click sets the frame's label.
      IO.race(window.closeRequested, clicks.through(frame.labels).compile.drain).void
    }
