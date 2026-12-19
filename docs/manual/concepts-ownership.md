# Ownership and deletion

FLTK is a C++ library with its own ownership rules, and Scala has a garbage collector. This chapter
explains who owns what, when C++ objects are deleted, and what a Scala handle does once its object
is gone. The rules follow Rust's fltk-rs, which faces the same problem.

## The short version

| Object | Owner | Freed when | Scala handle after that |
|---|---|---|---|
| A widget inside a group | its parent group | the parent is deleted, `clear()`ed, or you call `delete()` | `isDeleted` is true, any use throws `WidgetDeletedException` |
| A window or other widget with no parent | you | you call `delete()` (or the process ends) | same |
| An image you created | you | you call `close()` | `isClosed` is true, any use throws `ImageClosedException` |
| An image you got from FLTK (`widget.image`) | the widget | the widget drops or replaces it | borrowed: `close()` does nothing |
| A `TextBuffer` you created | you | you call `close()`, once no display uses it | throws `TextBufferClosedException` |
| A tree item | its `Tree` | it's removed or the tree is cleared | `isDeleted` is true, use throws `TreeItemDeletedException` |
| `Offscreen`, `ImageSurface`, `PixelBuffer`, `Preferences`, file choosers | you | you call `close()` | throws |

The garbage collector never frees a C++ object. Dropping the last Scala reference to a widget
doesn't delete it, and keeping a reference doesn't keep it alive.

## Widgets belong to their parent group

FLTK's rule: a widget belongs to the group it was added to, and deleting a group deletes all its
children. A new widget is added to the *current group*. Creating a group or window makes it the
current group until you call `end()`:

```scala
val win = Window(100, 100, 400, 300, "Hi")
val btn = Button(160, 210, 80, 40, "Click") // added to win
win.end()
win.show()
```

This is the example from [`GroupExt`](api:GroupExt)'s documentation in
[Group.scala](../../modules/fltk-core/src/main/scala/fltk/Group.scala). Other ways to set the parent:

- [`GroupExt.add`](api:GroupExt.add) moves a widget into a group, out of its previous one.
- [`GroupExt.remove`](api:GroupExt.remove) takes it out without deleting it. It then has no parent,
  so nobody frees it but you.
- [`GroupExt.within`](api:GroupExt.within) runs a block with the group as the current group and
  `end()`s it.
