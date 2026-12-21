// Ported from FLTK `test/ask.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/ask.cxx
//   Copyright 1998-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/ask.cxx: the standard dialogs. Each button asks for its new
  * label (a text input, a password input); closing the window asks whether
  * to quit; and every 5 seconds (10 times at most) a timer pops up a choice
  * dialog, over any dialog already open, until "Stop these funny popups".
  *
  * Deviations: cfltk has no `fl_message_position(widget)` and no `maxchar`
  * for `fl_password` (docs/FINDINGS.md §9), so the "Dunno" message isn't
  * centered over the window and the password isn't limited to 20
  * characters. Quit calls `App.quit()` where the original calls `exit(0)`.
  */
object Ask:
  // Button callback: what == 0 ("input") or 1 ("password")
  def renameButton(o: Widget, what: Int): Unit =
    val input =
      if what == 0 then
        Dialog.messageIconLabel("§")
        Dialog.input("Input (no size limit, use ctrl/j for newline):", o.label)
      else
        Dialog.messageIconLabel("€")
        // fl_password(20, ...): cfltk has no maxchar argument
        Dialog.password("Enter password (max. 20 characters):", o.label)
    input.foreach { s =>
      o.label = s
      o.redraw()
    }

  def windowCallback(win: WindowExt): Unit =
    val hotspot = Dialog.hotspot
    Dialog.hotspot = false
    Dialog.messageTitle("note: no hotspot set for this dialog")
    val rep = Dialog.choice("Are you sure you want to quit?", "Cancel", "Quit", "Dunno")
    Dialog.hotspot = hotspot
    if rep == 1 then
      App.quit() // exit(0)
    else if rep == 2 then // (Dunno)
      // fl_message_position(win): no cfltk function (see above)
      Dialog.messageTitle("This dialog must be centered over the main window")
      Dialog.message("Well, maybe you should know before we quit.")

  /* This timer callback shows a message dialog (fl_choice) window every 5
     seconds to test "recursive" (aka nested) common dialogs.

     The timer can be stopped by clicking the button "Stop these funny popups"
     or pressing the Enter key. As it is currently implemented, clicking the
     "Close" button will reactivate the popups (only possible if "recursive"
     dialogs are enabled, see below).

     Note 1: This dialog box had been blocked in FLTK 1.3 if another common
     dialog was already open because the used window was a static (i.e.
     permanently allocated) Fl_Window instance. This has been fixed in FLTK 1.4.
     See STR #334 ("technical change : remove statics in fl_ask") and also
     STR #2751 ("Limit input field characters").
   */
  var stop = false
  var n = 0
  final val Delta = 5.0 // delay of popups
  final val NMax = 10   // limit no. of popups

  def timerCb(t: Timeout): Unit =
    n += 1
    if n >= NMax then stop = true
    val messageIcon = Dialog.messageIcon.get

    if stop then
      messageIcon.color = Color.White
      return

    t.repeat(Delta)

    // Change the icon box color:
    var c = (messageIcon.color.code + 1) % 32
    if c == messageIcon.labelColor.code then c += 1
    messageIcon.color = Color(c)

    // test message title assignment with a local buffer: the C++ overwrites
    // its buffer after the call (Scala strings can't be)
    Dialog.messageTitle(s"Message #$n") // set message title

    // pop up a message:
    stop |= Dialog.choice(
      "Timeout. Click the 'Close' button or press Escape.\n" +
        "Note: this message had been blocked in FLTK 1.3\n" +
        "and earlier if another message window was open.\n" +
        "This message should pop up every 5 seconds (max. 10 times)\n" +
        "in FLTK 1.4 and later until stopped by clicking the button\n" +
        "below or by pressing the Enter (Return) key.\n",
      "Close", "Stop these funny popups") != 0

  var timer: Timeout = null

  def main(args: Array[String]): Unit =
    val buffer = "Test text"
    val buffer2 = "MyPassword"

    // This is a test to make sure automatic destructors work. Pop up
    // the question dialog several times and make sure it doesn't crash.

    val window = DoubleWindow(200, 105, "")
    val b = ReturnButton(20, 10, 160, 35, buffer)
    b.setCallback(renameButton(_, 0))
    val b2 = fltk.Button(20, 50, 160, 35, buffer2)
    b2.setCallback(renameButton(_, 1))
    window.end()
    window.resizable(b)
    window.show()

    // Also we test to see if the exit callback works:
    window.setCallback(windowCallback)

    // Test: set default message window title:
    // Dialog.messageTitleDefault("Default Message Title")

    // Test: multiple (nested, aka "recursive") popups (see timerCb())
    timer = App.addTimeout(Delta)(timerCb)

    App.run()
