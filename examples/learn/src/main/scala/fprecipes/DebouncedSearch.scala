// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package fprecipes

import cats.effect.{IO, Ref, Resource}
import scala.concurrent.duration.*

import fltk.effect.*

/** Search as you type, once the typing pauses, in the fp layer: the field's
  * edits are a stream, and fs2's `debounce` passes on the last edit of a
  * burst once 0.3 s have gone by without another.
  */
object DebouncedSearch extends FltkApp.Simple:
  val fruit = Vector("apple", "apricot", "avocado", "banana", "blackberry", "blueberry", "cherry",
    "clementine", "coconut", "cranberry", "date", "fig", "grape", "grapefruit", "guava", "kiwi",
    "lemon", "lime", "lychee", "mango", "melon", "nectarine", "orange", "papaya", "passion fruit",
    "peach", "pear", "pineapple", "plum", "pomegranate", "raspberry", "strawberry", "watermelon")

  final case class Ui(window: Window, query: Input, list: Widget[fltk.Browser], status: Frame)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window   <- gui.window(300, 330, "Search")
      query    <- window.input(10, 10, 280, 28) // calls back on every edit
      list     <- window.child(fltk.Browser(10, 46, 280, 240))
      status   <- window.frame(10, 292, 280, 28)
      _        <- Resource.eval(status.setAlign(fltk.Align.Left | fltk.Align.Inside))
      searches <- Resource.eval(Ref[IO].of(0))
      search    = (text: String) =>
                    searches.updateAndGet(_ + 1).flatMap { n =>
                      val found = fruit.filter(_.contains(text.trim.toLowerCase))
                      list.exec { l => l.clear(); found.foreach(f => l.add(f)) } >>
                        status.setLabel(s"${found.size} found (searches so far: $n)")
                    }
      _        <- Resource.eval(search("") >> window.show)
      edits    <- query.subscribeCallbacks(_.value)
      _        <- edits.debounce(300.millis).foreach(search).compile.drain.background
    yield Ui(window, query, list, status)

  def run(gui: Gui): IO[Unit] = ui(gui).use(_.window.closeRequested)