- [`Group.unparented`](api:GroupStatics.unparented) runs a block with no current group.
- `Window(w, h, title)` (without a position) always makes a top-level window, even if a group is
  current. `Window(x, y, w, h, title)` joins the current group, which is how subwindows are made
  (see [Gotchas](gotchas.md#a-window-created-inside-another-windows-group)).

[`GroupExt.clear`](api:GroupExt.clear) deletes all children. Inside a callback it is deferred like
`delete()` below (`Terminal` and `Table` keep FLTK's own meaning of `clear()`).

## Deleting widgets

[`Widget.delete`](api:Widget.delete) removes the widget from its parent and deletes the C++ object
and its children. The handle is dead at once: `isDeleted` is true and every later call throws
`WidgetDeletedException` instead of touching freed memory.

Inside a callback (any FLTK callback, including timers and `handle`/`draw` hooks), the C++ deletion is
*deferred*: it goes through FLTK's `Fl::delete_widget`, which deletes the widget the next time the event
loop runs. Deleting it immediately would free the widget whose callback is running. Widgets FLTK
created itself (a dialog's buttons, a scroll's scrollbars) always go through `Fl::delete_widget`, even
outside callbacks. Deleting a child whose parent was already deleted this way only kills the child's
handle: the parent's deletion takes the child with it. Two consequences:

- A widget can delete itself from its own callback. The regression test does exactly that:

  ```scala
  val self = Button(10, 160, 80, 30, "bye")
  win.end()
  self.setCallback(b => b.delete())
  self.doCallback()
  expect(self.isDeleted, "self-deleting button not marked deleted")
  ```

  ([WidgetLifecycle.scala](../../examples/upstream/src/main/scala/regress/WidgetLifecycle.scala))
- Resources shared with the deleted widget are still in use until the loop runs. A `TextBuffer`
  shown by an editor inside a window you just deleted can't be closed yet. Detach it first
  (`editor.setBuffer(None)`), then delete, then close
  ([Findings 8.7](../FINDINGS.md#87-delete-inside-a-callback-is-deferred-so-shared-resources-cant-be-released-right-away-binding-pitfall)).

The deferred deletion runs at the next `Fl::wait` or `Fl::check` (so also a modal dialog or a popup menu), even one
later in the same callback. Delete after any dialog in that callback, not before
([`regress/delete_then_nested_loop`](../EXAMPLES.md#regress-delete-then-nested-loop)).

## How handles learn that their widget is gone

There are two kinds of widget handles. [`Widget.isDerived`](api:Widget.isDerived) tells them apart.

**Widgets created from Scala** (`Button(...)`, `Window(...)`) are cfltk `Widget_Derived<T>` objects.
When the handle is made, the library installs cfltk's deletion callback on the widget. It runs in the
C++ destructor, whoever deletes the widget: you, its parent, `clear()`, or FLTK. It marks the handle
dead, drops the closures registered for it (callback, `handle`, `draw` and resize hooks), and runs
the listeners you added with [`Widget.onDelete`](api:Widget.onDelete). Only these widgets accept the
`handle`, `draw` and `resizeCallback` hooks.

**Widgets FLTK created itself**: a scroll's scrollbars, the parts of an `InputChoice`, a dialog's
buttons. You reach them through `parent`, `children`, `child(i)` or
[`Widget.fromRaw`](api:Widget.fromRaw). They are wrapped as their real C++ class (found with
`dynamic_cast`) and watched with FLTK's `Fl_Widget_Tracker`, a weak pointer, because no callback tells
anyone when they go. Their deletion is noticed the next time the handle is used. Installing a hook on
one throws `UnsupportedOperationException`: cfltk's hook setters assume their own subclass and would
corrupt memory ([Findings 8.2](../FINDINGS.md#82-cfltk-hooks-on-fltk-created-widgets-corrupt-memory-cfltk-design)).

Handles are canonical: there is one Scala object per C++ widget, so `child(0)`, `parent` and a
callback's argument are the same object you created (`eq`), and `==` is that identity too: a dead
widget's handle never equals a new widget that later gets the same address
([`regress/handle_address_reuse`](../EXAMPLES.md#regress-handle-address-reuse)).

`onDelete` is the place to free things tied to a widget's life. From
[RoundedImages.scala](../../examples/upstream/src/main/scala/rs/RoundedImages.scala):

```scala
val widget: Frame = Frame(0, 0, radius * 2, radius * 2)
widget.box = BoxType.FlatBox
widget.onDelete(() => image.close())
```

## Images, buffers and other closeable objects

Objects that aren't widgets have no parent, so nothing frees them for you. Call `close()`. Images,
`TextBuffer`, `PixelBuffer`, `Offscreen`, surfaces, `Printer` and the file choosers are
`AutoCloseable`, so `scala.util.Using` works with them (`Preferences` has `close()` but isn't). From
[Animations.scala](../../examples/upstream/src/main/scala/rs/Animations.scala):

```scala
Using.resource(Pixmap(Pxm)) { pxm =>
  pxm.scale(200, 200, proportional = true, canExpand = true)
  frame.image = Some(pxm) // a copy
}
```

Setting an image on a widget gives FLTK a *copy*, so closing yours afterwards is fine. The exception
is a [`SharedImage`](api:SharedImage): its "copy" is the same pooled image with its reference count
raised, so the widget shares it, and a change to it shows in every widget that uses it
([Findings 3.1](../FINDINGS.md#31-set_image--set_deimage--browser-set_icon-copy-the-image-cfltk-design)).
cfltk frees tree icons and window shapes with `delete`, which would break a `SharedImage`'s pool, so
those setters give it an RGB copy of a `SharedImage` instead (the tree's open/close icon setters still
leak one copy per call, a cfltk bug)
([Findings 3.15](../FINDINGS.md#315-tree-icons-and-window-shapes-are-freed-with-delete-which-breaks-shared-images-tree-openclose-icons-leak-cfltk-bug-high)).
An image read
back from a widget (`widget.image`) is *borrowed*: the widget owns it and closing it does nothing. See
[Images and pixel buffers](concepts-images.md).

A [`TextBuffer`](api:TextBuffer) is used by the displays it is attached to, even in their
destructors, so `close()` throws while any display still uses it
([`regress/close_attached_buffer`](../EXAMPLES.md#regress-close-attached-buffer)).

In `fltk-effect`, `gui.owned(create)` makes any such object a `Resource` that is closed on the GUI
thread. See [Rules of the fp layer](concepts-fp-rules.md).

## Finding leaks

The library keeps every callback in Scala-side registries keyed by integers or C++ pointers, never by
pointers into the Scala heap. Three counters let tests check that the registries shrink back:

- [`Widget.liveCount`](api:Widget.liveCount): widgets created from Scala whose C++ object still
  exists.
- [`App.pendingTimeouts`](api:App.pendingTimeouts): timers that are armed.
- [`Diagnostics.counts`](api:Diagnostics.counts): the size of every registry (widgets, timers, idle
  callbacks, menu callbacks, text buffers, key bindings, file chooser callbacks), and
  `Diagnostics.grown(baseline)` for the ones that grew.

[`regress/widget_lifecycle`](../EXAMPLES.md#regress-widget-lifecycle) deletes a group of 23
widgets with callbacks and checks that `Widget.liveCount` is back to its baseline. `examples/soak`
does the same for five minutes, with every registry.

## Why it works this way

- C never holds a reference into the Scala heap. Each callback receives the C++ widget pointer, and
  the library looks the handle up in a registry. Timers, menu items, browser lines, idle/check
  callbacks and symbols use integer ids, so an unknown id does nothing. Tasks for the GUI thread
  (`App.execute`) wait in a Scala queue, and FLTK only gets a wake-up, so C holds nothing.
- The deletion callback frees a widget's registrations whoever deletes it. Without it, widgets
  deleted by their parent would leak their closures, which happened in go-fltk and fltk-rs
  ([Findings 8.1](../FINDINGS.md#81-widgets-deleted-by-their-parent-binding-pitfall-high)).
- The design and its history are in the [Journal](../JOURNAL.md).
