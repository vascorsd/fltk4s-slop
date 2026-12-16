package rs

import java.nio.file.{Files, Path, Paths}

import scala.scalanative.unsafe.Ptr

import fltk.*
import fltk.sys.{Fl_Flex, Fl_Widget}

/** fltk-rs examples/editor.rs ("Ted"): a minimal text editor with a system
  * menu bar, file dialogs and drag-and-drop of files.
  *
  * Differences: the global `State` is a plain object; the editor is a field
  * rather than looked up by widget id; Flex's `fixed`/`set_pad` (not wrapped
  * in core yet) are called through fltk.sys.
  */
object Editor extends harness.Example:
  def source = "fltk-rs/fltk/examples/editor.rs"

  private val Width  = 800
  private val Height = 600

  private object State:
    var saved: Boolean    = true
    var buf: TextBuffer   = null
    var currentFile: Path = Paths.get("")

  private var menu: SysMenuBar = null
  private var ed: TextEditor   = null

  private def initMenu(m: SysMenuBar): Unit =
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

  private def quitCb(): Unit =
    if State.saved then App.quit()
    else if Dialog.choice("Are you sure you want to exit without saving?", "&Yes", "&No") == 0 then App.quit()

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
          if Files.exists(path) then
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

  private def menuCb(m: SysMenuBar): Unit =
    m.itemPathname().foreach {
      case "&File/&New...\t" =>
        if State.buf.text.nonEmpty then
          if Dialog.choice("Are you sure you want to clear the buffer?", "&Yes", "&No") == 0 then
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
        if !State.saved && Files.exists(State.currentFile) then
          try Files.writeString(State.currentFile, State.buf.text) catch case _: java.io.IOException => ()
      case "&File/Save &as...\t" =>
        nfcGetFile(FileDialogType.BrowseSaveFile).foreach { c =>
          try Files.writeString(c, State.buf.text) catch case _: java.io.IOException => ()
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
    fltk.sys.fl.Fl_get_system_colors()

    val buf = TextBuffer()
    buf.tabDistance = 4
    State.buf = buf

    val w = Window().withSize(Width, Height).withLabel("Ted")
    w.xclass = "ted"
    locally {
      val col = Flex(0, 0, Width, Height).withType(FlexType.Column.code)
      fltk.sys.group.Fl_Flex_set_pad(col.raw.asInstanceOf[Ptr[Fl_Flex]], 0)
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
      fltk.sys.group.Fl_Flex_set_size(col.raw.asInstanceOf[Ptr[Fl_Flex]], menu.raw.asInstanceOf[Ptr[Fl_Widget]], 30) // col.fixed(&m, 30)
      col.end()
    }
    w.end()
    w.show()
    w.setCallback(_ => if App.event == Event.Close then quitCb())
    App.run()

  override def selfTest(): Unit =
    // the menu: paths, the red Quit item, shortcuts
    val quit = menu.findItem("&File/&Quit\t").getOrElse(throw AssertionError("no Quit item"))
    assert(quit.labelColor == Color.Red, s"quit color ${quit.labelColor.name}")
    assert(menu.findItem("&Edit/&Paste\t").isDefined)
    // typing marks the state unsaved (the editor's callback, trigger Changed)
    State.buf.text = "hello"
    ed.insertPosition = 5
    ed.doCallback()
    assert(!State.saved)
    // "Cut" through the menu: select all, pick the item, buffer is empty
    State.buf.select(0, State.buf.length)
    val cut = menu.findItem("&Edit/Cu&t\t").get
    assert(menu.setItem(cut))
    assert(menu.itemPathname().contains("&Edit/Cu&t\t"), s"path ${menu.itemPathname()}")
    cut.doCallback(menu)
    assert(State.buf.text == "", s"buffer '${State.buf.text}'")
    // "Save" with no current file does nothing (no dialog)
    menu.setItem(menu.findItem("&File/&Save\t").get)
    menu.findItem("&File/&Save\t").get.doCallback(menu)
