# Menus

FLTK has four menu widgets. They share one API, [`MenuExt`](api:MenuExt), which is fltk-rs's `MenuExt`
and FLTK's `Fl_Menu_`:

| Class | FLTK | What it is |
|---|---|---|
| [`MenuBar`](api:MenuBar) | `Fl_Menu_Bar` | a menu bar inside the window |
| [`SysMenuBar`](api:SysMenuBar) | `Fl_Sys_Menu_Bar` | on macOS, the system menu bar at the top of the screen; elsewhere a `MenuBar` |
| [`MenuButton`](api:MenuButton) | `Fl_Menu_Button` | a button that pops up a menu, or an invisible popup area |
| [`Choice`](api:Choice) | `Fl_Choice` | a drop-down list that shows the current pick |

[`MenuItem`](api:MenuItem) is a handle to one item.

## Adding items with callbacks

[`add(path, shortcut, flag)(callback)`](api:MenuExt.add) adds an item and returns its index. The path
uses `/` for submenus and `&` for the underlined accelerator letter. (With `addChoice`, text after a
tab is read as a shortcut; with `add`, a tab stays in the label.) From fltk-rs's `editor`
([rs/Editor.scala](../../examples/upstream/src/main/scala/rs/Editor.scala)):

```scala
m.add("&File/&New...\t", Shortcut.Ctrl + Key.fromChar('n'))(menuCb)
m.add("&File/&Open...\t", Shortcut.Ctrl + Key.fromChar('o'))(menuCb)
m.add("&File/&Save\t", Shortcut.Ctrl + Key.fromChar('s'))(menuCb)
m.add("&File/Save &as...\t", Shortcut.Ctrl + Key.fromChar('w'), MenuFlag.MenuDivider)(menuCb)
val idx = m.add("&File/&Quit\t", Shortcut.Ctrl + Key.fromChar('q'))(menuCb)
m.add("&Edit/Cu&t\t", Shortcut.Ctrl + Key.fromChar('x'))(menuCb)
m.add("&Edit/&Copy\t", Shortcut.Ctrl + Key.fromChar('c'))(menuCb)
m.add("&Edit/&Paste\t", Shortcut.Ctrl + Key.fromChar('v'))(menuCb)
m.add("&Help/&About\t")(menuCb)
```

