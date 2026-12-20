// Ported from FLTK `examples/draggable-group.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/draggable-group.cxx
//   Copyright 2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/DraggableGroup.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{IO, Ref, Resource}
import fs2.Stream
import scala.concurrent.duration.*

import fltk.effect.*
import fltk.{App, Event}
import harness.Check

/** FLTK examples/draggable-group.cxx: a group whose direct children can be
  * dragged inside its borders with the right mouse button. Draggable groups
  * are nested (a draggable square group inside a draggable group inside the
  * draggable area); a plain Fl_Group, its squares and a button can be dragged
  * too, and clicking a button shows a status message for two seconds.
  *
  * Dragging: FLTK must know at once whether a group used a mouse event (if
  * not, Fl_Group's own handling runs), so each group's handle hook stays
  * synchronous. It is a thin shell around a pure function, [[decide]]: from
  * the drag in progress and the event to the next drag, whether the event was
  * used, and what to do to the widgets. As in the core version, the event
  * position, button and the widget below the mouse are parameters, so the
  * test can drag without a real mouse.
  *
  * The status message: the button clicks are a stream; each message is
  * cleared two seconds later by a timer that the next click cancels
  * (`switchMap`), like the original's `Fl::remove_timeout`.
  */
object DraggableGroup extends harness.FpExample:
  def name    = "fltkexamples/draggable_group"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/DraggableGroup.scala")

  /** A drag in progress: the dragged child, pointer offsets relative to its
    * x/y, and its index in the group (restored at the end).
    */
  final case class Drag(w: fltk.Widget, xoff: Int, yoff: Int, index: Int)

  /** A mouse event on a draggable group, with what [[decide]] needs to know. */
  final case class Mouse(e: Event, x: Int, y: Int, button: Int, below: Option[fltk.Widget])

  /** The group's inner area (inside its borders) and its children. */
  final case class Area(left: Int, top: Int, right: Int, bottom: Int, children: Seq[fltk.Widget])

  enum Act:
    /** Raise the dragged widget to the top (last child) of its group, so it
      * stays visible while it's dragged.
      */
    case Raise(w: fltk.Widget)
    case Move(w: fltk.Widget, x: Int, y: Int)
    /** Restore the widget's place in the group (this can hide it behind
      * another widget; it keeps the order given by the programmer).
      */
    case Restore(w: fltk.Widget, index: Int)

  /** Handle Push, Drag, and Released: the next drag, whether the event was
    * used (if not, Fl_Group handles it), and what to do. Only direct
    * children are dragged, with the right mouse button, inside the borders.
    */
  def decide(drag: Option[Drag], m: Mouse, area: Area, pos: fltk.Widget => (Int, Int, Int, Int)): (Option[Drag], Boolean, List[Act]) =
    m.e match
      case Event.Push =>
        m.below match
          case Some(bm) if m.button == 3 && area.children.exists(_.raw == bm.raw) => // FL_RIGHT_MOUSE
            val (bx, by, _, _) = pos(bm)
            // save pointer offsets relative to the widget's x/y position
            (Some(Drag(bm, m.x - bx, m.y - by, area.children.indexWhere(_.raw == bm.raw))), true, List(Act.Raise(bm)))
          case _ => (drag, false, Nil)
      case Event.Drag =>
        drag match
          case None => (drag, false, Nil)
          case Some(d) =>
            val (_, _, w, h) = pos(d.w)
            // keep the widget inside its parent's borders
            def clamp(v: Int, lo: Int, hi: Int, size: Int) = if v < lo then lo else if v + size > hi then hi - size else v
            val nX = clamp(m.x - d.xoff, area.left, area.right, w) // new x coordinate
            val nY = clamp(m.y - d.yoff, area.top, area.bottom, h) // new y coordinate
            (drag, true, List(Act.Move(d.w, nX, nY)))
      case Event.Released =>
        drag match
          case Some(d) if m.button == 3 => (None, true, List(Act.Restore(d.w, d.index)))
          case _                        => (drag, false, Nil)
      case _ => (drag, false, Nil)

  /** A draggable group: the group, and its handling (with the event's
    * details as parameters, for the test) and drag state, on the GUI thread.
    */
  final class Draggable(val g: fltk.Group):
    var drag: Option[Drag] = None // GUI thread

    def handle(e: Event, x: Int, y: Int, button: Int, below: Option[fltk.Widget]): Boolean =
      // left/right and top/bottom border width (Fl::box_dx/box_dy)
      val bbx  = g.box.dx
      val bby  = g.box.dy
      val area = Area(g.x + bbx, g.y + bby, g.x + g.w - bbx, g.y + g.h - bby, g.children)
      val (next, used, acts) = decide(drag, Mouse(e, x, y, button, below), area, w => (w.x, w.y, w.w, w.h))
      drag = next
      acts.foreach {
        case Act.Raise(w)          => g.add(w); g.redraw() // add() first removes the widget, then adds it last
        case Act.Move(w, nx, ny)   => w.setPos(nx, ny); g.redraw()
        case Act.Restore(w, index) =>
          g.insert(w, index)
          g.initSizes() // save widget positions for later resizing
          g.redraw()
          g.parent.foreach(_.redraw())
      }
      used

  private def draggable(parent: Widget[fltk.GroupExt], x: Int, y: Int, w: Int, h: Int, l: String = ""): Resource[IO, (Widget[fltk.Group], Draggable)] =
    parent.child {
      val g = fltk.Group(x, y, w, h, l)
      g.box = BoxType.UpBox
      g
    }.evalMap { g =>
      g.exec { core =>
        val d = Draggable(core)
        core.superHandleFirst(false) // the hook first; Fl_Group::handle only if it returns false
        core.handle((_, e) => d.handle(e, App.eventX, App.eventY, App.eventButton, App.belowMouse))
        (g, d)
      }
    }

  private def square(parent: Widget[fltk.GroupExt], x: Int, y: Int, w: Int, c: Color): Resource[IO, Frame] =
    parent.child { val f = fltk.Frame(x, y, w, w); f.color = c; f.box = BoxType.FlatBox; f }

  // tooltips:
  private val ttDrag   = "Drag this DraggableGroup and/or its child groups and squares. " +
                         "Use the right mouse button (MB3) to drag objects."
  private val ttGroup  = "You can drag this Fl_Group, but not its children (squares)."
  private val ttButton = "You can drag this button with the right mouse button " +
                         "and you can click it with the left mouse button."

  final case class Ui(win: Widget[fltk.DoubleWindow], area: Draggable, dobj: Draggable, dobj3: Draggable, dobj2: Widget[fltk.Group],
                      b1: Frame, b3: Frame, b5: Frame, button1: Button, button2: Button, status: Frame,
                      clears: Ref[IO, (Int, Int)], logic: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    def withTooltip[W <: fltk.Widget](r: Resource[IO, Widget[W]], tip: String, align: Align) =
      r.evalTap(_.exec { w => w.tooltip = tip; w.align = align })
    for
      win          <- gui.window(fltk.DoubleWindow(500, 500, "Drag children within their parent group"))
      (areaW, area) <- draggable(win, 0, 0, 500, 400, "Use the right mouse button (MB3)\nto drag objects")
      _            <- Resource.eval(areaW.exec { g => g.align = Align.Inside; g.tooltip = ttDrag })
      // draggable group inside draggable area
      (dW, dobj)   <- draggable(areaW, 5, 5, 140, 140, "DraggableGroup")
      _            <- Resource.eval(dW.exec { g => g.align = Align.Inside; g.tooltip = ttDrag })
      b1           <- square(dW, 25, 25, 20, Color.Red)
      _            <- square(dW, 105, 105, 20, Color.Green)
      // regular group inside draggable area
      dobj2        <- withTooltip(areaW.child { val g = fltk.Group(5, 280, 110, 110, "Fl_Group"); g.box = BoxType.DownBox; g }, ttGroup, Align.Inside)
      b3           <- square(dobj2, 15, 290, 20, Color.Blue)
      _            <- square(dobj2, 85, 360, 20, Color.Yellow)
      // draggable group inside draggable area
      (d3W, dobj3) <- draggable(areaW, 245, 5, 150, 150, "DraggableGroup")
      _            <- Resource.eval(d3W.exec { g => g.align = Align.Inside; g.tooltip = ttDrag })
      // nested draggable group
      (d4W, _)     <- draggable(d3W, 250, 10, 50, 50)
      b5           <- square(d4W, 255, 15, 15, Color.Black)
      _            <- square(d4W, 275, 30, 15, Color.White)
      _            <- Resource.eval(d4W.exec(_.tooltip = ttDrag))
      button1      <- withTooltip(areaW.button(200, 350, 180, 40, "Fl_Button inside DraggableGroup"), ttButton, Align.Inside | Align.Wrap)
      button2      <- withTooltip(win.button(200, 410, 180, 40, "Fl_Button outside DraggableGroup"),
                        "This is a normal button and can't be dragged.", Align.Inside | Align.Wrap)
      status       <- win.child { val f = fltk.Frame(0, 460, 500, 40, "Messages ..."); f.box = BoxType.DownBox; f }
      _            <- Resource.eval(win.exec(w => w.resizable(w)) >> win.show)
      // button callback: display status message for two seconds
      clicks1      <- button1.subscribeCallbacks(_.label)
      clicks2      <- button2.subscribeCallbacks(_.label)
      clears       <- Resource.eval(Ref[IO].of((0, 0))) // clear timers started, and pending (for the test)
      clear         = Stream.bracket(clears.update((s, p) => (s + 1, p + 1)))(_ => clears.update((s, p) => (s, p - 1))) >>
                        Stream.sleep[IO](2.seconds) >> Stream.eval(status.exec { s => s.label = ""; s.redraw() })
      logic        <- harness.Logic(
                        clicks1.merge(clicks2)
                          .evalTap(l => status.exec { s => s.label = s"button_cb: '$l'.\n"; s.redraw() })
                          .switchMap(_ => clear) // a new message cancels the pending clear
                          .compile.drain
                      )
    yield Ui(win, area, dobj, dobj3, dobj2, b1, b3, b5, button1, button2, status, clears, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.logic).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def pos(w: fltk.Widget) = (w.x, w.y)
    for
      _ <- gui.exec {
             val (d, b1c, b3c, b5c, d2) = (dobj.g, b1.core, b3.core, b5.core, dobj2.core)
             val bbx = BoxType.UpBox.dx
             val bby = BoxType.UpBox.dy
             assert(d.find(b1c) == 0 && d.childCount == 2)
             // right-press on the red square in dobj (offset 5,5): it's raised to the top
             assert(dobj.handle(Event.Push, 30, 30, 3, Some(b1c)))
             val dr = dobj.drag.get
             assert(d.find(b1c) == 1 && (dr.xoff, dr.yoff) == (5, 5) && dr.index == 0, s"raised to ${d.find(b1c)}")
             // drag it
             assert(dobj.handle(Event.Drag, 60, 70, 3, None))
             assert(pos(b1c) == (55, 65), s"b1 at ${pos(b1c)}")
             // dragged too far: kept inside dobj's borders
             assert(dobj.handle(Event.Drag, 1000, -50, 3, None))
             assert(pos(b1c) == (5 + 140 - 20 - bbx, 5 + bby), s"b1 clamped at ${pos(b1c)}")
             assert(dobj.handle(Event.Drag, -1000, 1000, 3, None))
             assert(pos(b1c) == (5 + bbx, 5 + 140 - 20 - bby), s"b1 clamped at ${pos(b1c)}")
             // release: the order is restored
             assert(dobj.handle(Event.Released, 0, 0, 3, None))
             assert(d.find(b1c) == 0 && dobj.drag.isEmpty)
             // a drag without a press isn't used
             assert(!dobj.handle(Event.Drag, 10, 10, 3, None))
             // left button, or a widget that isn't a direct child: not dragged
             assert(!dobj.handle(Event.Push, 30, 30, 1, Some(b1c)))
             assert(!area.handle(Event.Push, 30, 30, 3, Some(b1c)))   // b1 belongs to dobj
             assert(!area.handle(Event.Push, 20, 300, 3, Some(b3c)))  // b3 belongs to the plain Fl_Group
             assert(!dobj3.handle(Event.Push, 260, 20, 3, Some(b5c))) // b5 belongs to the nested dobj4
             assert(area.drag.isEmpty && dobj3.drag.isEmpty)
             // drag the plain group in the area: its squares move with it
             val b3At = pos(b3c)
             assert(area.handle(Event.Push, 10, 285, 3, Some(d2)))
             assert(area.g.find(d2) == area.g.childCount - 1)
             assert(area.handle(Event.Drag, 110, 185, 3, None))
             assert(pos(d2) == (105, 180) && pos(b3c) == (b3At._1 + 100, b3At._2 - 100), s"dobj2 at ${pos(d2)}, b3 at ${pos(b3c)}")
             assert(area.handle(Event.Released, 110, 185, 3, None))
             assert(area.g.find(d2) == 1, s"dobj2 back at ${area.g.find(d2)}")
             // and back
             assert(area.handle(Event.Push, 110, 185, 3, Some(d2)) && area.handle(Event.Drag, 10, 285, 3, None))
             assert(area.handle(Event.Released, 10, 285, 3, None))
             assert(pos(d2) == (5, 280) && pos(b3c) == b3At)
             // move the red square back where it was
             assert(dobj.handle(Event.Push, b1c.x + 1, b1c.y + 1, 3, Some(b1c)) && dobj.handle(Event.Drag, 26, 26, 3, None))
             assert(dobj.handle(Event.Released, 26, 26, 3, None) && pos(b1c) == (25, 25), s"b1 at ${pos(b1c)}")
           }
      // the buttons show a message, cleared by a single 2 s timer
      _ <- button1.click
      _ <- Check.eventually(status.label.flatMap(l => Check(l == "button_cb: 'Fl_Button inside DraggableGroup'.\n", s"status '$l'")))
      _ <- Check.eventually(clears.get.flatMap(c => Check(c == (1, 1), s"clears started, pending: $c")))
      _ <- button2.click
      _ <- Check.eventually(status.label.flatMap(l => Check(l == "button_cb: 'Fl_Button outside DraggableGroup'.\n", s"status '$l'")))
      // the second timer started and only it is pending: the first was
      // cancelled (else it would be pending for 2 s, longer than this waits)
      _ <- Check.eventually(clears.get.flatMap(c => Check(c == (2, 1), s"clears started, pending: $c: the first wasn't cancelled")),
             within = 1.second)
      _ <- gui.exec(assert(button1.core.parent.exists(_.raw == area.g.raw) && button2.core.parent.exists(_.raw != area.g.raw)))
    yield ()
