package fltktest

import fltk.*
import harness.Find

/** Checks [[HandleKeys]] from outside: the key names, for each kind of key;
  * the window lists key down events, and key up and shortcut events only when
  * their boxes are checked, numbered up to 999; Clear leaves the headline;
  * the GUI scaling box reports; the window's close button and Quit hide it.
  * The events sent here carry no key data (cfltk can't set it), so only the
  * line's start and its flags' shape are checked. Copy (the clipboard) is
  * never pressed.
  */
object HandleKeysCheck extends harness.Example:
  def source = harness.Source.fltk("test/handle_keys.cxx")
  def run(): Unit = _root_.fltktest.HandleKeys.main(Array.empty)

  override def selfTest(): Unit =
    import _root_.fltktest.HandleKeys as P
    val app  = P.appWindow
    val win  = app.widget
    val tty  = app.tty
    def lines = tty.text().linesIterator.map(_.stripTrailing).filter(_.nonEmpty).toList
    def send(ev: Event): Unit = { val _ = win.handleEvent(ev) }

    // the key names
    val names = Map(
      0 -> ("0", 1), 1 -> ("^A", 2), 'a'.toInt -> ("'a'", 3), 0xe9 -> ("'é'", 4), // bytes, as snprintf counts
      0xffbd + 5 -> ("FL_F+5", 6), 0xff80 + '5' -> ("FL_KP+'5'", 9), Key.KPEnter.code -> ("FL_KP_Enter", 11),
      0xffbd -> ("FL_KP+'='", 9), // FL_F itself is FL_KP_Last
      0xfee8 + 3 -> ("FL_Button+3", 11), Key.Escape.code -> ("FL_Escape", 9), 0xfe03 -> ("FL_Alt_Gr", 9),
      0x80 -> ("0x0080", 6), Key.Delete.code -> ("FL_Delete", 9))
    for (k, expected) <- names do
      assert(P.getKeyname(k) == expected, f"key 0x$k%x: ${P.getKeyname(k)}, expected $expected")

    // the setup
    assert(app.headline.label == P.headlineText && app.headline.tooltip == P.tt && app.headline.labelFont == Font.Courier)
    assert(tty.showUnknown && tty.textFont == Font.Courier && tty.textSize == 12 && tty.color == Color.White)
    assert(lines == List("Please press any key ..."), lines.toString)
    assert(P.keydown.value && !P.keyup.value && !P.shortcut.value && !P.scaling.value)
    assert(P.keydown.x < P.keyup.x && P.keyup.x < P.shortcut.x && P.keydown.y < Find.labelled[Button]("Clear").y)

    // the events: (count) name, padded to 12, then the key and flags
    val Line = raw"\[(...)\] (.{12})    0x[0-9a-f]{4,}  .{14}[C.] [A.] [S.] [M.] [N.] [L.]  ''".r
    def last: (String, String) = lines.last match
      case Line(n, name) => (n, name)
      case other         => throw AssertionError(s"line '$other'")
    send(Event.KeyDown)
    assert(last == ("  1", "FL_KEYDOWN  ") && app.eventnum == 1, lines.last)
    send(Event.KeyUp); send(Event.Shortcut) // not shown yet
    assert(lines.size == 2 && app.eventnum == 1, lines.toString)
    P.keyup.value = true; P.shortcut.value = true
    send(Event.KeyUp)
    assert(last == ("  2", "FL_KEYUP    "), lines.last)
    send(Event.Shortcut)
    assert(last == ("  3", "FL_SHORTCUT "), lines.last)
    P.keydown.value = false
    send(Event.KeyDown); send(Event.Push)
    assert(lines.size == 4 && app.eventnum == 3, lines.toString)
    app.eventnum = 998
    send(Event.KeyUp); send(Event.KeyUp)
    assert(last == ("  0", "FL_KEYUP    ") && app.eventname == "FL_KEYUP", lines.last)
    P.keydown.value = true; P.keyup.value = false; P.shortcut.value = false

    // Clear: only the headline
    Find.labelled[Button]("Clear").doCallback()
    assert(lines == List(P.headlineText), lines.toString)

    // GUI scaling: reported when turned on
    P.scaling.value = true; P.scaling.doCallback()
    val zoom = if App.option(AppOption.SimpleZoomShortcut) then "ON" else "OFF"
    assert(lines.last == s"GUI-Scaling = ON, OPTION_SIMPLE_ZOOM_SHORTCUT = $zoom", lines.last)
    P.scaling.value = false; P.scaling.doCallback()
    assert(lines.size == 2)

    // closing: the close button (not from Esc, a shortcut event) and Quit hide the window
    assert(App.event != Event.Shortcut)
    win.doCallback()
    assert(!win.shown, "close")
    win.show()
    Find.labelled[Button]("Quit").doCallback()
    assert(!win.shown, "Quit")
    win.show()

    // back to the start, for the screenshot
    Find.labelled[Button]("Clear").doCallback()
    tty.clearScreenHome(false); tty.clearHistory()
    tty.append("Please press any key ...\n")
    app.eventnum = 0
