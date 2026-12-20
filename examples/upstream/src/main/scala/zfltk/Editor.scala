// Ported from zfltk `examples/editor.zig`
//   https://github.com/MoAlyousef/zfltk/blob/e73965b6ea4bfc41b8f216d3653358569eef4a52/examples/editor.zig
//   Copyright (c) 2021 Mohammed Alyousef. MIT: examples/upstream/licenses/zfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package zfltk

import fltk.*

/** zfltk examples/editor.zig: an editor with a menu bar whose items get the
  * editor (or the window) as their callback data, native file dialogs and a
  * red Quit item.
  *
  * zfltk passes the editor/window to callbacks as `void*` data; here the
  * callbacks close over them.
  */
object Editor extends harness.Example:
  def source = harness.Source.zfltk("examples/editor.zig")

  private var mymenu: MenuBar  = null
  private var editor: TextEditor = null
  private var win: Window      = null

  // To avoid exiting when hitting escape.
  // Also logic can be added to prompt the user to save their work
  private def winCb(w: Window): Unit =
    if App.event == Event.Close then w.hide()

  private def newCb(editor: TextEditor): Unit = editor.buffer.get.text = ""

  private def fileDialog(kind: FileDialogType, opts: FileDialogOptions): Option[String] =
    val dlg = NativeFileChooser(kind)
    try
      dlg.setOption(opts)
      dlg.filter = "*.{txt,zig}"
      dlg.show()
      dlg.filename.filter(_.nonEmpty)
    finally dlg.close()

  private def openCb(editor: TextEditor): Unit =
    fileDialog(FileDialogType.BrowseFile, FileDialogOptions.NoOptions).foreach(editor.buffer.get.loadFile(_))

  private def saveCb(editor: TextEditor): Unit =
    fileDialog(FileDialogType.BrowseSaveFile, FileDialogOptions.SaveAsConfirm).foreach(editor.buffer.get.saveFile(_))

  private def quitCb(win: Widget): Unit = win.hide()
  private def cutCb(editor: TextEditor): Unit = editor.cut()
  private def copyCb(editor: TextEditor): Unit = editor.copy()
  private def pasteCb(editor: TextEditor): Unit = editor.paste()
  private def helpCb(): Unit = Dialog.message("This editor was built using fltk and zig!")

  def run(): Unit =
    App.setScheme(Scheme.Gtk)
    App.setBackground(211, 211, 211)

    win = Window(800, 600, "Editor")
    win.freePosition()
    mymenu = MenuBar(0, 0, 800, 35)

    editor = TextEditor(2, 37, 800 - 2, 600 - 37)
    editor.setBuffer(TextBuffer()) // zfltk's TextEditor.init makes one
    editor.linenumberWidth = 24
    editor.showCursor(true)
    win.end()

    win.add(editor)
    win.resizable(editor)

    win.show()
    win.setCallback(winCb)

    def ctrl(c: Char) = Shortcut.Ctrl + Key.fromChar(c)
    mymenu.add("&File/New...\t", ctrl('n'))(_ => newCb(editor))
    mymenu.add("&File/Open...\t", ctrl('o'))(_ => openCb(editor))
    mymenu.add("&File/Save...\t", ctrl('s'), MenuFlag.MenuDivider)(_ => saveCb(editor))
    mymenu.add("&File/Quit...\t", ctrl('q'))(_ => quitCb(win))
    mymenu.add("&Edit/Cut...\t", ctrl('x'))(_ => cutCb(editor))
    mymenu.add("&Edit/Copy...\t", ctrl('c'))(_ => copyCb(editor))
    mymenu.add("&Edit/Paste...\t", ctrl('v'))(_ => pasteCb(editor))
    // Ctrl-Q again, as in editor.zig: the menu bar takes the first item with
    // that shortcut, Quit, so About has none that works
    mymenu.add("&Help/About...\t", ctrl('q'))(_ => helpCb())

    val item = mymenu.findItem("&File/Quit...\t").get
    item.labelColor = Color.Red

    App.run()

  override def selfTest(): Unit =
    val buf = editor.buffer.get
    assert(mymenu.findItem("&File/Quit...\t").get.labelColor == Color.Red)
    // Copy, Cut and Paste use the system clipboard: not run by the test,
    // which must not change the user's clipboard.
    for p <- List("Cut", "Copy", "Paste") do assert(mymenu.findItem(s"&Edit/$p...\t").isDefined, p)
    buf.text = "some text"
    mymenu.findItem("&File/New...\t").get.doCallback(mymenu)
    assert(buf.text == "")
    mymenu.findItem("&File/Quit...\t").get.doCallback(mymenu)
    assert(!win.shown, "Quit hides the window")
