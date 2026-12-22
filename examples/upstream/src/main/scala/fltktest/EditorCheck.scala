package fltktest

import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.{Files, Path}

import scala.collection.mutable

import fltk.*
import harness.Find

/** Checks [[Editor]] from outside, in a temp dir: the menus as the
  * chapters build them; the title with the file name and " *" while
  * changed; loading (and failing to), Save to the loaded file, New and
  * Quit asking first; undo; find (case-insensitive) and replace, through
  * the menus and the replace dialog; line numbers, the split view; syntax
  * highlighting, its styles checked against ones worked out by hand, kept
  * up to date as the text changes, drawn in blue, and turned off again.
  * Nothing here opens a file chooser or touches the clipboard.
  */
object EditorCheck extends harness.Example:
  def source = harness.Source.fltk("test/editor.cxx")
  def run(): Unit = _root_.fltktest.Editor.main(Array.empty)

  override def selfTest(): Unit =
    import _root_.fltktest.Editor as P
    val win  = P.appWindow
    val menu = P.appMenuBar
    val buf  = P.appTextBuffer
    val ed   = P.appEditor
    def pick(path: String): Unit = Find.pickMenuItem(menu, path)
    def turns(n: Int): Unit = for _ <- 1 to n do App.waitFor(0.02)

    // dialogs answered by a timer, as in AskCheck
    case class Seen(texts: List[String])
    val answers = mutable.Queue.empty[WindowExt => Unit]
    val seen = mutable.ListBuffer.empty[Seen]
    val closer = App.repeat(0.02) { _ =>
      App.modal.filter(_.shown).foreach { w =>
        seen += Seen(w.children.toList.map(_.label))
        if answers.isEmpty then w.hide() // not expected: the checks below fail
        else answers.dequeue()(w)
      }
    }
    def press(label: String)(w: WindowExt): Unit = Find.labelled[Widget](label).doCallback()
    def typeIn(text: String)(w: WindowExt): Unit =
      w.children.collectFirst { case i: InputExt if i.visible => i }.get.value = text
      press("OK")(w)
    def answering(as: (WindowExt => Unit)*)(body: => Unit): List[Seen] =
      seen.clear(); answers.enqueueAll(as)
      body
      assert(answers.isEmpty, s"line 51: ${s"${answers.size} dialogs didn't come up"}")
      assert(App.modal.isEmpty, s"line 52: ${"a dialog is left"}")
      seen.toList

    val dir = Files.createTempDirectory("fltk-editor")
    try
      // the window and the menus, in the order the chapters insert them
      assert(win.label == "FLTK Editor" && win.xclass == "fl_editor" && win.w == 640 && win.h == 480, "line 58")
      assert(menu.h == 25 && ed.y == 25 && ed.h == 455 && ed.textFont == Font.Courier, "line 59")
      val file = List("New", "Open", "Save", "Save as...", "Quit Editor").map(n => menu.findIndex(s"File/$n"))
      assert(file == file.indices.map(_ + file.head).toList, s"line 61: ${s"File menu: $file"}")
      assert(file.indices.map(j => menu.mode(file(j)).has(MenuFlag.MenuDivider)) == List(false, true, false, true, false), "line 62")
      val edit = List("Undo", "Redo", "Cut", "Copy", "Paste", "Delete").map(n => menu.findIndex(s"Edit/$n"))
      assert(edit == edit.indices.map(_ + edit.head).toList && menu.mode(edit(1)).has(MenuFlag.MenuDivider), s"line 64: ${s"Edit menu: $edit"}")
      assert(List("Find...", "Find Next", "Replace...", "Replace Next").forall(n => menu.findIndex(s"Find/$n") > 0), "line 65")
      val toggles = List("Line Numbers", "Word Wrap", "Split", "Syntax Highlighting").map(n => menu.findIndex(s"Window/$n"))
      assert(toggles.forall(j => j > 0 && menu.mode(j).has(MenuFlag.Toggle)), s"line 67: ${s"Window menu: $toggles"}")
      assert(P.appTile.children.toList == List(ed, P.appSplitEditor) && !P.appSplitEditor.visible, "line 68")

      // an edit marks the text changed (without a file name, no " *")
      buf.insert(0, "x")
      assert(P.textChanged && win.label == "FLTK Editor", "line 72")
      // New asks first: Cancel keeps the text, New clears it
      val asked = answering(press("Cancel"))(pick("File/New"))
      assert(asked.exists(_.texts.exists(_.startsWith("Changes in your text have not been saved."))), s"line 75: ${asked.toString}")
      assert(buf.text == "x" && P.textChanged, "line 76")
      answering(press("New"))(pick("File/New"))
      assert(buf.text == "" && !P.textChanged && win.label == "FLTK Editor", "line 78")

      // loading: the title is the file's name; a failure is an alert
      val code = "#include <stdio.h>\n// hi\nint main() {\n  /* c */ return \"a\\\"b\";\n}\n"
      val path = dir.resolve("hello.c")
      Files.write(path, code.getBytes(UTF_8))
      P.load(path.toString)
      assert(buf.text == code && P.appFilename == path.toString && win.label == "hello.c" && !P.textChanged, s"line 85: ${win.label}")
      val failed = answering(press("Close"))(P.load(dir.resolve("missing.c").toString))
      assert(failed.exists(_.texts.exists(_.startsWith("Failed to load file\n"))), s"line 87: ${failed.toString}")
      assert(buf.text == code && win.label == "hello.c", "line 88")
      // an edit: " *"; Save writes the loaded file and clears it. (At the
      // start: an insert where the last one ended joins its undo step,
      // src/Fl_Text_Buffer.cxx#L1424-L1426, and the load was one.)
      buf.insert(0, "// top\n")
      assert(win.label == "hello.c *", s"line 93: ${win.label}")
      pick("File/Save")
      assert(String(Files.readAllBytes(path), UTF_8) == "// top\n" + code && win.label == "hello.c", "line 95")
      // undo through the menu, with the editor focused (and nothing without the focus)
      App.focus = ed
      pick("Edit/Undo")
      assert(buf.text == code && win.label == "hello.c *", s"line 99: ${buf.text}")
      App.clearFocus()
      buf.insert(0, "y")
      pick("Edit/Undo")
      assert(buf.text == "y" + code, "line 103")
      buf.remove(0, 1)
      P.saveTo(path.toString); P.setChanged(false)

      // find: case-insensitive, from the cursor; at the end, an alert
      App.focus = ed
      ed.insertPosition = 0
      answering(typeIn("INT"))(pick("Find/Find..."))
      val int1 = code.indexOf("int")
      assert(P.lastFindText == "INT" && buf.selectionPosition.contains((int1, int1 + 3)) && ed.insertPosition == int1 + 3, s"line 112: ${s"${buf.selectionPosition}"}")
      val notFound = answering(press("Close"))(pick("Find/Find Next"))
      assert(notFound.exists(_.texts.contains("No further occurrences of 'INT' found!")), s"line 114: ${notFound.toString}")
      // the dialog proposes the last text
      val proposed = answering(w => { assert(w.children.collectFirst { case i: InputExt if i.visible => i.value }.contains("INT"), "line 116"); press("Cancel")(w) })(pick("Find/Find..."))
      assert(proposed.size == 1 && P.lastFindText == "INT", "line 117")

      // replace: the dialog, then Replace Next
      ed.insertPosition = 0
      pick("Find/Replace...")
      val rd = P.replaceDialog
      // Fl_Flex lays out its buttons when it's first drawn: after the expose (X11 can take a while)
      rd.window.waitForExpose(); App.flush()
      assert(rd.window.shown && rd.window.label == "Find and Replace" && rd.findTextInput.value == "INT", "line 124")
      assert(rd.findTextInput.label == "Find:" && rd.replaceTextInput.label == "Replace:", "line 125")
      val bs = List(rd.findNextButton, rd.replaceAndFindButton, rd.closeButton)
      assert(bs.map(_.label) == List("Next", "Replace", "Close") && bs.map(_.y).distinct == List(75) && bs.forall(b => b.h == 25 && b.w == 100), s"line 127: ${bs.map(b => (b.x, b.y, b.w, b.h))}")
      assert(bs(1).x - (bs(0).x + bs(0).w) == 10 && bs(0).x == 100, "line 128")
      rd.findTextInput.value = "return"
      rd.replaceTextInput.value = "RET"
      rd.findNextButton.doCallback()
      val ret = code.indexOf("return")
      assert(P.lastFindText == "return" && P.lastReplaceText == "RET" && buf.selectionPosition.contains((ret, ret + 6)), "line 133")
      val again = answering(press("Close"))(rd.replaceAndFindButton.doCallback())
      val code2 = code.replace("return", "RET")
      assert(buf.text == code2 && again.size == 1 && win.label == "hello.c *", s"line 136: ${buf.text}")
      rd.closeButton.doCallback()
      assert(!rd.window.shown, "line 138")
      // Replace Next replaces the selection, then finds the next one
      P.lastFindText = "MAIN"; P.lastReplaceText = "start"
      ed.insertPosition = 0
      val m = code2.indexOf("main")
      buf.select(m, m + 4)
      answering(press("Close"))(pick("Find/Replace Next"))
      val code3 = code2.replace("main", "start")
      assert(buf.text == code3 && buf.selectionPosition.contains((m, m + 5)), s"line 146: ${buf.text}")

      // line numbers and word wrap, on and off
      pick("Window/Line Numbers")
      assert(ed.linenumberWidth == 40 && P.appSplitEditor.linenumberWidth == 40, "line 150")
      pick("Window/Line Numbers")
      assert(ed.linenumberWidth == 0 && P.appSplitEditor.linenumberWidth == 0, "line 152")
      val long = ("word " * 60) + "\n"
      buf.insert(0, long)
      turns(3)
      assert(ed.lineEnd(0, true) == long.length - 1, s"line 156: ${ed.lineEnd(0, true)}") // unwrapped: the whole line
      pick("Window/Word Wrap")
      turns(3)
      assert(ed.lineEnd(0, true) < long.length - 1 && P.appSplitEditor.lineEnd(0, true) < long.length - 1, s"line 159: ${ed.lineEnd(0, true)} ${P.appSplitEditor.lineEnd(0, true)}")
      pick("Window/Word Wrap")
      turns(3)
      assert(ed.lineEnd(0, true) == long.length - 1, "line 162")
      buf.remove(0, long.length)

      // the split view: two halves of the tile, then one again
      val tile = P.appTile
      pick("Window/Split")
      val sp = P.appSplitEditor
      assert(sp.visible && ed.h == tile.h / 2 && sp.y == tile.y + tile.h / 2 && sp.h == tile.h - tile.h / 2, s"line 169: ${s"${ed.h} ${sp.y} ${sp.h}"}")
      assert(sp.buffer.contains(buf), "line 170")
      pick("Window/Split")
      assert(!sp.visible && ed.h == tile.h && sp.h == 0, "line 172")

      // syntax highlighting: styles worked out by hand for the sample
      buf.text = code
      val want =
        "E" * 19 +                     // #include <stdio.h>\n: a directive, to the end of the line
        "B" * 6 +                      // // hi\n
        "FFF" + "A" * 8 + "G" + "A" +   // int main() {\n: a type, plain, a brace
        "AA" + "C" * 7 + "A" + "G" * 6 + "A" + "D" * 6 + "AA" + // a comment, a keyword, a string with \"
        "GA"                           // }\n
      assert(want.length == code.length, "line 182")
      pick("Window/Syntax Highlighting")
      val sb = P.appStyleBuffer
      assert(sb.text == want, s"line 185: ${sb.text}")
      assert(ed.styleBuffer.contains(sb) && sp.styleBuffer.contains(sb), "line 186")
      // edits restyle: an opening comment turns everything up to "*/" into a comment
      buf.insert(0, "/*")
      val want2 = "CC" + "C" * (19 + 6 + 13) + "C" * 9 + want.drop(19 + 6 + 13 + 9)
      assert(sb.text == want2, s"line 190: ${sb.text}")
      // removing it restyles from the style the line had, a comment, so the
      // comment stays (FLTK's own functions give the same: this port's check
      // was compared with them, compiled against FLTK 1.4.5)
      buf.remove(0, 2)
      assert(sb.text == want2.drop(2), s"line 195: ${sb.text}")
      buf.text = code
      assert(sb.text == want, s"line 197: ${sb.text}")
      buf.insert(buf.length, "return x;\n")
      assert(sb.text == want + "GGGGGGAAAA", s"line 199: ${sb.text}")
      buf.remove(code.length, buf.length)
      assert(sb.text == want, s"line 201: ${sb.text}")
      // drawn: keywords and strings in blue, directives and types in dark
      // red, comments in dark green; black without highlighting. (Captured
      // through the display's color profile: FL_BLUE reads as about 4, 51,
      // 255 on a Mac, so the bounds are loose.)
      buf.unselect()
      App.clearFocus()
      def colored: Option[(Int, Int, Int)] =
        turns(3)
        Draw.captureWindowPart(win, ed.x, ed.y, ed.w, ed.h).map { img =>
          try
            val px = img.toRgbData
            val d = px.length / (img.w * img.h)
            val rgb = (0 until img.w * img.h).map(i => (px(i * d) & 0xff, px(i * d + 1) & 0xff, px(i * d + 2) & 0xff))
            (rgb.count((r, g, b) => b > 200 && r < 60 && g < 100),
             rgb.count((r, g, b) => r > 120 && g < 60 && b < 60),
             rgb.count((r, g, b) => g > 120 && r < 60 && b < 60))
          finally img.close()
        }
      val on = colored
      assert(on.isDefined || !scala.scalanative.meta.LinktimeInfo.isMac, "line 221")
      assert(on.forall((bl, rd, gr) => bl > 20 && rd > 20 && gr > 20), s"line 222: blue, red, green pixels: $on")
      // off: no style buffer, no more restyling, nothing in color
      pick("Window/Syntax Highlighting")
      assert(ed.styleBuffer.isEmpty && sp.styleBuffer.isEmpty, "line 225")
      buf.insert(0, "/*")
      assert(sb.text == want, "line 227")
      buf.remove(0, 2)
      val off = colored
      assert(off.forall(_ == (0, 0, 0)), s"line 230: blue, red, green pixels: $off")
      // on again: parsed afresh
      buf.insert(0, "/*")
      pick("Window/Syntax Highlighting")
      assert(sb.text == want2 && ed.styleBuffer.contains(sb), s"line 234: ${sb.text}")
      pick("Window/Syntax Highlighting")
      buf.remove(0, 2)

      // Quit asks: Cancel stays; Save saves to the file and stays too
      P.setChanged(true)
      answering(press("Cancel"))(pick("File/Quit Editor"))
      assert(win.shown && P.textChanged, "line 241")
      answering(press("Save"))(win.doCallback()) // the window's close button
      assert(win.shown && !P.textChanged && win.label == "hello.c", "line 243")
      assert(String(Files.readAllBytes(path), UTF_8) == code, "line 244")
    finally
      closer.cancel()
      if P.replaceDialog != null then P.replaceDialog.window.hide()
      Files.list(dir).forEach(f => Files.delete(f))
      Files.delete(dir)
