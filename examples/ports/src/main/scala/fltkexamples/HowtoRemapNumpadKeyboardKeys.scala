// Ported from FLTK `examples/howto-remap-numpad-keyboard-keys.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-remap-numpad-keyboard-keys.cxx
//   Copyright 1998-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import scala.scalanative.libc.stdlib
import scala.scalanative.unsafe.*

import fltk.*

/** FLTK examples/howto-remap-numpad-keyboard-keys.cxx: a global event
  * dispatcher (`Fl::event_dispatch`) that rewrites key events so the
  * numeric keypad types digits even with NumLock off (keypad 7 gives '7',
  * not Home), while the dedicated Home/End keys keep working. A check
  * button turns the remapping off.
  *
  * `App.setEventDispatch` is `Fl::event_dispatch`, and `App.deliver` is
  * `Fl::handle_`. Neither cfltk nor core can *set* the event data the
  * dispatcher rewrites (`Fl::e_text`, `e_length`, `e_keysym`), so they are
  * reached as the C++ static members they are, through their mangled
  * symbol names in libfltk (the FLTK ABI of the pinned build, Itanium C++
  * mangling).
  */
object HowtoRemapNumpadKeyboardKeys:

  /** FLTK's event data: `Fl::e_text`, `Fl::e_length`, ... (static members). */
  @extern
  private object FlEvent:
    @name("_ZN2Fl6e_textE") var eText: CString = extern
    @name("_ZN2Fl8e_lengthE") var eLength: CInt = extern
    @name("_ZN2Fl8e_keysymE") var eKeysym: CInt = extern

  private val FlKp     = 0xff80 // FL_KP
  private val FlKpLast = 0xffbd // FL_KP_Last
  private var gCheckbut: CheckButton = null

  // static: we don't want buffer to go out of scope
  private val buf: CString = stdlib.malloc(2).asInstanceOf[CString]

  // Global event handler: FLTK calls this after event translation. It's up to us
  // to call App.deliver(e, w) to actually deliver the event to the widgets. If we
  // don't and just return, the event will be dropped. See docs for more.
  private def myHandler(e: Event, w: Option[WindowExt]): Boolean =
    // Remapping disabled (or the check button already gone)? Early exit..
    if gCheckbut == null || gCheckbut.isDeleted || !gCheckbut.value then return App.deliver(e, w)
    // Keyboard key pressed? See if we should remap..
    if e == Event.KeyDown || e == Event.KeyUp then
      // Get FLTK keycode /before/ NumLock state is applied (see above DESCRIPTION)
      val keycode = App.eventOriginalKey.code        // get keycode before FLTK applies NumLock
      if keycode >= FlKp && keycode <= FlKpLast then // keypad key pressed?
        buf(0) = (keycode - FlKp).toByte             // convert keypad keycode -> ascii
        buf(1) = 0.toByte                            // terminate string (for safety)
        FlEvent.eText = buf                          // point to our static buffer
        FlEvent.eLength = 1                          // only first char relevant
        FlEvent.eKeysym = keycode                    // note: some input widgets require this too
    App.deliver(e, w)                                // let FLTK deliver event to widgets

  def main(args: Array[String]): Unit =
    val win = DoubleWindow(400, 150, "Keyboard Translation Test")
    win.begin()
    val input = Input(100, 10, 200, 25, "Input:")
    gCheckbut = CheckButton(100, 40, 280, 25, "Force numeric keypad to type numbers")
    gCheckbut.labelSize = 12
    gCheckbut.value = true
    win.end()
    win.resizable(win)
    win.show()
    win.tooltip = "Turn NumLock OFF, then type into Input:\nusing numeric keypad to test translation"
    // Set up our event handler to manage events
    App.setEventDispatch(myHandler)
    App.run()
    App.resetEventDispatch() // FLTK's own dispatch again (the C++ just exits)
