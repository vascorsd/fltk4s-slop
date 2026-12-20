// Ported from fltk-rs `fltk/examples/closable_tabs2.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/closable_tabs2.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/ClosableTabs2.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.{App, PackType}
import fltk.effect.*
import harness.{Check, Mvu}

/** fltk-rs examples/closable_tabs2.rs: home-made closable tabs (a Pack of
  * label+close buttons over a contents Group). The buttons' messages carry
  * the tab's index, read when the callback runs (as the original does); the
  * model is the open tabs and the foreground index, the view removes closed
  * tabs and restyles the labels.
  *
  * Deviations: closing a tab before the foreground one moves the foreground
  * index down with it (upstream leaves it pointing one past its tab, so
  * closing the front tab later shows nothing), and a closed tab is deleted
  * (upstream only removes it from its groups, so it is never freed).
  */
object ClosableTabs2 extends harness.FpExample:
  def name    = "rs/closable_tabs2"
  def mirrors = Some("examples/upstream/src/main/scala/rs/ClosableTabs2.scala")

  enum Message:
    case Foreground(idx: Int)
    case Delete(idx: Int)
    case InsertNew(idx: Int)

  /** @param open     the tabs left (ids: their index when created)
    * @param current  the foreground index (Rust's `current`)
    * @param restyled bumped whenever the original's `set_foreground` runs
    */
  final case class Model(open: Vector[Int], current: Option[Int], restyled: Int)

  private def setForeground(m: Model, idx: Int): Model =
    m.copy(current = if m.open.nonEmpty then Some(idx) else m.current, restyled = m.restyled + 1)

  def update(m: Model, msg: Message): Model = msg match
    case Message.Foreground(idx) => setForeground(m, idx)
    case Message.Delete(idx) =>
      val m1 = m.copy(open = m.open.patch(idx, Nil, 1))
      m.current match
        case Some(c) if c == idx =>
          if idx > 1 then setForeground(m1, idx - 1)
          else if m1.open.nonEmpty then setForeground(m1, 0)
          else m1
        case Some(c) if c > idx => m1.copy(current = Some(c - 1)) // same tab, one place down
        case _                  => m1
    case Message.InsertNew(_) => m

  private def createTabButton(label: String): fltk.Group =
    val grp = fltk.Group(0, 0, 150, 40)
    grp.align = Align.Left | Align.Inside
    val butHandle = fltk.Button(grp.x + 5, grp.y + 5, 110, 30, "")
    butHandle.align = Align.Left | Align.Inside
    butHandle.label = label
    val butClose = fltk.Button(grp.x + 120, grp.y + 10, 20, 20, "@1+")
    butHandle.box = BoxType.FlatBox
    butHandle.visibleFocus = false
    butClose.box = BoxType.FlatBox
    grp.end()
    grp.box = BoxType.UpFrame
    grp

  /** A tab's contents, already sized to the contents area. */
  private def createTab(from: Int, to: Int, area: (Int, Int, Int, Int)): fltk.Group =
    val grp = fltk.Group(0, 0, 800, 600)
    for idx <- from until to do
      fltk.Button(idx * 10 + (idx - from) * 42, idx * 10 + (idx - from) * 42, 80, 40).withLabel(s"button $idx")
    grp.end()
    grp.resize(area._1, area._2, area._3, area._4)
    grp

  /** One tab: its contents and its label group's two buttons. */
  final case class Tab(page: Widget[fltk.Group], label: Widget[fltk.Group], handle: Button, close: Button)

  final case class Ui(win: Window, tabLabels: Widget[fltk.Pack], contents: Widget[fltk.Group], tabs: Vector[Tab], mvu: Mvu[Model])

  val Tabs = Vector((1, 3, "tab 1"), (4, 7, "tab 2"), (8, 11, "tab 3"), (12, 15, "tab 4"), (16, 22, "tab 5"))

  def ui(gui: Gui): Resource[IO, Ui] =
    val (x, y, w, h) = (0, 0, 800, 600)
    for
      win       <- gui.window(fltk.Window().withSize(800, 600))
      parentGrp <- win.child(fltk.Group(x, y, w, h))
      tabLabels <- parentGrp.child {
                     val p = fltk.Pack(x + 5, y, w - 10, 40)
                     p.spacing = 3
                     p.packType = PackType.Horizontal
                     p
                   }
      contents  <- parentGrp.child { val c = fltk.Group(x, y + 40, w, h - 40); c.box = BoxType.NoBox; c }
      _         <- Resource.eval(win.show)
      area       = (x, y + 40, w, h - 40)
      tabs      <- Tabs.traverse { (from, to, label) =>
                     for
                       page  <- contents.child(createTab(from, to, area))
                       lbl   <- tabLabels.child(createTabButton(label))
                       btns  <- Resource.eval(gui.exec((0 to 1).map(i => gui.wrap(lbl.core.child(i).get.asInstanceOf[fltk.Button]))))
                     yield Tab(page, lbl, btns(0), btns(1))
                   }
      // Each message is the tab's index in `contents` when the button is clicked.
      msgs      <- tabs.flatTraverse { t =>
                     def idx = contents.core.find(t.page.core)
                     Vector(t.close.subscribeCallbacks(_ => Message.Delete(idx)),
                       t.handle.subscribeCallbacks(_ => Message.Foreground(idx))).sequence
                   }
      init       = setForeground(Model(tabs.indices.toVector, None, 0), 2)
      mvu       <- Mvu(init, msgs.reduce(_ merge _))(update)((prev, m) => view(tabs, tabLabels, contents)(prev, m))
    yield Ui(win, tabLabels, contents, tabs, mvu)

  def view(tabs: Vector[Tab], tabLabels: Widget[fltk.Pack], contents: Widget[fltk.Group])(prev: Option[Model], m: Model): IO[Unit] =
    contents.gui.exec {
      val closed = prev.fold(Vector.empty[Int])(_.open.diff(m.open))
      // delete() also takes the widget out of its group (deferred while in a
      // callback); the resources that made them then find them deleted.
      closed.foreach { id =>
        tabs(id).page.core.delete()
        tabs(id).label.core.delete()
      }
      if prev.forall(_.restyled != m.restyled) then m.current.foreach { fgIdx =>
        for idx <- 0 until contents.core.childCount do
          val lbl = tabLabels.core.child(idx).get
          if idx != fgIdx then
            contents.core.child(idx).get.hide()
            lbl.labelColor = Color.Inactive
            lbl.color = Color.Inactive
            lbl.box = BoxType.DownFrame
          else
            contents.core.child(idx).get.show()
            lbl.labelColor = Color.Selection
            lbl.color = Color.Selection
            lbl.box = BoxType.NoBox
          lbl.redraw()
      }
      if prev.isDefined then App.redraw()
    }

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  // Click "tab 5" (foreground), then the close button of "tab 3".
  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      m0 <- mvu.model
      v  <- contents.exec(_.child(2).get.visible)
      _  <- Check(m0.current == Some(2) && v, s"foreground ${m0.current}, visible $v")
      _  <- mvu.after(tabs(4).handle.click)
      m  <- mvu.after(tabs(2).close.click)
      n  <- gui.exec((contents.core.childCount, tabLabels.core.childCount))
      _  <- Check(n == (4, 4), s"$n tabs")
      // The labels left are tabs 1, 2, 4 and 5; tab 5 (index 3 now) is still
      // the foreground (upstream would still say 4).
      _  <- Check(m.current == Some(3), s"foreground ${m.current}")
      ls <- gui.exec((0 until 4).map(i => tabLabels.core.child(i).get.asInstanceOf[fltk.Group].child(0).get.label))
      _  <- Check(ls == Seq("tab 1", "tab 2", "tab 4", "tab 5"), ls.toString)
      v3 <- contents.exec(_.child(3).get.visible)
      _  <- Check(v3, "tab 5 contents hidden")
    yield ()
