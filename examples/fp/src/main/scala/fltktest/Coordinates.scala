// Ported from FLTK `test/coordinates.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/coordinates.cxx
//   Copyright 1998-2021 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Coordinates.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.effect.*
import fltk.{Frame as CFrame, Group as CGroup, Window as CWindow}
import harness.{Check, Logic}

/** FLTK test/coordinates.cxx: subwindows and groups in one window, labelled
  * with their coordinates: children of a subwindow are placed relative to
  * it, children of a group relative to the main window. A status line shows
  * the mouse position: the window's event stream, mapped by a pure function
  * to the status text. Unlike the core port, whose handle hook returns true
  * for these events as MainWindow::handle does, the stream only observes:
  * the window's own handling decides what FLTK sees as handled, and the
  * status line changes one async step after the event.
  */
object Coordinates extends harness.FpExample:
  def name    = "fltktest/coordinates"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Coordinates.scala")

  private def box(x: Int, y: Int, w: Int, h: Int, c: Color, t: String): CFrame =
    val b = CFrame(x, y, w, h, t)
    b.align = Align.Inside | Align.Center
    b.box = BoxType.DownBox
    b.labelColor = c
    b.labelSize = 11
    b

  private def title(x: Int, y: Int, w: Int, h: Int, c: Color, t: String): CFrame =
    val b = CFrame(x, y, w, h, t)
    b.align = Align.Inside | Align.Center | Align.Top
    b.box = BoxType.NoBox
    b.labelColor = c
    b.labelSize = 12
    b

  final case class Parts(messageBox: CFrame, tlWindow: CWindow, trGroup: CGroup, tlBox: CFrame, brBox: CFrame, trBox: CFrame, blBox: CFrame)
  final case class Ui(window: Window, messageBox: Frame, parts: Parts, logic: IO[Nothing])

  /** MainWindow(X, Y, T) */
  private def mainWindow(w: Int, h: Int, t: String): (CWindow, Parts) =
    val win = CWindow(w, h, t)
    val tlWindow = CWindow(0, 0, 250, 100)
    tlWindow.box = BoxType.EngravedBox
    title(10, 10, 230, 40, Color.Red, "Fl_Window TL(0, 0, 250, 100)\nx, y relative to main window")
    val tlBox = box(25, 50, 200, 40, Color.Red, "Fl_Box tl(25, 50, 200, 40)\nx, y relative to TL window")
    tlWindow.end()

    val brWindow = CWindow(250, 100, 250, 100)
    brWindow.box = BoxType.EngravedBox
    title(10, 10, 230, 40, Color.Magenta, "Fl_Window BR(250, 100, 250, 100)\nx, y relative to main window")
    val brBox = box(25, 50, 200, 40, Color.Magenta, "Fl_Box br(25, 50, 200, 40)\nx, y relative to BR window")
    brWindow.end()

    val trGroup = CGroup(250, 0, 250, 100)
    trGroup.box = BoxType.EngravedBox
    title(260, 10, 230, 40, Color.Blue, "Fl_Group TR(250, 0, 250, 100)\nx, y relative to main window")
    val trBox = box(275, 50, 200, 40, Color.Blue, "Fl_Box tr(275, 50, 200, 40)\nx, y relative to main window")
    trGroup.end()

    val blGroup = CGroup(0, 100, 250, 100)
    blGroup.box = BoxType.EngravedBox
    title(10, 110, 230, 40, Color.Black, "Fl_Group BL(0, 100, 250, 100)\nx, y relative to main window")
    val blBox = box(25, 150, 200, 40, Color.Black, "Fl_Box bl(25, 150, 200, 40)\nx, y relative to main window")
    blGroup.end()

    // member variable
    val messageBox = CFrame(0, 201, 500, 30)
    messageBox.align = Align.Inside | Align.Center
    messageBox.box = BoxType.EngravedBox
    messageBox.labelFont = Font.Courier
    messageBox.labelSize = 12
    win.end()
    (win, Parts(messageBox, tlWindow, trGroup, tlBox, brBox, trBox, blBox))

  /** MainWindow::handle's switch: the status line for an event at (ex, ey)
    * in a w x h window; None if the event isn't one it handles.
    */
  def status(event: Event, ex: Int, ey: Int, w: Int, h: Int): Option[String] =
    val fmt = "Mouse position relative to main window: %3d,%3d"
    if event == Event.Enter || event == Event.Leave then Some("")
    else if event == Event.Move || event == Event.Drag then
      Some(if 0 < ex && ex < w && 0 < ey && ey < h then fmt.format(ex, ey) else "")
    else None

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      built  <- Support.built(gui)(mainWindow(500, 232, "FLTK Coordinate Systems"))
      (window, parts) = built
      msg    <- Resource.eval(gui.exec(gui.wrap(parts.messageBox)))
      events <- window.subscribeEvents
      logic  <- Logic(events
                  .evalMap(e => window.exec(w => status(e.event, e.x, e.y, w.w, w.h)))
                  .unNone
                  .through(msg.labels)
                  .compile
                  .drain)
      _      <- Resource.eval(window.show)
    yield Ui(window, msg, parts, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.window.closeRequested, ui.logic).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*, parts.*
    for
      // a subwindow's children are relative to it, a group's to the window
      s <- gui.exec((
             tlWindow.isWindow && !trGroup.isWindow,
             tlBox.x == 25 && tlBox.y == 50 && brBox.x == 25 && brBox.y == 50,
             trBox.x == 275 && blBox.y == 150,
             tlBox.window.exists(_.raw == tlWindow.raw) && trBox.window.exists(_.raw == window.core.raw)
           ))
      _ <- Check(s._1)
      _ <- Check(s._2, "subwindow children not relative")
      _ <- Check(s._3, "group children not window-relative")
      _ <- Check(s._4)
      // the status line
      _ <- Check(status(Event.Move, 123, 45, 500, 232).contains("Mouse position relative to main window: 123, 45"),
             s"'${status(Event.Move, 123, 45, 500, 232)}'")
      _ <- Check(status(Event.Drag, 600, 10, 500, 232).contains("")) // outside
      _ <- Check(status(Event.Leave, 0, 0, 500, 232).contains(""))
      _ <- Check(status(Event.Push, 7, 8, 500, 232).isEmpty)
      // and through FLTK's dispatch: an enter event reaches the stream
      _ <- ui.messageBox.setLabel(status(Event.Move, 7, 8, 500, 232).get)
      _ <- window.exec(_.handleEvent(Event.Enter))
      _ <- Check.eventually(ui.messageBox.label.flatMap(l => Check(l == "", "the event didn't reach the status line")))
    yield ()
