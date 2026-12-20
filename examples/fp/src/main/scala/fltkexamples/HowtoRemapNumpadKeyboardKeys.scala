// Ported from FLTK `examples/howto-remap-numpad-keyboard-keys.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-remap-numpad-keyboard-keys.cxx
//   Copyright 1998-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/ports/src/main/scala/fltkexamples/HowtoRemapNumpadKeyboardKeys.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{IO, Resource}
import scala.scalanative.libc.stdlib
import scala.scalanative.unsafe.*

import fltk.effect.*

/** FLTK examples/howto-remap-numpad-keyboard-keys.cxx: a global event
  * dispatcher (`Fl::event_dispatch`) that rewrites key events so the
  * numeric keypad types digits even with NumLock off (keypad 7 gives '7',
  * not Home), while the dedicated Home/End keys keep working. A check
  * button turns the remapping off.
  *
  * The dispatcher rewrites FLTK's event data while FLTK delivers the event,
  * so it is core code by nature (`App.setEventDispatch`, and FLTK's event
  * data reached through its C++ symbols, as in the core version). Here it is
  * a resource: installed with the UI, removed on
  * release. It reads the check button's state when an event arrives.
  *
  * The test sends the event that keypad 7 with NumLock off produces (keysym
  * Home, original key KP 7, no text) through `Fl::handle`: with the
  * remapping on, the input gets a '7'; off, nothing is typed.
  */
object HowtoRemapNumpadKeyboardKeys extends harness.FpExample:
  def name    = "fltkexamples/howto_remap_numpad_keyboard_keys"
  def mirrors = Some("examples/ports/src/main/scala/fltkexamples/HowtoRemapNumpadKeyboardKeys.scala")

  /** FLTK's event data: `Fl::e_text`, `Fl::e_length`, ... (static members). */
  @extern
  private object FlEvent:
    @name("_ZN2Fl6e_textE") var eText: CString = extern
    @name("_ZN2Fl8e_lengthE") var eLength: CInt = extern
    @name("_ZN2Fl8e_keysymE") var eKeysym: CInt = extern
    @name("_ZN2Fl17e_original_keysymE") var eOriginalKeysym: CInt = extern
    @name("_ZN2Fl7e_stateE") var eState: CInt = extern

  private val FlKp     = 0xff80 // FL_KP
  private val FlKpLast = 0xffbd // FL_KP_Last
  private val FlHome   = 0xff50 // FL_Home

  // GUI thread: the check button the dispatcher reads (set while the UI is up)
  private var gCheckbut: fltk.CheckButton | Null = null

  // static: we don't want buffer to go out of scope
  private val buf: CString = stdlib.malloc(2).asInstanceOf[CString]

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
      if keycode >= FlKp && keycode <= FlKpLast then // keypad key pressed?
        buf(0) = (keycode - FlKp).toByte             // convert keypad keycode -> ascii
        buf(1) = 0.toByte                            // terminate string (for safety)
        FlEvent.eText = buf                          // point to our static buffer
        FlEvent.eLength = 1                          // only first char relevant
        FlEvent.eKeysym = keycode                    // note: some input widgets require this too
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

  private val empty: CString = c""

  /** What keypad 7 sends with NumLock off: Home, from the keypad key, no text. */
  private def pressKeypad7(win: fltk.WindowExt): Unit =
    for e <- Seq(Event.KeyDown, Event.KeyUp) do
      FlEvent.eKeysym = FlHome
      FlEvent.eOriginalKeysym = FlKp + '7'
      FlEvent.eText = empty
      FlEvent.eLength = 0
      FlEvent.eState = 0
      fltk.App.handle(e, win)

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    gui.exec {
      val i = input.core
      i.takeFocus()
      i.value = "12"
      i.position = 2
      pressKeypad7(win.core)
      assert(i.value == "127", s"remapping on: '${i.value}'")
      checkbut.core.value = false
      pressKeypad7(win.core) // Home: moves the cursor, types nothing
      assert(i.value == "127" && i.position == 0, s"remapping off: '${i.value}' at ${i.position}")
    }
