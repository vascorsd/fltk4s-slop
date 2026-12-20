// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A tree of folders and files built from paths; picking an item shows
  * its path, and for a folder how many items it holds.
  */
object FolderTree:
  val paths = List(
    "Documents/Letters/to the bank.txt",
    "Documents/Letters/to the school.txt",
    "Documents/taxes 2025.pdf",
    "Music/Bach/Goldberg Variations.flac",
    "Music/Satie/Gymnopedie 1.mp3",
    "Pictures/beach.jpg",
    "notes.txt",
  )

  def main(args: Array[String]): Unit =
    val window = Window(360, 320, "Files")
    val tree   = Tree(10, 10, 340, 250)
    tree.showRoot = false     // the items are the top level, not one "ROOT" above them
    for p <- paths do tree.add(p) // "a/b/c" makes the folders a and a/b as needed
    tree.close("Music")       // starts closed: click its [+] to open it
    val status = Frame(10, 270, 340, 40, "Pick a file or a folder.")
    status.align = Align.Left | Align.Inside
    window.end()

    tree.setCallback { t =>
      // The callback also runs when an item is opened, closed or deselected.
      if t.callbackReason == TreeReason.Selected then
        for item <- t.callbackItem; path <- t.itemPathname(item) do
          val n = item.childCount
          status.label =
            if item.hasChildren then s"Folder $path: $n item${if n == 1 then "" else "s"}"
            else s"File $path"
    }

    window.show()
    App.run()
