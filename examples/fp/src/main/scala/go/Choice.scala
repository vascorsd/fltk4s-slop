// Ported from go-fltk `examples/choice/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/choice/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/go/Choice.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package go

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.{Check, Mvu}

/** go-fltk examples/choice/main.go: a Choice whose items add, insert, remove
  * and relabel items of the same menu. Item picks are messages (through an
  * [[Emitter]]); the model holds what was printed and the list of menu edits,
  * which the view applies (edits as data, Elm's commands).
  */
object Choice extends harness.FpExample:
  def name    = "go/choice"
  def mirrors = Some("examples/upstream/src/main/scala/go/Choice.scala")

  enum Msg:
    case Say(text: String)
    case AddAtEnd, InsertAtStart, RemoveFirst, ReplaceFirst

  enum Edit:
    case Add(label: String, msg: Msg)
    case InsertFirst(label: String, msg: Msg)
    case RemoveFirst
    case RelabelFirst(label: String)

  final case class Model(printed: Vector[String], edits: Vector[Edit])

  val init = Model(
    Vector.empty,
    Vector(
      Edit.Add("An item", Msg.Say("Item selected")),
      Edit.Add("Add item at end", Msg.AddAtEnd),
      Edit.Add("Insert item at start", Msg.InsertAtStart),
      Edit.Add("Remove first item", Msg.RemoveFirst),
      // go-fltk's Replace(i, label): relabel item i
      Edit.Add("Replace first label", Msg.ReplaceFirst)
    )
  )

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.Say(s)        => m.copy(printed = m.printed :+ s)
    case Msg.AddAtEnd      => m.copy(edits = m.edits :+ Edit.Add("Added item", Msg.Say("Added item selected")))
    case Msg.InsertAtStart => m.copy(edits = m.edits :+ Edit.InsertFirst("Inserted item", Msg.Say("Inserted item selected")))
    case Msg.RemoveFirst   => m.copy(edits = m.edits :+ Edit.RemoveFirst)
    case Msg.ReplaceFirst  => m.copy(edits = m.edits :+ Edit.RelabelFirst("New label"))

  final case class Ui(win: Window, choice: Widget[fltk.Choice], mvu: Mvu[Model])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win    <- gui.window(300, 200, "")
      choice <- win.child(fltk.Choice(5, 5, 100, 20, "Choice"))
      _      <- Resource.eval(win.show)
      picks  <- Emitter[Msg]
      view = (prev: Option[Model], m: Model) =>
               IO(m.printed.drop(prev.fold(0)(_.printed.size)).foreach(println)) >>
                 choice.exec { c =>
                   m.edits.drop(prev.fold(0)(_.edits.size)).foreach {
                     case Edit.Add(l, msg)         => c.add(l)(_ => picks.emit(msg))
                     case Edit.InsertFirst(l, msg) => c.insert(0, l)(_ => picks.emit(msg))
                     case Edit.RemoveFirst         => c.remove(0)
                     case Edit.RelabelFirst(l)     => c.at(0).foreach(_.label = l)
                   }
                 }
      mvu    <- Mvu(init, picks.stream)(update)(view)
    yield Ui(win, choice, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def labels = choice.exec(_.items.flatMap(_.label).toList)
    def pick(label: String) = mvu.after(choice.exec { c =>
      val idx = c.findIndex(label)
      assert(idx >= 0, s"no '$label' in ${c.items.flatMap(_.label).toList}")
      c.at(idx).get.doCallback(c)
    })
    for
      m <- pick("An item")
      _ <- Check(m.printed == Vector("Item selected"))
      _ <- pick("Add item at end")
      l <- labels
      _ <- Check(l.last == "Added item", l.toString)
      _ <- pick("Insert item at start")
      l <- labels
      _ <- Check(l.head == "Inserted item", l.toString)
      m <- pick("Inserted item")
      _ <- Check(m.printed.last == "Inserted item selected")
      _ <- pick("Replace first label")
      l <- labels
      _ <- Check(l.head == "New label", l.toString)
      _ <- pick("Remove first item")
      l <- labels
      _ <- Check(l.head == "An item" && !l.contains("New label"), l.toString)
      m <- pick("Added item")
      _ <- Check(m.printed.last == "Added item selected")
    yield ()
