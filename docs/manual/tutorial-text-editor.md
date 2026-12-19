# A text editor

FLTK's text widgets separate the text from the widget that shows it:

- a [`TextBuffer`](api:TextBuffer) (`Fl_Text_Buffer`) holds the text, the selection, undo and the
  change callbacks;
- a [`TextDisplay`](api:TextDisplay) (`Fl_Text_Display`) shows a buffer, read-only;
- a [`TextEditor`](api:TextEditor) (`Fl_Text_Editor`) shows a buffer and edits it.

Both widgets share the [`DisplayExt`](api:DisplayExt) API, which is fltk-rs's `DisplayExt`. This
chapter follows fltk-rs's `editor` example, ported in
[rs/Editor.scala](../../examples/upstream/src/main/scala/rs/Editor.scala). Run it with
`sbt "upstream/run rs/editor"`.

![rs/editor](../screenshots/rs_editor.png)

## Buffer and editor

```scala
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
  val menu = SysMenuBar()
  initMenu(menu)
  val ed = TextEditor()
  ed.setBuffer(buf)
  ed.linenumberWidth = 40
  ed.textFont = Font.Courier
  ed.when = CallbackTrigger.Changed
  ed.setCallback(_ => State.saved = false)
  // ...
  w.resizable(col)
```

- `TextBuffer()` creates a buffer **you own**.
- [`setBuffer`](api:DisplayExt.setBuffer) attaches it to the editor. A display does not own its buffer.
- [`linenumberWidth`](api:DisplayExt.linenumberWidth) turns on the line-number column.
  [`textFont`](api:DisplayExt.textFont), [`textSize`](api:DisplayExt.textSize) and
  [`textColor`](api:DisplayExt.textColor) style the text.
- With `CallbackTrigger.Changed`, the editor's callback runs on every edit. The example uses it to mark
  the file as unsaved.
- The `SysMenuBar` and its callbacks are in [Menus](tutorial-menus.md).

## Working with the text

Positions in a buffer are **byte offsets into the UTF-8 text**, not character indices. The most used
calls on [`TextBuffer`](api:TextBuffer):

| Call | What it does |
|---|---|
| `text` / `text = s` | the whole text |
| `append(s)`, `insert(pos, s)`, `remove(start, end)`, `replace(start, end, s)` | edit |
| `textRange(start, end)` | part of the text, `Option[String]` |
| `length` | length in bytes |
| `lineStart(pos)`, `lineEnd(pos)`, `wordStart(pos)`, `wordEnd(pos)`, `countLines(start, end)` | navigation |
| `select(start, end)`, `selectionText`, `selectionPosition`, `removeSelection()` | the selection |
| `searchForward(start, s)`, `searchBackward(start, s)` | search, `Option[Int]` |
| `undo()`, `redo()`, `canUndo` | undo |
| `loadFile(path)`, `saveFile(path)` | file I/O |

The editor itself has the clipboard and key commands: [`cut()`](api:TextEditor.cut),
[`copy()`](api:TextEditor.copy), [`paste()`](api:TextEditor.paste) and
[`undo()`](api:TextEditor.undo). These are FLTK's `kf_*` key functions. The menu callback in the
example calls them:

```scala
case "&Edit/Cu&t\t"   => ed.cut()
case "&Edit/&Copy\t"  => ed.copy()
case "&Edit/&Paste\t" => ed.paste()
```

