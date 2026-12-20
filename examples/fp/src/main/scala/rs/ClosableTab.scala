// Ported from fltk-rs `fltk/examples/closable_tab.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/closable_tab.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/ClosableTab.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import cats.effect.std.Queue
import fs2.Stream

import fltk.{App, CallbackReason, TabsOverflow}
import fltk.effect.*
import harness.{Check, Mvu}

/** fltk-rs examples/closable_tab.rs: Tabs whose children ask for a close box
  * (trigger FL_WHEN_CLOSED, `CallbackTrigger(16)`). Each tab's callbacks,
  * with their reason (read when the callback runs), are messages; the model
  * is the list of open tabs, and the view removes the closed ones.
  *
  * The callback reason can't be faked from code, so the self-test sends the
  * message a Closed callback would send (the core test calls its close logic
  * with `CallbackReason.Closed` directly).
  *
  * Deviation: a closed tab is deleted (upstream only removes it from the
  * tabs, so it is never freed); its resource then finds it deleted.
  */
object ClosableTab extends harness.FpExample:
  def name    = "rs/closable_tab"
  def mirrors = Some("examples/upstream/src/main/scala/rs/ClosableTab.scala")

  val WhenClosed: CallbackTrigger = CallbackTrigger(16)

  /** A tab's callback ran, for `reason`. */
  final case class TabCallback(tab: Int, reason: CallbackReason)

  /** The open tabs (indices into `Ui.tabPages`). Only a Closed callback closes one. */
  def update(open: Vector[Int], msg: TabCallback): Vector[Int] =
    if msg.reason == CallbackReason.Closed then open.filterNot(_ == msg.tab) else open

  final case class Ui(
      win: Window,
      tabs: Widget[fltk.Tabs],
      tabPages: Vector[Widget[fltk.Flex]],
      test: Queue[IO, TabCallback],
      mvu: Mvu[Vector[Int]]
  )

  private def tab(label: String): fltk.Flex =
    val c = fltk.Flex().withLabel(label).column()
    c.when = WhenClosed
    c

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win  <- gui.window(fltk.Window().withSize(800, 600))
      row  <- win.child(fltk.Flex(0, 0, 800, 600).row()) // Flex.defaultFill()
      tabs <- row.child {
                val t = fltk.Tabs()
                t.tabAlign = Align.Right
                t.handleOverflow(TabsOverflow.Compress)
                t
              }
      col1 <- tabs.child(tab("\t\ttab1"))
      col2 <- tabs.child(tab("\t\ttab2"))
      _    <- Resource.eval(tabs.exec(_.autoLayout()))
      _    <- Resource.eval(win.show)
      pages = Vector(col1, col2)
      cbs  <- pages.zipWithIndex.foldLeft(Resource.pure[IO, Stream[IO, TabCallback]](Stream.empty)) { case (acc, (p, i)) =>
                acc.flatMap(s => p.subscribeCallbacks(_ => TabCallback(i, App.callbackReason)).map(s.merge))
              }
      test <- Resource.eval(Queue.unbounded[IO, TabCallback])
      mvu  <- Mvu(pages.indices.toVector, cbs.merge(Stream.fromQueueUnterminated(test)))(update) { (prev, open) =>
                val closed = prev.getOrElse(open).diff(open)
                gui.exec {
                  closed.foreach(i => pages(i).core.delete()) // also takes it out of the tabs
                  if closed.nonEmpty then App.redraw()
                }
              }
    yield Ui(win, tabs, pages, test, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    val (col1, col2) = (tabPages(0), tabPages(1))
    for
      g <- gui.exec((col1.core.when.code, tabs.core.w, col1.core.y))
      _ <- Check(g._1 == 16, s"when ${g._1}")
      _ <- Check(g._2 == 800 && g._3 == 30, s"tabs w=${g._2}, tab y=${g._3}")
      _ <- mvu.after(col1.trigger) // reason Unknown: must not close
      n <- tabs.exec(_.childCount)
      _ <- Check(n == 2, "closed without the Closed reason")
      _ <- mvu.after(test.offer(TabCallback(0, CallbackReason.Closed)))
      r <- gui.exec((tabs.core.childCount, tabs.core.child(0).contains(col2.core)))
      _ <- Check(r == (1, true), "tab1 not removed")
    yield ()
