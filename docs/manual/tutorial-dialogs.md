# Dialogs

FLTK has ready-made modal dialogs (`fl_ask.H`): messages, yes/no questions, text prompts, and colour and
file choosers. In `fltk-core` the common ones are in the [`Dialog`](api:Dialog) object, which
corresponds to fltk-rs's `fltk::dialog`. The file choosers are the classes
[`NativeFileChooser`](api:NativeFileChooser) and [`FileChooser`](api:FileChooser).

## How a modal dialog runs

Each dialog call **runs a nested event loop** and returns when the user answers. While it is open:

- the rest of the UI keeps redrawing;
- timers and other callbacks keep running, and they can re-enter your code;
- work queued from other threads with `App.execute` keeps running.

Like everything in core, dialogs must be called on the GUI thread. A callback is the usual place.

## Messages and questions

FLTK's `test/message.cxx` shows them one after another
([fltktest/Message.scala](../../examples/upstream/src/main/scala/fltktest/Message.scala)):

```scala
Dialog.message(s"Spelling check sucessful, ${1002} errors found with ${g(100 * (15 / 77.0))}% confidence")

Dialog.alert("Quantum fluctuations in the space-time continuum detected,\n" +
  s"you have ${g(10.0)} seconds to comply.\n\n" + /* ... */ "")

printf(s"fl_choice returned ${Dialog.choice("Do you really want to continue?", "No", "Yes")}")

printf(s"fl_choice returned ${Dialog.choice("Choose one of the following:", "choice0", "choice1", "choice2")}")

var r = Dialog.input("Please enter a string for 'testing':", "this is the default value")
printf(s"fl_input returned \"${r.getOrElse("NULL")}\"")

r = Dialog.password("Enter somebody's password:", "")
printf(s"fl_password returned \"${r.getOrElse("NULL")}\"")
```

(`g` and `printf` are small helpers in the example. The real `alert` text is longer.)

| Call | FLTK | Returns |
|---|---|---|
| [`Dialog.message(text)`](api:Dialog.message) | `fl_message` | `Unit` |
| [`Dialog.alert(text)`](api:Dialog.alert) | `fl_alert` | `Unit` |
| [`Dialog.choice(text, b0, b1, b2 = "")`](api:Dialog.choice) | `fl_choice` | the index of the button clicked |
| [`Dialog.choice2(...)`](api:Dialog.choice2) | `fl_choice_n` | `Some(index)`, or `None` if the dialog was closed |
| [`Dialog.input(text, default)`](api:Dialog.input) | `fl_input` | `Some(text)`, or `None` if cancelled |
| [`Dialog.password(text, default)`](api:Dialog.password) | `fl_password` | `Some(text)`, or `None` if cancelled |

Details that trip people up:

- **Button order.** `choice`'s buttons are laid out **right to left**: `button0` is the rightmost.
  `button1` is the default, so Enter picks it. An empty `button2` isn't shown.
- **Closing the dialog** with Esc or the close button counts as button 0 for `choice`. Use `choice2` to
  tell the two apart.
