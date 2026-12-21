# Gotchas

The bugs and surprises in FLTK 1.4.5, cfltk 1.5.24 and fltk-rs 1.5.24 that matter when you use this
library, grouped by topic. Each one says what goes wrong, what this library does about it, where the
full write-up is in [Findings](../FINDINGS.md), and which test checks it, when one can.

The status labels mean:

- **Fixed in code**: the library works around it. You can't hit it through `fltk-core` or `fltk-effect`.
- **Guarded**: the library refuses the dangerous call by throwing an exception or ignoring it, so
  you get an error instead of a crash.
- **Documented**: nothing in code can prevent it. Read the item and follow its rule.
- **Not exposed**: the C function is in `fltk-sys` only. It's a problem only if you call the raw
  layer yourself.
- **Checked**: a test shows it is harmless; nothing to do.

Tests named `regress/...` are in
[examples/upstream/src/main/scala/regress](../../examples/upstream/src/main/scala/regress/WidgetLifecycle.scala)
and run in `examples/upstream/smoke.sh`. Tests named `upstreambugs/...` are in
[UpstreamBugs.scala](../../examples/upstream/src/main/scala/upstreambugs/UpstreamBugs.scala). They show
that an upstream bug is still there, so they start failing once upstream fixes it. The fltk-effect
tests (`regress/effect_*`) are in
[examples/fp/src/main/scala/regress](../../examples/fp/src/main/scala/regress/EffectRegressions.scala).
The [examples catalog](../EXAMPLES.md) describes every test.

> [!WARNING]
> Like the rest of this repository, these findings were written by AI agents and no human has
> reviewed them. Every claim links to its source, so check it before you rely on it.

## Threads and the event loop

### One GUI thread

FLTK isn't thread-safe, and on macOS only the main thread may touch the UI. Calls on widgets, images,
buffers and `App` check which thread they run on and throw `NotOnGuiThreadException` on any other
thread. From other threads, use [`App.execute`](api:App.execute), a [`Channel`](api:Channel), or
`gui.exec` in `fltk-effect` ([`App.awake`](api:App.awake) only wakes the loop).
**Guarded** (the internal `App.checkThread`, in [App.scala](../../modules/fltk-core/src/main/scala/fltk/App.scala)).
See [Threads and the event loop](concepts-threading.md).

### `Fl_lock` must not block the garbage collector

