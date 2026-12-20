// Ported from fltk-rs `fltk/examples/editor.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/editor.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import java.nio.file.{Files, Path, Paths}


import fltk.*

/** fltk-rs examples/editor.rs ("Ted"): a minimal text editor with a system
  * menu bar, file dialogs and drag-and-drop of files.
  *
  * Differences: the global `State` is a plain object; the editor is a field
  * rather than looked up by widget id.
  *
  * Deviation: upstream's "Save" never marks the text saved, and its "Save as"
  * marks it saved even when the write failed (the error is dropped). Here both
  * mark it saved only after a successful write, and show an alert on failure.
  */
object Editor extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/editor.rs")

  private val Width  = 800
  private val Height = 600

  private object State:
    var saved: Boolean    = true
    var buf: TextBuffer   = null
    var currentFile: Path = Paths.get("")

  private var menu: SysMenuBar = null
  private var ed: TextEditor   = null

  private def initMenu(m: SysMenuBar): Unit =
    // Ctrl as in upstream; on macOS `Shortcut.Command` (Cmd) is the usual choice.
    m.add("&File/&New...\t", Shortcut.Ctrl + Key.fromChar('n'))(menuCb)
    m.add("&File/&Open...\t", Shortcut.Ctrl + Key.fromChar('o'))(menuCb)
    m.add("&File/&Save\t", Shortcut.Ctrl + Key.fromChar('s'))(menuCb)
    m.add("&File/Save &as...\t", Shortcut.Ctrl + Key.fromChar('w'), MenuFlag.MenuDivider)(menuCb)
    val idx = m.add("&File/&Quit\t", Shortcut.Ctrl + Key.fromChar('q'))(menuCb)
    m.at(idx).get.labelColor = Color.Red
    m.add("&Edit/Cu&t\t", Shortcut.Ctrl + Key.fromChar('x'))(menuCb)
    m.add("&Edit/&Copy\t", Shortcut.Ctrl + Key.fromChar('c'))(menuCb)
    m.add("&Edit/&Paste\t", Shortcut.Ctrl + Key.fromChar('v'))(menuCb)
    m.add("&Help/&About\t")(menuCb)

  private def nfcGetFile(mode: FileDialogType): Option[Path] =
    val nfc = NativeFileChooser(mode)
    try
      if mode == FileDialogType.BrowseSaveFile then nfc.setOption(FileDialogOptions.SaveAsConfirm)
      else if mode == FileDialogType.BrowseFile then
        nfc.setOption(FileDialogOptions.NoOptions)
        nfc.filter = "*.{txt,rs,toml}"
      try
        nfc.show() match
          case NativeFileChooser.Result.Picked =>
            nfc.filename.filter(_.nonEmpty) match
              case None       => Dialog.alert("Please specify a file!"); None
              case Some(name) => Some(Paths.get(name))
          case NativeFileChooser.Result.Cancelled => None
      catch case e: IllegalStateException => Console.err.println(e.getMessage); None
    finally nfc.close()

  // choice2, not choice: Esc or closing the dialog gives None. With choice it
  // gives 0, here "&Yes", which would quit without saving.
  private def quitCb(): Unit =
    if State.saved then App.quit()
    else if Dialog.choice2("Are you sure you want to exit without saving?", "&Yes", "&No").contains(0) then App.quit()

  private def handleDragDrop(editor: TextEditor): Unit =
    var dnd      = false
    var released = false
    val buf      = editor.buffer.get
    editor.handle { (_, ev) =>
      ev match
        case Event.DndEnter => dnd = true; true
        case Event.DndDrag  => true
        case Event.DndRelease => released = true; true
        case Event.Paste if dnd && released =>
          val path = Paths.get(App.eventText.trim.replace("file://", ""))
          // nonEmpty: Paths.get("") is the current directory, which exists
          if path.toString.nonEmpty && Files.exists(path) then
            // a timeout, to avoid pasting the path into the buffer
            App.addTimeout(0.0) { _ =>
              try buf.loadFile(path.toString)
              catch case e: java.io.IOException => Dialog.alert(s"An issue occured while loading the file: $e")
            }
          dnd = false
          released = false
          true
        case Event.Paste    => false
        case Event.DndLeave => dnd = false; released = false; true
        case _              => false
    }

  /** Writes the buffer to `path`; on failure shows an alert. True if written. */
  private def write(path: Path): Boolean =
    try { Files.writeString(path, State.buf.text); true }
    catch
      case e: java.io.IOException =>
        Dialog.alert(s"An issue occured while saving the file: $e")
        false

  private def menuCb(m: SysMenuBar): Unit =
    m.itemPathname().foreach {
      case "&File/&New...\t" =>
        if State.buf.text.nonEmpty then
          if Dialog.choice2("Are you sure you want to clear the buffer?", "&Yes", "&No").contains(0) then
            State.buf.text = ""
            State.saved = false
      case "&File/&Open...\t" =>
        nfcGetFile(FileDialogType.BrowseFile).foreach { c =>
          val text = try Some(Files.readString(c)) catch case _: java.io.IOException => None
          text.foreach { t =>
            State.buf.text = t
            State.saved = false
            State.currentFile = c
          }
        }
      case "&File/&Save\t" =>
        // Rust's `PathBuf::new().exists()` is false, but Java's Files.exists(Paths.get(""))
        // is true (the current directory): check for the empty path, or this would
        // try to write the text over the current directory.
        if !State.saved && State.currentFile.toString.nonEmpty && Files.exists(State.currentFile) then
          if write(State.currentFile) then State.saved = true
      case "&File/Save &as...\t" =>
        nfcGetFile(FileDialogType.BrowseSaveFile).foreach { c =>
          if write(c) then
            State.saved = true
            State.currentFile = c
        }
      case "&File/&Quit\t"  => quitCb()
      case "&Edit/Cu&t\t"   => ed.cut()
      case "&Edit/&Copy\t"  => ed.copy()
      case "&Edit/&Paste\t" => ed.paste()
      case "&Help/&About\t" => Dialog.message("A minimal text editor written using fltk-rs!")
      case other            => throw IllegalStateException(s"unreachable: $other")
    }

  def run(): Unit =
    App.setScheme(Scheme.Oxy)
    App.getSystemColors()

    val buf = TextBuffer()
    buf.tabDistance = 4
    State.buf = buf

    val w = Window().withSize(Width, Height).withLabel("Ted")
    w.xclass = "ted"
    locally {
      val col = Flex(0, 0, Width, Height).withType(FlexType.Column.code)
      col.pad = 0
      menu = SysMenuBar()
      initMenu(menu)
      ed = TextEditor()
      ed.setBuffer(buf)
      ed.linenumberWidth = 40
      ed.textFont = Font.Courier
      ed.when = CallbackTrigger.Changed
      ed.setCallback(_ => State.saved = false)
      handleDragDrop(ed)
      w.resizable(col)
      col.fixed(menu, 30)
      col.end()
    }
    w.end()
    w.show()
    w.setCallback(_ => if App.event == Event.Close then quitCb())
    App.run()

  override def selfTest(): Unit =
    // the menu: paths and the red Quit item (cfltk has no shortcut getter)
    val quit = menu.findItem("&File/&Quit\t").getOrElse(throw AssertionError("no Quit item"))
    assert(quit.labelColor == Color.Red, s"quit color ${quit.labelColor.name}")
    assert(menu.findItem("&Edit/&Paste\t").isDefined)
    // typing marks the state unsaved (the editor's callback, trigger Changed)
    State.buf.text = "hello"
    ed.insertPosition = 5
    ed.doCallback()
    assert(!State.saved)
    // The menu's picked item and its path. (Cut itself isn't run: it uses the
    // system clipboard, which a test must not change.)
    val cut = menu.findItem("&Edit/Cu&t\t").get
    assert(menu.setItem(cut))
    assert(menu.itemPathname().contains("&Edit/Cu&t\t"), s"path ${menu.itemPathname()}")
    // "Save" with no current file does nothing (no dialog)
    menu.setItem(menu.findItem("&File/&Save\t").get)
    menu.findItem("&File/&Save\t").get.doCallback(menu)
    assert(!State.saved, "saved without a file")
    assert(State.currentFile.toString.isEmpty, s"current file '${State.currentFile}'")
