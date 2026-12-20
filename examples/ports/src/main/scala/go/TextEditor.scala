// Ported from go-fltk `examples/texteditor/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/texteditor/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/ports/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package go

import java.nio.file.{Files, Paths}

import fltk.*

/** go-fltk examples/texteditor/main.go: a text editor in a Flex column with a
  * menu bar, using FLTK's own file chooser (Fl_File_Chooser).
  *
  * The original's `menuBar.SetType(FLAT_BOX)` is meant as the box.
  *
  * Deviation: Save with no file name yet asks for one (Save As) where the
  * original panics, write errors are printed (as the original does for read
  * errors) and leave the text marked changed where the original ignores them,
  * and Open clears the changed flag.
  */
object TextEditor:
  private val WidgetHeight  = 400
  private val WidgetPadding = 0
  private val WidgetWidth   = 800

  final class EditorApp:
    var win: Window                = null
    var textBuffer: TextBuffer     = null
    var textEditor: fltk.TextEditor = null
    var menuBar: MenuBar           = null
    var fileName: String           = ""
    var isChanged: Boolean         = false

    def buildGui(): Unit =
      App.setScheme(Scheme.Gtk)

      win = Window(WidgetWidth, WidgetHeight, "")
      win.label = "TextEditor"
      win.resizable(win)

      val col = Flex(WidgetPadding, WidgetPadding, win.w, WidgetHeight).withType(FlexType.Column.code)
      col.pad = WidgetPadding

      menuBar = MenuBar(0, 0, 0, 0)
      col.fixed(menuBar, 20)
      menuBar.box = BoxType.FlatBox
      menuBar.activate()
      menuBar.addItem("File", Shortcut.Alt + Key.fromChar('f'), MenuFlag.Submenu)
      menuBar.add("File/&Open", Shortcut.Ctrl + Key.fromChar('o'), MenuFlag.Value)(_ => callbackMenuFileOpen())
      menuBar.add("File/&Save", Shortcut.Ctrl + Key.fromChar('s'), MenuFlag.Value)(_ => callbackMenuFileSave())
      menuBar.add("File/Save &As")(_ => callbackMenuFileSaveAs())
      menuBar.addItem("Help", Shortcut.None, MenuFlag.Submenu)
      menuBar.add("Help/&About")(_ => callbackMenuHelpAbout())

      textBuffer = TextBuffer()
      textEditor = fltk.TextEditor(0, 0, 0, 0)
      textEditor.setBuffer(textBuffer)

      textEditor.when = CallbackTrigger.Changed
      textEditor.setCallback(_ => isChanged = true)
      textEditor.parent.foreach(_.asGroup.foreach(_.resizable(textEditor)))
      col.end()
      win.end()
      isChanged = false

    private def choose(kind: FileChooserType, title: String): Seq[String] =
      val fChooser = FileChooser("./", "*.*", kind, title)
      try fChooser.showAndWait()
      finally fChooser.close()

    def callbackMenuFileOpen(): Unit =
      val fnames = choose(FileChooserType.Single, "Open text file")
      if fnames.length == 1 then
        println(s"select file name ${fnames(0)}")
        openFile(fnames(0))

    /** Open, once a file is picked. */
    def openFile(name: String): Unit =
      try
        textBuffer.text = Files.readString(Paths.get(name))
        fileName = name
        isChanged = false
      catch case e: java.io.IOException => println(e.getMessage)

    def callbackMenuFileSave(): Unit =
      if isChanged then
        if fileName.isEmpty then callbackMenuFileSaveAs()
        else saveFile(fileName)

    def callbackMenuFileSaveAs(): Unit =
      val fnames = choose(FileChooserType.Create, "Enter/Select file name")
      if fnames.length == 1 then saveFile(fnames(0))

    /** Writes the text to `name`. On an error the text stays changed. */
    private def saveFile(name: String): Unit =
      try
        Files.writeString(Paths.get(name), textBuffer.text)
        isChanged = false
        fileName = name
      catch case e: java.io.IOException => println(e.getMessage)

    def callbackMenuHelpAbout(): Unit = Dialog.message("Sample Text Editor")

  def main(args: Array[String]): Unit =
    val myapp = EditorApp()
    myapp.buildGui()
    myapp.win.show()
    App.run()
