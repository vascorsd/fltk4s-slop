// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** Search as you type, but only once the typing pauses: each keystroke
  * cancels the pending search and starts a new 0.3 s timer, so a word typed
  * quickly is searched once. Worth it when a search is slow (a disk, a
  * network, a big collection); here it filters a list of fruit.
  */
object DebouncedSearch:
  val fruit = Vector("apple", "apricot", "avocado", "banana", "blackberry", "blueberry", "cherry",
    "clementine", "coconut", "cranberry", "date", "fig", "grape", "grapefruit", "guava", "kiwi",
    "lemon", "lime", "lychee", "mango", "melon", "nectarine", "orange", "papaya", "passion fruit",
    "peach", "pear", "pineapple", "plum", "pomegranate", "raspberry", "strawberry", "watermelon")

  def main(args: Array[String]): Unit =
    val window = Window(300, 330, "Search")
    val query  = Input(10, 10, 280, 28)
    query.when = CallbackTrigger.Changed // a callback on every keystroke
    val list   = Browser(10, 46, 280, 240)
    val status = Frame(10, 292, 280, 28)
    status.align = Align.Left | Align.Inside
    window.end()

    var pending: Option[Timeout] = None // the search waiting for the typing to pause
    var searches = 0

    def search(text: String): Unit =
      searches += 1
      val found = fruit.filter(_.contains(text.trim.toLowerCase))
      list.clear()
      found.foreach(list.add)
      status.label = s"${found.size} found (searches so far: $searches)"

    query.setCallback { q =>
      pending.foreach(_.cancel())
      val text = q.value // read now: by the time the timer runs it may have changed again
      pending = Some(App.addTimeout(0.3) { _ =>
        pending = None
        search(text)
      })
    }

    search("")
    window.show()
    App.run()
