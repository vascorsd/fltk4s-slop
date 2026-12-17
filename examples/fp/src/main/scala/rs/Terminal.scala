// Ported from fltk-rs `fltk/examples/terminal.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/terminal.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Terminal.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import java.nio.charset.StandardCharsets.UTF_8

import cats.effect.{IO, Ref, Resource}
import cats.syntax.all.*

import fltk.*
import fltk.effect.{Gui, Widget as EWidget, closeRequested, subscribeHandledEvents}
import harness.{Check, Logic}

/** fltk-rs examples/terminal.rs: the test program of the Terminal wrapper
  * (by Jonathan Griffitts): startup tests, then five more sets of tests on
  * the menu items Test1..Test5 (Alt-1..Alt-5).
  *
  * The tests themselves are GUI-thread code on the widget, the same as in
  * the core version (with the same differences from the original: `text(true)`
  * is checked for its prefix and trailing blank lines, `pwidth` is printed).
  * The program around them is fp: the startup tests run as one GUI step once
  * the window is up, the menu bar's picks are a stream running the chosen
  * test, the keys the terminal takes are a stream appended to it (handled
  * once the startup tests ran: the original installs its key handler at
  * their end), and the startup and test counts are the program's state.
  */
object Terminal extends harness.FpExample:
  def name    = "rs/terminal"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Terminal.scala")

  private val WinWidth  = 900
  private val WinHeight = 600

  // xterm colors as Rust's Color::Xterm* (Fl_Terminal's defaults)
  private val XtermBlack  = XtermColor.FgBlack
  private val XtermGreen  = XtermColor.FgGreen
  private val XtermWhite  = XtermColor.FgWhite
  private val XtermBgBlue = XtermColor.BgBlue
  private val TransparentBg = XtermColor.TransparentBg

  private def assertEq[A](a: A, b: A, msg: String = ""): Unit =
    if a != b then throw AssertionError(s"$a != $b ${msg}")


  final case class Ui(
      win: EWidget[fltk.Window],
      menuBar: EWidget[MenuBar],
      startupDone: IO[Unit],
      testsRun: Ref[IO, Int],
      failed: IO[Nothing]
  )

  private val tests = List[fltk.Terminal => Unit](mbTest1Cb, mbTest2Cb, mbTest3Cb, mbTest4Cb, mbTest5Cb)

  /** What a key does in the terminal (decided when it's pressed). */
  private enum KeyIn:
    case Ctrl(text: String)  // a control keystroke: appended as UTF-8
    case Plain(text: String) // a normal printable keystroke

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      built   <- PortKit.built(gui) {
                   val mainWin = Window(2285, 180, WinWidth, WinHeight, "FLTK/Terminal Rust wrapper test")
                   mainWin.typeCode = WindowType.Double.code
                   mainWin.makeResizable(true)
                   val menuBar = MenuBar(0, 0, WinWidth, 30)
                   val term = fltk.Terminal(0, 30, WinWidth, WinHeight - 30)
                   term.label = "term"
                   mainWin.resizable(term)
                   term.labelType = LabelType.None
                   for n <- tests.indices do
                     val idx = menuBar.addChoice(s"Test&${n + 1}")
                     menuBar.at(idx).get.setShortcut(Shortcut(0x80031 + n)) // Alt-1 .. Alt-5
                   mainWin.end()
                   (mainWin, (gui.wrap(menuBar), gui.wrap(term)))
                 }
      (win, (menuBar, term)) = built
      _        <- Resource.eval(win.show)
      // a pick runs the item's test (the items have no callback of their own)
      picks    <- menuBar.subscribeCallbacks(m => m.value)
      testsRun <- Resource.eval(Ref[IO].of(0))
      started  <- Resource.eval(cats.effect.Deferred[IO, Unit])
      // Keyboard handler: ESC and the rest go on to FLTK
      keys     <- term.subscribeHandledEvents { (_, e) =>
                    if e.event != Event.KeyDown || e.key == Key.Escape || App.eventLength != 1 then None
                    else if App.eventCtrl then Some(KeyIn.Ctrl(e.text))
                    else if !App.eventAlt then Some(KeyIn.Plain(e.text))
                    else None
                  }(_ => true)
      startup   = IO.println("Startup tests\n") >> term.exec(startupTests) >> started.complete(()).void
      typing    = keys.foreach {
                    case KeyIn.Ctrl(t)  => term.exec(_.appendUtf8(t))
                    case KeyIn.Plain(t) => term.exec { x => x.takeFocus(); x.append(t) }
                  }
      menuTests = picks.foreach { i =>
                    IO.whenA(i >= 0 && i < tests.size)(term.exec(tests(i)) >> testsRun.update(_ + 1))
                  }
      failed   <- Logic(startup >> typing.merge(menuTests).compile.drain)
    yield Ui(win, menuBar, started.get, testsRun, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  // Smoke test: once the startup tests ran, pick Test1..Test5 from the menu.
  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- IO.race(startupDone, failed).timeout(scala.concurrent.duration.DurationInt(10).seconds)
      _ <- (0 until 5).toList.traverse_ { i =>
             menuBar.exec { m =>
               val idx = m.findIndex(s"Test&${i + 1}")
               assert(idx >= 0, s"no Test${i + 1}")
               m.setValue(idx)
               m.doCallback()
             }
           }
      // the core version checks this at the deadline
      _ <- Check.eventually(IO.race(testsRun.get, failed).flatMap(n => Check(n == Left(5), s"menu tests run: $n")))
    yield ()

  private def startupTests(term: fltk.Terminal): Unit =
    println("Startup tests\n")
    term.append("Startup tests\n\n")
    term.append("<tmp>\n") // This line will be overwritten later

    term.cursorUp(2, false)
    assertEq(term.text(false), "Startup tests\n\n") // Ignores lines below cursor
    val all = term.text(true)
    assert(all.startsWith("Startup tests\n\n<tmp>\n") && all.drop(22).forall(_ == '\n') && all.length > 30, all)

    // Testing ansi() and set_ansi() methods
    assert(term.ansi, "Default ANSI mode should be ON at startup")
    term.append("ANSI mode is \u001b[4mON\u001b[0m\n")
    term.ansi = false
    assert(!term.ansi)
    term.append("ANSI mode is \u001b[4mOFF\u001b[0m\n")
    // append() method is already being used/tested. Test the u8, ascii, and utf8 variants
    term.appendU8("Appending u8 array\n".getBytes(UTF_8))
    term.appendAscii("Appending ASCII array ↑ (up-arrow is dropped)\n")
    term.ansi = true // Restore ANSI state

    // Play with the horizontal scrollbar
    assertEq(term.hscrollbarStyle, ScrollbarStyle.Auto)
    term.hscrollbarStyle = ScrollbarStyle.On
    assertEq(term.hscrollbarStyle, ScrollbarStyle.On)

    // Test show_unknown() as incidental part of testing append methods
    term.showUnknown = true
    assert(term.showUnknown)
    term.appendAscii("Appending ASCII array with show_unknown() ↑ (up-arrow is three unknown bytes)\n")
    term.showUnknown = false
    assert(!term.showUnknown)

    term.appendUtf8("Appending UTF8 array ↑ (up-arrow is visible)\n")
    term.appendUtf8U8("Appending UTF8 array as u8 ↑ (up-arrow is visible)\n".getBytes(UTF_8))

    val r = term.cursorRow
    assertEq(term.cursorCol, 0)
    term.append(s"Testing cursor row/col $r")
    assertEq(term.cursorCol, 24)
    assertEq(term.cursorRow, r)

    // Test cursor color methods
    assertEq(term.cursorBgColor, XtermGreen, "Default cursor bg at startup")
    assertEq(term.cursorFgColor, Color.fromHex(0xfffff0), "Default cursor fg at startup")
    term.cursorBgColor = Color.Red
    assertEq(term.cursorBgColor, Color.Red)
    assertEq(term.cursorFgColor, Color.fromHex(0xfffff0))
    term.cursorFgColor = Color.Blue
    assertEq(term.cursorBgColor, Color.Red)
    assertEq(term.cursorFgColor, Color.Blue)
    term.cursorBgColor = XtermGreen // Restore the defaults
    term.cursorFgColor = Color.fromHex(0xfffff0)
    assertEq(term.cursorBgColor, XtermGreen)
    assertEq(term.cursorFgColor, Color.fromHex(0xfffff0))

    // The default display_rows() will derive from the window size
    val dr     = term.displayRows
    val height = term.height
    assertEq(height, term.h)
    assert(dr > 20, "Default display_rows at startup")
    term.resize(term.x, term.y, term.w, height * 2)
    assertEq(term.h, height * 2)
    assert(term.displayRows > dr)
    term.resize(term.x, term.y, term.w, height)

    // The default display_columns() will derive from the window size
    val dc = term.displayColumns
    assert(dc > 80, "Default display_rows at startup")
    term.displayColumns = 200
    assertEq(term.displayColumns, 200)
    term.append("\n         1         2         3         4         5         6         7         8         9")
    term.append("\n123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890")
    term.append("[This text should be truncated by display_columns() call below.]\n") // We shouldn't see this on screen
    term.displayColumns = 90
    assertEq(term.displayColumns, 90)
    term.displayColumns = dc // Set back to default
    assertEq(term.displayColumns, dc)

    assertEq(term.historyRows, 100, "Default history_rows at startup")
    term.historyRows = 50
    assertEq(term.historyRows, 50)
    term.historyRows = 100 // Set back to default
    assertEq(term.historyRows, 100)

    val hu = term.historyUse
    term.append(s"history_use = $hu (it's not clear what this means)\n")

    term.append(s"margins = b:${term.marginBottom} l:${term.marginLeft} r:${term.marginRight} t${term.marginTop}\n")
    assertEq(term.marginBottom, 3)
    assertEq(term.marginLeft, 3)
    assertEq(term.marginRight, 3)
    assertEq(term.marginTop, 3)

    term.marginBottom = 5
    term.marginLeft = 10
    term.marginRight = 15
    term.marginTop = 20
    assertEq(term.marginBottom, 5)
    assertEq(term.marginLeft, 10)
    assertEq(term.marginRight, 15)
    assertEq(term.marginTop, 20)

    term.append("Single character: '")
    term.printChar('X')
    term.append("', single UTF-8 character: '")
    term.printCharUtf8('↑')
    term.append("'\n")

    val rr = term.redrawRate
    assertEq(rr, 0.1f, "Default redraw rate at startup")
    term.append(s"Redraw rate $rr\n")
    term.redrawRate = 1.0f
    assertEq(term.redrawRate, 1.0f)
    term.redrawRate = rr
    assertEq(term.redrawRate, rr)

    val rs = term.redrawStyle
    term.append(s"Redraw style ${rs.code}\n")
    assertEq(rs, RedrawStyle.RateLimited, "Default redraw style at startup")
    term.redrawStyle = RedrawStyle.NoRedraw
    assertEq(term.redrawStyle, RedrawStyle.NoRedraw)
    term.redrawStyle = rs
    assertEq(term.redrawStyle, rs)

    // Sanity checks: enum values are implicitly assigned in the C++ code so could change unexpectedly
    assertEq(RedrawStyle.NoRedraw.code, 0x0000, "RedrawStyle enum values have been reassigned")
    assertEq(RedrawStyle.RateLimited.code, 0x0001, "RedrawStyle enum values have been reassigned")
    assertEq(RedrawStyle.PerWrite.code, 0x0002, "RedrawStyle enum values have been reassigned")

    val sb  = term.scrollbar
    val hsb = term.hscrollbar
    // Both vertical and horizontal scrollbars are at zero
    assertEq(sb.value, 0.0)
    assertEq(hsb.value, 0.0)
    term.hscrollbarStyle = ScrollbarStyle.Auto

    term.append(s"Scrollbar actual size ${term.scrollbarActualSize}\n")
    assertEq(term.scrollbarActualSize, 16)
    term.append(s"Scrollbar size ${term.scrollbarSize}\n")
    assertEq(term.scrollbarSize, 0, "Default scrollbar size at startup")
    term.scrollbarSize = 40
    assertEq(term.scrollbarSize, 40)
    assertEq(term.scrollbarActualSize, 40)
    term.append(s"Scrollbar actual size ${term.scrollbarActualSize}\n")
    term.scrollbarSize = 0 // Restore default
    assertEq(term.scrollbarSize, 0)
    assertEq(term.scrollbarActualSize, 16)

    val sfc = term.selectionFgColor
    val sbc = term.selectionBgColor
    assertEq(sfc, Color.Black)
    assertEq(sbc, Color.White)
    term.append(s"Selection colors: ${sfc.name} ${sbc.name}\n")
    term.selectionFgColor = Color.Green
    term.selectionBgColor = Color.DarkBlue
    assertEq(term.selectionFgColor, Color.Green)
    assertEq(term.selectionBgColor, Color.DarkBlue)
    term.selectionFgColor = sfc
    term.selectionBgColor = sbc
    assertEq(term.selectionFgColor, Color.Black)
    assertEq(term.selectionBgColor, Color.White)

    val tfcd = term.textFgColorDefault
    val tbcd = term.textBgColorDefault
    assertEq(tfcd, XtermWhite)
    assertEq(tbcd, TransparentBg)
    term.append(s"Default text colors: ${sfc.name} ${sbc.name}\n")
    term.textFgColorDefault = Color.Green
    term.textBgColorDefault = Color.DarkBlue
    assertEq(term.textFgColorDefault, Color.Green)
    assertEq(term.textBgColorDefault, Color.DarkBlue)
    term.textFgColorDefault = tfcd
    term.textBgColorDefault = tbcd
    assertEq(term.textFgColorDefault, XtermWhite)
    assertEq(term.textBgColorDefault, TransparentBg)

    val tfc = term.textFgColor
    val tbc = term.textBgColor
    assertEq(tfc, XtermWhite)
    assertEq(tbc, TransparentBg)
    term.append(s"Text colors: ${sfc.name} ${sbc.name}\n")
    term.textFgColor = Color.Green
    term.textBgColor = Color.DarkBlue
    assertEq(term.textFgColor, Color.Green)
    assertEq(term.textBgColor, Color.DarkBlue)
    term.textFgColor = tfc
    term.textBgColor = tbc
    assertEq(term.textFgColor, XtermWhite)
    assertEq(term.textBgColor, TransparentBg)

    val tf = term.textFont
    term.append(s"Text font: ${tf.name}\n")
    assertEq(tf, Font.Courier)
    term.textFont = Font.Screen
    assertEq(term.textFont, Font.Screen)
    term.textFont = tf
    assertEq(term.textFont, Font.Courier)

    val ts = term.textSize
    term.append(s"Text size: $ts, h_to_row(100): ${term.hToRow(100)}, w_to_col(100): ${term.wToCol(100)}\n")
    assertEq(ts, 14)
    term.textSize = 30
    assertEq(term.textSize, 30)
    term.append(s"Text size: ${term.textSize}, h_to_row(100): ${term.hToRow(100)}, w_to_col(100): ${term.wToCol(100)}\n")
    term.textSize = ts
    assertEq(term.textSize, ts)
    term.append(s"Text size: ${term.textSize}, h_to_row(100): ${term.hToRow(100)}, w_to_col(100): ${term.wToCol(100)}\n")

    val attrSave = term.textAttrib
    term.textAttrib = Attrib.Inverse | Attrib.Italic
    term.append("\nStartup tests complete. Keyboard is live.\n")
    assertEq(term.textAttrib, Attrib.Inverse | Attrib.Italic)
    term.textAttrib = attrSave
    assertEq(term.textAttrib, attrSave)
    term.redraw()

  /** More tests that run when the menu bar Test1 is clicked */
  private def mbTest1Cb(term: fltk.Terminal): Unit =
    term.takeFocus()
    term.resetTerminal()
    for i <- 0 to 9 do term.append(s"0123456789 $i\n")
    term.append("------------\n")

    term.textFgColor = Color.Green
    for (c, i) <- "ABCDEF".zipWithIndex do term.plotChar(c, i, i)
    term.textFgColor = XtermWhite

    assertEq(term.cursorRow, 11)
    assertEq(term.cursorCol, 0)

    term.textBgColor = Color.DarkBlue
    for (c, row) <- "bcdefg".zipWithIndex do
      term.plotCharUtf8(c, 8, row + 1)
      term.plotCharUtf8('↑', 9, row + 1)
    term.textBgColor = TransparentBg

    term.textAttrib = Attrib.Inverse | Attrib.Italic
    term.append("Done!\n")
    term.textAttrib = Attrib.Normal

  /** More tests that run when the menu bar button Test2 is clicked */
  private def mbTest2Cb(term: fltk.Terminal): Unit =
    term.takeFocus()
    term.resetTerminal()
    for i <- 0 until 50 do term.append(s"$i\n")
    assertEq(term.historyRows, 100)

    term.clearHistory()
    assertEq(term.historyUse, 0)

    term.textAttrib = Attrib.Inverse | Attrib.Italic
    term.append("\nDone!\n")
    term.textAttrib = Attrib.Normal

  /** Another set of tests that run when Test3 is clicked */
  private def mbTest3Cb(term: fltk.Terminal): Unit =
    term.takeFocus()
    term.resetTerminal()
    assertEq(term.textBgColorDefault, TransparentBg)

    assertEq(term.historyUse, 0)
    term.clear()
    assertEq(term.cursorRow, 0)
    assertEq(term.historyUse, term.displayRows) // A screenful of lines added to history

    term.append("Test\ntext\na\nb\nc\nd")
    assertEq(term.cursorRow, 5)
    val hist = term.historyUse
    term.clearScreenHome(false)
    assertEq(term.cursorRow, 0)
    assertEq(term.historyUse, hist) // History not changed

    term.append("Test\ntext\na\nb\nc\nd\ne")
    assertEq(term.cursorRow, 6)
    term.clearScreenHome(true)
    assertEq(term.cursorRow, 0)

    term.append("Test\ntext\na\nb\nc\n")
    assertEq(term.cursorRow, 5)
    term.clearToColor(Color.DarkBlue)
    assertEq(term.textBgColorDefault, TransparentBg)
    assertEq(term.textBgColor, TransparentBg)
    assertEq(term.cursorRow, 0)

    // Test cursor_home()
    term.append("Test\n\n\n\n\n\n\n\n\n\n")
    assertEq(term.cursorRow, 10)
    term.cursorHome()
    assertEq(term.cursorRow, 0)

    // Test the widget color
    assertEq(term.color, Color.Black) // Default
    term.color = Color.DarkGreen
    assertEq(term.color, Color.DarkGreen)
    term.color = Color.Black
    assertEq(term.color, Color.Black)
    term.append("This should be one line of white text on black, embedded into the top of a blue field.\n")

    assertEq(term.outputTranslate, OutFlags.LfToCrlf) // default
    term.outputTranslate = OutFlags.Off
    assertEq(term.outputTranslate, OutFlags.Off)
    term.outputTranslate = OutFlags.LfToCrlf // restore default
    assertEq(term.outputTranslate, OutFlags.LfToCrlf)

    term.textAttrib = Attrib.Inverse | Attrib.Italic
    term.append("\nDone!\n")
    term.textAttrib = Attrib.Normal

  /** Subtract row numbers, modulo `rows` */
  private def rowDiff(rows: Int, a: Int, b: Int): Int = if a - b < 0 then a - b + rows else a - b

  /** Reads back all rows from the display into a long string (no scrollback
    * history), trimming trailing blanks on each line.
    */
  private def readDisp(term: fltk.Terminal): String =
    (0 until term.displayRows).map(row => term.u8cDispRow(row).trim.text + "\n").mkString

  /** Another set of tests for the ring-buffer access methods.
    * Note: these depend heavily on the low-level "protected" parts of FLTK.
    */
  private def mbTest4Cb(term: fltk.Terminal): Unit =
    val selLen = term.selectionTextLen
    val sel    = term.selectionText

    term.takeFocus()
    term.resetTerminal()
    // Test the Utf8Char primitive
    val uc = Utf8Char('Q')
    assertEq(uc.text, "Q")
    assertEq(uc.attrib, Attrib.Normal)
    assertEq(uc.charFlags, CharFlags.FgXterm | CharFlags.BgXterm)
    assertEq(uc.fgColor, XtermWhite)
    assertEq(uc.bgColor, TransparentBg)

    val ringRows = term.ringRows

    term.takeFocus()
    term.clearHistory()
    assertEq(term.historyUse, 0)

    def checkRing(): Unit =
      // disp_srow is always 1 greater than hist_erow, modulo (ring_rows+1)
      assertEq(rowDiff(ringRows, term.dispSrow, term.histErow), 1)
      for v <- List(term.dispSrow, term.dispErow, term.histSrow, term.histErow, term.offset) do
        assert(v >= 0 && v <= ringRows, s"$v out of 0..$ringRows")
      assertEq(term.ringSrow, 0)
      assertEq(term.ringErow, ringRows - 1)
      assertEq(rowDiff(ringRows, term.dispErow, term.dispSrow) + 1, term.displayRows)
      assertEq(rowDiff(ringRows, term.histErow, term.histSrow) + 1, term.historyRows)
    checkRing()
    assertEq(term.ringErow, term.ringRows - 1)
    assertEq(term.ringSrow, 0)

    term.clear()
    term.append("Top line  ↑ (up-arrow)")
    term.textAttrib = Attrib.Underline
    term.append("  ")
    term.textAttrib = Attrib.Normal
    term.append("  \n")
    // Trim trailing empty lines. The two plain blanks at the end are trimmed, the two underlined ones retained.
    var textOut = readDisp(term).reverse.dropWhile(_ == '\n').reverse
    assertEq(textOut, "Top line  ↑ (up-arrow)  ")
    var r = term.u8cDispRow(0)
    assertEq(r.col(0).text, "T")
    assertEq(r.col(10).textUtf8.toList, "↑".getBytes(UTF_8).toList) // UTF-8 up-arrow
    assertEq(r.col(24).text, " ") // First blank after test text, NOT trimmed
    r = term.u8cDispRow(1)
    assertEq(r.col(0).text, " ") // Second row starts with blanks
    assertEq(r.col(1).text, " ") // Second row is full of blanks

    // Clear the screen again, then append test text, then read it back and compare
    val testText = """The wind was a torrent of darkness among the gusty trees.
The moon was a ghostly galleon tossed upon cloudy seas.
The road was a ribbon of moonlight over the purple moor,
And the highwayman came riding—
            Riding—riding—
The highwayman came riding, up to the old inn-door."""

    term.clearHistory()
    term.clear()
    val bgSave = term.textBgColor
    val fgSave = term.textFgColor
    term.textBgColor = Color.DarkBlue // Set spooky colors
    term.textFgColor = Color.rgb(0x40, 0x40, 0xff)
    term.append(testText)
    term.textBgColor = bgSave
    term.textFgColor = fgSave

    textOut = readDisp(term).reverse.dropWhile(_ == '\n').reverse
    assertEq(testText, textOut)
    checkRing()

    term.append(s"\n\nScreen has ${term.displayRows} rows of ${term.displayColumns} columns.\n")
    term.append(s"Selection len: $selLen\nSelection: '$sel'\n")

  /** Yet another set of tests for misc cursor functions and other stuff. */
  private def mbTest5Cb(term: fltk.Terminal): Unit =
    term.takeFocus()

    // Test the attr_fg_color and attr_bg_color methods.
    // Put a single character 'A' into the buffer and check it
    term.clear() // No reset_terminal(), just clear() to preserve the mouse selection for later
    term.textBgColor = TransparentBg
    term.textFgColor = XtermWhite
    term.append("A")
    var r  = term.u8cDispRow(0)
    var uc = r.col(0)
    assertEq(uc.text, "A")
    assertEq(uc.attrFgColor(None), XtermWhite)
    assertEq(uc.attrBgColor(None), TransparentBg)
    assertEq(uc.attrBgColor(Some(term)), Color.Black)
    assertEq(uc.attrFgColor(Some(term)), XtermWhite)
    assertEq(uc.attrib, Attrib.Normal)

    // "BCD" in the first line, with fg color change after the 'B' and bold after 'C'
    term.clear()
    term.setTextFgColorXterm(XtermColor.White)
    term.setTextBgColorXterm(XtermColor.Black)
    assertEq(term.textAttrib, Attrib.Normal)

    assert(term.ansi)
    term.append("B\u001b[32mC\u001b[1mD\n")

    r = term.u8cDispRow(0)
    def check(i: Int, ch: Char, fg: Color, bg: Color, afg: Color, abg: Color): Utf8Char =
      val uc = r.col(i)
      assertEq(uc.text, ch.toString)
      assert(uc.isChar(ch))
      assertEq(uc.fgColor, fg, s"fg of $ch")
      assertEq(uc.bgColor, bg, s"bg of $ch")
      assertEq(uc.attrFgColor(None), afg, s"attr fg of $ch")
      assertEq(uc.attrBgColor(None), abg, s"attr bg of $ch")
      assertEq(uc.charFlags, CharFlags.FgXterm | CharFlags.BgXterm)
      uc
    uc = check(0, 'B', XtermWhite, XtermBlack, XtermWhite, XtermBlack)
    assert(!uc.isChar('A'))
    check(1, 'C', XtermGreen, XtermBlack, XtermGreen, XtermBlack)
    uc = check(2, 'D', XtermGreen, XtermBlack, Color.rgb(0x20, 0xf0, 0x20), Color.rgb(0x20, 0x20, 0x20))
    assertEq(uc.attrFgColor(Some(term)), Color.rgb(0x20, 0xf0, 0x20))

    // "BCDE", with fg color change after the 'B', bg change after 'C', and bold after 'D'
    term.clear()
    term.setTextFgColorXterm(XtermColor.White)
    term.setTextBgColorXterm(XtermColor.Black)
    term.textAttrib = Attrib.Normal
    assertEq(term.textAttrib, Attrib.Normal)

    assert(term.ansi)
    term.append("B\u001b[37mC\u001b[44mD\u001b[1mE\n")

    r = term.u8cDispRow(0)
    uc = check(0, 'B', XtermWhite, XtermBlack, XtermWhite, XtermBlack)
    assert(!uc.isChar('A'))
    check(1, 'C', XtermWhite, XtermBlack, XtermWhite, XtermBlack)
    check(2, 'D', XtermWhite, XtermBgBlue, XtermWhite, XtermBgBlue)
    uc = check(3, 'E', XtermWhite, XtermBgBlue, Color.fromHex(0xf0f0f0), Color.fromHex(0x2020e0))

    // Test some miscellaneous Utf8 constants
    assertEq(uc.length, 1)
    assertEq(uc.maxUtf8, 4)
    println(s"pwidth ${uc.pwidth} (${uc.pwidthInt})") // 9 px in the original's environment

    term.setTextFgColorXterm(XtermColor.White)
    term.setTextBgColorXterm(XtermColor.Black)
    term.clear()
    term.textAttrib = Attrib.Normal

    // Mouse selection functions
    term.append(s"Mouse selection: ${term.selection}\n")
    term.clearMouseSelection()
    assertEq(term.selection, None)

    // Play with cursor position
    term.append("0123456789\n") // Set up test pattern
    term.append("ABCDEFGHIJ\n")
    term.append("abcdefghij\n")

    def cursorAt(row: Int, col: Int, ch: String): Unit =
      assertEq(term.cursorRow, row, "cursor row")
      assertEq(term.cursorCol, col, "cursor col")
      assertEq(term.u8cCursor.text, ch, s"char at $row,$col")

    term.cursorRow = 1
    assertEq(term.cursorRow, 1)
    term.cursorCol = 1
    cursorAt(1, 1, "1")

    term.append("----") // Overwrites text at cursor and moves cursor forward
    cursorAt(1, 5, "5")
    term.cursorCol = 1
    assertEq(term.u8cCursor.text, "-") // Overwritten text

    term.cursorUp(1, false)
    cursorAt(0, 1, "o")

    // Hit top of screen, so nothing happens
    term.cursorUp(1, false)
    cursorAt(0, 1, "o")

    // Hit top of screen with scroll enabled. A blank line from history is scrolled in.
    term.cursorUp(1, true)
    cursorAt(0, 1, " ")

    // Go back down to the overwritten text
    term.cursorDown(2, false)
    cursorAt(2, 1, "-")

    // Go right past the overwritten text
    term.cursorRight(4, false)
    cursorAt(2, 5, "5")

    // Go left to the end of the overwritten text
    term.cursorLeft(1)
    cursorAt(2, 4, "-")

    // Scroll back down, removing the blank line at the top.
    // Cursor stays in place, the text moves under it.
    term.scroll(1)
    cursorAt(2, 4, "E")

    // Clear from here to end-of-line
    term.clearEol()
    cursorAt(2, 4, " ")

    // Now clear from here to start-of-line. Cursor does not move.
    term.clearSol()
    cursorAt(2, 4, " ")
    term.cursorLeft(1)
    assertEq(term.u8cCursor.text, " ")
    term.cursorCol = 0
    assertEq(term.u8cCursor.text, " ")

    // Clear some lines
    term.clearLine(1)
    assertEq(term.cursorRow, 2)
    assertEq(term.cursorCol, 0)
    term.cursorRow = 1
    assertEq(term.u8cCursor.text, " ")
    term.cursorRow = 3
    term.clearCurLine()
    cursorAt(3, 0, " ")

    term.append("Two lines above are intentionally left blank.\n")
    assertEq(term.cursorRow, 4)
    assertEq(term.cursorCol, 0)

    // Set up the test pattern again, then play with insert/delete
    term.append("0123456789\n")
    term.append("ABCDEFGHIJ\n")
    term.append("abcdefghij\n")
    assertEq(term.cursorRow, 7)

    term.cursorRow = 4
    term.cursorCol = 4
    assertEq(term.u8cCursor.text, "4")

    term.insertChar('x', 5) // Push this row right 5 chars starting at col 4
    assertEq(term.u8cCursor.text, "x")
    term.cursorRight(5, false)
    assertEq(term.cursorCol, 9)
    assertEq(term.u8cCursor.text, "4")

    // Insert two blank rows above cursor. Cursor stays put.
    term.insertRows(2)
    cursorAt(4, 9, " ")
    term.cursorDown(2, false) // Go down to find our text again
    assertEq(term.u8cCursor.text, "4")

    // Go back to the beginning of the inserted 'x' characters and delete them.
    term.cursorLeft(5)
    assertEq(term.u8cCursor.text, "x")
    term.deleteCurChars(5)
    cursorAt(6, 4, "4")

    term.deleteChars(7, 2, 2) // Delete "CD" from the next row
    term.cursorDown(1, false)
    term.cursorLeft(2)
    assertEq(term.u8cCursor.text, "E")

    term.deleteRows(1) // Middle row of pattern is gone, cursor stays put
    assertEq(term.u8cCursor.text, "c")
    term.cursorUp(1, false)
    term.deleteRows(2) // Delete remains of test pattern

    term.textAttrib = Attrib.Bold
    term.insertCharEol('-', 3, 15, 20)
    term.cursorRow = 3
    term.cursorCol = 15
    assertEq(term.u8cCursor.text, "-") // Check the insertion
    assertEq(term.u8cCursor.attrib, Attrib.Bold)

    term.textAttrib = Attrib.Italic
    term.append(" and all lines below")
    term.textAttrib = Attrib.Normal
    term.cursorDown(1, false)

    val hsb = term.hscrollbar
    val sb  = term.scrollbar
    hsb.value = 100.0
    assertEq(hsb.value, 100.0)
    sb.value = 50.0
    assertEq(sb.value, 50.0)
    hsb.value = 0.0
    assertEq(hsb.value, 0.0)
    sb.value = 0.0
    assertEq(sb.value, 0.0)
