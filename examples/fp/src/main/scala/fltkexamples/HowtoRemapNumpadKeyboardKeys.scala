// Ported from FLTK `examples/howto-remap-numpad-keyboard-keys.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-remap-numpad-keyboard-keys.cxx
//   Copyright 1998-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/ports/src/main/scala/fltkexamples/HowtoRemapNumpadKeyboardKeys.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{IO, Resource}

import fltk.effect.*

/** FLTK examples/howto-remap-numpad-keyboard-keys.cxx: a global event
  * dispatcher (`App.setEventDispatch`, FLTK's `Fl::event_dispatch`) that
  * makes the numeric keypad type digits even with NumLock off (keypad 7
  * gives '7', not Home), while the dedicated Home/End keys keep working. A
  * check button turns the remapping off.
  *
  * The dispatcher runs while FLTK delivers the event, so it is core code by
  * nature, as in the core version: cfltk can read the event's data but not
  * set it, so it types the digit into the focused input itself and drops
  * the key event. Here it is a resource: installed with the UI, removed on
  * release. It reads the check button's state when an event arrives.
  *
  * The test checks the UI: the remapping needs a keypad key with NumLock
  * off, and cfltk can't set the key of an event.
  */
object HowtoRemapNumpadKeyboardKeys extends harness.FpExample:
  def name    = "fltkexamples/howto_remap_numpad_keyboard_keys"
  def mirrors = Some("examples/ports/src/main/scala/fltkexamples/HowtoRemapNumpadKeyboardKeys.scala")

  private val FlKp     = 0xff80 // FL_KP
  private val FlKpLast = 0xffbd // FL_KP_Last

  // GUI thread: the check button the dispatcher reads (set while the UI is up)
  private var gCheckbut: fltk.CheckButton | Null = null

  // Global event handler: FLTK calls this after event translation. It's up to us
  // to call App.deliver(e, w) to actually deliver the event to the widgets.
  private def myHandler(e: Event, w: Option[fltk.WindowExt]): Boolean =
    val cb = gCheckbut
    // Remapping disabled? Early exit..
    if cb == null || cb.isDeleted || !cb.value then return fltk.App.deliver(e, w)
    // Keyboard key pressed? See if we should remap..
    if e == Event.KeyDown || e == Event.KeyUp then
      // Get FLTK keycode /before/ NumLock state is applied
      val keycode = fltk.App.eventOriginalKey.code   // get keycode before FLTK applies NumLock
      val c       = (keycode - FlKp).toChar          // convert keypad keycode -> ascii
      if keycode >= FlKp && keycode <= FlKpLast && c >= ' ' && c <= '~' then // a keypad key that types
        fltk.App.focus match
          case Some(input: fltk.InputExt) =>
            if e == Event.KeyDown then input.insert(c.toString) // type it ourselves
            return true                              // and drop the key event
          case _ => ()
    fltk.App.deliver(e, w)                           // let FLTK deliver event to widgets

  final case class Ui(win: Widget[fltk.DoubleWindow], input: Widget[fltk.Input], checkbut: Widget[fltk.CheckButton])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win      <- gui.window(fltk.DoubleWindow(400, 150, "Keyboard Translation Test"))
      input    <- win.child(fltk.Input(100, 10, 200, 25, "Input:"))
      checkbut <- win.child {
                    val c = fltk.CheckButton(100, 40, 280, 25, "Force numeric keypad to type numbers")
                    c.labelSize = 12
                    c.value = true
                    c
                  }
      _        <- Resource.eval(win.exec(w => w.resizable(w)) >> win.show >>
                    win.setTooltip("Turn NumLock OFF, then type into Input:\nusing numeric keypad to test translation"))
      // Set up our event handler to manage events
      _        <- Resource.make(gui.exec { gCheckbut = checkbut.core; fltk.App.setEventDispatch(myHandler) })(_ =>
                    gui.exec { fltk.App.resetEventDispatch(); gCheckbut = null })
    yield Ui(win, input, checkbut)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    gui.exec {
      assert(input.core.value.isEmpty && checkbut.core.value, s"input '${input.core.value}', remapping ${checkbut.core.value}")
    }