Scala Native's GC stops every thread before it collects. A worker waiting inside C for FLTK's lock
can't stop, so if the GUI thread allocates at that moment, the process deadlocks. cfltk takes the
lock inside almost every function, so this can happen with any raw call from a worker. `Fl_lock`,
`Fl_wait` and every modal dialog function are therefore declared `@blocking` in `fltk-sys`.
**Fixed in code** (the generated bindings).
[Findings 1.1](../FINDINGS.md#11-fl_lock-must-be-blocking-for-any-gc-that-stops-the-world-binding-pitfall-high).
Tests: `examples/stress`, `cfltk/cthreads`,
[`regress/channel_many_threads`](../EXAMPLES.md#regress-channel-many-threads).

### Never leave an extra lock on the GUI thread

`App.init` takes `Fl::lock()` once. The lock is recursive, and a nested lock balanced by an unlock
is harmless, but `Fl::wait` releases it only once before it sleeps. If the GUI thread takes the lock a
second time and doesn't release it, it still holds it while it sleeps, and every worker that wants the
lock waits forever. If you use `fltk.sys` directly, call
`fl.Fl_lock()` only on worker threads.
**Documented** (in [`App.init`](api:App.init) and [`Channel`](api:Channel)).
[Findings 1.2](../FINDINGS.md#12-never-leave-an-extra-unbalanced-fllock-on-the-gui-thread-fltk-behaviour-high).
Test: `cfltk/cthreads`.

### FLTK's awake ring drops messages past 1023

`Fl::awake(cb, data)` fails once 1023 entries are pending (the ring has 1024 slots, one always empty), and the message is lost. `App.execute` and
`Channel` keep their own unbounded queues and send FLTK only one pending wake-up at a time, so
nothing is lost. **Fixed in code.**
[Findings 1.3](../FINDINGS.md#13-the-awake-ring-holds-1023-entries-extra-awakes-are-dropped-fltk-behaviour).
Tests: [`regress/awake_burst`](../EXAMPLES.md#regress-awake-burst) (10k posts from 8 threads),
[`upstreambugs/awake_ring_limit`](../EXAMPLES.md#upstreambugs-awake-ring-limit).

### Removing one timeout can remove them all

`Fl::remove_timeout(cb, NULL)` removes every timeout with that callback, whatever its data. Every
[`Timeout`](api:Timeout) here has its own non-null id as its data, so `cancel()` removes only that
timer. **Fixed in code.**
[Findings 1.4](../FINDINGS.md#14-flremove_timeoutcb-null-removes-every-timeout-using-cb-fltk-behaviour).
Tests: [`regress/many_timeouts`](../EXAMPLES.md#regress-many-timeouts),
[`upstreambugs/remove_timeout_wildcard`](../EXAMPLES.md#upstreambugs-remove-timeout-wildcard).

### Hiding the last window from a timer (macOS)

On macOS, `Fl::wait` sleeps until the next event, and a window going away isn't an event. So
`App.run()` slept forever after a one-shot timer hid or deleted the last window. `hide()` and
`delete()` now wake the loop when no window is left. **Fixed in code** (the internal `App.wakeIfNoWindows`).
[Findings 1.10](../FINDINGS.md#110-on-macos-hiding-the-last-window-from-a-timer-leaves-flwait-asleep-fltk-behaviour-macos).
Test: `examples/soak`.

### Quitting from another thread

Hiding windows from a worker thread is a race, and on macOS it is illegal.
[`App.quit()`](api:App.quit) is thread-safe: it sets a flag and wakes the loop, and `run()` then
returns on the GUI thread. **Fixed in code.**
[Findings 1.8](../FINDINGS.md#18-quitting-from-another-thread-binding-pitfall).
Test: [`regress/quit_from_thread`](../EXAMPLES.md#regress-quit-from-thread).

### Cmd-Q leaves a flag set

macOS Quit closes the windows and sets FLTK's `program_should_quit` flag. `run`, `runUntilQuit` and
`waitEvent` stop on it, and it stays set, as in FLTK: a later `run()` returns at once unless you clear
it with `App.programShouldQuit(false)`. `fltk-effect` clears it once the quit is reported.
**Fixed in code.** [Findings 1.12](../FINDINGS.md#112-apprununtilquit-ignored-cmd-q-binding-gap-med-fixed).
Tests: [`regress/program_should_quit`](../EXAMPLES.md#regress-program-should-quit),
`regress/effect_program_should_quit` (fp).

### Event numbers FLTK doesn't name

cfltk sends a synthetic event 28 to a window after it resizes, and FLTK's event list ends at 27.
Bindings that convert event numbers to a closed enum crashed on it. Here every enum is an opaque `Int`
with named constants, so any value passes through, and `Event.name` shows `Event(28)`.
**Fixed in code** (the generated [enums](api:Event)).
[Findings 1.6](../FINDINGS.md#16-synthetic-event-28-on-window-resize-cfltk-quirk).
Test: [`regress/resize_event28`](../EXAMPLES.md#regress-resize-event28).

### Idle callbacks use a whole core

While an idle callback is installed, `Fl::wait` returns at once, so the loop spins. Remove the idle
callback ([`IdleHandle.remove`](api:IdleHandle.remove)) when it has nothing to do.
**Documented.** [Findings 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation).

### `Channel` is not a data pipe

A `Channel` handles about 10k messages a second, which is plenty for UI updates. Don't stream bulk
data through it. **Documented.**
[Findings 1.9](../FINDINGS.md#19-channel--awake-throughput-measurement).

### `Draw.showColormap` can't be cancelled

`fl_show_colormap` keeps looping after its window is hidden, and returns only when the user picks a
color. **Documented** (no example calls it).
[Findings 1.7](../FINDINGS.md#17-fl_show_colormap-keeps-looping-after-its-window-is-hidden-fltk-behaviour).

## Widget lifetime

### Widgets deleted by their parent

Deleting a group deletes its children in C++, and nobody tells the bindings. Each widget created from
Scala gets a cfltk deletion callback that marks its handle dead and frees its closures (callback,
`handle`, `draw` and resize hooks). Using a dead handle throws `WidgetDeletedException`. Widgets FLTK
created itself are watched with an `Fl_Widget_Tracker` instead. **Fixed in code**
([Widget.scala](../../modules/fltk-core/src/main/scala/fltk/Widget.scala),
[Callbacks.scala](../../modules/fltk-core/src/main/scala/fltk/Callbacks.scala)).
[Findings 8.1](../FINDINGS.md#81-widgets-deleted-by-their-parent-binding-pitfall-high).
Test: [`regress/widget_lifecycle`](../EXAMPLES.md#regress-widget-lifecycle). See
[Ownership and deletion](concepts-ownership.md).

### Hooks on widgets FLTK created

cfltk's `handle`, `draw` and deletion setters cast the widget to cfltk's own subclass without checking.
On a widget FLTK made itself, such as a scroll's scrollbar or a dialog's button, that corrupts memory.
Those widgets are wrapped as their real class (found with `dynamic_cast`), `isDerived` is false, and
installing a hook on one throws `UnsupportedOperationException`. **Guarded.**
[Findings 8.2](../FINDINGS.md#82-cfltk-hooks-on-fltk-created-widgets-corrupt-memory-cfltk-design).
Test: [`regress/widget_lifecycle`](../EXAMPLES.md#regress-widget-lifecycle).

### `delete()` inside a callback is deferred

Inside any callback, timers included, [`Widget.delete`](api:Widget.delete) goes through
`Fl::delete_widget`, so the C++ object lives until the event loop next runs. The handle is dead at
once. The trap is a shared resource: after deleting a window that holds a text editor, the editor
still uses its `TextBuffer`, so the buffer can't be closed yet. `TextBuffer.close` throws while a
display uses it. Detach first (`editor.setBuffer(None)`), then delete, then close.
**Guarded.**
[Findings 8.7](../FINDINGS.md#87-delete-inside-a-callback-is-deferred-so-shared-resources-cant-be-released-right-away-binding-pitfall).
Test: `examples/soak`.

### Deleting, then running a nested loop in the same callback

The deferred deletion happens at the next `Fl::wait` or `Fl::check` (so also a dialog), even
one made later in the *same* callback. So delete widgets only after any dialog or `App.check()` in that
callback. Handles of deleted widgets throw `WidgetDeletedException` rather than touch freed memory.
**Guarded.** [Findings 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation).
Test: [`regress/delete_then_nested_loop`](../EXAMPLES.md#regress-delete-then-nested-loop).

### Deleting a group, then one of its children

In one callback, `group.delete()` then `child.delete()`: the group's deletion is deferred and takes the
child with it, so the second call only kills the child's handle. **Fixed in code.**
[Findings 8.10](../FINDINGS.md#810-deleting-a-parent-and-then-its-child-in-the-same-callback-binding-pitfall-med). Test: [`regress/research_fixes`](../EXAMPLES.md#regress-research-fixes).

### Replacing the system menu bar in one callback

FLTK keeps one system menu bar, and on macOS a new `SysMenuBar` deletes the previous one. If that
one was deleted in the same callback, its deferred deletion would free it a second time and crash.
`SysMenuBar(...)` throws `IllegalStateException` while the old one is still queued: create the new
one from a later callback (`App.addTimeout(0)`). **Guarded.**
[Findings 8.12](../FINDINGS.md#812-a-new-sysmenubar-while-the-deleted-one-is-queued-for-deletion-binding-pitfall-high).
Test: [`regress/sys_menu_bar_recreate`](../EXAMPLES.md#regress-sys-menu-bar-recreate).

### `show()` inside `within`

Showing a window for the first time makes FLTK forget the current group, so widgets created after
it inside `group.within { }` had no parent. `show()` puts the group back. **Fixed in code.**
[Findings 8.8](../FINDINGS.md#88-show-resets-the-current-group-fltk-behaviour-med). Test: [`regress/research_fixes`](../EXAMPLES.md#regress-research-fixes).

### Moving children by hand

A group remembers its children's positions on its first resize. After moving or resizing children
from code, call [`initSizes()`](api:GroupExt.initSizes), or the next window resize puts them back.
**Documented.** [Findings 8.9](../FINDINGS.md#89-moving-or-resizing-children-by-hand-needs-init_sizes-fltk-behaviour-med).

### Widgets with no parent are never freed

FLTK frees a widget only together with its parent. A widget created with no current group, or removed
from its group and then dropped, lives until you call `delete()`. **Documented.**
[Findings 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation).

### A window created inside another window's group

`Fl_Window(x, y, w, h)` adds the new window to the current group, so a dialog created after a
forgotten `end()` ends up embedded in the other window. Here `Window(w, h, title)` (no position) always
makes a top-level window, like FLTK's `Fl_Window(w, h)`. `Window(x, y, w, h, title)` still embeds,
which is how subwindows are made. **Fixed in code** (`WindowCompanion.apply`, in
[Window.scala](../../modules/fltk-core/src/main/scala/fltk/Window.scala)).
[Findings 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation).
Test: [`regress/window_in_current_group`](../EXAMPLES.md#regress-window-in-current-group).

### A scroll's scrollbars are children too

`Fl_Scroll` keeps its two scrollbars as its last children. Removing "every child" by index removes
them too, and the scroll then crashes or stops scrolling. [`GroupExt.clear`](api:GroupExt.clear) calls
`Fl_Scroll::clear`, which keeps them (inside a callback it deletes the other children, deferred,
and keeps them too), and `Scroll.contents` leaves them out. **Fixed in code.**
[Findings 8.3](../FINDINGS.md#83-fl_scroll-keeps-its-two-scrollbars-as-its-last-children-fltk-behaviour).
Test: [`regress/scroll_clear`](../EXAMPLES.md#regress-scroll-clear).

### Removing children while iterating forward

Removing child `i` shifts the others down, so a forward loop by index skips every other child. Iterate
backwards. **Documented.**
[Findings 8.4](../FINDINGS.md#84-removing-children-by-index-while-iterating-forward-skips-every-other-child).
Test: [`regress/remove_backwards`](../EXAMPLES.md#regress-remove-backwards).

### Exceptions in callbacks and hooks

An exception must never unwind through C++ frames. Every trampoline catches it and passes it to
[`App.onError`](api:App.onError), which prints it by default. Fatal errors abort the process.
`App.errorCount` counts them, and the smoke tests fail if it isn't 0. **Fixed in code**
(`Callbacks.guard`).
[Findings 8.5](../FINDINGS.md#85-exceptions-in-drawhandle-hooks).
Tests: [`regress/draw_hook_throws`](../EXAMPLES.md#regress-draw-hook-throws),
[`regress/table_draw_cell_throws`](../EXAMPLES.md#regress-table-draw-cell-throws).

## Strings and pointers

### Constructors and some setters keep your pointer

cfltk's `X_new(x, y, w, h, title)` gives `title` to the FLTK constructor, which keeps the pointer.
`Fl_Menu_Item_set_label` keeps it too. A string from a `Zone` dangles once the zone ends. `fltk-core`
creates widgets with a null label and then calls `copy_label` (the internal `Widget.create`), and menu labels go
through `add`, which copies. **Fixed in code.**
[Findings 2.1](../FINDINGS.md#21-constructors-and-label-setters-keep-the-callers-pointer-cfltkfltk-behaviour-high).
Test: [`upstreambugs/pointers_kept`](../EXAMPLES.md#upstreambugs-pointers-kept).

The same goes for `Browser::column_widths`, `File_Browser::filter`, `File_Chooser` strings and
`fl_add_symbol` names: the array or string must outlive the widget. The library keeps that memory per
widget and frees it when the widget is deleted. **Fixed in code.**
[Findings 2.2](../FINDINGS.md#22-setters-that-keep-pointers-browsercolumn_widths-file_browserfilter-file_chooser-strings-fl_add_symbol-names-fltk-behaviour).
See [Strings and C memory](concepts-strings-memory.md).

### Text getters return memory you must free

`Fl_Text_Buffer_text`, `selection_text`, `line_text`, `text_range` and the terminal `text` functions
return `malloc`'d strings. `fltk-core` copies them into a Scala `String` and frees them. **Fixed in
code.** If you call these through `fltk.sys`, free the result with `Fl_free_str`.
[Findings 2.3](../FINDINGS.md#23-text-getters-return-mallocd-strings-that-the-caller-must-free-cfltk-api-contract).
Test: [`regress/text_buffer_text_freed`](../EXAMPLES.md#regress-text-buffer-text-freed).

### `Fl_choice` with no third button

cfltk calls `strlen` on button 2 without checking for `NULL`. [`Dialog.choice`](api:Dialog.choice)
passes `""` for "no button". **Fixed in code.**
[Findings 2.4](../FINDINGS.md#24-fl_choice-calls-strlen-on-button-2-unconditionally-cfltk-bug).
Test: [`regress/dialog_choice_empty`](../EXAMPLES.md#regress-dialog-choice-empty).

### `%` in dialog messages

FLTK's message functions are printf-style, but cfltk already passes your text through `"%s"`. Don't
escape `%`: write it as is. **Fixed in code** (nothing to do).
[Findings 2.5](../FINDINGS.md#25--in-dialog-messages-fltk-behaviour).
Test: [`regress/message_percent`](../EXAMPLES.md#regress-message-percent).

### `@`, `&` and `/` in labels

A leading `@` draws a symbol (`@->` is an arrow), and so does the last single `@` after the second
character, which turns the rest of the label into a symbol name: "Write to ada@example" loses
"@example" ([Findings 14](../FINDINGS.md#14-seen-while-writing-the-recipes)). `&` underlines the next
character as a shortcut. In menu paths, `/` starts a submenu and a leading `_` adds a divider. Escape text that
comes from users or files with [`Labels.escape`](api:Labels.escape), which doubles `@` and `&`.
**Documented**, with a helper.
[Findings 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation).
Test: [`regress/label_special_chars`](../EXAMPLES.md#regress-label-special-chars).

### NUL characters cut strings

Strings go to C as NUL-terminated UTF-8, so FLTK sees the text only up to the first `\u0000`.
fltk-rs cuts them the same way ([`CString::safe_new`](https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/src/utils/mod.rs#L19-L29); its FAQ says they are checked, but
the code cuts). **Documented.**
[Findings 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation).
Test: [`regress/nul_in_strings`](../EXAMPLES.md#regress-nul-in-strings).

### Tree paths and labels

`Fl_Tree_item_pathname` ignores the buffer length and doesn't terminate the string. [`Tree.itemPathname`](api:Tree.itemPathname)
passes a zeroed 257-byte buffer. **Fixed in code.**
[Findings 2.6](../FINDINGS.md#26-fl_tree_item_pathname-ignores-the-callers-buffer-length-and-doesnt-terminate-cfltk-bug).
Test: [`upstreambugs/tree_pathname_unterminated`](../EXAMPLES.md#upstreambugs-tree-pathname-unterminated).

`Fl_Tree_Item_label` crashes on an item with no label. The library always gives items a label, so
this can't happen through `fltk-core`. **Not exposed.**
[Findings 2.7](../FINDINGS.md#27-fl_tree_item_label-returns-new-memory-and-crashes-on-an-item-with-no-label-cfltk-bug).

## Images

### Setting an image copies it

`widget.image = Some(img)`, `deimage` and a browser's `setIcon` give FLTK a copy. You still own the
original: close it when you no longer need it. Changing it later doesn't change the widget. Except for
a `SharedImage`: FLTK's `copy()` of it is the same pooled image with its reference count raised, so
the widget shares it.
**Documented** (in [`Image`](api:Image)).
[Findings 3.1](../FINDINGS.md#31-set_image--set_deimage--browser-set_icon-copy-the-image-cfltk-design).
Tests: [`regress/set_image_copies`](../EXAMPLES.md#regress-set-image-copies),
[`regress/image_replace_loop`](../EXAMPLES.md#regress-image-replace-loop).

### Scale after setting, not before

FLTK's `copy()` of a scaled image resamples it to the displayed size, so scaling and then setting
loses the HiDPI detail. Set the image first, then scale the widget's copy.
[`Widget.setImageScaled`](api:Widget.setImageScaled) does that. **Fixed in code.**
[Findings 3.2](../FINDINGS.md#32-copy-of-a-scaled-image-resamples-to-the-drawing-size-fltk-behaviour).

### XBM and tiled images report failure

FLTK's `fail()` reports an error for any image of depth 0, and bitmaps and tiled images have depth 0.
fltk-rs's `XbmImage::load` therefore always fails. The loaders here check the size instead.
**Fixed in code** ([ImageTypes.scala](../../modules/fltk-core/src/main/scala/fltk/ImageTypes.scala)).
[Findings 3.3](../FINDINGS.md#33-tiled-and-xbm-images-report-fail-fltk-behaviour-affects-fltk-rs).
Tests: [`regress/image_loaders`](../EXAMPLES.md#regress-image-loaders),
[`upstreambugs/depth_zero_images_fail`](../EXAMPLES.md#upstreambugs-depth-zero-images-fail).

### JPEG data has no length

`Fl_JPEG_Image_from` takes no length, so FLTK's decoder reads past the end of truncated data.
`JpegImage.fromData` writes the bytes to a temporary file and loads that. **Fixed in code.**
[Findings 3.5](../FINDINGS.md#35-fl_jpeg_image_from-takes-no-length-cfltk-api-bug).

### Window icons and cursors must be RGB images

cfltk's window `set_icon` and `set_cursor_image` cast any image to `Fl_RGB_Image*`. `setIcon` and
`setCursorImage` convert other image types with `toRgb` first, and no icon getter is exposed. Before
the fix, an XPM cursor killed the process. **Fixed in code.**
[Findings 3.12](../FINDINGS.md#312-window-set_icon-casts-any-fl_image-to-fl_rgb_image-cfltk-bug).

### Shared images as tree icons or a window shape

cfltk stores a copy and later `delete`s it, but a `SharedImage`'s copy is the pooled image itself.
Tree icon setters and `Window.shape` give cfltk an RGB copy of a `SharedImage` instead. The tree's
open/close icon setters still leak one copy per call (cfltk). **Fixed in code.**
[Findings 3.15](../FINDINGS.md#315-tree-icons-and-window-shapes-are-freed-with-delete-which-breaks-shared-images-tree-openclose-icons-leak-cfltk-bug-high). Test: [`regress/research_fixes`](../EXAMPLES.md#regress-research-fixes).

### Don't load untrusted BMP or GIF files

FLTK 1.4.5's BMP and GIF loaders can overflow on crafted files; the fixes are only on FLTK's master
branch. Load such files only from sources you trust. **Documented.** [Findings 3.16](../FINDINGS.md#316-bmp-and-gif-loaders-overflow-on-crafted-files-fltk-bug-fixed-on-master-only-high).

### Pixel buffers: copied or borrowed

`Fl_RGB_Image_new` copies the pixels, and `Fl_RGB_Image_from_data` keeps a pointer to them. A
borrowed buffer must outlive the image, and in a garbage-collected language that means native
memory. [`RgbImage(...)`](api:RgbImageStatics.apply) copies.
[`RgbImage.fromBuffer`](api:RgbImageStatics.fromBuffer) borrows a [`PixelBuffer`](api:PixelBuffer),
and closing the buffer closes the images that use it. **Fixed in code.**
[Findings 3.14](../FINDINGS.md#314-pixel-buffers-fl_rgb_image_new-copies-fl_rgb_image_from_data-borrows-cfltk-design).
Test: [`regress/rgb_data_lifetime`](../EXAMPLES.md#regress-rgb-data-lifetime).

### Negative strides

cfltk's `Fl_RGB_Image_new` copies bottom-up data (a negative line size) in the wrong row order.
`RgbImage(...)` flips the rows itself and passes a positive stride. **Fixed in code.**
[Findings 3.8](../FINDINGS.md#38-fl_rgb_image_new-with-a-negative-ld-cfltk-bug).

### Animated GIFs and their canvas

An `Fl_Anim_GIF_Image` and its canvas widget point at each other. Closing the image takes it off the
canvas, and deleting the canvas stops the image. **Fixed in code** (`AnimGifImage`).
[Findings 3.13](../FINDINGS.md#313-animated-gif-canvas-lifetime-binding-pitfall).
Test: [`regress/anim_gif_canvas`](../EXAMPLES.md#regress-anim-gif-canvas).

### Small leaks and raw-only bugs

These are cfltk bugs you meet only through `fltk.sys`, or as a small one-off leak:

- `Fl_watch_widget_pointer` / `Fl_release_widget_pointer` watch their own parameter, a stack slot that
  is gone when they return: never call them. **Not exposed.** [Findings 8.11](../FINDINGS.md).
- `Fl_Tiled_Image_new` leaks a copy of the image, once per tiled image. **Documented.**
  [Findings 3.4](../FINDINGS.md#34-fl_tiled_image_new-copies-the-image-and-the-copy-leaks-cfltk-bug).
- `Fl_capture_window_part` returns the wrong pointer and leaks. `Draw.captureWindowPart` reads the
  window back instead. **Fixed in code.**
  [Findings 3.6](../FINDINGS.md#36-fl_capture_window_part-returns-the-wrong-thing-and-leaks-cfltk-bug).
- `Fl_RGB_Image_from_pixmap` dereferences before its null check.
  [Findings 3.9](../FINDINGS.md#39-fl_rgb_image_from_pixmap-dereferences-before-its-null-check-cfltk-bug).
- `Fl_Shared_Image_from_rgb(rgb, 0)` leaks.
  [Findings 3.10](../FINDINGS.md#310-fl_shared_image_from_rgbrgb-own_it0-leaks-cfltk-bug).
- `Fl_ICO_Image_icondirentry` reports a count as a byte size.
  [Findings 3.11](../FINDINGS.md#311-fl_ico_image_icondirentry-reports-the-entry-count-as-a-byte-size).

## Drawing and surfaces

### Drawing only works while FLTK draws

`Draw` functions need a graphics context: call them inside a `draw` hook, or between `begin`/`end`
of an [`Offscreen`](api:Offscreen) or while an [`ImageSurface`](api:ImageSurface) is current.
Outside of those FLTK may crash. **Documented** (in [`Draw`](api:Draw)). See
[Drawing and surfaces](concepts-drawing.md). The text-measuring functions are the exception: they
work at any time (FLTK 1.4.5 crashed measuring before any font was set; the library sets one first).
[Findings 4.5](../FINDINGS.md#45-measuring-text-before-any-font-is-set-crashes-on-macos-fltk-bug-fixed-on-master-high). Test: [`regress/measure_before_font`](../EXAMPLES.md#regress-measure-before-font).

### Restore drawing state, even when a hook throws

A clip, matrix or surface pushed and not popped stays in effect for every later draw. A hook that
throws between a raw `pushClip` and `popClip` leaves it pushed. Use `Draw.clipped { }`,
`Draw.withMatrix { }` and `surface.drawing { }`, which pop in `finally`. **Documented.**
[Findings 4.6](../FINDINGS.md#46-drawing-state-must-be-balanced-before-returning-to-fltk-also-when-a-hook-throws-fltk-rule-binding-pitfall).

### Reading pixels back on macOS

`fl_read_image` leaves alpha at 0 when it reads RGBA on macOS, although FLTK documents the alpha
argument as the value to write (an FLTK bug). [`Draw.readImage`](api:Draw.readImage)
sets every alpha byte to the value you asked for. **Fixed in code.**
[Findings 3.7](../FINDINGS.md#37-fl_read_image-leaves-alpha-at-0-on-macos-rgba-reads-fltk-bug-macos).
Tests: [`regress/offscreen_readback`](../EXAMPLES.md#regress-offscreen-readback),
[`upstreambugs/read_image_alpha`](../EXAMPLES.md#upstreambugs-read-image-alpha).

### Dash patterns come in pairs

FLTK reads the dash list as (dash, gap) pairs up to a 0, so an odd count is undefined behaviour.
[`Draw.setLineStyle`](api:Draw.setLineStyle) rejects it. Reset the style with
`Draw.setLineStyle(LineStyle.Solid)` after drawing. **Guarded.**
[Findings 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation).
Test: [`regress/line_style_dashes`](../EXAMPLES.md#regress-line-style-dashes).

### Text in a box with an image

cfltk's `Fl_draw5` dereferences its image argument even when you mean "no image".
[`Draw.drawTextBox`](api:Draw.drawTextBox) passes a pointer to a null pointer. **Fixed in code.**
[Findings 4.1](../FINDINGS.md#41-fl_draw5-text-in-a-box-with-an-image-always-dereferences-its-image-argument-cfltk-bug).

### Popping a surface

cfltk's `Fl_Surface_Device_pop_current` always returns `NULL`. `SurfaceDevice.popCurrent` keeps its
own stack. **Fixed in code.**
[Findings 4.2](../FINDINGS.md#42-fl_surface_device_pop_current-always-returns-null-cfltk-bug).
Test: [`upstreambugs/pop_current_returns_null`](../EXAMPLES.md#upstreambugs-pop-current-returns-null).

### SVG files that can't be written

`Fl_SVG_File_Surface_new` doesn't check that it could open the file.
[`SvgFileSurface`](api:SvgFileSurface) opens the path itself first and throws `IOException`.
**Fixed in code.**
[Findings 4.3](../FINDINGS.md#43-fl_svg_file_surface_new-doesnt-check-fopen-cfltk-bug).

### FLTK 1.4 box types

cfltk's and fltk-rs's box type lists stop at FLTK 1.3, so in 1.4 their numbers are wrong from 56 on.
The enums here are generated from FLTK 1.4's `Enumerations.H` and checked against it. **Fixed in
code.** [Findings 4.4](../FINDINGS.md#44-box-types-stop-at-fltk-13-in-cfltk-and-fltk-rs). See
[Versions](versions.md).

### Line cap and join styles

cfltk's enum gives the cap and join styles in decimal (`CapRound = 200`), but FLTK's are hex
(`FL_CAP_ROUND = 0x200`), so with cfltk's values a line gets another cap or join. `LineStyle` here
has FLTK's values, checked against `fl_draw.H`. **Fixed in code.**
[Findings 4.7](../FINDINGS.md#47-line-cap-and-join-styles-have-the-wrong-values-in-cfltks-enum-cfltk-bug-fixed-here).
Test: [`regress/line_style_values`](../EXAMPLES.md#regress-line-style-values).

## Menus

### Setting a menu item's mode by index does nothing

cfltk's `Fl_Menu_X_set_mode` calls the getter `mode(i)` instead of the setter. Item flags are set
through the item itself here. **Fixed in code.**
[Findings 5.1](../FINDINGS.md#51-fl_menu_x_set_mode-calls-the-getter-cfltk-bug).
Test: [`upstreambugs/menu_set_mode_noop`](../EXAMPLES.md#upstreambugs-menu-set-mode-noop).

### Menu callbacks and removed items

FLTK frees menu items on `remove`, `clear` and re-`add` without telling the binding, so their
closures would leak. Menu callbacks here are registered under integer ids, and every change to the
menu sweeps ids that are gone. **Fixed in code** ([Menu.scala](../../modules/fltk-core/src/main/scala/fltk/Menu.scala)).
[Findings 5.2](../FINDINGS.md#52-menu-item-callbacks-leak-on-remove--clear--re-add-binding-pitfall).
Tests: [`regress/menu_callbacks_freed`](../EXAMPLES.md#regress-menu-callbacks-freed),
[`regress/rebuild_submenu`](../EXAMPLES.md#regress-rebuild-submenu).

### Don't change a menu from its own callback

FLTK keeps using the picked item after the callback returns. `add`, `insert`, `remove`, `clear` and
`clearSubmenu` throw `IllegalStateException` when called from one of the same menu's callbacks (an
item's or the menu's). Do it after the callback: `App.execute(() => menu.add(...))`. Relabeling is
allowed. **Guarded.** [Findings 5.5](../FINDINGS.md#55-dont-change-a-menu-from-its-own-callback-fltk-rule-med-high). Tests:
[`regress/research_fixes`](../EXAMPLES.md#regress-research-fixes),
[`regress/review_fixes`](../EXAMPLES.md#regress-review-fixes).

### The macOS menu bar ignores item setters

A `SysMenuBar` item changed through its `MenuItem` (activate, label, flags) keeps its old state in the
native menu: FLTK refreshes it only from the menu's own `add`/`insert`/`remove`. Rebuild the item
instead. **Documented.** [Findings 5.6](../FINDINGS.md#56-the-macos-system-menu-bar-needs-update-after-item-setters-fltk-behaviour-med).

### Popup of an empty menu

Returns nothing and doesn't crash. **Checked.**
[Findings 5.4](../FINDINGS.md#54-popup-of-an-empty-menu-fltk-behaviour).
Test: [`regress/empty_menu_popup`](../EXAMPLES.md#regress-empty-menu-popup).

`Fl_Menu_Item_new` arrays can't grow ([Findings 5.3](../FINDINGS.md#53-adding-to-a-menu-array-made-by-fl_menu_item_new-overflows-it-cfltk-bug)):
**not exposed**.

## Text widgets

### A buffer must outlive its displays

A text display uses its buffer in its destructor, so closing the buffer first is a use-after-free.
[`TextBuffer.close`](api:TextBuffer.close) throws while a display still uses the buffer. **Guarded.**
[Findings 6.3](../FINDINGS.md#63-a-text-display-uses-its-buffer-in-its-destructor-fltk-behaviour).
Test: [`regress/close_attached_buffer`](../EXAMPLES.md#regress-close-attached-buffer).

### `setHighlightData` leaks a style table per call

cfltk allocates a new style table on every call and never frees the old one.
[`setHighlightData`](api:DisplayExt.setHighlightData) skips a call that repeats the same buffer
and entries, but each call with new entries still leaks one table. Set the styles once per display.
**Partly fixed, documented.**
[Findings 6.1](../FINDINGS.md#61-set_highlight_data-leaks-a-style-table-per-call-cfltk-bug).

### Modify callbacks fire on selection too

Selecting text calls the buffer's modify callbacks with nothing inserted or deleted. Test
`inserted != 0 || deleted != 0` to react to edits only. **Documented.** [Findings 6.5](../FINDINGS.md#65-modify-callbacks-also-fire-when-the-selection-changes-fltk-behaviour-med).

### Copying text within one buffer

FLTK's `copy()` uses `memcpy` on overlapping memory when the source is the buffer itself.
`TextBuffer.copyFrom` copies through a temporary buffer then. **Fixed in code.** [Findings 6.6](../FINDINGS.md#66-fl_text_buffercopy-uses-memcpy-on-overlapping-memory-fltk-bug-fixed-on-master-only).

### Style buffers need one byte per text byte

A style buffer needs one style byte for every byte of text, newlines and every byte of a multi-byte
UTF-8 character included. Only the style of a character's first byte is read, so the others can hold
anything (FLTK's documentation suggests 0). **Documented.**
[Findings 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation).

### Removing modify callbacks

fltk-rs's `remove_modify_callback` can never remove anything. Here modify callbacks are registered
under integer ids and removed with the same id. **Fixed in code.**
[Findings 6.2](../FINDINGS.md#62-rusts-remove_modify_callback-can-never-remove-anything-fltk-rs-bug).

`undo` on a fresh editor is safe ([Findings 6.4](../FINDINGS.md#64-undo-on-a-fresh-editor); test
[`regress/undo_fresh_editor`](../EXAMPLES.md#regress-undo-fresh-editor)).

## Browsers, trees and tables

### Browser lines start at 1

Browser lines are numbered from 1. In cfltk, line 0 or `size + 1` crashes `hide`, `show` and the icon
calls. Out-of-range lines are ignored by setters here, and getters give `None` or `false`.
**Guarded** ([Browser.scala](../../modules/fltk-core/src/main/scala/fltk/Browser.scala)).
[Findings 7.1](../FINDINGS.md#71-browser-line-numbers-are-1-based-line-0-and-size1-crash-in-hideshowicon-calls-fltkcfltk).
Test: [`regress/browser_line_range`](../EXAMPLES.md#regress-browser-line-range).

Per-line data is kept on the Scala side and freed when lines are removed, cleared or loaded.
**Fixed in code.** [Findings 7.2](../FINDINGS.md#72-browser-per-line-data-must-be-freed-on-removeclearload).
Test: [`regress/browser_data`](../EXAMPLES.md#regress-browser-data).

### Don't change a browser's lines from its own callback

When the keyboard moves the selection, FLTK calls back and then scrolls to the selected line, so a
line freed by the callback would be used after free. `remove`, `clear`, `load` and `setText` throw
`IllegalStateException` from the browser's own callback; `add` is allowed. Do the rest after the
callback: `App.execute(() => ...)`. **Guarded.** Test:
[`regress/review_fixes`](../EXAMPLES.md#regress-review-fixes).

### Tree items die with their tree position

`Fl_Tree_Item*` belongs to the tree: `remove`, `clear` and `replace` free it. A
[`TreeItem`](api:TreeItem) handle reports `isDeleted` and throws `TreeItemDeletedException` instead of
reading freed memory. **Guarded.**
[Findings 7.4](../FINDINGS.md#74-tree-item-handles-after-removal-binding-pitfall).
Test: [`regress/tree_item_after_remove`](../EXAMPLES.md#regress-tree-item-after-remove).

### `Fl_Tree_close` always runs the callback

cfltk ignores the `docallback` argument of `Fl_Tree_close`. **Documented.**
[Findings 7.3](../FINDINGS.md#73-fl_tree_close-always-runs-the-callback-cfltk-bug).
Test: [`upstreambugs/tree_close_ignores_docallback`](../EXAMPLES.md#upstreambugs-tree-close-ignores-docallback).

## Layout

### `Flex` defaults differ between FLTK and fltk-rs

FLTK's `Fl_Flex` starts as a column with no gap. fltk-rs's `Flex::new` makes a row. Here
`Flex(...)` follows Rust: a row with a 5 px gap. Use `.column()` or `Flex.column()` for a column.
Code ported from C++ or go-fltk must spell out FLTK's defaults, or it lays out sideways without any
error. **Documented** (in [`FlexStatics.apply`](api:FlexStatics.apply)).
[Findings 8.6](../FINDINGS.md#86-fl_flex-defaults-differ-between-fltk-and-fltk-rs-binding-pitfall).
Caught by the `go/crud` screenshot in the [examples catalog](../EXAMPLES.md#go-crud).

After changing the children of a shown `Flex` (adding, hiding, `fixed`), call
[`layout()`](api:FlexMethods.layout).

### A `Scroll` starts at its top-left-most child

`Fl_Scroll` computes its scroll area from its children, so a margin left above or beside them is
lost: after the first draw the position is negative, and `scrollTo(0, 0)` puts the first child
against the edge. Put the content in one `Group` at the Scroll's top-left corner. **FLTK behaviour.**
[Findings 14](../FINDINGS.md#14-seen-while-writing-the-recipes).
Test: [`learn/recipes/scrolling_area`](../EXAMPLES.md#learn-recipes-scrolling-area).

## Events and input

### What `handle` returns matters

FLTK sends Drag and Release only to a widget that returned true for Push, Move and Leave only after
Enter, and keys only after Focus. With cfltk's default, FLTK's own handler runs first and the result
is FLTK's result OR yours, so a hook can't stop FLTK's handling. Call `superHandleFirst(false)` to run
your hook first; FLTK's handler then runs only if the hook returns false. **Documented.**
[Findings 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation).
See [Callbacks and events](tutorial-callbacks.md).

### A table calls back on both the push and the release

A click on a `Table` cell or header calls back when the mouse goes down and again when it comes up
over the same row. Code that toggles or sorts must react to one of them (`App.event == Event.Push`),
or the click is undone. **FLTK behaviour.**
[Findings 14](../FINDINGS.md#14-seen-while-writing-the-recipes).
Test: [`learn/recipes/planet_table`](../EXAMPLES.md#learn-recipes-planet-table).

### A double click is still counted during later key events

`App.eventClicks` changes only on a mouse down, so a callback caused by a key after a double click
still sees the double click. Check the event too (`App.event == Event.Released`).
**FLTK behaviour.** [Findings 14](../FINDINGS.md#14-seen-while-writing-the-recipes).
Test: [`learn/recipes/contact_list`](../EXAMPLES.md#learn-recipes-contact-list).

### Esc and Cmd-Q go through the window callback

Setting a window's callback replaces its default "hide". Esc and the close button then run your
callback, and on macOS so does Cmd-Q (for each window, until one stays open). Your callback must hide
the window itself. **Documented** (on [`WindowExt`](api:WindowExt)).
[Findings 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation).
Test: [`regress/window_callback_close`](../EXAMPLES.md#regress-window-callback-close).

### Drag and drop

The dropped text is reliable only in the final `Paste` event. A widget must return true on `DndEnter`
to get the later DnD events. Don't open dialogs while handling `DndRelease`. Dropped file names come
one per line. **Documented.**
[Findings 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation).

### macOS: Ctrl-click is not a right click

Check for Ctrl plus button 1 yourself if you want it to act like a right click. **Documented.**

### The environment changes rendering

`FLTK_SCHEME`, `FLTK_SCALING_FACTOR`, the `Fl::option` defaults in FLTK's preference file, and
Cmd +/−/0 all change what is drawn. The smoke tests clear the two variables. **Documented.**
[Findings 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation).

## Scala-specific

### `import fltk.*` shadows `scala.sys`

The raw bindings live in the package `fltk.sys`, so after `import fltk.*` the name `sys` means
`fltk.sys`. Write `scala.sys.exit`, `scala.sys.props` and so on. **Documented.**
[Findings 11](../FINDINGS.md#11-bugs-found-in-this-repos-own-code-fixed).

## The fp layer

These come from [fp and core side by side](../FP-VS-CORE.md#changes-to-fltk-effect).

- **The effect layer owns the callback and the `handle` hook** of every widget whose `callbacks` or
  `events` you use. Don't set those yourself with `exec(_.setCallback(...))`.
  [`subscribeClaimedEvents`](api:effect.Widget.subscribeClaimedEvents) owns the `handle` hook while in use,
  so it can't be combined with `events` on the same widget. See
  [Rules of the fp layer](concepts-fp-rules.md).
- **Subscribe before you act.** A stream started later misses earlier callbacks. Use the
  `subscribe...` variants, which return a `Resource` already subscribed when acquired. Test:
  `regress/effect_no_lost_events`.
- **A window with listeners on `closeRequests` doesn't close by itself.** You decide what to do.
- **Cancelling a dialog hides the top modal window.** If another modal window was opened over it,
  that one is hidden instead. Test: `regress/effect_dialog_cancel`.
- **A `gui.exec` thunk can't be interrupted once it runs.** Keep it short, and use `gui.modal` for
  blocking calls.
- **Streams of widgets FLTK created end late**: such a widget's deletion is noticed only when it is
  next used.

## Missing from cfltk

cfltk 1.5.24 has no C function for these, so neither this library nor fltk-rs has them:
`Fl_Browser::show(line)` (showing a hidden line again; `makeVisible` exists), unchecking one
`Fl_Check_Browser` item, a menu item's shortcut getter, `Fl_Menu_::replace`, `Fl::add_fd`,
`Fl_Counter::lstep`, `Fl_Flex`'s `fixed(w)` getter and `need_layout`, `FL_WHEN_CLOSED`,
`Fl_Preferences::flush()` and `Fl_Sys_Menu_Bar::update()`. [Findings 9](../FINDINGS.md#9-missing-from-cfltk-1524-no-c-function).

`Fl::option` is `App.option(AppOption.X)` / `App.setOption`, `Fl::event_dispatch` is
`App.setEventDispatch`, and an `OverlayWindow` draws its overlay with `drawOverlay { ... }` and
`redrawOverlay()`. cfltk has no function to set event data (`Fl::e_text`, `e_keysym`, ...) or to load
GIFs as animated (`Fl_GIF_Image::animate`), and nothing here goes around cfltk, so those can't be done.
[Findings 12](../FINDINGS.md#12-seen-while-porting-fltks-own-test-and-examples-programs).

## Preferences

[`Preferences.fromPath`](api:Preferences.fromPath) writes `dir/app.prefs` with no vendor folder.
Group headers read back as `[./Name]`. The file is written only when the root is closed: FLTK has
`Fl_Preferences::flush()`, but cfltk doesn't bind it. [Findings 10](../FINDINGS.md#10-preferences).
