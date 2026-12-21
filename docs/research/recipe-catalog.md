<!--
Research notes, written by an AI agent on 2026-12-18. Nothing here was run: no GUI program, no sbt.
Sources read (web pages, read as data; nothing downloaded or built):
- 7GUIs tasks: https://eugenkiss.github.io/7guis/tasks/
- go-fltk 7GUIs: https://github.com/pwiecz/go-fltk/tree/main/examples/7GUIs
- TkDocs tutorial: https://tkdocs.com/tutorial/ (and its "first real example" page)
- React tic-tac-toe tutorial: https://react.dev/learn/tutorial-tic-tac-toe
- Elm guide: https://guide.elm-lang.org/ (architecture: buttons, text fields, forms)
- Qt Widgets examples and tutorials: https://doc.qt.io/qt-6/examples-widgets.html, https://doc.qt.io/qt-6/widget-tutorials.html
- gtk-rs book: https://gtk-rs.org/gtk4-rs/stable/latest/book/ (chapter list from its SUMMARY.md)
- iced examples: https://github.com/iced-rs/iced/tree/master/examples
- Dear ImGui demo: https://github.com/ocornut/imgui/blob/master/imgui_demo.cpp ("Examples" menu)
- fltk-rs book: https://fltk-rs.github.io/fltk-book/ (chapter list, "State Management")
- fltk-rs examples and demos: https://github.com/fltk-rs/fltk-rs/tree/master/fltk/examples, https://github.com/fltk-rs/demos
- Greg Ercolano's FLTK cheat page: https://www.seriss.com/people/erco/fltk/
- Rosetta Code GUI category: https://rosettacode.org/wiki/Category:GUI
- This repo: docs/manual/*.md, docs/EXAMPLES.md, docs/PENDING-EXAMPLES.md, modules/fltk-core,
  modules/fltk-effect, and the pinned FLTK/cfltk sources under native/fltk-sys-1.5.24 (from native/fetch.sh).
Every fltk-core / fltk-effect name below was found with grep in modules/. Behaviour claims that were
not checked against a source or a test say "unchecked".
-->

# Recipe and tutorial catalogue

Date: 2026-12-18.

This is a plan for the manual's recipes and tutorials. It borrows the usual exercises from other GUI
toolkits' teaching material, and maps each one to this library's API. Nothing here was written as
manual text yet when this was written. Each recipe will become a small compiled program with its
screenshot (see the round 2 plan in [README.md](README.md)).

> **Status (2026-12-21):** 36 core recipes and 4 fp ones are complete programs (24 added on 2026-12-20, the rest on 2026-12-21; see the index at
> the top of [recipes.md](../manual/recipes.md)); the tables below were not updated row by row.
> **Status (2026-12-19):** started. The maximized window, settings form and calculator recipes (plus
> a click counter) are complete programs in `examples/learn/src/main/scala/recipes`, copied by
> [recipes.md](../manual/recipes.md) ("Complete small programs"). T1 is written: tic-tac-toe in 7
> steps (see T1). `Shortcut.Command` and `App.option` exist now (section 3). Line numbers into
> `modules/` are as of commit 743982f.

Key to the tables:

- **API**: the fltk-core (or fltk-effect) names the recipe uses. All were grepped in `modules/`.
- **In recipes.md**: *yes* if [recipes.md](../manual/recipes.md) already answers it, *tutorial* if
  only a tutorial chapter covers it, *example* if only a ported example shows it, *no* otherwise.
- **Shot**: whether the recipe needs a screenshot. *Desktop* means the result depends on the screen
  (size, position, other windows), so a screenshot of the window alone doesn't show it; test it with a
  getter instead (for example `maximizeActive`).
- **Idea from**: where the question comes from. "ours" means one of our ported examples.

## 1. Recipes

### 1.1 Windows

| I want... | Short answer | API | In recipes.md | Shot | Idea from |
|---|---|---|---|---|---|
| a window with a button that does something | Create the window, the button, `end()`, `show()`, then run the loop. | `Window(...)`, `Button(...)`, `setCallback`, `end`, `show`, `App.run` | yes | yes | [TkDocs first example](https://tkdocs.com/tutorial/firstexample.html), fltk-rs `hello_button` |
| a maximized window (**done**: `recipes.MaximizedWindow`) | Make it resizable, show it, then maximize. FLTK ignores `maximize()` before `show()` or on a window that can't be resized ([`Fl_Window.cxx:1017`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/src/Fl_Window.cxx#L1017)). `unMaximize()` undoes it. Unchecked on macOS: whether it must wait for the window to be mapped (`waitForExpose()`). | `resizable`, `show`, `maximize`, `maximizeActive`, `unMaximize`, `waitForExpose` | yes | desktop | user; [Rosetta "Window management"](https://rosettacode.org/wiki/Window_management) |
| a full-screen window | `fullscreen(true)`; Esc does not leave it unless you handle it. | `fullscreen`, `fullscreenActive` | no | desktop | [ImGui "Fullscreen window"](https://github.com/ocornut/imgui/blob/master/imgui_demo.cpp) |
| a window centred on the screen | `centerScreen()` before `show()`. | `centerScreen` | no | desktop | common |
| a minimum / maximum size, or a fixed size | `sizeRange(minW, minH, maxW, maxH)`; equal min and max means fixed. | `sizeRange` | no | no | [ImGui "Constrained-resizing window"](https://github.com/ocornut/imgui/blob/master/imgui_demo.cpp) |
| the contents to follow the window when resized | Give the window a resizable child. | `resizable` | tutorial | yes (two sizes) | [TkDocs grid chapter](https://tkdocs.com/tutorial/grid.html), ours `fltktest/resize_example*` |
| to change the title while running | A window's label is its title. | `label_=` | no | no | [ImGui "Manipulating window titles"](https://github.com/ocornut/imgui/blob/master/imgui_demo.cpp) |
| a splash screen | A borderless window, hidden by a timeout, then show the main window. | `border_=`, `centerScreen`, `App.addTimeout`, `hide` | no | yes | common |
| a window icon | Set an RGB image as icon (FLTK copies it). | `setIcon` | yes (in the SVG recipe) | no | ours `rs/hello_svg` |
| a semi-transparent window | `opacity = 200` (0 to 255). | `opacity_=` | no | desktop | common |
| a window that isn't a rectangle | Set a shape image. | `shape_=` | example | yes | ours `fltkexamples/shapedwindow` |
| a second window | Create another top-level `Window(w, h, title)` and show it. | `Window(w, h, title)`, `show`, `Windows.all` | example | yes | [iced `multi_window`](https://github.com/iced-rs/iced/tree/master/examples/multi_window), ours `fltktest/twowin` |
| to minimize a window from code | `iconize()`. | `iconize` | example | desktop | ours `fltktest/iconize` |
| to know the screens and their usable area | `Screen.count`, `Screen.workArea(n)`; put a window on screen `n`. | `Screen.count`, `Screen.workArea`, `screenNum_=` | example | no | ours `rs/screens_info`, [Rosetta "GUI/Maximum window dimensions"](https://rosettacode.org/wiki/GUI/Maximum_window_dimensions) |
| a busy (wait) cursor | Set it on the window, restore `Cursor.Default` after. | `setCursor`, `Cursor.Wait`, `Cursor.Default` | example | no | ours `fltktest/cursor` |
| to ask before closing | Set the window callback; check `App.event == Event.Close`. Ask with `Dialog.choice2(...).contains(0)`: with `Dialog.choice`, Esc counts as button 0 ("Yes"). | `setCallback`, `App.event`, `Event.Close`, `Dialog.choice2`, `App.quit` | yes | no | ours `rs/editor` |
| a tool window that floats above its owner | Not available: FLTK's `set_non_modal()` has no cfltk function. | gap (section 3) | no | – | [TkDocs windows chapter](https://tkdocs.com/tutorial/windows.html) |

### 1.2 Buttons

| I want... | Short answer | API | In recipes.md | Shot | Idea from |
|---|---|---|---|---|---|
| a button, explained line by line | The beginner version of the first recipe: what `(x, y, w, h, label)` means, why `end()`, what a callback gets. | `Button`, `setCallback`, `label_=` | partly (no explanation) | yes | user; [Qt "Widgets Tutorial"](https://doc.qt.io/qt-6/widget-tutorials.html) |
| a default button that Enter presses | `ReturnButton`: it draws the return symbol and takes Enter. | `ReturnButton` | no | yes | [TkDocs dialogs](https://tkdocs.com/tutorial/windows.html), Qt dialogs |
| Esc to press "Cancel" | Give the button an Escape shortcut. FLTK only closes the window on Esc when no widget or handler took the key ([`Fl.cxx:1567-1571`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/src/Fl.cxx#L1567-L1571)). | `shortcut_=`, `Shortcut.key`, `Key.Escape` | no | no | common |
| a keyboard shortcut on a button (Alt-S, `&Save`) | `&` in the label underlines the letter; or set `shortcut`. | `label_=`, `shortcut_=`, `Shortcut.Alt`, `Key.fromChar` | no | yes | [Tk underline option](https://tkdocs.com/tutorial/widgets.html) |
| to disable a button until a form is valid | `deactivate()` / `activate()`, or `active = ok`. | `activate`, `deactivate`, `active_=` | no | yes (greyed) | [7GUIs flight booker](https://eugenkiss.github.io/7guis/tasks/) |
| a toggle (on/off) button | `ToggleButton`; read `value`. | `ToggleButton`, `value`, `isToggled` | example | yes | ours `go/toggle` |
| a check box | `CheckButton`; `checked` / `checked_=`. | `CheckButton`, `checked`, `checked_=` | no | yes | [TkDocs basic widgets](https://tkdocs.com/tutorial/widgets.html), [iced `checkbox`](https://github.com/iced-rs/iced/tree/master/examples/checkbox) |
| radio buttons (one of several) | `RadioRoundButton`s in their own `Group`; FLTK unsets the others. | `RadioRoundButton`, `Group`, `value` | no | yes | TkDocs basic widgets |
| a button that repeats while held | `RepeatButton`. | `RepeatButton` | example | no | ours `fltktest/buttons` |
| a button with an icon | Set an image and align it next to the text. | `image_=`, `align_=`, `Align.ImageNextToText` | example | yes | ours `fltkexamples/howto_text_over_image_button` |
| a coloured / flat / rounded button | Box type, colours, down box. | `box_=`, `BoxType.RFlatBox`, `color_=`, `selectionColor_=`, `labelColor_=`, `downBox_=` | example | yes | ours `rs/calculator2`, `rs/frames` |
| a tooltip | Set `tooltip`; global delays on `Tooltip`. | `tooltip_=`, `Tooltip.delay_=` | no | no (hover) | [Erco "Slider+Tooltip"](https://www.seriss.com/people/erco/fltk/) |

### 1.3 Input and forms

| I want... | Short answer | API | In recipes.md | Shot | Idea from |
|---|---|---|---|---|---|
| a text field I can read and set | `Input`; `value` and `value_=`. | `Input`, `value`, `value_=` | no | yes | [Elm "Text Fields"](https://guide.elm-lang.org/architecture/text_fields.html) |
| to react on every keystroke, or only on Enter | `when = CallbackTrigger.Changed` or `CallbackTrigger.EnterKey`. | `when_=`, `CallbackTrigger.*` | partly (editor uses `Changed`) | no | [7GUIs temperature](https://eugenkiss.github.io/7guis/tasks/) |
| a password field | `SecretInput`. | `SecretInput` | no | yes | [Elm "Forms"](https://guide.elm-lang.org/architecture/forms.html) |
| numbers only | `IntInput` / `FloatInput` (FLTK refuses other keys). | `IntInput`, `FloatInput` | no | no | TkDocs "validation" |
| a maximum length | `maximumSize = 20`. | `maximumSize_=` | no | no | Qt "Line Edits" |
| a read-only field | `Output`, or `readonly = true`. | `Output`, `readonly_=` | example | yes | ours `fltktest/output` |
| several lines of text | `MultilineInput` (or a `TextEditor` for real editing). | `MultilineInput`, `wrap_=` | no | yes | TkDocs "Text" |
| to show the field is invalid | Red background or text colour, and a message frame. | `color_=`, `textColor_=`, `redraw` | no | yes | [7GUIs flight booker](https://eugenkiss.github.io/7guis/tasks/), [Elm "Forms"](https://guide.elm-lang.org/architecture/forms.html) |
| grey hint text in an empty field ("placeholder") | FLTK has none. Draw it in a draw hook when the value is empty. | gap (section 3); `draw`, `Draw.drawText` | no | yes | Qt `QLineEdit::placeholderText` |
| a drop-down list | `Choice`; `add` items, read `value` (index) or `choice` (text). | `Choice`, `add`, `addChoice`, `value`, `choice` | example | yes | [iced `pick_list`](https://github.com/iced-rs/iced/tree/master/examples/pick_list), ours `go/choice` |
| an editable combo box | `InputChoice`. | `InputChoice`, `add`, `value` | example | yes | [iced `combo_box`](https://github.com/iced-rs/iced/tree/master/examples/combo_box), ours `fltktest/input_choice` |
| a number with up/down arrows | `Spinner` with `setRange`, `step_=`. | `Spinner`, `setRange`, `step_=`, `value` | no | yes | TkDocs "spinbox" |
| a slider that shows its value | `HorValueSlider` with `setBounds`/`minimum_=`/`maximum_=`. | `HorValueSlider`, `minimum_=`, `maximum_=`, `step` | example | yes | [Erco "Slider+Input"](https://www.seriss.com/people/erco/fltk/), [iced `slider`](https://github.com/iced-rs/iced/tree/master/examples/slider) |
| a login form | Grid or Flex with labels, `Input`, `SecretInput`, two buttons. | `Grid`, `setWidget`, `Input`, `SecretInput`, `ReturnButton` | yes (grid excerpt) | yes | ours `fltktest/grid_login`, `fltktest/flex_login` |
| a form with Save / Reset / Defaults / Back (**done**: `recipes.SettingsForm`) | One `Model` case class; `load(model)` fills the widgets, `read()` builds a model. Save validates then stores; Reset reloads the last saved model; Defaults loads `Model.default`; Back asks if dirty. | `Input`, `CheckButton`, `Choice`, `changed`, `clearChanged`, `Dialog.choice`, `Wizard.prev` | yes | yes | user; Qt 5 "Config Dialog" example, [gtk-rs book "Settings"](https://gtk-rs.org/gtk4-rs/stable/latest/book/settings.html) |
| to know if the user changed anything | Each widget's `changed` flag; clear it after saving. | `changed`, `clearChanged` | no | no | common |
| to keep settings between runs | `Preferences` (writes on close). | `Preferences.fromPath`, `newGroup`, `setString`, `getInt` | yes | no | [gtk-rs book "Saving Window State"](https://gtk-rs.org/gtk4-rs/stable/latest/book/saving_window_state.html) |
| a date field | No date widget in FLTK: validate an `Input` with `java.time`, or build a calendar (composite). | `Input`, `WidgetWrapper` | example (flight booker) | yes | [7GUIs flight booker](https://eugenkiss.github.io/7guis/tasks/), [fltk-rs/demos `calendar`](https://github.com/fltk-rs/demos) |
| a feet-to-metres (unit) converter | `FloatInput`, a button and an `Output`; Enter also converts. | `FloatInput`, `ReturnButton`, `Output`, `takeFocus` | no | yes | [TkDocs first example](https://tkdocs.com/tutorial/firstexample.html) |

### 1.4 Layout

| I want... | Short answer | API | In recipes.md | Shot | Idea from |
|---|---|---|---|---|---|
| widgets placed relative to each other | Builder methods. | `withSize`, `withLabel`, `belowOf`, `rightOf`, `centerOfParent` | yes | yes | fltk-rs |
| a column that fills the window | `Flex.defaultFill().column()`, `fixed` for fixed rows. | `Flex`, `column`, `row`, `fixed` | yes | yes | ours `rs/flex` |
| a grid | `Grid.setLayout`, `setWidget`. | `Grid`, `setLayout`, `setWidget`, `setRowGap` | yes | yes | ours `fltktest/grid_login` |
| a form whose input column stretches | Grid column weights: labels weight 0, inputs weight 1. | `setColWeight`, `setColWidth`, `setMargin`, `setGap` | no | yes (two sizes) | [TkDocs grid chapter](https://tkdocs.com/tutorial/grid.html) |
| tabs | `Tabs` with one group per tab. | `Tabs`, `value` | yes | yes | TkDocs "notebook" |
| a draggable splitter between panes | `Tile` with two children. | `Tile` | example | yes | TkDocs "paned window", [iced `pane_grid`](https://github.com/iced-rs/iced/tree/master/examples/pane_grid), ours `rs/tile` |
| a scrolling area | `Scroll` larger content; `scrollTo`. | `Scroll`, `scrollTo`, `scrollType_=` | example | yes | [iced `scrollable`](https://github.com/iced-rs/iced/tree/master/examples/scrollable), ours `fltktest/scroll` |
| a toolbar | A horizontal `Pack` (or `Flex` row) of small image buttons. | `Pack`, `packType_=`, `PackType.Horizontal`, `spacing_=` | no | yes | [Erco "A Toolbar Widget with Fl_Pack"](https://www.seriss.com/people/erco/fltk/) |
| a status bar | `Flex` column: content, then a `Frame` with `fixed(frame, 24)`. | `Flex`, `fixed`, `Frame`, `align_=` | no | yes | Qt main window examples |
| pages with Next / Back | `Wizard` with one group per page. | `Wizard`, `next`, `prev`, `value` | example | yes | ours `fltktest/wizard`, `rs/wizard` |

### 1.5 Menus

| I want... | Short answer | API | In recipes.md | Shot | Idea from |
|---|---|---|---|---|---|
| a menu bar with shortcuts | `add("&File/&Open", shortcut)(cb)`. | `MenuBar`, `SysMenuBar`, `add`, `Shortcut.Ctrl`, `Key.fromChar` | yes | yes | ours `rs/editor` |
| Cmd-key shortcuts on macOS | Use `Shortcut.Command` (Cmd on macOS, Ctrl elsewhere; commit 040bdc2). | `Shortcut.Command` | no | no | TkDocs "platform menus" |
| a right-click menu | `MenuButton` with `MenuButtonType.Popup3`. | `MenuButton`, `withType`, `addChoice`, `choice` | yes | yes | [Erco "Right-Click Context Menu"](https://www.seriss.com/people/erco/fltk/) |
| a check or radio menu item | `MenuFlag.Toggle` / `MenuFlag.Radio`; read the item's `value`. | `add`, `MenuFlag.Toggle`, `MenuFlag.Radio`, `at`, `MenuItem.value` | no | yes | [Erco "Toggling menu items"](https://www.seriss.com/people/erco/fltk/) |
| to grey out a menu item | `at(idx).get.deactivate()`. | `at`, `MenuItem.activate`, `MenuItem.deactivate` | no | yes | common |
| an "Open Recent" submenu | Clear the submenu, then add the paths again. Escape `/` and `&` in paths. | `clearSubmenu`, `findIndex`, `add`, `Labels.escape` | no | yes | [Erco "Dynamic Open Recent submenu"](https://www.seriss.com/people/erco/fltk/) |
| an About item in the macOS app menu | `MacAppMenu.setAboutCallback`. | `MacAppMenu.setAboutCallback`, `MacAppMenu.setAbout` | no | no | TkDocs "platform menus" |

### 1.6 Dialogs

| I want... | Short answer | API | In recipes.md | Shot | Idea from |
|---|---|---|---|---|---|
| a message, a question, a text prompt | `Dialog.message`, `choice`, `input`, `password`. | `Dialog.*` | yes | yes | TkDocs dialogs |
| to set the dialogs' title | `Dialog.messageTitle` (next dialog) or `messageTitleDefault`. | `Dialog.messageTitle`, `Dialog.messageTitleDefault` | no | yes | common |
| to pick a file | `NativeFileChooser`, closed after use. | `NativeFileChooser`, `show`, `filename`, `close` | yes | no (native) | ours `rs/editor` |
| to pick a colour | `Dialog.colorChooser` returns `Option[(r, g, b)]`. | `Dialog.colorChooser`, `Color.rgb` | tutorial | yes | TkDocs "colors" |
| my own modal dialog | A window with `makeModal(true)`, then a nested loop until hidden. | `makeModal`, `shown`, `App.waitFor`, `hide` | tutorial | yes | ours `rs/custom_popup` |
| an About box | Own dialog with an image and a `HelpView` for formatted text, or `Dialog.message`. | `HelpView`, `value_=`, `Frame`, `image_=` | no | yes | Qt main-window "Application" example |
| a "toast" that fades out | A borderless window near the corner, hidden by a timeout. | `border_=`, `App.addTimeout`, `opacity_=`, `hide` | no | yes | [iced `toast`](https://github.com/iced-rs/iced/tree/master/examples/toast) |

### 1.7 Lists, tables and trees

| I want... | Short answer | API | In recipes.md | Shot | Idea from |
|---|---|---|---|---|---|
| a list to pick one line from | `HoldBrowser`; lines start at 1. | `HoldBrowser`, `add`, `value`, `text` | yes | yes | ours `fltkexamples/browser_simple` |
| several selected lines | `MultiBrowser`; `selectedItems`. | `MultiBrowser`, `selectedItems` | no | yes | TkDocs "listbox" |
| a list with columns | Tab-separated lines plus `columnWidths`. | `columnWidths_=`, `columnChar_=`, `formatChar_=` | no | yes | [Erco "Fl_Browser with Columns"](https://www.seriss.com/people/erco/fltk/) |
| a to-do list with check boxes | `CheckBrowser`; `add(text, checked)`, `nchecked`. Unchecking one item has no cfltk call ([gotchas](../manual/gotchas.md#missing-from-cfltk)). | `CheckBrowser`, `add`, `checked`, `setChecked`, `nchecked` | no | yes | [iced `todos`](https://github.com/iced-rs/iced/tree/master/examples/todos), [gtk-rs book to-do app](https://gtk-rs.org/gtk4-rs/stable/latest/book/todo_1.html) |
| a list that filters as I type | Rebuild the browser from the model in the input's `Changed` callback. | `Input`, `when_=`, `clear`, `add` | example | yes | [7GUIs CRUD](https://eugenkiss.github.io/7guis/tasks/), ours `go/crud` |
| a table drawn cell by cell | `Table.drawCell`. | `Table`, `drawCell`, `rows_=`, `cols_=` | yes | yes | ours `rs/table` |
| a million rows without slowness | Same: a `Table` only draws visible cells; keep the data in Scala. | `Table`, `drawCell`, `rows_=` | no | yes | [iced `lazy`](https://github.com/iced-rs/iced/tree/master/examples/lazy), ImGui "Long text display" |
| rows that sort on a header click | `TableRow`; in its callback check `callbackContext == TableContext.ColHeader`, sort, `redraw`. | `TableRow`, `callbackContext`, `callbackCol`, `selectRow` | no | yes | FLTK `examples/table-sort.cxx` (pending) |
| editable cells | An `Input` moved over the cell being edited. | `Table`, `findCell`, `Input`, `resize`, `show`, `hide` | example | yes | ours `fltkexamples/table_spreadsheet` |
| a tree | `Tree.add("a/b/c")`. | `Tree`, `add`, `selectedItems`, `itemPathname` | yes | yes | ours `rs/tree` |
| widgets inside tree items | Tree items as containers. | `Tree`, `TreeItem.widget_=` | example | yes | ours `fltkexamples/tree_as_container` |

### 1.8 Drawing

| I want... | Short answer | API | In recipes.md | Shot | Idea from |
|---|---|---|---|---|---|
| a widget that draws itself | `CustomWidget` + `draw` hook. | `CustomWidget`, `draw`, `Draw.*` | yes | yes | ours `fltkexamples/howto_draw_an_x` |
| to draw circles, lines, text | Inside a draw hook: set the colour, then draw. | `Draw.setDrawColor`, `Draw.line`, `Draw.drawCircle`, `Draw.pie`, `Draw.drawText`, `Draw.setFont` | partly | yes | [iced `arc`, `clock`](https://github.com/iced-rs/iced/tree/master/examples) |
| to draw with the mouse | `handle`: Push and Drag return true. | `handle`, `Event.Push`, `Event.Drag`, `App.eventX` | yes | yes | ours `rs/paint`, [Qt "Scribble"](https://doc.qt.io/qt-6/examples-widgets.html) |
| click to place shapes, click to select | Keep shapes in a Scala list; hit-test on Push; `redraw()`. | `handle`, `App.eventX`, `App.eventY`, `App.eventButton`, `redraw` | no | yes | [7GUIs circle drawer](https://eugenkiss.github.io/7guis/tasks/) |
| a simple animation | `App.repeat(1.0 / 60)` updates the model and calls `redraw`. | `App.repeat`, `Timeout.cancel`, `redraw` | partly (pixels recipe) | yes | [Rosetta "Animation"](https://rosettacode.org/wiki/Animation), ours `rs/animations` |
| a clock face | `Clock` widget, or draw it with `Draw.pie`/`Draw.line`. | `Clock`, `ClockType.Round` | example | yes | [Qt "Analog Clock"](https://doc.qt.io/qt-6/examples-widgets.html), ours `fltkhs/clock` |
| a bar or pie chart | `Chart`; `add(value, label, colour)`, `chartType_=`. | `Chart`, `add`, `chartType_=`, `ChartType.Pie` | example | yes | ours `rs/charts`, [Erco "Fl_Chart"](https://www.seriss.com/people/erco/fltk/) |
| smooth drawing with no flicker | Draw into an `Offscreen`, then copy it. | `Offscreen`, `Offscreen.copy` | example | yes | ours `fltktest/doublebuffer` |
| a grid simulation (Game of Life) | A `CustomWidget` that draws cells with `Draw.rectf`; a timer steps the model. | `CustomWidget`, `Draw.rectf`, `App.repeat` | no | yes | [iced `game_of_life`](https://github.com/iced-rs/iced/tree/master/examples/game_of_life) |
| to measure text before drawing it | `Draw.measure` (or `measureLabel` on a widget). | `Draw.measure`, `measureLabel` | no | no | common |

### 1.9 Images

| I want... | Short answer | API | In recipes.md | Shot | Idea from |
|---|---|---|---|---|---|
| to show an image file | Load, set on a frame (copied), close yours. | `SharedImage.load`, `image_=`, `close` | yes | yes | ours `rs/image` |
| to scale an image to fit, keeping its shape | Set first, then `scale(w, h, proportional = true, canExpand = true)` on the widget's copy. | `image_=`, `Image.scale` | yes | yes | ours `rs/image` |
| an image viewer with scroll bars and zoom | A `Scroll` holding a `Frame` the size of the scaled image; +/- buttons rescale. | `Scroll`, `Frame`, `Image.scale`, `resize` | no | yes | [Erco "Scrollable Image Viewer"](https://www.seriss.com/people/erco/fltk/), ImGui "Image Viewer" |
| thumbnails in a grid | A `Scroll` of `Frame`s, each with a scaled copy. | `Scroll`, `Pack`, `Frame`, `image_=` | no | yes | [Erco "Thumbnails In Scroller"](https://www.seriss.com/people/erco/fltk/) |
| an animated GIF | `AnimGifImage` on a canvas widget that outlives it. | `AnimGifImage`, `start`, `stop` | example | yes | ours `fltkexamples/animgifimage_simple` |
| an SVG image or icon | `SvgImage.load` / `fromData`. | `SvgImage` | yes | yes | ours `rs/hello_svg` |
| a screenshot of my window | `Draw.captureWindow(win)` gives an `RgbImage`. | `Draw.captureWindow` | partly (tutorial) | no | [iced `screenshot`](https://github.com/iced-rs/iced/tree/master/examples/screenshot) |
| to save an image as PNG | Not in cfltk. SVG output works through `SvgFileSurface`. | gap (section 3); `SvgFileSurface` | no | – | common |
| rounded-corner images | Draw through a mask or use the fltk-rs approach. | `RgbImage`, `Draw.*` | example | yes | ours `rs/rounded_images` |

### 1.10 Time and threads

| I want... | Short answer | API | In recipes.md | Shot | Idea from |
|---|---|---|---|---|---|
| to run something later, or repeatedly | `App.addTimeout`, `App.repeat`; both return a cancellable `Timeout`. | `App.addTimeout`, `App.repeat`, `Timeout.cancel` | yes | no | ours |
| a stopwatch (start, stop, lap, reset) | `App.repeat(0.05)` reads `System.nanoTime` (don't count ticks); Stop cancels the timeout. | `App.repeat`, `Timeout.cancel`, `Output`, `label_=` | no | yes | [iced `stopwatch`](https://github.com/iced-rs/iced/tree/master/examples/stopwatch) |
| a countdown with a progress bar | 7GUIs Timer. | `Progress`, `HorValueSlider`, `App.repeat` | example | yes | [7GUIs timer](https://eugenkiss.github.io/7guis/tasks/), ours `sevenguis/timer` |
| a progress bar for work on another thread | The worker posts progress with `App.awakeCallback`; the GUI sets `Progress.value`. | `Progress`, `minimum_=`, `maximum_=`, `value_=`, `App.awakeCallback` | partly | yes | [iced `download_progress`](https://github.com/iced-rs/iced/tree/master/examples/download_progress), [Erco "Progress Bar Demo"](https://www.seriss.com/people/erco/fltk/) |
| to cancel a running worker | An `AtomicBoolean` the worker checks; Cancel sets it. The GUI side stays on the GUI thread. | `App.awakeCallback`, `deactivate` | no | yes | TkDocs "event loop" |
| messages from workers | `App.channel`. | `App.channel`, `Sender.send`, `Receiver.recv` | yes | no | ours `rs/threads_windows` |
| to search only when the user stops typing (debounce) | On each `Changed`, cancel the pending timeout and add a new one (300 ms). | `when_=`, `App.addTimeout`, `Timeout.cancel` | no | no | common |

### 1.11 Keyboard, mouse and focus

| I want... | Short answer | API | In recipes.md | Shot | Idea from |
|---|---|---|---|---|---|
| to handle keys in a window | `handle`: true on `Focus`, then `KeyDown` and `App.eventKey`. | `handle`, `Event.Focus`, `Event.KeyDown`, `App.eventKey` | yes | no | ours `rs/pong` |
| an app-wide shortcut | `App.addHandler` for `Event.Shortcut`. | `App.addHandler`, `Event.Shortcut`, `App.eventKey`, `App.eventCommand` | no | no | Qt "Shortcut Editor" |
| the cursor in the first field at start | `takeFocus()` after `show()`. | `takeFocus`, `App.focus_=` | no | no | [TkDocs first example](https://tkdocs.com/tutorial/firstexample.html) |
| a sensible Tab order | Tab follows the order widgets were added to their group. | `Group.insert`, `children` | no | no | common |
| to hide the dotted focus box | `App.visibleFocus = false`, or per widget `visibleFocus_=`. | `App.visibleFocus_=`, `visibleFocus_=` | no | yes | common |
| double click | `App.eventClicks > 0` on Push. | `App.eventClicks`, `App.eventIsClick` | no | no | [Erco "Double Click Detection"](https://www.seriss.com/people/erco/fltk/) |
| the mouse wheel | `Event.MouseWheel`, `App.eventDy`. | `Event.MouseWheel`, `App.eventDy` | no | no | common |
| hover effects | `Event.Enter` / `Event.Leave` (return true on Enter). | `Event.Enter`, `Event.Leave`, `color_=`, `redraw` | no | yes | common |
| to drop files from Finder onto a widget | Return true for `DndEnter`, `DndDrag`, `DndRelease`; the paths arrive in `Event.Paste` as `App.eventText`. | `Event.DndEnter`, `Event.DndRelease`, `Event.Paste`, `App.eventText` | no | no | FLTK `examples/howto-drag-and-drop.cxx` (pending) |
| copy and paste | `App.copy(text)`; `App.paste(widget)` sends `Event.Paste`. Not to be run by the smoke tests on a shared desktop (CLAUDE.md safety rule). | `App.copy`, `App.paste`, `App.clipboardContains` | no | no | [Erco "Right-Click Copy/Paste Menu"](https://www.seriss.com/people/erco/fltk/) |

### 1.12 Look and feel

| I want... | Short answer | API | In recipes.md | Shot | Idea from |
|---|---|---|---|---|---|
| a more modern look | `App.setScheme(Scheme.Gtk)` (also `Gleam`, `Plastic`, `Oxy`). | `App.setScheme`, `Scheme` | partly (tutorial) | yes, one per scheme | ours `rs/defaults`; [TkDocs themes](https://tkdocs.com/tutorial/styles.html) |
| a dark theme | Set background, foreground, selection colours before creating widgets. | `App.setBackground`, `App.setForeground`, `App.setSelectionColor`, `App.setColor`, `Color.fromHex` | no | yes | ours `rs/calculator2`; [fltk-book "Style"](https://fltk-rs.github.io/fltk-book/) |
| to follow the system's dark mode | FLTK 1.4 has no query for it. | gap (section 3) | no | – | gtk-rs, Qt |
| bigger text everywhere | `App.setFontSize`, or scale the whole UI with `App.scale_=`. | `App.setFontSize`, `App.scale_=` | no | yes | common |
| rounded frames, shadows | `App.frameBorderRadiusMax_=`, `App.frameShadowWidth_=`; box types. | `App.frameBorderRadiusMax_=`, `box_=`, `BoxType.RoundedBox` | no | yes | ours `rs/frames` |
| a system font | `Font.loadSystemFonts()`, then `Font.byName`. | `Font.loadSystemFonts`, `Font.byName`, `labelFont_=` | example | yes | ours `rs/system_fonts` |
| symbols in labels (arrows, etc.) | `@->`, `@+9circle`, ... in the label; escape user text. | `label_=`, `Labels.escape` | yes (escaping) | yes | ours `fltktest/symbols` |

### 1.13 The fp layer

| I want... | Short answer | API | In recipes.md | Shot | Idea from |
|---|---|---|---|---|---|
| button clicks as a stream | `subscribeCallbacks`, then `through(frame.labels)`. | `subscribeCallbacks`, `labels` | yes | yes | ours fp `rs/hello_button` |
| model / update / view | Fold messages into an immutable model; draw from it. The loop helper is in the examples, not the library. | `Mvu` (examples/fp/harness), `SignallingRef` | tutorial | yes | [Elm architecture](https://guide.elm-lang.org/architecture/), [fltk-book "State Management"](https://fltk-rs.github.io/fltk-book/State-Management.html) (flemish, fltk-observe) |
| a confirm-before-quit that doesn't block | `closeRequests.evalFilter(gui.choice(...))`. | `closeRequests`, `gui.choice` | yes | no | ours `Demo.scala` |
| a timer as a stream | `Stream.awakeEvery[IO](1.second)` merged into the messages. | fs2 `Stream.awakeEvery` | partly (tutorial) | no | [Elm "Time"](https://guide.elm-lang.org/effects/time.html) |
| menu picks as values | `subscribeItems(Seq(MenuEntry(path, value, shortcut)))`. | `subscribeItems`, `MenuEntry` | no | yes | ours |
| a text input as a stream | `changes` (each edit) and `setValue`. | `changes`, `value`, `setValue` | no | no | [Elm "Text Fields"](https://guide.elm-lang.org/architecture/text_fields.html) |
| drawing with mouse events in fp | `subscribeClaimedEvents` (claims Push/Drag). | `subscribeClaimedEvents`, `EventInfo` | yes (mentioned) | yes | ours fp `rs/paint` |
| a prompt as an `IO` | `gui.prompt(text, default)` gives `IO[Option[String]]`. | `gui.prompt`, `gui.message`, `gui.alert` | no | yes | ours |
| any core call or blocking dialog from `IO` | `gui.exec` for short calls, `gui.modal` for blocking ones (file and colour choosers). | `gui.exec`, `gui.modal` | partly | no | ours |
| a core object freed for me | `gui.owned(TextBuffer())`. | `gui.owned` | yes | no | ours fp `go/text_editor` |
| messages from my own code into the stream | `Emitter[Msg]`, `emit`, `stream`. | `Emitter`, `emit`, `send`, `stream` | partly | no | ours |

### 1.14 Counts

- 137 recipe rows. 31 are already answered in recipes.md (*yes*). 4 more are covered only by a
  tutorial, 27 only by a ported example, and 10 are partly covered. 65 are new. (On 2026-12-18:
  29 *yes* and 67 new; the maximized window and settings form recipes were written since.)
- 4 rows need a gap closed, or a workaround written, first (section 3); 5 before `Shortcut.Command`.
- 5 rows need care with screenshots (*desktop*); test them with getters.

## 2. Tutorials

Each step is a small program that compiles and runs on its own, adds one concept, and has a
screenshot. A step's program is the previous one plus a short diff, so the reader can follow along.
All are fltk-core unless they say fp. The games are generic (tic-tac-toe, Game of Life, memory pairs).

### T1. Beginner: tic-tac-toe

**End result.** A 300×380 window titled "Tic-tac-toe". A 3×3 grid of big square buttons. Under it a
status line: "Next: X", "Winner: O" or "Draw". A "New game" button. A list of moves on the right,
"Go to move #3", that rewinds the board (time travel). The winning three squares are drawn in green.
Keys 1 to 9 play the squares. Optional last step: the computer plays O.

| Step | Program | Concepts taught | API |
|---|---|---|---|
| 1 | A window with one `Button` labelled "X" | window, button, `end`, `show`, `run`; what the GUI thread is | `Window`, `Button`, `end`, `show`, `App.run` |
| 2 | Nine buttons in a `Grid` | layout instead of coordinates; loops create widgets | `Grid`, `setLayout`, `setWidget`, `labelSize_=` |
| 3 | Clicking a square writes X | callbacks; a handle is not the widget | `setCallback`, `label_=` |
| 4 | Board state in Scala: `Vector[Option[Player]]`, buttons drawn from it | the model is the truth, widgets show it | `label_=`, a `render()` function |
| 5 | Taking turns; full squares ignore clicks | state transitions | `deactivate` |
| 6 | Declaring a winner; status `Frame` | pure function `winner(board)`; derived state | `Frame`, `label_=`, `color_=` |
| 7 | New game button; ask if a game is running | dialogs | `Dialog.choice` with the safe answer as button 0 (Esc counts as button 0), or `Dialog.choice2` |
| 8 | History list and time travel | immutable history; `HoldBrowser` | `HoldBrowser`, `add`, `clear`, `value`, `setCallback` |
| 9 | Keyboard: keys 1 to 9 | shortcuts | `shortcut_=`, `Key.fromChar` |
| 10 | Highlight the winning line; a scheme | look and feel | `color_=`, `App.setScheme` |
| 11 (optional) | Computer plays O after a short delay | timers; never block the loop | `App.addTimeout` |

> **Status (2026-12-19):** written as [tutorial-tictactoe.md](../manual/tutorial-tictactoe.md), in 7
> steps instead of 11 (planned steps 2-3, 4-5, 7 and 9, and 10-11 are merged), each a program in
> `examples/learn/src/main/scala/tictactoe/step1` to `step7`. The window grows from 300×300 to
> 300×340 (status line, step 4) and 460×340 (move list, steps 6 and 7), not 300×380. The plan above changed in one
> point: choosing an earlier board in the list only shows it; the game changes only when you play a
> square there, which drops the later moves (commit 3b268f8; before it, step 7's computer replayed
> as soon as you looked back).

**Borrows from**: [React "Tutorial: Tic-Tac-Toe"](https://react.dev/learn/tutorial-tic-tac-toe)
(order of steps: board, props, state, lifting state up, taking turns, winner, history, time travel,
and its closing ideas: highlight the winning squares, show move coordinates). Ideas only; we write our
own code (section 4).

### T2. Beginner: a calculator

> **Status (2026-12-21):** written as [tutorial-calculator.md](../manual/tutorial-calculator.md), in
> the 6 steps planned (`examples/learn/src/main/scala/calculator/step1` to `step6`). Changes from
> the plan: the display is a `Frame` (an `Output` can't align its text to the right), the window is
> 240×320, there's no `%` key (the recipe has it), and the keyboard is checked through a pure
> `keyFor` function, since a check can't type. The finished calculator is also a recipe
> (`examples/learn/src/main/scala/recipes/Calculator.scala`).

**End result.** A 240×320 window. An `Output` display at the top. A 4×5 grid of buttons: digits,
`.`, `+ − × ÷`, `=`, `C`, `±`. The keyboard works (digits, operators, Enter, Esc, Backspace).
Division by zero shows "Error". A dark variant in the last step.

| Step | Program | Concepts taught | API |
|---|---|---|---|
| 1 | Display and one digit button | output widgets | `Output`, `value_=`, `Button` |
| 2 | All buttons in a `Grid`, one callback per kind | building widgets from data | `Grid`, `setWidget`, `setCallback` |
| 3 | A pure `Calc` state machine (`enter digit`, `apply op`, `equals`) | keep logic out of the GUI; test it without a window | – (plain Scala) |
| 4 | Keyboard input | `handle`, keys, shortcuts | `handle`, `Event.KeyDown`, `App.eventKey`, `App.eventText`, `Key.Enter`, `Key.Escape`, `Key.BackSpace` |
| 5 | Resizable: the grid grows with the window | resizing | `resizable`, `sizeRange` |
| 6 | Dark theme, flat rounded buttons | colours, box types | `App.setBackground`, `App.setForeground`, `box_=`, `BoxType.RFlatBox`, `Color.fromHex` |

**Borrows from**: [Qt "Calculator" example](https://doc.qt.io/qt-6/examples-widgets.html) (BSD-3:
code may be adapted with notice), fltk-rs `calculator.rs` and `calculator2.rs` (MIT, already ported:
`rs/calculator`, `rs/calculator2`). The tutorial writes new, smaller code and links to the ports.

### T3. Intermediate: the 7GUIs, as a series

> **Status (2026-12-21):** written as [tutorial-7guis.md](../manual/tutorial-7guis.md). Tasks 1 to 5
> are the go-fltk ports, explained and linked (not copied: they carry go-fltk's notice). Tasks 6 and
> 7 are new, CC0, written from the task descriptions: `examples/learn/src/main/scala/circledrawer`
> and `cells`, checked by `learn/sevenguis/*`. They have no fp versions (`examples/learn` programs
> use fltk-core only).

**End result.** Seven programs, one per task, each in core and fp, each with screenshots and a
self-test. Together they cover the usual GUI problems in order of difficulty.

| Step | Task | Concepts taught | API | Status here |
|---|---|---|---|---|
| 1 | Counter | state, one callback | `Output`, `Button`, `setCallback` | ported (`sevenguis/counter`, fp too) |
| 2 | Temperature converter | two-way binding, validation, no feedback loops | `FloatInput`, `when_=`, `CallbackTrigger.Changed`, `value_=` | ported (`sevenguis/temperature`, fp too; also `rs/temp_converter*`) |
| 3 | Flight booker | constraints between widgets; enabling and colouring | `Choice`, `Input`, `active_=`, `color_=`, `Dialog.message` | ported (`sevenguis/flight_booker`, fp too) |
| 4 | Timer | a timer and the user at once | `Progress`, `HorValueSlider`, `App.repeat` | ported (`sevenguis/timer`, fp too) |
| 5 | CRUD | domain model apart from the view; filtering; layout that fills | `HoldBrowser`, `Input`, `Flex`, `Grid` | ported (`go/crud`, fp too: `examples/fp/src/main/scala/go/Crud.scala`) |
| 6 | Circle drawer | custom drawing, hit tests, undo/redo, a modal dialog with a live slider | `CustomWidget`, `draw`, `handle`, `App.eventButton`, `Draw.drawCircle`, `makeModal`, `HorValueSlider` | **not ported** (go-fltk has `circle`, MIT) |
| 7 | Cells | a spreadsheet: `Table` + editing `Input`, formula parsing, change propagation | `Table`, `drawCell`, `findCell`, `Input`, `App.eventClicks` | **not ported** (go-fltk has `cells`, SUM only, MIT; FLTK `table-spreadsheet` ported) |

**Borrows from**: the [7GUIs tasks](https://eugenkiss.github.io/7guis/tasks/) (specification only;
no license stated, so we take the task, not any code) and
[go-fltk's 7GUIs](https://github.com/pwiecz/go-fltk/tree/main/examples/7GUIs) (MIT, ported already).

### T4. Intermediate: an address book (forms and CRUD)

> **Status (2026-12-21):** written as [tutorial-address-book.md](../manual/tutorial-address-book.md),
> in 8 steps (`examples/learn/src/main/scala/addressbook/step1` to `step8`). Changes from the plan:
> Save/Reset/Defaults and the dirty `*` come in step 2 with the model; the menu is a `MenuBar` (a
> `SysMenuBar` is mentioned); the list's columns are surname, name and category. The step 5 check
> answers the real `Dialog.choice2` question from a timer.

**End result.** A main window split by a `Tile`: on the left a filtered list of contacts with a search
field; on the right a form (name, surname, e-mail, phone as text, birthday as text with
validation, a "favourite" check box, a category `Choice`). Buttons: New, Save, Reset, Defaults,
Delete. Unsaved changes are marked in the title with `*`, and leaving a changed contact asks first.
The data is stored with `Preferences` in a temp directory. A menu bar with File/Edit and shortcuts.

| Step | Program | Concepts taught | API |
|---|---|---|---|
| 1 | The form alone, in a `Grid` with stretching inputs | grid weights, labels | `Grid`, `setColWeight`, `Input`, `CheckButton`, `Choice` |
| 2 | A `Contact` case class; `load` and `read` | model ↔ form mapping | `value`, `value_=`, `checked_=` |
| 3 | Validation: red fields, Save disabled | live validation | `when_=`, `color_=`, `deactivate` |
| 4 | Save / Reset / Defaults; dirty flag in the title | change tracking | `changed`, `clearChanged`, window `label_=` |
| 5 | The list and the search field, in a `Tile` | filtering, selection | `HoldBrowser`, `Tile`, `value`, `select` |
| 6 | Ask before leaving a changed contact, and before quitting | dialogs, window callback | `Dialog.choice2` (Esc gives `None`, not "Yes"), `Event.Close`, `App.quit` |
| 7 | Menu bar and shortcuts | menus | `SysMenuBar`, `add`, `Shortcut.Command` |
| 8 | Persist with `Preferences` | settings files | `Preferences.fromPath`, `newGroup`, `setString` |
| 9 | Sort by clicking the list's column header (switch to `TableRow`) | tables | `TableRow`, `drawCell`, `callbackContext` |

**Borrows from**: [7GUIs CRUD](https://eugenkiss.github.io/7guis/tasks/), the classic Qt "Address
Book" tutorial (Qt 5 docs; Qt 6 examples are BSD-3), [Elm "Forms"](https://guide.elm-lang.org/architecture/forms.html)
(validation messages; ideas only), [gtk-rs book "Settings" and "Saving Window State"](https://gtk-rs.org/gtk4-rs/stable/latest/book/)
(CC BY 4.0 text, MIT code).

### T5. Intermediate to advanced: a drawing program

> **Status (2026-12-21):** written as [tutorial-paint.md](../manual/tutorial-paint.md), in 8 steps
> (`examples/learn/src/main/scala/paint/step1` to `step8`). Changes from the plan: shapes and the
> tool bar are one step (a shape is a tool and the points of its drag); the tool bar is a `Flex` row
> of `RadioButton`s; no `Scroll` (left as an exercise); export is SVG only (the library can't write
> PNG: cfltk has no image writer).

**End result.** A window with a toolbar (pen, line, rectangle, ellipse, eraser as radio toggle
buttons; a colour button; a width `Spinner`), a canvas in a `Scroll`, a status bar with the mouse
position, Undo/Redo (menu and Cmd-Z / Shift-Cmd-Z), and "Export as SVG" to a temp file.

| Step | Program | Concepts taught | API |
|---|---|---|---|
| 1 | A canvas that draws a dot on click | custom widget, `handle`, `draw` | `CustomWidget`, `handle`, `draw`, `Event.Push` |
| 2 | Freehand lines | drag events | `Event.Drag`, `Event.Released`, `Draw.line` |
| 3 | Shapes as data (`List[Shape]`), redrawn from the list | retained model, `redraw` | `redraw`, `Draw.rect`, `Draw.drawCircle` |
| 4 | Toolbar of tools | radio buttons, `Pack` | `Pack`, `RadioButton`, `image_=` |
| 5 | Colour and width | colour dialog, spinner | `Dialog.colorChooser`, `Spinner`, `Draw.setLineStyle` |
| 6 | Undo / redo | two stacks of immutable states | `MenuBar.add`, `Shortcut.Command` |
| 7 | Status bar and cursor | `Flex` fixed rows; cursors | `Flex`, `fixed`, `setCursor`, `Cursor.Cross` |
| 8 | Faster drawing | offscreen buffer | `Offscreen`, `Offscreen.copy` |
| 9 | Export | surfaces | `SvgFileSurface`, `ImageSurface` |

**Borrows from**: [7GUIs circle drawer](https://eugenkiss.github.io/7guis/tasks/) (undo/redo,
selection), [Qt "Scribble"](https://doc.qt.io/qt-6/examples-widgets.html) (BSD-3), fltk-rs `paint.rs`
(MIT, ported as `rs/paint`), [iced `bezier_tool`](https://github.com/iced-rs/iced/tree/master/examples/bezier_tool)
(MIT), [TkDocs "Canvas"](https://tkdocs.com/tutorial/canvas.html) (sketch example; ideas only).

### T6. Advanced (fp): tic-tac-toe and the address book again, with model / update / view

**Status: done** (2026-12-21), as [tutorial-mvu.md](../manual/tutorial-mvu.md), in 7 steps rather
than the 9 below. Tic-tac-toe has 4: model, update and view with a test without a window; a view
that writes only what changed; the computer as a timed message; questions in a `Loop`. The address
book has 3: the form; the list, search and menus; background saving. Step 1 of the table (a first
`FltkApp`) is [tutorial-fp.md](../manual/tutorial-fp.md)'s.

**End result.** T1 and T4 rewritten in `fltk-effect`. Each has a `Model`, a `Msg` enum, a pure
`update`, and a `view` that only changes widgets whose part of the model changed. Timers and the
computer player are streams. Dialogs are `IO`s that keep the app running. A test runs `update` with no
window at all.

| Step | Program | Concepts taught | API |
|---|---|---|---|
| 1 | `FltkApp` with one button and a label | `Gui`, resources, streams | `FltkApp`, `gui.window`, `button`, `subscribeCallbacks`, `labels` |
| 2 | Tic-tac-toe model and `update`; tests without a GUI | pure core | – (plain Scala) |
| 3 | Nine buttons as one message stream | merging streams | `subscribeCallbacks`, `parJoinUnbounded` |
| 4 | `view(prev, next)` | rendering from the model; skipping stale states | `Mvu`, `setLabel`, `setColor` |
| 5 | Computer player as a delayed stream | time as a stream | `Stream.sleep`, `Emitter` |
| 6 | Confirm quit, new game | dialogs as `IO` | `closeRequests`, `gui.choice` |
| 7 | Address book form: `changes` into `Msg.FieldEdited` | inputs as streams | `changes`, `setValue` |
| 8 | Menus as values | menu streams | `subscribeItems`, `MenuEntry` |
| 9 | Save in the background | `IO` effects off the GUI thread | `IO.blocking`, `gui.exec` |

**Borrows from**: [The Elm Architecture](https://guide.elm-lang.org/architecture/) (ideas only:
CC BY-NC-ND), [fltk-book "State Management"](https://fltk-rs.github.io/fltk-book/State-Management.html)
(flemish, fltk-observe MVVM; MIT), [iced `tour` and `todos`](https://github.com/iced-rs/iced/tree/master/examples)
(MIT), and this repo's [tutorial-fp.md](../manual/tutorial-fp.md).

### Smaller tutorials worth keeping in reserve

- **A to-do list** (iced `todos`, gtk-rs book to-do chapters): `CheckBrowser` or a `Scroll` of rows,
  filter All / Active / Done, persistence. Good second beginner tutorial.
- **A stopwatch and a countdown** (iced `stopwatch`, 7GUIs timer): timers, monotonic time.
- **Game of Life** (iced `game_of_life`): custom drawing, a timer, mouse editing. Generic game.
- **Memory pairs**: a grid of face-down buttons, two flips per turn, a timer that hides a wrong
  pair. Generic game.
- **An image viewer** (Erco, ImGui, Qt "Image Viewer"): file chooser, `Scroll`, zoom, thumbnails.
- **A settings dialog with tabs** (Qt 5 "Config Dialog" example, TkDocs IDLE case study): `Tabs`, `Preferences`,
  OK / Cancel / Apply / Defaults.
- **A worker with progress and cancel** (iced `download_progress`, FLTK `test/threads.cxx`, pending):
  threads, `App.awakeCallback`, `Progress`.
- **A text editor** exists already: [tutorial-text-editor.md](../manual/tutorial-text-editor.md).

## 3. API gaps found while mapping

"cfltk has it" was checked by grepping `native/fltk-sys-1.5.24/cfltk/include/cfltk/*.h`, including the
macro families in `cfl_macros.h` and `cfl_window.h`.

| Gap | Needed by | Where it would go in fltk-core | cfltk has it? | Notes |
|---|---|---|---|---|
| ~~`Shortcut.Command` (Cmd on macOS, Ctrl elsewhere)~~ **Status (2026-12-19):** added (`EnumExtras.scala`, commit 040bdc2) | menus, shortcuts in every tutorial | `EnumExtras.scala`, `ShortcutExtras` | no: `FL_COMMAND` is a C++ macro (`FL/platform_types.h:75,136`) | Pure Scala. On our only platform (macOS) it equals `Shortcut.Meta`. |
| Open a URL in the browser | About box, help links | `App` or `Utils.scala` | **yes**: `Fl_open_uri` (`cfl_utils.h:12`); bound in `fltk-sys` (`sys/utils.scala`) | Not in fltk-core. Examples must not run it (it starts a process). |
| Several icon sizes for a window | window icons | `Window.scala`, `WindowExt` | **yes**: `Fl_Window_set_icons`; bound in `fltk-sys` (`sys/window.scala`) | fltk-core has only `setIcon(img)`. |
| Default icon for all windows | window icons | `Window.scala`, `WindowCompanion` | no (`Fl_Window::default_icon(s)`, `Fl_Window.H:383-384`) | |
| Non-modal (floating tool) windows | tool palettes | `Window.scala`, `WindowExt` | no (`Fl_Window::set_non_modal`, inline in `Fl_Window.H:255`) | |
| Full screen across several monitors | full screen | `Window.scala`, `WindowExt` | no (`fullscreen_screens`) | Low priority. |
| Save an image as PNG | screenshots, paint export | `ImageTypes.scala` (`RgbImage`) | no; FLTK 1.4 has `fl_write_png` (`FL/Fl_PNG_Image.H:43-45`), present in the prebuilt `libfltk_images.a` only as a mangled C++ symbol | Options: a small pure-Scala PNG encoder (only cfltk may be called, so not `fl_write_png`). `SvgFileSurface` covers vector output. |
| Placeholder text in inputs | forms | `Button.scala`, `InputExt` (a helper using `draw`) | n/a: FLTK has no placeholder | Write a helper or a recipe with a draw hook; needs a test for focus and redraw. |
| `Input` redo / can-undo / can-redo | forms, editors | `Button.scala`, `InputExt` | no (`Fl_Input_::redo`, `can_redo`, `Fl_Input_.H:404,407`) | `undo` exists. |
| Follow the system's dark mode | themes | `App` | n/a: FLTK 1.4 has no dark-mode query | Would need the macOS appearance API through the Objective-C runtime: not in the library, which stays portable (only an isolated, opt-in add-on could; App.scala no longer calls `objc_autoreleasePoolPush`). Unchecked. |
| A date picker / calendar | flight booker, forms | a composite (`WidgetWrapper`, `Custom.scala`) | n/a: FLTK has no calendar widget | fltk-rs/demos has a `calendar` dialog (MIT) to compare with. |
| `Mvu` in the library | T6, fp recipes | `modules/fltk-effect` | n/a | Done (2026-12-21): `fltk.effect.Mvu`, `Loop` and `View`. |
| fp file and colour choosers | fp dialogs | `fltk-effect`, `Gui` | n/a | Only through `gui.modal(...)`. A thin `gui.pickFile` / `gui.pickColor` would read better in tutorials. |
| Unchecking one `CheckBrowser` item | to-do list | `Browser.scala`, `CheckBrowserMethods` | no (already in [gotchas](../manual/gotchas.md#missing-from-cfltk)) | Workaround: rebuild the list from the model. |
| ~~`Fl::option` (arrow-key focus, etc.)~~ **Status (2026-12-19):** added as `App.option` / `App.setOption` with `AppOption` (a17461e) | keyboard navigation recipe | `App` | **yes**: `Fl_option`, `Fl_set_option` (`cfl.h`); the earlier "no" was wrong | `fltktest/navigation` uses it. |
| Accessibility (screen readers) | all | – | n/a: FLTK 1.4 has none | The fltk-book has an "Accessibility" chapter (fltk-rs uses an AccessKit crate). Out of scope; say so in the manual. |
| System tray, notifications | – | – | n/a: not part of FLTK | Out of scope; say so. |

Behaviour to check with a test before writing the recipe (not gaps):

- `maximize()` straight after `show()` on macOS: does it need `waitForExpose()`? The C++ returns
  early when the window isn't shown or isn't resizable (`Fl_Window.cxx:1017`).
- A button with an Escape shortcut takes Esc before the window callback (`Fl.cxx:1550-1571` says
  yes: widgets and handlers see `FL_SHORTCUT` first).
- `opacity_=` on a double-buffered window on macOS.

## 4. Licensing: what may be adapted, and what is ideas only

The rule in this repo: ported code keeps its upstream header and license; what we write is CC0.
Recipes and tutorials should be **our own code**. They borrow the *exercise* (a task, a step order),
and cite it. Only port code where the license allows it, with the usual provenance header.

| Source | License | Use |
|---|---|---|
| FLTK `test/`, `examples/` | LGPL-2.0 with the FLTK exceptions | Code may be ported (as now). |
| fltk-rs examples, fltk-rs book, fltk-rs/demos | MIT | Code may be adapted with notice. Many are ported already. |
| go-fltk (including its 7GUIs) | MIT | Code may be adapted with notice. `circle` and `cells` are not ported yet. |
| Qt 6 widget examples | BSD-3-Clause or commercial (checked: `calculator.cpp` header, `SPDX-License-Identifier: LicenseRef-Qt-Commercial OR BSD-3-Clause`) | Code may be adapted with notice. Qt's documentation text is GFDL 1.3: don't copy prose. |
| iced examples | MIT | Code may be adapted with notice (Rust, Elm-style). |
| Dear ImGui demo | MIT (`LICENSE.txt`, Omar Cornut) | Code may be adapted with notice; mostly ideas (immediate mode). |
| gtk-rs book | Text CC BY 4.0, code snippets MIT (stated on the book's introduction) | Code may be adapted; text may be adapted with attribution. Prefer our own text. |
| React tic-tac-toe tutorial | Docs CC BY 4.0 (`LICENSE-DOCS.md` in react.dev's repository); a separate code license was not confirmed | Take the step order and cite it. Write our own text and code. |
| 7GUIs | No license found on the site or repository | The task specifications as ideas, cited. No code. |
| TkDocs | CC BY-NC-SA 4.0 (stated on the tutorial page) | Ideas only. NC and SA are not compatible with a CC0 manual. |
| Elm guide | CC BY-NC-ND 4.0 (`LICENSE` in its repository) | Ideas only. |
| Rosetta Code | GFDL 1.3 | Ideas only (task names). |
| Greg Ercolano's cheat page | No license stated; the page says the examples are meant to be copied to get started | Ideas only, unless the same program is in FLTK's own tree (then LGPL as above). |

Nothing here is legal advice. When in doubt, take the idea, cite it, and write new code.
