// Ported from fltkhs `c-examples/tree-simple.c`
//   https://github.com/deech/fltkhs/blob/71af56f7194946a495e0d9d6457470f97988f754/c-examples/tree-simple.c
//   Copyright (c) 2013 Aditya Siram. MIT: examples/ports/licenses/fltkhs-MIT.txt
// which was itself ported from FLTK `examples/tree-simple.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tree-simple.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkhs

import fltk.*

/** fltkhs c-examples/tree-simple.c (itself FLTK's examples/tree-simple.cxx):
  * a tree whose callback reports the item and the reason (selected, opened...).
  * Paths with '/' or '\' in item names are escaped with '\'. As in fltkhs's
  * version, deselecting, opening and closing are reported too: FLTK's has
  * those lines commented out.
  */
object TreeSimple:
  private def treeCallback(tree: Tree): Unit =
    tree.callbackItem.foreach { item =>
      tree.callbackReason match
        case TreeReason.Selected =>
          val pathname = tree.itemPathname(item).getOrElse("")
          println(s"TreeCallback: Item selected='${item.label}', Full pathname='$pathname'")
        case TreeReason.Deselected => println(s"TreeCallback: Item '${item.label}' deselected")
        case TreeReason.Opened     => println(s"TreeCallback: Item '${item.label}' opened")
        case TreeReason.Closed     => println(s"TreeCallback: Item '${item.label}' closed")
        case _                     => ()
    }

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    val window = Window(250, 400, "Simple Tree")
    window.begin()
    val tree = Tree(10, 10, window.w - 20, window.h - 20)
    tree.showRoot = false

    tree.add("Flintstones/Fred")
    tree.add("Flintstones/Wilma")
    tree.add("Flintstones/Pebbles")
    tree.add("Simpsons/Homer")
    tree.add("Simpsons/Marge")
    tree.add("Simpsons/Bart")
    tree.add("Simpsons/Lisa")
    tree.add("Pathnames/\\/bin")                       // front slashes
    tree.add("Pathnames/\\/usr\\/sbin")
    tree.add("Pathnames/C:\\\\Program Files")          // backslashes
    tree.add("Pathnames/C:\\\\Documents and Settings")

    tree.close("Simpsons")
    tree.close("Pathnames")
    tree.setCallback(treeCallback)
    window.end()
    window.show()
    App.run()
