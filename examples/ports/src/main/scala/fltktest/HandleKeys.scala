// Ported from FLTK `test/handle_keys.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/handle_keys.cxx
//   Copyright 2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** The keyboard event test: every key down (and optionally key up and
  * shortcut) event the window gets, with its key, key name, modifier flags
  * and text, listed in a terminal.
  *
  * Difference: the original's terminal refuses key events (its `handle`
  * returns 0 for them, so the window gets them). cfltk's handle hooks can't
  * refuse an event without FLTK's own handling running, so this terminal
  * keeps the keys `Fl_Terminal` uses when it has focus: Ctrl/Cmd-C and
  * Ctrl/Cmd-A, and the arrows and Page Up/Down (`src/Fl_Terminal.cxx`,
  * `Fl_Terminal::handle`). Those aren't listed.
  */
object HandleKeys:
  // Global variables to simplify the code
  var keydown, keyup, shortcut, scaling: CheckButton = null

  // Text in the headline and after clearing the terminal buffer. For alignment ...
  //          1         2         3         4         5         6         7         8
  // 1234567890123456789012345678901234567890123456789012345678901234567890123456789012345
  val headlineText =
    "[nnn] Event           Key     Name,  Flags: C A S M N L  Text  Unicode   UTF-8/hex"

  val lkn = 14 // length of key name field

  // Tooltip for headline and terminal widgets
  val tt =
    "Flags:\n" +
      "C=Ctrl, A=Alt, S=Shift, M=Meta\n" +
      "N=NumLock, L=CapsLock"

  // This table is a duplicate of the table in test/keyboard.cxx.
  val keyTable: Seq[(Int, String)] = Seq(
    Key.Escape.code    -> "FL_Escape",
    Key.BackSpace.code -> "FL_BackSpace",
    Key.Tab.code       -> "FL_Tab",
    Key.IsoKey.code    -> "FL_Iso_Key",
    Key.Enter.code     -> "FL_Enter",
    Key.Print.code     -> "FL_Print",
    Key.ScrollLock.code -> "FL_Scroll_Lock",
    Key.Pause.code     -> "FL_Pause",
    Key.Insert.code    -> "FL_Insert",
    Key.Home.code      -> "FL_Home",
    Key.PageUp.code    -> "FL_Page_Up",
    Key.Delete.code    -> "FL_Delete",
    Key.End.code       -> "FL_End",
    Key.PageDown.code  -> "FL_Page_Down",
    Key.Left.code      -> "FL_Left",
    Key.Up.code        -> "FL_Up",
    Key.Right.code     -> "FL_Right",
    Key.Down.code      -> "FL_Down",
    Key.ShiftL.code    -> "FL_Shift_L",
    Key.ShiftR.code    -> "FL_Shift_R",
    Key.ControlL.code  -> "FL_Control_L",
    Key.ControlR.code  -> "FL_Control_R",
    Key.CapsLock.code  -> "FL_Caps_Lock",
    Key.AltL.code      -> "FL_Alt_L",
    Key.AltR.code      -> "FL_Alt_R",
    Key.MetaL.code     -> "FL_Meta_L",
    Key.MetaR.code     -> "FL_Meta_R",
    Key.Menu.code      -> "FL_Menu",
    Key.Help.code      -> "FL_Help",
    Key.NumLock.code   -> "FL_Num_Lock",
    Key.KPEnter.code   -> "FL_KP_Enter",
    0xfe03             -> "FL_Alt_Gr"
  )

  private val FlF  = 0xffbd // FL_F
  private val FlKP = Key.KP.code

  /** The key's name and its length: what `snprintf` returned, so in bytes
    * (one more than the characters for the ISO-8859-1 keys, as in the original).
    */
  def getKeyname(k: Int): (String, Int) =
    def sized(s: String) = (s, s.getBytes("UTF-8").length)
    if k == 0 then ("0", 1)
    else if k < 32 then sized(s"^${(k + 64).toChar}")                // control character
    else if k < 128 then sized(s"'${k.toChar}'")                     // ASCII
    else if k >= 0xa0 && k <= 0xff then sized(s"'${k.toChar}'")      // ISO-8859-1 (international keyboards)
    else if k > FlF && k <= Key.FLast.code then sized(s"FL_F+${k - FlF}")
    else if k >= FlKP && k <= Key.KPLast.code then
      if k == Key.KPEnter.code then sized("FL_KP_Enter")
      else sized(s"FL_KP+'${(k - FlKP).toChar}'")
    else if k >= Key.Button.code && k <= Key.Button.code + 7 then sized(s"FL_Button+${k - Key.Button.code}")
    else
      keyTable.find(_._1 == k) match
        case Some((_, text)) => (text, text.length)
        case None            => sized(f"0x$k%04x")

  // fl_eventnames[] (FL/names.h), the events printed here
  private val eventNames = Map(Event.KeyDown -> "FL_KEYDOWN", Event.KeyUp -> "FL_KEYUP", Event.Shortcut -> "FL_SHORTCUT")

  // Class to handle events
  final class AppWindow(x: Int, y: Int, w: Int, h: Int, l: String = "") extends WidgetWrapper[DoubleWindow]:
    val widget: DoubleWindow = DoubleWindow(x, y, w, h, l)
    // storage for the last event
    var eventnum                  = 0
    var eventname: String | Null  = null
    val headline: Frame           = Frame(2, 0, w - 4, 25, "")
    headline.color = Color.Light2
    headline.box = BoxType.FlatBox
    headline.align = Align.Left | Align.Inside
    headline.labelFont = Font.Courier
    headline.labelSize = 12
    headline.label = headlineText
    headline.tooltip = tt
    val tty: Terminal = Terminal(0, 25, w, h - 100, "")
    tty.color = Color.White
    tty.textFgColor = Color.Blue.darker
    tty.selectionBgColor = Color.Blue
    tty.selectionFgColor = Color.White
    tty.textFont = Font.Courier
    tty.textSize = 12
    // tty->selection_color(FL_RED);
    tty.tooltip = tt
    widget.handle((_, ev) => handle(ev))

    // print_event() counts and prints the current event.
    // Returns true if printed (used), false if suppressed.
    // The event counter is incremented only if the event is printed
    // and wraps at 1000.
    def printEvent(ev: Event): Boolean =
      ev match
        case Event.KeyDown =>
          if !keydown.value then return false
          tty.textFgColor = Color.Black
        case Event.KeyUp =>
          if !keyup.value then return false
          tty.textFgColor = Color.Blue
        case Event.Shortcut =>
          if !shortcut.value then return false
          tty.textFgColor = Color(0x00aa0000) // dark green
        case _ => return false
      eventnum += 1
      eventnum %= 1000
      eventname = eventNames(ev)
      tty.append(f"[$eventnum%3d] ${eventNames(ev)}%-12s")
      true

    // Event handling: after the window's own (cfltk runs it first; its result counts)
    private def handle(ev: Event): Boolean =
      // filter and output keyboard events only
      if !printEvent(ev) then return false

      val etxt  = App.eventText.getBytes("UTF-8")
      val ekey  = App.eventKey.code
      val elen  = App.eventLength
      val state = App.eventState.code
      def flag(bit: Int, c: Char) = if (state & bit) != 0 then c else '.'
      val ctrl   = flag(Shortcut.Ctrl.code, 'C')
      val alt    = flag(Shortcut.Alt.code, 'A')
      val shift  = flag(Shortcut.Shift.code, 'S')
      val meta   = flag(Shortcut.Meta.code, 'M')
      val numlk  = flag(0x100000, 'N') // FL_NUM_LOCK
      val capslk = flag(Shortcut.CapsLock.code, 'L')

      val ekns = f"0x$ekey%04x" // event key (hex) as string
      tty.append(f"$ekns%10s  ") // event key number (hex)

      val (name, lg) = getKeyname(ekey)
      tty.append(name)
      if lg < lkn then
        for _ <- 0 until lkn - lg do tty.appendAscii(" ")

      tty.append(s"$ctrl $alt $shift $meta $numlk $capslk  ")

      if elen != 0 then
        if elen == 1 && etxt(0) < 32 then // control character (0-31)
          tty.append(s"'^${(etxt(0) + 64).toChar}' ")
        else tty.append(s"'${App.eventText}'  ")
        val ucs = App.eventText.codePointAt(0) // fl_utf8decode
        tty.append(f" U+$ucs%04x   ")
        for b <- etxt.take(elen) do tty.append(f" ${b & 0xff}%02x")
      else tty.append("'' ")
      tty.textFgColor = Color.Black
      tty.append("\n")
      false

  // Quit button callback: closes the window
  def quitCb(w: Widget): Unit = w.window.foreach(_.hide())

  private def ttyOf(w: Widget): Terminal = appWindow.tty

  // Clear button callback: clears the terminal widget
  def clearCb(b: Widget): Unit =
    val tty = ttyOf(b)
    tty.clearScreenHome(false)
    tty.clearHistory()
    tty.append(s"$headlineText\n") // helpful if copied to the clipboard
    tty.redraw()
    tty.takeFocus()

  // Copy button callback: copies the selected text to the clipboard
  def copyCb(b: Widget): Unit =
    val tty = ttyOf(b)
    var what = "Full"
    val text =
      if tty.selectionTextLen > 0 then
        what = "Selected"
        tty.selectionText
      else tty.text()
    App.copy(text) // Fl::copy(text, tlen, 1, Fl::clipboard_plain_text)
    tty.append(s"[$what text copied to clipboard, length = ${text.getBytes("UTF-8").length}]\n")
    tty.takeFocus()

  // Callback for all (light) buttons
  def toggleCb(w: Widget): Unit = ttyOf(w).takeFocus()

  // Toggle recognition of GUI scaling shortcuts
  def toggleScaling(w: CheckButton): Unit =
    val toggle = w.value
    App.keyboardScreenScaling(toggle)
    if toggle then
      val simpleZoom = App.option(AppOption.SimpleZoomShortcut)
      ttyOf(w).append(s"GUI-Scaling = ${if toggle then "ON" else "OFF"}, OPTION_SIMPLE_ZOOM_SHORTCUT = ${if simpleZoom then "ON" else "OFF"}\n")
    toggleCb(w) // give focus to 'app'

  // Window close callback (Esc does not close the window)
  def closeCb(win: Widget): Unit =
    if App.event == Event.Shortcut then return
    win.hide()

  var appWindow: AppWindow = null

  // Main program
  def main(args: Array[String]): Unit =
    val WW  = 700
    val WH  = 400
    val app = AppWindow(0, 0, WW, WH)
    appWindow = app
    val win = app.widget
    app.tty.box = BoxType.DownBox
    app.tty.showUnknown = true
    app.tty.textFgColor = Color.Black
    app.tty.append("Please press any key ...\n")

    val grid = Grid(0, WH - 75, WW, 75, "")
    grid.setLayout(2, 5, 5, 5)

    keydown = CheckButton(0, 0, 80, 30, "Keydown")
    grid.setWidget(keydown, 0, 0)
    keydown.value = true
    keydown.setCallback(toggleCb)
    keydown.tooltip = "Show FL_KEYDOWN aka FL_KEYBOARD events"

    keyup = CheckButton(0, 0, 80, 30, "Keyup")
    grid.setWidget(keyup, 0, 1)
    keyup.value = false
    keyup.setCallback(toggleCb)
    keyup.tooltip = "Show FL_KEYUP events"

    shortcut = CheckButton(0, 0, 80, 30, "Shortcut")
    grid.setWidget(shortcut, 0, 2)
    shortcut.value = false
    shortcut.setCallback(toggleCb)
    shortcut.tooltip = "Show FL_SHORTCUT events"

    scaling = CheckButton(0, 0, 80, 30, "GUI scaling")
    grid.setWidget(scaling, 0, 3)
    scaling.value = false
    scaling.setCallback(toggleScaling)
    scaling.tooltip = "Use GUI scaling shortcuts"
    toggleScaling(scaling)

    val clear = Button(0, 0, 80, 30, "Clear")
    grid.setWidget(clear, 1, 0)
    clear.setCallback(clearCb)
    clear.tooltip = "Clear the display"

    val copy = Button(0, 0, 80, 30, "Copy")
    grid.setWidget(copy, 1, 1)
    copy.setCallback(copyCb)
    copy.tooltip = "Copy terminal contents to clipboard"

    val quit = Button(WW - 70, WH - 50, 80, 30, "Quit")
    grid.setWidget(quit, 1, 4)
    quit.box = BoxType.ThinUpBox
    quit.setCallback(quitCb)
    quit.tooltip = "Exit the program"

    grid.end()
    win.end()
    win.setCallback(closeCb)
    win.resizable(app.tty)
    win.sizeRange(660, 300)
    win.show()
    App.run()
