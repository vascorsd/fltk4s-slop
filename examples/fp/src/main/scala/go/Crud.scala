// Ported from go-fltk `examples/7GUIs/crud/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/7GUIs/crud/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/go/Crud.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package go

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.{Check, Mvu}

/** go-fltk 7GUIs/crud/main.go: 7GUIs task 5, a CRUD list of names with a
  * surname-prefix filter, as model / update / view. The "database" is part of
  * the immutable model. Each browser line carries the user id as data.
  */
object Crud extends harness.FpExample:
  def name    = "go/crud"
  def mirrors = Some("examples/upstream/src/main/scala/go/Crud.scala")

  val WidgetHeight  = 25
  val WidgetPadding = 5
  val WidgetWidth   = 80

  // ---- model / update ------------------------------------------------------------
  final case class User(id: Int, name: String, surname: String)

  /** @param listVersion bumped whenever the core version rebuilds the list
    *                    (`reflushList`), which also clears the selection
    */
  final case class Model(users: Vector[User], lastId: Int, prefix: String, selected: Option[Int], listVersion: Int):
    def findUser(id: Int): Option[User] = users.find(_.id == id)
    def shown: Vector[User] = if prefix.isEmpty then users else users.filter(_.surname.startsWith(prefix))
    private[Crud] def refreshed = copy(selected = None, listVersion = listVersion + 1)

  object Model:
    def of(names: (String, String)*): Model =
      names.foldLeft(Model(Vector.empty, 0, "", None, 0)) { case (m, (n, s)) => m.create(n, s) }

  extension (m: Model)
    def create(name: String, surname: String): Model =
      m.copy(users = m.users :+ User(m.lastId + 1, name, surname), lastId = m.lastId + 1)

  enum Msg:
    case PrefixEdited(text: String)
    case Selected(id: Option[Int])
    // Like the core version, the buttons read the selection and the fields
    // when they're clicked.
    case Create(name: String, surname: String)
    case Update(id: Option[Int], name: String, surname: String)
    case Delete(id: Option[Int])

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.PrefixEdited(text) => m.copy(prefix = text).refreshed
    case Msg.Selected(id)       => m.copy(selected = id)
    case Msg.Create(name, surname) =>
      if name != "" && surname != "" then m.create(name, surname).refreshed else m
    case Msg.Update(id, name, surname) =>
      id.flatMap(m.findUser) match
        case None =>
          id.foreach(i => println(s"fail to update: user with ID($i) is not found"))
          m
        case Some(_) =>
          m.copy(users = m.users.map(u => if id.contains(u.id) then u.copy(name = name, surname = surname) else u)).refreshed
    case Msg.Delete(None) => m
    case Msg.Delete(Some(id)) =>
      // Like the original's `for index = range ... break`: falls back to the last one.
      val index = m.users.indexWhere(_.id == id) match
        case -1 => m.users.size - 1
        case i  => i
      if index < 0 then { println(s"fail to delete: user with ID($id) is not found"); m }
      else m.copy(users = m.users.patch(index, Nil, 1)).refreshed

  // ---- view ------------------------------------------------------------------------
  final case class Ui(
      win: Window,
      prefixInput: Input,
      listBrowser: Widget[fltk.HoldBrowser],
      nameInput: Input,
      surnameInput: Input,
      createBtn: Button,
      updateBtn: Button,
      deleteBtn: Button,
      mvu: Mvu[Model]
  ):
    def view(prev: Option[Model], m: Model): IO[Unit] = win.gui.exec {
      if prev.forall(_.listVersion != m.listVersion) then
        val b = listBrowser.core
        b.clear()
        m.shown.foreach(u => b.addWithData(s"${u.name}, ${u.surname}", u.id))
      updateBtn.core.active = m.selected.isDefined
      deleteBtn.core.active = m.selected.isDefined
      // Only a new selection fills the fields: never write back what the user types.
      if prev.forall(_.selected != m.selected) then
        m.selected.flatMap(m.findUser).foreach { u =>
          nameInput.core.value = u.name
          surnameInput.core.value = u.surname
        }
    }

  // go-fltk's NewFlex keeps FLTK's defaults (a column, no gap); our Flex(...)
  // follows Rust (a row, 5 px gap), so spell FLTK's defaults out.
  private def flex(x: Int, y: Int, w: Int, h: Int, t: fltk.FlexType = fltk.FlexType.Column, pad: Int = 0): fltk.Flex =
    val f = fltk.Flex(x, y, w, h).withType(t.code)
    f.pad = pad
    f
  private def row(pad: Int = 0): fltk.Flex = flex(0, 0, 0, 0, fltk.FlexType.Row, pad)
  private def label(s: String): fltk.Frame = fltk.Frame(0, 0, 0, 0, s).withAlign(Align.Inside | Align.Left)
  private def selected(b: fltk.HoldBrowser): Option[Int] = b.dataAs[Int](b.value)
  private def fixed(parent: Widget[fltk.Flex], child: Widget[fltk.Widget]): Resource[IO, Unit] =
    Resource.eval(parent.exec(_.fixed(child.core, WidgetHeight)))

  def ui(gui: Gui): Resource[IO, Ui] =
    val W = WidgetWidth * 4 + WidgetPadding * 3
    val H = WidgetHeight * 6 + WidgetPadding * 4
    for
      _       <- Resource.eval(gui.setScheme(Scheme.Gtk))
      win     <- gui.window(W, H, "")
      _       <- Resource.eval(win.setLabel("CURD"))
      col     <- win.child(flex(WidgetPadding, WidgetPadding, W - WidgetPadding * 2, H - WidgetPadding * 2, pad = WidgetPadding))

      r1      <- col.child(row())
      _       <- fixed(col, r1)
      _       <- r1.child(label("Filter prefix:"))
      prefix  <- r1.input(0, 0, 0, 0) // its callback runs on every edit
      _       <- r1.frame(0, 0, 0, 0) // invisible
      _       <- r1.frame(0, 0, 0, 0) // invisible

      r2      <- col.child(row(WidgetPadding))
      browser <- r2.child { val b = fltk.HoldBrowser(0, 0, 0, 0); b.when = CallbackTrigger.Changed; b }
      c       <- r2.child(flex(0, 0, 0, 0))
      nameRow <- c.child(row())
      _       <- fixed(c, nameRow)
      _       <- nameRow.child(label("Name:"))
      name    <- nameRow.child(fltk.Input(0, 0, 0, 0))
      surRow  <- c.child(row())
      _       <- fixed(c, surRow)
      _       <- surRow.child(label("Surname:"))
      surname <- surRow.child(fltk.Input(0, 0, 0, 0))

      r3      <- col.child(row(WidgetPadding))
      _       <- fixed(col, r3)
      create  <- r3.button(0, 0, 0, 0, "Create")
      upd     <- r3.button(0, 0, 0, 0, "Update")
      del     <- r3.button(0, 0, 0, 0, "Delete")
      _       <- r3.frame(0, 0, 0, 0) // invisible
      _       <- Resource.eval(win.exec(_.resizable(col.core)) >> win.show)

      prefixes <- prefix.subscribeCallbacks(p => Msg.PrefixEdited(p.value))
      picks    <- browser.subscribeCallbacks(b => Msg.Selected(selected(b)))
      creates  <- create.subscribeCallbacks(_ => Msg.Create(name.core.value, surname.core.value))
      updates  <- upd.subscribeCallbacks(_ => Msg.Update(selected(browser.core), name.core.value, surname.core.value))
      deletes  <- del.subscribeCallbacks(_ => Msg.Delete(selected(browser.core)))
      ui0       = Ui(win, prefix, browser, name, surname, create, upd, del, null)
      mvu      <- Mvu(
                    Model.of("Emil" -> "Hans", "Mustermann" -> "Max", "Tisch" -> "Roman"),
                    prefixes.merge(picks).merge(creates).merge(updates).merge(deletes)
                  )(update)(ui0.view)
    yield ui0.copy(mvu = mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def lines = listBrowser.exec(b => (1 to b.size).flatMap(b.text))
    def check(cond: fltk.HoldBrowser => Boolean, msg: => String) =
      gui.exec(assert(cond(listBrowser.core), msg))
    def click(b: Button) = mvu.after(b.click)
    for
      l <- lines
      _ <- Check(l == Seq("Emil, Hans", "Mustermann, Max", "Tisch, Roman"), l.toString)
      _ <- gui.exec(assert(!updateBtn.core.active && !deleteBtn.core.active, "nothing selected yet"))
      // select Mustermann: the inputs get its name
      _ <- mvu.after(listBrowser.exec { b => b.select(2); b.doCallback() })
      _ <- gui.exec(assert(nameInput.core.value == "Mustermann" && surnameInput.core.value == "Max" && deleteBtn.core.active))
      // update it
      _ <- nameInput.setValue("Musterfrau")
      m <- click(updateBtn)
      l <- lines
      _ <- Check(l(1) == "Musterfrau, Max" && m.findUser(2).exists(_.name == "Musterfrau"), l.toString)
      // create one, filter by surname prefix
      _ <- nameInput.setValue("Doe") >> surnameInput.setValue("John")
      _ <- click(createBtn)
      _ <- check(b => b.size == 4 && b.dataAs[Int](4).contains(4), "created")
      _ <- mvu.after(prefixInput.exec { p => p.value = "R"; p.doCallback() })
      l <- lines
      _ <- check(_.dataAs[Int](1).contains(3), "data of line 1")
      _ <- Check(l == Seq("Tisch, Roman"), l.toString)
      // delete it
      _ <- mvu.after(listBrowser.exec { b => b.select(1); b.doCallback() })
      m <- click(deleteBtn)
      _ <- check(b => b.size == 0 && m.findUser(3).isEmpty && !deleteBtn.core.active, "deleted")
      _ <- mvu.after(prefixInput.exec { p => p.value = ""; p.doCallback() })
      l <- lines
      _ <- check(_.dataCount == 3, "browser data freed")
      _ <- Check(l == Seq("Emil, Hans", "Musterfrau, Max", "Doe, John"), l.toString)
    yield ()