- **No `%` escaping needed.** FLTK formats dialog texts printf-style, but cfltk passes them through
  `"%s"`, so the text is shown as is
  ([Findings §2.5](../FINDINGS.md#25--in-dialog-messages-fltk-behaviour)).
- **Position.** Without coordinates, dialogs open under the mouse (FLTK's "hotspot") or centered.
  [`Dialog.hotspot`](api:Dialog.hotspot) switches between the two. Every call also has an
  `(x, y, ...)` variant.

The plain example confirms quitting like this
([Plain.scala](../../examples/plain/src/main/scala/Plain.scala)):

```scala
quit.setCallback { _ =>
  if Dialog.choice("Really quit?", "No", "Yes") == 1 then win.hide()
}
```

### Customising the dialogs

- [`messageTitle(t)`](api:Dialog.messageTitle) sets the title of the *next* dialog only.
  [`messageTitleDefault(t)`](api:Dialog.messageTitleDefault) sets it for all of them.
- [`setFont(font, size)`](api:Dialog.setFont) sets the message text's font.
- [`messageIcon`](api:Dialog.messageIcon) is the icon box, and
  [`messageIconLabel`](api:Dialog.messageIconLabel) changes its text for the next dialog.
- `yesLabel`, `noLabel`, `okLabel`, `cancelLabel` and `closeLabel` translate the standard buttons.
- [`Dialog.beep()`](api:Dialog.beep) plays the system alert sound.

## Choosing a colour

[`Dialog.colorChooser(title, mode, (r, g, b))`](api:Dialog.colorChooser) opens FLTK's colour chooser.
It returns `Some((r, g, b))`, or `None` if cancelled. [`Dialog.showColormap(old)`](api:Dialog.showColormap)
shows the 256-colour palette. From FLTK's `test/color_chooser.cxx`
([fltktest/ColorChooser.scala](../../examples/upstream/src/main/scala/fltktest/ColorChooser.scala)):

```scala
c = Dialog.showColormap(c) // c: a var holding the current colour
// ...
Dialog.colorChooser("New color:", ColorMode.Hsv, c.toRgb) match
```

## Choosing files

[`NativeFileChooser`](api:NativeFileChooser) uses the operating system's dialog (an `NSOpenPanel` on
macOS). It is `AutoCloseable`. Create it, set it up, call `show()` (a nested loop), read the result,
and close it. From fltk-rs's `editor`
([rs/Editor.scala](../../examples/upstream/src/main/scala/rs/Editor.scala)):

```scala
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
```

- [`FileDialogType`](api:FileDialogType) selects what to pick: `BrowseFile`, `BrowseSaveFile`,
  directories, or several files.
- `show()` returns `Picked` or `Cancelled`. It **throws** `IllegalStateException` with FLTK's message
  if the dialog couldn't be shown.
- [`filename`](api:NativeFileChooser.filename) is the first picked path.
  [`filenames`](api:NativeFileChooser.filenames) holds all of them.

[`FileChooser`](api:FileChooser) is FLTK's own chooser window, drawn by FLTK. Its `show()` returns at
once; [`showAndWait()`](api:FileChooser.showAndWait) waits and returns the picked paths. FLTK keeps
pointers to some of its strings (title, labels), so the class copies them and frees them in `close()`
([Findings §2.2](../FINDINGS.md#22-setters-that-keep-pointers-browsercolumn_widths-file_browserfilter-file_chooser-strings-fl_add_symbol-names-fltk-behaviour)).

> [!NOTE]
> The examples in this repo never open real file dialogs during the smoke tests. Their self-tests
> check the dialog setup and answer modal dialogs from a timer. The safety rules for running examples
> on a real desktop forbid writing files outside a temporary directory.

## Your own dialog window

A dialog is just a window. To make it modal, call [`makeModal(true)`](api:WindowExt.makeModal), then run a
nested event loop until it is hidden. fltk-rs's `custom_popup` builds a popup menu this way, from a
borderless modal window full of buttons. Each button stores its label and hides the window
([rs/CustomPopup.scala](../../examples/upstream/src/main/scala/rs/CustomPopup.scala)):

```scala
val win: Window   = Window().withSize(120, choices.length * 25)
private val pack  = Pack().sizeOfParent()
// ...
win.border = false
win.makeModal(true)
win.end()
// ... one button per choice: its callback sets `value` and calls win.hide() ...

def popup(x: Int, y: Int): String =
  win.show()
  win.setPos(x, y)
  win.redraw()
  while win.shown do App.waitFor(1e6) // a nested event loop, like Rust's app::wait()
  value
```

[`App.waitFor(seconds)`](api:App.waitFor) runs one turn of the event loop and waits at most that long.
`Window(w, h, title)` (three arguments) always creates a **top-level** window, even inside another
window's `begin()`/`end()`. A dialog created that way is never embedded by accident
([Findings §13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation)).

## In the fp layer

Dialogs are cancelable `IO`s on [`Gui`](api:effect.Gui). The demo asks before quitting
([Demo.scala](../../examples/demo/src/main/scala/Demo.scala)):

```scala
val quitConfirmed: IO[Unit] =
  ui.win.closeRequests
    .evalFilter(_ => gui.choice("Quit the demo?", "No", "Yes").map(_ == 1))
    .head
    .compile
    .drain
```

While the dialog is open, the rest of the app (timers, rendering) keeps running.
