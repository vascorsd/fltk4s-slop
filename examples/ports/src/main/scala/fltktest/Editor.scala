// Ported from FLTK `test/editor.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/editor.cxx
//   Copyright 1998-2026 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import java.nio.charset.StandardCharsets.{US_ASCII, UTF_8}

import fltk.*

/** The editor of the Programmer's Guide chapter "Designing a Simple Text
  * Editor", as built by its last tutorial chapter (10): files, undo and the
  * clipboard, find and replace, line numbers, word wrap, a split view and
  * C/C++ syntax highlighting.
  *
  * Differences: no file is loaded from the command line or from the
  * desktop's "open" requests (`Fl::args`, `fl_open_callback`; CLAUDE.md,
  * "Safety"); failed loads and saves show the exception's message, not
  * `strerror(errno)`. cfltk has no `Fl_Window::set_non_modal` and no
  * `Fl::hide_all_windows`: the replace dialog is an ordinary window, and
  * quitting hides the windows one by one, as FLTK does
  * (src/Fl.cxx `hide_all_windows`). Menu items are found by path, not by
  * callback (`find_index(menu_quit_callback)`); the replace dialog is
  * ended. Loading and saving go through [[load]] and [[saveTo]].
  */
object Editor:
  var appWindow: DoubleWindow = null
  var appMenuBar: MenuBar = null
  var textChanged = false
  var appFilename = ""

  // ---- Tutorial Chapter 2 ---------------------------------------------------

  /** `fl_filename_name`: what follows the last '/' (src/filename_name.cxx; '\\' too on Windows). */
  def filenameName(path: String): String = path.substring(path.lastIndexOf('/') + 1)

  def updateTitle(): Unit =
    if appFilename.nonEmpty then
      val fname = filenameName(appFilename)
      appWindow.label = if textChanged then s"$fname *" else fname
    else appWindow.label = "FLTK Editor"

  def setChanged(v: Boolean): Unit =
    if v != textChanged then
      textChanged = v
      updateTitle()

  def setFilename(newFilename: Option[String]): Unit =
    appFilename = newFilename.getOrElse("")
    updateTitle()

  def tut2BuildAppMenuBar(): Unit =
    appWindow.begin()
    appMenuBar = MenuBar(0, 0, appWindow.w, 25)
    appMenuBar.add("File/Quit Editor", Shortcut.Command | 'q')(_ => menuQuit())
    appWindow.setCallback(_ => menuQuit())
    appWindow.end()

  // ---- Tutorial Chapter 3 ---------------------------------------------------

  var appEditor: TextEditor = null
  var appSplitEditor: TextEditor = null // for later
  var appTextBuffer: TextBuffer = null

  def menuNew(): Unit =
    if textChanged then
      val c = Dialog.choice(
        "Changes in your text have not been saved.\nDo you want to start a new text anyway?",
        "New", "Cancel")
      if c == 1 then return
    appTextBuffer.text = ""
    setFilename(None)
    setChanged(false)

  def tut3BuildMainEditor(): Unit =
    appWindow.begin()
    appTextBuffer = TextBuffer()
    appTextBuffer.addModifyCallback { (_, nInserted, nDeleted, _, _) =>
      if nInserted != 0 || nDeleted != 0 then setChanged(true)
    }
    appEditor = TextEditor(0, appMenuBar.h, appWindow.w, appWindow.h - appMenuBar.h)
    appEditor.setBuffer(appTextBuffer)
    appEditor.textFont = Font.Courier
    appWindow.resizable(appEditor)
    appWindow.end()
    // find the Quit menu and insert the New menu there
    val ix = appMenuBar.findIndex("File/Quit Editor")
    appMenuBar.insert(ix, "New", Shortcut.Command | 'n')(_ => menuNew())

  // ---- Tutorial Chapter 4 ---------------------------------------------------

  private def presetFrom(fc: NativeFileChooser): Unit =
    if appFilename.nonEmpty then
      val name = filenameName(appFilename)
      fc.presetFile = name
      fc.directory = appFilename.dropRight(name.length)

  def menuSaveAs(): Unit =
    val fileChooser = NativeFileChooser(FileDialogType.BrowseSaveFile)
    try
      fileChooser.title = "Save File As..."
      presetFrom(fileChooser)
      if fileChooser.show() == NativeFileChooser.Result.Picked then
        fileChooser.filename.foreach { f =>
          if saveTo(f) then
            setFilename(Some(f))
            setChanged(false)
        }
    finally fileChooser.close()

  /** `app_text_buffer->savefile(path)`, with the original's alert when it fails. */
  def saveTo(path: String): Boolean =
    try { appTextBuffer.saveFile(path); true }
    catch case e: java.io.IOException =>
      Dialog.alert(s"Failed to save file\n$path\n${e.getMessage}")
      false

  def menuSave(): Unit =
    if appFilename.isEmpty then menuSaveAs()
    else if saveTo(appFilename) then setChanged(false)

  /** `Fl::hide_all_windows()` (src/Fl.cxx): hide the first window until none is left. */
  def hideAllWindows(): Unit =
    var w = App.firstWindow
    while w.isDefined do
      w.get.hide()
      w = App.firstWindow

  def menuQuit(): Unit =
    if textChanged then
      val r = Dialog.choice(
        "The current file has not been saved.\nWould you like to save it now?",
        "Cancel", "Save", "Don't Save")
      if r == 0 then return // cancel
      if r == 1 then // save
        menuSave()
        return
    hideAllWindows()

  def load(filename: String): Unit =
    try
      appTextBuffer.loadFile(filename)
      setFilename(Some(filename))
      setChanged(false)
    catch case e: java.io.IOException =>
      Dialog.alert(s"Failed to load file\n$filename\n${e.getMessage}")

  def menuOpen(): Unit =
    if textChanged then
      val r = Dialog.choice(
        "The current file has not been saved.\nWould you like to save it now?",
        "Cancel", "Save", "Don't Save")
      if r == 0 then return // cancel
      if r == 1 then menuSave() // save
    val fileChooser = NativeFileChooser(FileDialogType.BrowseFile)
    try
      fileChooser.title = "Open File..."
      presetFrom(fileChooser)
      if fileChooser.show() == NativeFileChooser.Result.Picked then fileChooser.filename.foreach(load)
    finally fileChooser.close()

  def tut4AddFileSupport(): Unit =
    val ix = appMenuBar.findIndex("File/Quit Editor")
    appMenuBar.insert(ix, "Open", Shortcut.Command | 'o', MenuFlag.MenuDivider)(_ => menuOpen())
    appMenuBar.insert(ix + 1, "Save", Shortcut.Command | 's')(_ => menuSave())
    appMenuBar.insert(ix + 2, "Save as...", Shortcut.Command | 'S', MenuFlag.MenuDivider)(_ => menuSaveAs())

  // ---- Tutorial Chapter 5 ---------------------------------------------------

  /** The focused editor, if one of ours has the focus. */
  private def focusedEditor: Option[TextEditor] =
    App.focus.flatMap { e =>
      if e == appEditor then Some(appEditor)
      else if appSplitEditor != null && e == appSplitEditor then Some(appSplitEditor)
      else None
    }

  def tut5CutCopyPaste(): Unit =
    appMenuBar.add("Edit/Undo", Shortcut.Command | 'z')(_ => focusedEditor.foreach(_.undo()))
    appMenuBar.add("Edit/Redo", Shortcut.Command | 'Z', MenuFlag.MenuDivider)(_ => focusedEditor.foreach(_.redo()))
    appMenuBar.add("Edit/Cut", Shortcut.Command | 'x')(_ => focusedEditor.foreach(_.cut()))
    appMenuBar.add("Edit/Copy", Shortcut.Command | 'c')(_ => focusedEditor.foreach(_.copy()))
    appMenuBar.add("Edit/Paste", Shortcut.Command | 'v')(_ => focusedEditor.foreach(_.paste()))
    appMenuBar.add("Edit/Delete")(_ => focusedEditor.foreach(_.kfDelete()))

  // ---- Tutorial Chapter 6 ---------------------------------------------------

  var lastFindText = ""

  private def byteLength(s: String): Int = s.getBytes(UTF_8).length

  def findNext(needle: String): Boolean =
    val editor = if appSplitEditor != null && App.focus.contains(appSplitEditor) then appSplitEditor else appEditor
    // FLTK's search_forward defaults to matchCase = 0 (FL/Fl_Text_Buffer.H)
    appTextBuffer.searchForward(editor.insertPosition, needle, matchCase = false) match
      case Some(pos) =>
        appTextBuffer.select(pos, pos + byteLength(needle))
        editor.insertPosition = pos + byteLength(needle)
        editor.showInsertPosition()
        true
      case None =>
        Dialog.alert(s"No further occurrences of '$needle' found!")
        false

  def menuFind(): Unit =
    Dialog.input("Find in text:", lastFindText).foreach { findText =>
      lastFindText = findText
      findNext(findText)
    }

  def menuFindNext(): Unit =
    if lastFindText.nonEmpty then findNext(lastFindText)
    else menuFind()

  def tut6ImplementFind(): Unit =
    appMenuBar.add("Find/Find...", Shortcut.Command | 'f')(_ => menuFind())
    appMenuBar.add("Find/Find Next", Shortcut.Command | 'g', MenuFlag.MenuDivider)(_ => menuFindNext())

  // ---- Tutorial Chapter 7 ---------------------------------------------------

  var lastReplaceText = ""

  def replaceSelection(newText: String): Unit =
    val editor = if appSplitEditor != null && App.focus.contains(appSplitEditor) then appSplitEditor else appEditor
    appTextBuffer.selectionPosition.foreach { (start, _) =>
      appTextBuffer.removeSelection()
      appTextBuffer.insert(start, newText)
      appTextBuffer.select(start, start + byteLength(newText))
      editor.insertPosition = start + byteLength(newText)
      editor.showInsertPosition()
    }

  final class ReplaceDialog(label: String):
    val window = DoubleWindow(430, 110, label)
    val findTextInput = Input(100, 10, 320, 25, "Find:")
    val replaceTextInput = Input(100, 40, 320, 25, "Replace:")
    private val buttonField = Flex(100, 70, window.w - 100, 40)
    buttonField.row()
    buttonField.setMargins(0, 5, 10, 10)
    buttonField.pad = 10
    val findNextButton = Button(0, 0, 0, 0, "Next")
    findNextButton.setCallback(_ => findNextCb())
    val replaceAndFindButton = Button(0, 0, 0, 0, "Replace")
    replaceAndFindButton.setCallback(_ => replaceAndFindCb())
    val closeButton = Button(0, 0, 0, 0, "Close")
    closeButton.setCallback(_ => window.hide())
    buttonField.end()
    window.end()

    def show(): Unit =
      findTextInput.value = lastFindText
      replaceTextInput.value = lastReplaceText
      window.show()

    private def findNextCb(): Unit =
      lastFindText = findTextInput.value
      lastReplaceText = replaceTextInput.value
      if lastFindText.nonEmpty then findNext(lastFindText)

    private def replaceAndFindCb(): Unit =
      replaceSelection(replaceTextInput.value)
      findNextCb()

  var replaceDialog: ReplaceDialog = null

  def menuReplace(): Unit =
    if replaceDialog == null then replaceDialog = ReplaceDialog("Find and Replace")
    replaceDialog.show()

  def menuReplaceNext(): Unit =
    if lastFindText.isEmpty then menuReplace()
    else
      replaceSelection(lastReplaceText)
      findNext(lastFindText)

  def tut7ImplementReplace(): Unit =
    appMenuBar.add("Find/Replace...", Shortcut.Command | 'r')(_ => menuReplace())
    appMenuBar.add("Find/Replace Next", Shortcut.Command | 't')(_ => menuReplaceNext())

  // ---- Tutorial Chapter 8 ---------------------------------------------------

  private def editors: List[TextEditor] = List(appEditor) ++ Option(appSplitEditor)

  def menuLinenumbers(menu: MenuBar): Unit =
    val on = menu.mvalue.exists(_.value)
    editors.foreach { e =>
      e.linenumberWidth = if on then 40 else 0
      e.redraw()
    }

  def menuWordwrap(menu: MenuBar): Unit =
    val on = menu.mvalue.exists(_.value)
    editors.foreach { e =>
      e.wrapMode(if on then WrapMode.AtBounds else WrapMode.None, 0)
      e.redraw()
    }

  def tut8EditorFeatures(): Unit =
    appMenuBar.add("Window/Line Numbers", Shortcut.Command | 'l', MenuFlag.Toggle)(menuLinenumbers)
    appMenuBar.add("Window/Word Wrap", Shortcut.None, MenuFlag.Toggle)(menuWordwrap)

  // ---- Tutorial Chapter 9 ---------------------------------------------------

  var appTile: Tile = null

  def menuSplit(menu: MenuBar): Unit =
    if menu.mvalue.exists(_.value) then
      val hSplit = appTile.h / 2
      appEditor.setSize(appTile.w, hSplit)
      appSplitEditor.resize(appTile.x, appTile.y + hSplit, appTile.w, appTile.h - hSplit)
      appSplitEditor.show()
    else
      appEditor.setSize(appTile.w, appTile.h)
      appSplitEditor.resize(appTile.x, appTile.y + appTile.h, appTile.w, 0)
      appSplitEditor.hide()
    appTile.resizable(appEditor)
    appTile.initSizes()
    appTile.redraw()

  def tut9SplitEditor(): Unit =
    appWindow.begin()
    appTile = Tile(appEditor.x, appEditor.y, appEditor.w, appEditor.h)
    appWindow.remove(appEditor)
    appTile.add(appEditor)
    appSplitEditor = TextEditor(appTile.x, appTile.y + appTile.h, appTile.w, 0)
    appSplitEditor.setBuffer(appTextBuffer)
    appSplitEditor.textFont = Font.Courier
    appSplitEditor.hide()
    appTile.end()
    appTile.sizeRangeByIndex(0, 25, 25)
    appTile.sizeRangeByIndex(1, 25, 25)
    appTile.initSizes()
    appWindow.end()
    appWindow.resizable(appTile)
    appTile.resizable(appEditor)
    appMenuBar.add("Window/Split", Shortcut.Command | 'i', MenuFlag.Toggle)(menuSplit)

  // ---- Tutorial Chapter 10 --------------------------------------------------

  var appStyleBuffer: TextBuffer = null
  private var styleUpdateReg: TextBuffer.Registration = null

  // Syntax highlighting stuff...
  val TS = 14 // default editor textsize
  val styletable: Seq[StyleTableEntry] = Seq( // Style table
    StyleTableEntry(Color.Black, Font.Courier, TS),             // A - Plain
    StyleTableEntry(Color.DarkGreen, Font.HelveticaItalic, TS), // B - Line comments
    StyleTableEntry(Color.DarkGreen, Font.HelveticaItalic, TS), // C - Block comments
    StyleTableEntry(Color.Blue, Font.Courier, TS),              // D - Strings
    StyleTableEntry(Color.DarkRed, Font.Courier, TS),           // E - Directives
    StyleTableEntry(Color.DarkRed, Font.CourierBold, TS),       // F - Types
    StyleTableEntry(Color.Blue, Font.CourierBold, TS),          // G - Keywords
  )
  val codeKeywords: Set[String] = Set( // List of known C/C++ keywords...
    "and", "and_eq", "asm", "bitand", "bitor", "break", "case", "catch", "compl", "continue",
    "default", "delete", "do", "else", "false", "for", "goto", "if", "new", "not", "not_eq",
    "operator", "or", "or_eq", "return", "switch", "template", "this", "throw", "true", "try",
    "while", "xor", "xor_eq")
  val codeTypes: Set[String] = Set( // List of known C/C++ types...
    "auto", "bool", "char", "class", "const", "const_cast", "double", "dynamic_cast", "enum",
    "explicit", "extern", "float", "friend", "inline", "int", "long", "mutable", "namespace",
    "private", "protected", "public", "register", "short", "signed", "sizeof", "static",
    "static_cast", "struct", "template", "typedef", "typename", "union", "unsigned", "virtual",
    "void", "volatile")

  // islower and isalnum in the "C" locale: ASCII only
  private def isLower(c: Int): Boolean = c >= 'a' && c <= 'z'
  private def isAlnum(c: Int): Boolean = isLower(c) || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')

  /** `style_parse()`: parse `length` bytes of text and produce style data
    * in place. Style letters: A plain, B line comments, C block comments,
    * D strings, E directives, F types, G keywords. Reads past `length`
    * see 0, as the C code sees the string's terminator.
    */
  def styleParse(text: Array[Byte], style: Array[Byte], length0: Int): Unit =
    def at(i: Int): Int = if i < text.length then text(i) & 0xff else 0
    def startsWith(i: Int, s: String): Boolean = at(i) == s(0) && at(i + 1) == s(1)
    var length = length0
    var t = 0 // text pointer
    var s = 0 // style pointer
    def put(c: Int): Unit = { style(s) = c.toByte; s += 1 }
    var current: Int = if style.length > 0 then style(0) else 0
    var col = 0
    var last = false
    while length > 0 do
      var continue = false
      if current == 'B' || current == 'F' || current == 'G' then current = 'A'
      if current == 'A' then
        // Check for directives, comments, strings, and keywords...
        if col == 0 && at(t) == '#' then
          // Set style to directive
          current = 'E'
        else if startsWith(t, "//") then
          current = 'B'
          while length > 0 && at(t) != '\n' do { put('B'); length -= 1; t += 1 }
          // C breaks out of the loop here; skipping to the next turn ends it too
          if length == 0 then continue = true
        else if startsWith(t, "/*") then current = 'C'
        else if startsWith(t, "\\\"") then
          // Quoted quote...
          put(current); put(current)
          t += 1; length -= 1; col += 2
          continue = true
        else if at(t) == '"' then current = 'D'
        else if !last && (isLower(at(t)) || at(t) == '_') then
          // Might be a keyword...
          var temp = t
          while (isLower(at(temp)) || at(temp) == '_') && temp - t < 254 do temp += 1
          if !isLower(at(temp)) && at(temp) != '_' then
            val word = String(text, t, temp - t, US_ASCII)
            val st = if codeTypes(word) then 'F' else if codeKeywords(word) then 'G' else 0
            if st != 0 then
              while t < temp do { put(st); t += 1; length -= 1; col += 1 }
              t -= 1; length += 1; last = true
              continue = true
      else if current == 'C' && startsWith(t, "*/") then
        // Close a C comment...
        put(current); put(current)
        t += 1; length -= 1; current = 'A'; col += 2
        continue = true
      else if current == 'D' then
        // Continuing in string...
        if startsWith(t, "\\\"") then
          // Quoted end quote...
          put(current); put(current)
          t += 1; length -= 1; col += 2
          continue = true
        else if at(t) == '"' then
          // End quote...
          put(current); col += 1; current = 'A'
          continue = true

      if !continue then
        // Copy style info...
        if current == 'A' && (at(t) == '{' || at(t) == '}') then put('G') else put(current)
        col += 1
        last = isAlnum(at(t)) || at(t) == '_' || at(t) == '.'
        if at(t) == '\n' then
          // Reset column and possibly reset the style
          col = 0
          if current == 'B' || current == 'E' then current = 'A'
      length -= 1; t += 1

  /** Bytes [start, end) of a buffer, exactly end - start of them. */
  private def bytesOf(b: TextBuffer, start: Int, end: Int): Array[Byte] =
    java.util.Arrays.copyOf(b.textRange(start, end).getOrElse("").getBytes(UTF_8), end - start)

  /** `style_init()`: initialize the style buffer... */
  def styleInit(): Unit =
    val n = appTextBuffer.length
    val style = Array.fill[Byte](n)('A')
    val text = bytesOf(appTextBuffer, 0, n)
    if appStyleBuffer == null then appStyleBuffer = TextBuffer()
    styleParse(text, style, n)
    appStyleBuffer.text = String(style, US_ASCII)

  /** `style_update()`: update the style buffer after a change of the text. */
  def styleUpdate(editor: TextEditor)(pos: Int, nInserted: Int, nDeleted: Int): Unit =
    // If this is just a selection change, just unselect the style buffer...
    if nInserted == 0 && nDeleted == 0 then
      appStyleBuffer.unselect()
      return
    // Track changes in the text buffer...
    if nInserted > 0 then
      // Insert characters into the style buffer...
      appStyleBuffer.replace(pos, pos + nDeleted, "A" * nInserted)
    else
      // Just delete characters in the style buffer...
      appStyleBuffer.remove(pos, pos + nDeleted)

    // Select the area that was just updated to avoid unnecessary callbacks...
    appStyleBuffer.select(pos, pos + nInserted - nDeleted)

    // Re-parse the changed region; we do this by parsing from the beginning
    // of the line of the changed region to the end of the line of the
    // changed region... Then we check the last style character and keep
    // updating if we have a multi-line comment character...
    val start = appTextBuffer.lineStart(pos)
    var end = appTextBuffer.lineEnd(pos + nInserted)
    var text = bytesOf(appTextBuffer, start, end)
    var style = bytesOf(appStyleBuffer, start, end)
    val last = if start == end then 0 else style(end - start - 1)

    styleParse(text, style, end - start)

    appStyleBuffer.replace(start, end, String(style, US_ASCII))
    editor.redisplayRange(start, end)

    if start == end || last != style(end - start - 1) then
      // Either the user deleted some text, or the last character on the
      // line changed styles, so reparse the remainder of the buffer...
      end = appTextBuffer.length
      text = bytesOf(appTextBuffer, start, end)
      style = bytesOf(appStyleBuffer, start, end)

      styleParse(text, style, end - start)

      appStyleBuffer.replace(start, end, String(style, US_ASCII))
      editor.redisplayRange(start, end)

  def menuSyntaxhighlight(menu: MenuBar): Unit =
    val on = menu.mvalue.exists(_.value)
    if on then
      styleInit()
      appEditor.setHighlightData(appStyleBuffer, styletable)
      styleUpdateReg = appTextBuffer.addModifyCallback((pos, ins, del, _, _) => styleUpdate(appEditor)(pos, ins, del))
    else
      if styleUpdateReg != null then { styleUpdateReg.remove(); styleUpdateReg = null }
      appEditor.unsetHighlightData()
    appEditor.redraw()
    if appSplitEditor != null then
      if on then appSplitEditor.setHighlightData(appStyleBuffer, styletable)
      else appSplitEditor.unsetHighlightData()
      appSplitEditor.redraw()

  def tut10SyntaxHighlighting(): Unit =
    appMenuBar.add("Window/Syntax Highlighting", Shortcut.None, MenuFlag.Toggle)(menuSyntaxhighlight)

  // ---- main -------------------------------------------------------------------

  def main(args: Array[String]): Unit =
    // tut1_build_app_window
    appWindow = DoubleWindow(640, 480, "FLTK Editor")
    appWindow.xclass = "fl_editor"
    tut2BuildAppMenuBar()
    tut3BuildMainEditor()
    tut4AddFileSupport()
    tut5CutCopyPaste()
    tut6ImplementFind()
    tut7ImplementReplace()
    tut8EditorFeatures()
    tut9SplitEditor()
    tut10SyntaxHighlighting()
    appWindow.show()
    App.run()