The *Open* item reads a file chosen in a [`NativeFileChooser`](tutorial-dialogs.md#choosing-files) and
puts it in the buffer:

```scala
case "&File/&Open...\t" =>
  nfcGetFile(FileDialogType.BrowseFile).foreach { c =>
    val text = try Some(Files.readString(c)) catch case _: java.io.IOException => None
    text.foreach { t =>
      State.buf.text = t
      State.saved = false
      State.currentFile = c
    }
  }
```

## Reacting to changes

[`addModifyCallback`](api:TextBuffer.addModifyCallback) runs a function after every change:
`(pos, inserted, deleted, restyled, deletedText)`. It returns a
[`Registration`](api:TextBuffer.Registration) with a `remove()`. fltk-rs's `format_text` keeps a style
buffer in step with the text this way
([rs/FormatText.scala](../../examples/upstream/src/main/scala/rs/FormatText.scala)):

```scala
textEditor.buffer.get.addModifyCallback { (pos, insItems, delItems, _, _) =>
```

fltk-rs's own `remove_modify_callback` can never remove anything
([Findings §6.2](../FINDINGS.md#62-rusts-remove_modify_callback-can-never-remove-anything-fltk-rs-bug)).
Here the callback lives in a registry under an integer id, and `remove()` really removes it.

Modify callbacks also run when the selection changes, with `inserted` and `deleted` both 0 and only
`restyled` set. A "modified" flag should test `inserted != 0 || deleted != 0`, as FLTK's own editor
tutorial does
([Findings 6.5](../FINDINGS.md#65-modify-callbacks-also-fire-when-the-selection-changes-fltk-behaviour-med)).

## Colours: the style buffer

To colour text, use a second buffer, the *style buffer*, with one byte per byte of text. `'A'` selects
the first entry of a style table, `'B'` the second, and so on. From FLTK's
`textdisplay-with-colors`, through MoonFLTK
([moonfltk/TextdisplayWithColors.scala](../../examples/upstream/src/main/scala/moonfltk/TextdisplayWithColors.scala)):

```scala
private val stable = List(
  // FONT COLOR      FONT FACE     FONT SIZE
  StyleTableEntry(Color.Red, Font.Courier, 18),        // A - Red
  StyleTableEntry(Color.DarkYellow, Font.Courier, 18), // B - Yellow
  StyleTableEntry(Color.DarkGreen, Font.Courier, 18),  // C - Green
  StyleTableEntry(Color.Blue, Font.Courier, 18)        // D - Blue
)

val win = Window(640, 480, "Simple Text Display With Colors")
val disp = TextDisplay(20, 20, 640 - 40, 480 - 40)

val tbuff = TextBuffer() // text buffer
val sbuff = TextBuffer() // style buffer
disp.setBuffer(tbuff)
disp.setHighlightData(sbuff, stable)

// Text
tbuff.text = "Red Line 1\nYel Line 2\nGrn Line 3\nBlu Line 4\n" +
  "Red Line 5\nYel Line 6\nGrn Line 7\nBlu Line 8\n"
// Style for text
sbuff.text = "AAAAAAAAAA\nBBBBBBBBBB\nCCCCCCCCCC\nDDDDDDDDDD\n" +
  "AAAAAAAAAA\nBBBBBBBBBB\nCCCCCCCCCC\nDDDDDDDDDD\n"
```

![moonfltk/textdisplay_with_colors](../screenshots/moonfltk_textdisplay_with_colors.png)

A [`StyleTableEntry`](api:StyleTableEntry) has a colour, a font, a size, an optional
[`TextAttr`](api:TextAttr) (underline, background colour, grammar or spelling marks) and a background
colour. cfltk allocates a new style table on every `set_highlight_data` call and never frees the old
one ([Findings §6.1](../FINDINGS.md#61-set_highlight_data-leaks-a-style-table-per-call-cfltk-bug)).
[`setHighlightData`](api:DisplayExt.setHighlightData) therefore skips the call when the buffer and
entries haven't changed. Still, don't call it on every keystroke with new entries.

For colours that follow the edits, see FLTK's `texteditor-with-dynamic-colors`
([fltkexamples/TexteditorWithDynamicColors.scala](../../examples/upstream/src/main/scala/fltkexamples/TexteditorWithDynamicColors.scala)).
It restyles in a modify callback.

## Wrapping, cursor and scrolling

- [`wrapMode(mode, margin)`](api:DisplayExt.wrapMode) sets the wrapping, with a [`WrapMode`](api:WrapMode):
  `None`, `AtColumn`, `AtPixel` or `AtBounds`.
- [`insertPosition`](api:DisplayExt.insertPosition) is the cursor position, and
  [`showInsertPosition()`](api:DisplayExt.showInsertPosition) scrolls to it.
- [`cursorStyle`](api:DisplayExt.cursorStyle) and [`cursorColor`](api:DisplayExt.cursorColor) set the
  cursor's look.
- [`scroll(topLine, hOffset)`](api:DisplayExt.scroll) scrolls the view.

## Who frees the buffer?

This is where text widgets bite in every binding:

- **A display uses its buffer until it is deleted, even in its destructor**
  ([Findings §6.3](../FINDINGS.md#63-a-text-display-uses-its-buffer-in-its-destructor-fltk-behaviour)).
  So a buffer must outlive every display that shows it.
- Here, [`TextBuffer.close()`](api:TextBuffer.close) **throws** while a live display still uses the buffer.
  You get an exception instead of a use-after-free.
- Deleting a window from inside a callback is **deferred** until the callback returns
  ([Findings §8.7](../FINDINGS.md#87-delete-inside-a-callback-is-deferred-so-shared-resources-cant-be-released-right-away-binding-pitfall)),
  so the editor still exists right after `delete()`. Detach first, then delete, then close:
  `editor.setBuffer(None)`, then `win.delete()`, then `buf.close()`.
- A buffer you never close lives until the program exits. The fltk-rs examples do that, and it's fine
  for a buffer that lives as long as the app.
- Buffers the widget created itself, such as `SimpleTerminal`'s, are *borrowed*: `close()` does
  nothing for them.

[Ownership and deletion](concepts-ownership.md) has the general rules.

## In the fp layer

The fp version of the editor,
[examples/fp/src/main/scala/rs/Editor.scala](../../examples/fp/src/main/scala/rs/Editor.scala), keeps
the buffer as a `Resource`, so it is closed after the editor is released.
[fp and core side by side](../FP-VS-CORE.md) compares the two versions.
