// Ported from fltkhs `c-examples/tree-simple.c`
//   https://github.com/deech/fltkhs/blob/71af56f7194946a495e0d9d6457470f97988f754/c-examples/tree-simple.c
//   Copyright (c) 2013 Aditya Siram. MIT: examples/upstream/licenses/fltkhs-MIT.txt
// which was itself ported from FLTK `examples/tree-simple.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tree-simple.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkhs/TreeSimple.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkhs

import cats.effect.{IO, Resource}

import fltk.effect.*
import fltk.TreeReason
import harness.{Check, Mvu}

/** fltkhs c-examples/tree-simple.c (itself FLTK's examples/tree-simple.cxx):
  * a tree whose callback reports the item and the reason (selected, opened...).
  * Paths with '/' or '\' in item names are escaped with '\'. As in fltkhs's
  * version, deselecting, opening and closing are reported too: FLTK's has
  * those lines commented out.
  *
  * The callback's snapshot is the line to report (the item and reason are
  * only valid while the callback runs); the model is the log of lines.
  */
object TreeSimple extends harness.FpExample:
  def name    = "fltkhs/tree_simple"
  def mirrors = Some("examples/upstream/src/main/scala/fltkhs/TreeSimple.scala")

  private def report(tree: fltk.Tree): Option[String] =
    tree.callbackItem.flatMap { item =>
      tree.callbackReason match
        case TreeReason.Selected =>
          val pathname = tree.itemPathname(item).getOrElse("")
          Some(s"TreeCallback: Item selected='${item.label}', Full pathname='$pathname'")
        case TreeReason.Deselected => Some(s"TreeCallback: Item '${item.label}' deselected")
        case TreeReason.Opened     => Some(s"TreeCallback: Item '${item.label}' opened")
        case TreeReason.Closed     => Some(s"TreeCallback: Item '${item.label}' closed")
        case _                     => None
    }

  final case class Ui(win: Window, tree: Widget[fltk.Tree], mvu: Mvu[Vector[String]])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _      <- Resource.eval(gui.setScheme(Scheme.Gtk))
      window <- gui.window(250, 400, "Simple Tree")
      tree   <- window.child {
                  val tree = fltk.Tree(10, 10, 250 - 20, 400 - 20)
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
                  tree
                }
      events <- tree.subscribeCallbacks(report)
      _      <- Resource.eval(window.show)
      mvu    <- Mvu(Vector.empty[String], events)((log, line) => log ++ line) { (prev, log) =>
                  IO(log.drop(prev.fold(0)(_.size)).foreach(println))
                }
    yield Ui(window, tree, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    // a tree call with doCallback = true: its result, and the log once handled
    def call(f: fltk.Tree => Boolean): IO[(Boolean, Vector[String])] =
      IO.ref(false).flatMap { r =>
        mvu.after(tree.exec(f).flatMap(r.set)).flatMap(log => r.get.map(_ -> log))
      }
    for
      _ <- tree.exec { tree =>
             val path = tree.findItem("Pathnames").get
             assert(path.children.map(_.label) == Seq("/bin", "/usr/sbin", "C:\\Program Files", "C:\\Documents and Settings"),
               path.children.map(_.label).toString)
             assert(tree.isClose("Simpsons") && tree.isOpen("Flintstones"))
           }
      r <- call(_.select("Flintstones/Wilma", doCallback = true))
      _ <- Check(r._1 && r._2.last == "TreeCallback: Item selected='Wilma', Full pathname='Flintstones/Wilma'", r._2.last)
      r <- call(_.open("Simpsons", doCallback = true))
      _ <- Check(r._1 && r._2.last == "TreeCallback: Item 'Simpsons' opened", r._2.last)
      r <- call(_.deselect("Flintstones/Wilma", doCallback = true))
      _ <- Check(r._1 && r._2.last == "TreeCallback: Item 'Wilma' deselected")
      _ <- tree.exec { tree =>
             val usr = tree.findItem("Pathnames/\\/usr\\/sbin").get
             assert(tree.itemPathname(usr).contains("Pathnames/\\/usr\\/sbin"), tree.itemPathname(usr).toString)
           }
      r <- call(_.close("Simpsons"))
      _ <- Check(r._1 && r._2.last == "TreeCallback: Item 'Simpsons' closed", r._2.last)
    yield ()
