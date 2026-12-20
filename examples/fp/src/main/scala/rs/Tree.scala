// Ported from fltk-rs `fltk/examples/tree.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/tree.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/ports/src/main/scala/rs/Tree.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Ref, Resource}

import fltk.{TreeItem, TreeReason, TreeSelect}
import fltk.effect.*
import harness.{Check, Logic}

/** fltk-rs examples/tree.rs: a tree whose keyboard focus follows the mouse,
  * and a multi-selection tree with a button listing the selected items.
  *
  * The mouse moves the first tree takes are a stream; the item that had the
  * focus is the program's state, and each move walks from it to the item
  * under the mouse (tree items are GUI objects: the walk runs on the GUI
  * thread). The button's clicks are a stream producing the report.
  *
  * Deviation: the first tree's picks print only for `TreeReason.Selected`,
  * which upstream meant `set_callback_reason` to do.
  */
object Tree extends harness.FpExample:
  def name    = "rs/tree"
  def mirrors = Some("examples/ports/src/main/scala/rs/Tree.scala")

  private enum State:
    case MovingUp, MovingDown, Undefined

  /** GUI thread. */
  private def verifyOpenTillRoot(opt: Option[TreeItem]): Boolean =
    var par    = opt
    var result = Option.empty[Boolean]
    while result.isEmpty do
      par.get.parent match
        case Some(p) => if p.isClose then result = Some(false) else par = Some(p)
        case None    => result = Some(true)
    result.get

  /** The focus walk for a mouse move to `mouseY`, from `previousFocus`: the
    * new previous focus. Sets the tree's focus when it changed. GUI thread.
    */
  private def followMouse(t: fltk.Tree, start: Option[TreeItem], mouseY: Int): Option[TreeItem] =
    var previousFocus = start
    var state         = State.Undefined
    var done          = false
    var update        = true
    while !done do
      previousFocus match
        case Some(item) =>
          val itemY = item.y
          state match
            case State.MovingUp =>
              if verifyOpenTillRoot(previousFocus) then
                if mouseY < itemY then previousFocus = item.prev else done = true
              else previousFocus = item.prev
            case State.MovingDown =>
              if verifyOpenTillRoot(previousFocus) then
                if mouseY > itemY + item.h then previousFocus = item.next else done = true
              else previousFocus = item.next
            case State.Undefined =>
              if mouseY < itemY then { previousFocus = item.prev; state = State.MovingUp }
              else if mouseY > itemY + item.h then { previousFocus = item.next; state = State.MovingDown }
              else { done = true; update = false } // same range: don't update the focus
        // End up here if y is outside tree boundaries, or no tree item is present
        case None =>
          state match
            case State.MovingUp | State.MovingDown => done = true; update = false
            case State.Undefined =>
              previousFocus = t.first
              state = State.MovingDown
              if previousFocus.isEmpty then { done = true; update = false }
    if update && verifyOpenTillRoot(previousFocus) then
      t.takeFocus()
      t.setItemFocus(previousFocus.get)
      println(s"Set focus to item: ${previousFocus.get.label}")
    previousFocus

  private def currentDir = java.io.File(".").getAbsoluteFile.getParent.replace('\\', '/') // posix paths

  final case class Ui(
      win: Window,
      tree: Widget[fltk.Tree],
      tree2: Widget[fltk.Tree],
      but: Button,
      report: Ref[IO, String],
      focus: Ref[IO, Option[TreeItem]],
      failed: IO[Nothing]
  )

  def ui(gui: Gui): Resource[IO, Ui] =
    val path = currentDir
    for
      _      <- Resource.eval(gui.setScheme(Scheme.Gtk))
      built  <- PortKit.built(gui) {
                  val wind = fltk.Window().withSize(400, 300)
                  val but  = fltk.Button(260, 255, 80, 40, "Get Items")
                  fltk.Frame(20, 255, 160, 40, "Focus follow mouse")
                  val tree = fltk.Tree(5, 10, 190, 240, "")
                  // Kept from upstream, but it filters nothing: FLTK sets the reason
                  // itself before each callback (Fl_Tree::do_callback_for_item), so
                  // the picks stream checks it.
                  tree.setCallbackReason(TreeReason.Selected)
                  tree.add(path)
                  tree.items(0).label = "/"

                  val tree2 = fltk.Tree(205, 10, 190, 240, "")
                  tree2.selectMode = TreeSelect.Multi
                  tree2.add("First")
                  tree2.add("First/1st")
                  tree2.add("First/2nd/3rd")
                  tree2.add("Second")
                  tree2.add("Third")
                  tree2.when = CallbackTrigger.ReleaseAlways

                  wind.makeResizable(true)
                  wind.end()
                  (wind, (gui.wrap(tree), gui.wrap(tree2), gui.wrap(but)))
                }
      (win, (tree, tree2, but)) = built
      _      <- Resource.eval(win.show)
      picks  <- tree.subscribeCallbacks(_.callbackReason)
      moves  <- tree.subscribeClaimedEvents(_.event == Event.Move)
      // the button reads the selection when it's clicked
      gets   <- but.subscribeCallbacks { _ =>
                  val t = tree2.core
                  t.selectedItems match
                    case Seq() => "No items selected"
                    case vals =>
                      s"In total ${vals.size} items selected:\n" + vals.map(i => t.itemPathname(i).getOrElse("") + "\n").mkString
                }
      report <- Resource.eval(Ref[IO].of(""))
      focus  <- Resource.eval(Ref[IO].of(Option.empty[TreeItem]))
      failed <- Logic(
                  picks.foreach(r => IO.whenA(r == TreeReason.Selected)(IO.println("clicked an item")))
                    .merge(moves.foreach(e => focus.get.flatMap(f => tree.exec(followMouse(_, f, e.y))).flatMap(focus.set)))
                    .merge(gets.foreach(r => report.set(r) >> IO.print(if r.endsWith("\n") then r else r + "\n")))
                    .compile.drain
                )
    yield Ui(win, tree, tree2, but, report, focus, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def reportIs(p: String => Boolean) = Check.eventually(report.get.flatMap(r => Check(p(r), r)))
    for
      r <- gui.exec((tree.core.root.map(_.label), tree.core.items.size, tree2.core.items.map(_.label)))
      (rootLabel, n, labels2) = r
      _ <- Check(rootLabel.contains("/"), "root label")
      segments = currentDir.split('/').count(_.nonEmpty)
      _ <- Check(n == segments + 1, s"$n items for $segments path segments")
      _ <- Check(labels2 == Seq("ROOT", "First", "1st", "2nd", "3rd", "Second", "Third"), s"items $labels2")
      _ <- but.click >> reportIs(_ == "No items selected")
      s <- tree2.exec(t => t.select("First/2nd/3rd") && t.select("Third"))
      _ <- Check(s)
      _ <- but.click >> reportIs(r => r.startsWith("In total 2 items selected:") && r.contains("First/2nd/3rd\n") && r.contains("Third\n"))
      // The walk with a mouse in the middle of the first child: it gets the focus.
      // (The real mouse is wherever it is, so the handler's own result can't be
      // predicted; the walk is the same code.)
      f <- focus.get
      w <- tree.exec { t =>
             val target = t.items(1)
             val now    = followMouse(t, f, target.y + target.h / 2)
             (target.h, target.label, now, t.itemFocus.contains(target))
           }
      (h, label, now, focused) = w
      _ <- focus.set(now)
      _ <- Check(h > 0, "items laid out")
      _ <- Check(focused, s"focus not on $label")
      _ <- tree.exec(_.handleEvent(Event.Move)) // runs the focus-follows-mouse handler
      // The first tree lists the working directory, a path of this machine:
      // fold it under the first folder so the screenshot doesn't show it.
      _ <- tree.exec(_.items(1).close())
    yield ()
