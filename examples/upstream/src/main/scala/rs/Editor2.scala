// Ported from fltk-rs `fltk/examples/editor2.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/editor2.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import java.nio.file.{Files, Path, Paths}

import fltk.*

/** fltk-rs examples/editor2.rs ("RustyEd"): an editor driven by messages,
  * with save state shown in the title and menu, file dialogs and printing.
  *
  * Rust's `app::channel` + `while app.wait() { r.recv() }` becomes
  * `send(msg) = App.execute(handle(msg))`: messages are handled on the GUI
  * thread between waits of `App.run()`, like the original's loop.
  *
  * Deviation: upstream panics when saving fails (`unwrap`); here an alert
  * says so and the text stays unsaved.
  *
  * Save's inactive state and Quit's red label are set through `MenuItem`
  * setters, as upstream does. The macOS menu bar ignores those (see "The
  * macOS menu bar ignores item setters" in docs/manual/gotchas.md): FLTK's
  * menu array changes, and the self-test checks that, but the native menu
  * keeps showing the state of the last `add`.
  */
object Editor2 extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/editor2.rs")

  enum Message:
    case Changed, New, Open, Save, SaveAs, Print, Quit, Cut, Copy, Paste, About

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

  private def send(m: Message): Unit = App.execute(() => app.handle(m))

  /** MyEditor */
  private def myEditor(buf: TextBuffer): TextEditor =
    val editor = TextEditor(5, 35, 790, 560)
    editor.setBuffer(buf)
    if scala.util.Properties.isMac then editor.resize(5, 5, 790, 590)
    editor.scrollbarSize = 15
    editor.textFont = Font.Courier
    editor.linenumberWidth = 32
    editor.linenumberFgColor = Color(0x008b_8386)
    editor.when = CallbackTrigger.Changed
    editor

  /** MyMenu */
  private def myMenu(): SysMenuBar =
    import Message.*
    val menu = SysMenuBar().withSize(800, 35)
    menu.box = BoxType.FlatBox
    def emit(path: String, sc: Shortcut, msg: Message, flag: MenuFlag = MenuFlag.Normal) =
      menu.add(path, sc, flag)(_ => send(msg))
    // Ctrl as in upstream; on macOS `Shortcut.Command` (Cmd) is the usual choice.
    emit("&File/&New...\t", Shortcut.Ctrl + Key.fromChar('n'), New)
    emit("&File/&Open...\t", Shortcut.Ctrl + Key.fromChar('o'), Open)
    emit("&File/&Save\t", Shortcut.Ctrl + Key.fromChar('s'), Save)
    emit("&File/Save &as...\t", Shortcut.Ctrl + Key.fromChar('w'), SaveAs)
    emit("&File/&Print...\t", Shortcut.Ctrl + Key.fromChar('p'), Print, MenuFlag.MenuDivider)
    emit("&File/&Quit\t", Shortcut.Ctrl + Key.fromChar('q'), Quit)
    emit("&Edit/Cu&t\t", Shortcut.Ctrl + Key.fromChar('x'), Cut)
    emit("&Edit/&Copy\t", Shortcut.Ctrl + Key.fromChar('c'), Copy)
    emit("&Edit/&Paste\t", Shortcut.Ctrl + Key.fromChar('v'), Paste)
    emit("&Help/&About\t", Shortcut.None, About)
    menu

  final class MyApp(args: Seq[String]):
    App.setScheme(Scheme.Gtk)
    App.setBackground(211, 211, 211)
    val buf = TextBuffer()
    buf.tabDistance = 4
    val mainWin = Window().withSize(800, 600).withLabel("RustyEd")
    mainWin.centerScreen()
    val menu = myMenu()
    var modified = false
    menu.findItem("&File/&Save\t").get.deactivate()
    val editor = myEditor(buf)
    editor.setCallback(_ => send(Message.Changed))
    mainWin.makeResizable(true)
    // only resize editor, not the menu bar
    mainWin.resizable(editor)
    mainWin.end()
    mainWin.show()
    mainWin.setCallback(_ => if App.event == Event.Close then send(Message.Quit))
    var filename: Option[Path] =
      args.headOption.flatMap { a =>
        val file = Paths.get(a)
        assert(Files.isRegularFile(file), "An error occurred while opening the file!")
        try { buf.loadFile(a); Some(file) }
        catch case e: java.io.IOException => Dialog.alert(s"An issue occured while loading the file: $e"); None
      }

    // Handle drag and drop
    locally {
      var dnd      = false
      var released = false
      editor.handle { (_, ev) =>
        ev match
          case Event.DndEnter   => dnd = true; true
          case Event.DndDrag    => true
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
    }

    // What shows when we attempt to print
    val printable = TextDisplay()
    printable.box = BoxType.NoBox
    printable.scrollbarSize = 0
    printable.setBuffer(buf)

    private def displayName = filename.map(_.toString).getOrElse("(Untitled)")

    private def markSaved(): Unit =
      modified = false
      menu.findItem("&File/&Save\t").get.deactivate()
      menu.findItem("&File/&Quit\t").get.labelColor = Color.Black

    /** Writes the buffer to `path`; on failure shows an alert. True if written. */
    private def write(path: Path): Boolean =
      try { buf.saveFile(path.toString); true }
      catch
        case e: java.io.IOException =>
          Dialog.alert(s"An issue occured while saving the file: $e")
          false

    /** Called by "Save": saves to the current file, or asks for one. True if saved. */
    def saveFile(): Boolean = filename match
      case Some(f) =>
        write(f) && {
          markSaved()
          mainWin.label = s"$displayName - RustyEd"
          true
        }
      case None => saveFileAs()

    /** Called by "Save As..." or by "Save" when no file is set yet. True if saved. */
    def saveFileAs(): Boolean =
      nfcGetFile(FileDialogType.BrowseSaveFile) match
        case Some(c) =>
          write(c) && {
            markSaved()
            filename = Some(c)
            mainWin.label = s"$c - RustyEd"
            true
          }
        case None => false

    def handle(msg: Message): Unit =
      import Message.*
      msg match
        case Changed =>
          if !modified then
            modified = true
            menu.findItem("&File/&Save\t").get.activate()
            menu.findItem("&File/&Quit\t").get.labelColor = Color.Red
            mainWin.label = s"* $displayName - RustyEd"
        case New =>
          if buf.text != "" then
            // choice2, not choice: Esc or closing the dialog gives None. With
            // choice it gives 0, here "&Yes", which would clear the buffer.
            val clear = Dialog.choice2("File unsaved, Do you wish to continue?", "&Yes", "&No!").contains(0)
            if clear then buf.text = ""
        case Open =>
          nfcGetFile(FileDialogType.BrowseFile).foreach { c =>
            if Files.exists(c) then
              try { buf.loadFile(c.toString); filename = Some(c) }
              catch case e: java.io.IOException => Dialog.alert(s"An issue occured while loading the file: $e")
            else Dialog.alert("File does not exist!")
          }
        case Save   => saveFile()
        case SaveAs => saveFileAs()
        case Print =>
          val printer = Printer()
          try
            if printer.beginJob(0).isDefined then
              val (w, h) = printer.printableRect
              printable.setSize(w - 40, h - 40)
              // Needs cleanup
              val lineCount = printable.countLines(0, buf.length, true) / 45
              for i <- 0 to lineCount do
                printable.scroll(45 * i, 0)
                printer.beginPage()
                printer.printWidget(printable, 20, 20)
                printer.endPage()
              printer.endJob()
          finally printer.close()
        case Quit =>
          if modified then
            // choice2: Esc or closing the dialog (None) cancels the quit
            Dialog.choice2("Would you like to save your work?", "&Yes", "&No") match
              case Some(0) => if saveFile() then App.quit()
              case Some(1) => App.quit()
              case _       => ()
          else App.quit()
        case Cut   => editor.cut()
        case Copy  => editor.copy()
        case Paste => editor.paste()
        case About => Dialog.message("This is an example application written in Rust and using the FLTK Gui library.")

  private var app: MyApp = null

  def run(): Unit =
    app = MyApp(Seq.empty) // the smoke runner passes the example's name, not a file
    App.run()

  override def selfTest(): Unit =
    val a = app
    assert(!a.menu.findItem("&File/&Save\t").get.active, "Save starts inactive")
    assert(a.mainWin.label == "RustyEd")
    // type: the editor's callback sends Changed
    a.buf.text = "hello world"
    a.editor.doCallback()
    assert(!a.modified && a.mainWin.label == "RustyEd", "messages are handled later, by the loop")
    // (Cut, Copy and Paste aren't run: they use the system clipboard, which a
    // test must not change.)
    for p <- List("Cu&t", "&Copy", "&Paste") do assert(a.menu.findItem(s"&Edit/$p\t").isDefined, p)

  override def finalCheck(): Unit =
    val a = app
    assert(a.modified)
    assert(a.mainWin.label == "* (Untitled) - RustyEd", s"title '${a.mainWin.label}'")
    assert(a.menu.findItem("&File/&Save\t").get.active, "Save active once modified")
    assert(a.menu.findItem("&File/&Quit\t").get.labelColor == Color.Red)
    assert(a.buf.text == "hello world", s"buffer '${a.buf.text}'")