- **Shortcuts** are [`Shortcut`](api:Shortcut) values: a modifier plus a key. `Shortcut.Ctrl + Key.fromChar('n')`
  and `Shortcut.Ctrl | 'n'` both work. The modifiers are `Shift`, `Ctrl`, `Alt` and `Meta` (⌘ on
  macOS), plus `Shortcut.Command` (⌘ on macOS, Ctrl elsewhere; FLTK's `FL_COMMAND`), the one to
  prefer for the usual shortcuts like Cmd-S.
  `Shortcut.None` means no shortcut.
- **Flags** are [`MenuFlag`](api:MenuFlag) values, combined with `|`: `Toggle`, `Radio`, `Inactive`,
  `Invisible`, `MenuDivider` (a line after the item), `Submenu`.
- **The callback** receives the menu widget. Here one function handles every item and asks which item
  was picked with [`itemPathname()`](api:MenuExt.itemPathname):

```scala
private def menuCb(m: SysMenuBar): Unit =
  m.itemPathname().foreach {
    case "&File/&New...\t" =>
      // ...
    case "&File/&Quit\t"  => quitCb()
    case "&Edit/Cu&t\t"   => ed.cut()
    case "&Edit/&Copy\t"  => ed.copy()
    case "&Edit/&Paste\t" => ed.paste()
    case "&Help/&About\t" => Dialog.message("A minimal text editor written using fltk-rs!")
    case other            => throw IllegalStateException(s"unreachable: $other")
  }
```

The path is returned exactly as added, with the `&` and `\t`.

On macOS, a [`SysMenuBar`](api:SysMenuBar) puts the items in the system menu bar. Fill it before the
first window is shown. The macOS application menu ("About", "Quit", ...) is configured with
[`MacAppMenu`](api:MacAppMenu).

![rs/editor](../screenshots/rs_editor.png)

## Items without callbacks

[`addChoice("A|B|C")`](api:MenuExt.addChoice) adds several items without callbacks, and
[`addItem`](api:MenuExt.addItem) adds one. Picking such an item runs the *menu widget's* callback. In
that callback, [`value`](api:MenuExt.value) is the index of the item and [`choice`](api:MenuExt.choice)
is its label. fltk-rs's `menubutton` example opens a popup with the right mouse button
([rs/MenuButton.scala](../../examples/upstream/src/main/scala/rs/MenuButton.scala)):

```scala
val win = Window().withSize(400, 300)
val frame = Frame().withSize(200, 100).withLabel("Right click me!").centerOfParent()
frame.box = BoxType.BorderFrame
frame.color = Color.Red
menu = fltk.MenuButton()
  .sizeOf(frame)
  .centerOf(frame)
  .withType(MenuButtonType.Popup3.code)
menu.addChoice("1st menu item\t|2nd menu item\t|3rd menu item\t")
menu.setCallback { m => picked += m.choice; println(m.choice) }
```

`MenuButtonType.Popup3` makes the button invisible. It pops the menu up on a right click anywhere in
its area. A [`Choice`](api:Choice) works the same way: fill it with `addChoice`, read `value` or
`choice` in its callback. See [rs/Charts.scala](../../examples/upstream/src/main/scala/rs/Charts.scala).

## Popup menus from code

[`MenuButton.popup()`](api:MenuButton.popup) opens the menu at the mouse and waits for a pick. It
runs a nested event loop, so other GUI work keeps running. It returns the picked item, or `None` if
the user dismissed the menu. An empty menu returns `None` at once, where FLTK itself would crash
([Findings §5.4](../FINDINGS.md#54-popup-of-an-empty-menu-fltk-behaviour)).

For a menu that doesn't belong to any widget, build a standalone item array with
[`MenuItem(labels*)`](api:MenuItem) and call [`popup(x, y)`](api:MenuItem.popup) on it. From fltk-rs's
`popup_browser` ([rs/PopupBrowser.scala](../../examples/upstream/src/main/scala/rs/PopupBrowser.scala)):

```scala
val menu = MenuItem("1st menu item\t", "2nd menu item\t", "3rd menu item\t")

b.setCallback { _ =>
  if App.eventButton == 3 then // right button
    val (x, y) = App.eventCoords
    menu.popup(x, y) match
      case None    => println("No value was chosen!")
      case Some(i) => println(i.label.getOrElse(""))
}
```

The handle that `MenuItem(...)` returns owns the C array. Call [`close()`](api:MenuItem.close) when
you're done with it. Closing throws if a menu widget still uses the array.

## Reading and changing items

- [`findItem("File/Open...")`](api:MenuExt.findItem) and [`at(index)`](api:MenuExt.at) return a
  [`MenuItem`](api:MenuItem). [`items`](api:MenuExt.items) returns all of them.
- On an item: `label`, `value` (checked state of a toggle or radio), `set()`/`clear()`,
  `activate()`/`deactivate()`, `show()`/`hide()`, [`setShortcut`](api:MenuItem.setShortcut) and
  [`setFlag`](api:MenuItem.setFlag).
- [`remove(index)`](api:MenuExt.remove), [`clear()`](api:MenuExt.clear) and
  [`clearSubmenu(index)`](api:MenuExt.clearSubmenu) remove items.

> [!WARNING]
> **`MenuItem` handles go stale.** FLTK keeps a menu as one flat array and moves items when the menu
> changes. Once you `add`, `insert`, `remove` or `clear`, any `MenuItem` you got earlier throws
> `StaleMenuItemException` if you use it. Look it up again after the change. Without this check the
> handle would point into freed or shifted memory.

> [!WARNING]
> **Not from the menu's own callbacks.** FLTK keeps using the picked item after its callback returns,
> so `add`, `insert`, `remove`, `clear` and `clearSubmenu` throw `IllegalStateException` when called
> from a callback of the same menu (an item's or the menu's). Do it after the callback:
> `App.execute(() => menu.add(...))`. Relabeling an item is allowed
> ([Gotchas](gotchas.md#dont-change-a-menu-from-its-own-callback)).

Two more things this binding takes care of:

- **Item callbacks are freed.** In FLTK, cfltk and fltk-rs, the closure of a removed or replaced item
  leaks. Here item callbacks are kept by integer id and swept on every change
  ([Findings §5.2](../FINDINGS.md#52-menu-item-callbacks-leak-on-remove--clear--re-add-binding-pitfall)).
- **`setMode(index, flag)`** goes through the item rather than cfltk's `Fl_Menu_X_set_mode`, which
  does nothing ([Findings §5.1](../FINDINGS.md#51-fl_menu_x_set_mode-calls-the-getter-cfltk-bug)).

## In the fp layer

[`subscribeItems`](../../modules/fltk-effect/src/main/scala/fltk/effect/Menus.scala) adds a list of
items to a menu and returns a stream of the values picked. The fp version of the editor is
[examples/fp/src/main/scala/rs/Editor.scala](../../examples/fp/src/main/scala/rs/Editor.scala).
