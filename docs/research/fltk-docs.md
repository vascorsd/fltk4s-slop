<!--
Research notes, written by an AI agent on 2026-12-18. It read the official FLTK 1.4 manual at
https://www.fltk.org/doc-1.4/index.html (every chapter linked from the index, and the class and
group reference pages listed in section 1), compared it with ../FINDINGS.md and ../manual/, and
checked the claims that matter against the pinned FLTK 1.4.5 and cfltk 1.5.24 sources.
Kept here so that others writing FLTK bindings can use it.
The FLTK documentation belongs to the FLTK project (FLTK license, LGPL 2 with exceptions); only
short fragments are quoted. Images are linked, not copied.
-->

# What the official FLTK 1.4 manual says, compared with this repo

Date: 2026-12-18. Pages were downloaded as untrusted data, converted to text, and read. Nothing was
built or run.

> Line numbers into `modules/` are as of commit 743982f. Most items have been acted on since; each is
> marked **Status (2026-12-19)**.

## 1. Sources and how to read this file

- **Manual:** `https://www.fltk.org/doc-1.4/`. In this file, a link like `common.html#common_labels`
  means `https://www.fltk.org/doc-1.4/common.html#common_labels`. The site says "FLTK 1.4.5", but the
  pages were generated from a later git revision of the 1.4 branch. The text spot-checked matches the
  manual source in the pinned tree (for example `documentation/src/advanced.dox:70`).
- **Pinned sources:** `[FL]` = `native/fltk-sys-1.5.24/cfltk/fltk/` (FLTK 1.4.5, a4b9c297),
  `[CF]` = `native/fltk-sys-1.5.24/cfltk/` (cfltk 1.5.24, f14494e8). They come from
  `native/fetch.sh`.
- **Labels:** "verified 1.4.5" means the claim was read in the pinned source at the given
  `file:line`. "Doc only" means only the manual says so.
- **Read:** all chapters (intro, basics, common, editor, drawing, events, subclassing, opengl,
  fluid, advanced, unicode, osissues, migration_1_4, development, examples, FAQ, resize,
  coordinates, fltk-options, enumerations). Class pages: `Fl`, `Fl_Widget`, `Fl_Group`,
  `Fl_Window`, `Fl_Double_Window`, `Fl_Widget_Tracker`, `Fl_Image`, `Fl_Shared_Image`,
  `Fl_RGB_Image`, `Fl_Anim_GIF_Image`, `Fl_Text_Buffer`, `Fl_Text_Display`, `Fl_Text_Editor`,
  `Fl_Menu_`, `Fl_Menu_Item`, `Fl_Sys_Menu_Bar`, `Fl_Browser`, `Fl_Browser_`, `Fl_Tree`,
  `Fl_Tree_Item`, `Fl_Table`, `Fl_Flex`, `Fl_Grid`, `Fl_Pack`, `Fl_Scroll`, `Fl_Tabs`, `Fl_Tile`,
  `Fl_Tooltip`, `Fl_Input_`, `Fl_Preferences`, `Fl_Native_File_Chooser`, `Fl_Image_Surface`,
  `Fl_Copy_Surface`, `Fl_Surface_Device`. Groups: `fl_del_widget`, `fl_multithread`, `fl_events`,
  `fl_windows`, `fl_attributes`, `fl_screen`, `fl_clipboard`, `group_comdlg`.
- **Read only for what matters to a binding:** the FLUID and OpenGL chapters (this repo has no
  FLUID or OpenGL support), and the development chapter. Not read: the generated pages of classes
  not listed above.

## 2. Confirmations: FINDINGS items the manual documents

These let FINDINGS and the manual cite FLTK's own words.

| FINDINGS | What the manual says | Doc URL |
|---|---|---|
| 1.1, 1.2 | Worker threads take `Fl::lock()`; `main()` calls `Fl::lock()` once before the loop. | `advanced.html#advanced_multithreading_lock` |
| 1.3 | The awake ring holds "over a thousand" entries, then `Fl::awake` returns -1. | `group__fl__multithread.html#ga22a404bcaf6641369e0725627d881556` |
| 1.4 | `remove_timeout(cb)` with no data removes every timeout using `cb`. | `classFl.html#acc9aec286a10ff0eefb3e9f4d93f5b29` |
| 1.5 | `Fl::wait()` returns immediately if no windows are shown (and no timeouts etc.). | `classFl.html#a108a84216f0b3fa1cb0c46ab7449a312` |
| 1.8 | Caveats: no window show/hide or dialogs from worker threads; only `Fl::awake` to talk to main. | `advanced.html#advanced_multithreading_caveats` |
| 2.1 | Labels and titles are "stored unchanged", not copied; use `copy_label()`. Menu labels added with `add()` are copied. | `basics.html#basics_creating`, `classFl__Widget.html#a8b8d231929f3a5f5726811af50161ec9`, `structFl__Menu__Item.html#details` |
| 2.2 | `column_widths` takes a static array in the manual's own example (no explicit "not copied" sentence). | `classFl__Browser.html#details` |
| 2.5 | `fl_message`, `fl_alert` etc. take a printf-style format. | `group__group__comdlg.html` |
| 3.1 | `bind_image()` makes the widget own an image; `image()` does not. cfltk `set_image` does `bind_image(img->copy())` (`[CF]/include/cfltk/cfl_macros.h:253-254`, verified). | `classFl__Widget.html#a3b39a8940aeb832156ece4945e8beb88` |
| 3.8 | `Fl_Image::ld()` must be positive; 0 means "rows are packed". | `classFl__Image.html#aa4bc0fa11331f6c25f9f191f4d0c371c` |
| 3.13 | Animated GIF frames draw on a canvas widget that must outlive the image. | `classFl__Anim__GIF__Image.html#a04a4b1ad10edd36daa6e08f2dcd1e4e1` |
| 4.4 | Box type table (1.4 adds more types than cfltk exposes). | `common.html#common_boxtypes` |
| 6.1 | The highlight style table is "managed by the caller". | `classFl__Text__Display.html` (`highlight_data`) |
| 6.3 | A display uses its buffer in its destructor; the buffer must outlive it. | `classFl__Text__Display.html#aa473b5387fd9f06daea61036b8271b05`, `#a0244a43078c78af8f528f933a6719490` |
| 7.1 | Browser lines are numbered from 1. | `classFl__Browser.html#details` |
| 8.3 | `Fl_Scroll` keeps its scrollbars as children; `clear()` keeps them; `delete_child` refuses them. | `classFl__Scroll.html#a5086557479a720ca2bd79e3ab4e7bcc7`, `#a2db34bcdcd1d78d17b4152d0238833a9`, `classFl__Group.html#aa6c65fb423de88c51dca35665d7fd3fd` |
| 8.6 | `Fl_Flex` defaults to `VERTICAL` in FLTK. | `classFl__Flex.html#details` |
| 8.7, 13 | `Fl::delete_widget` defers deletion to the next `Fl::wait`/`check`/`flush`; delete only the top group, not its children too. | `group__fl__del__widget.html#ga609413ac47ba433d1e7da8678a27164f` |
| 13 (window lands in current group) | A window created while a group is current becomes a subwindow. | `classFl__Window.html#a9718a55f909d150394f4a67ba762aa0c` |
| 13 (widgets with no parent) | `~Fl_Group` deletes its children; widgets not in a group must be deleted by the program. | `classFl__Group.html#af48163bbf0a8d18844b5d751946897c0`, `#a9a71aac1ca586825ff0c790f8f99f9cf` |
| 13 (Esc and Cmd-Q) | Escape sends the window callback; the `callback_reason` idiom tells Esc from the close button. On macOS Cmd-Q sends `FL_CLOSE` to every window. | `FAQ.html#faq_escape`, `osissues.html#osissues_macos`, `classFl__Window.html#details` |
| 13 (handle return values) | Return 1 from `FL_PUSH` to get drag/release, from `FL_ENTER` to get `FL_MOVE`, from `FL_FOCUS` to accept focus, from `FL_KEYBOARD` to stop propagation. | `events.html#events_fl_push`, `#events_fl_enter`, `#events_fl_focus`, `#events_fl_keydown` |
| 13 (DnD) | Return 1 from `FL_DND_ENTER`/`DRAG`/`RELEASE`, read data in `FL_PASTE`. | `events.html#events_dnd`, `#events_fl_dnd_enter`, `#events_fl_dnd_release`, `#events_fl_dnd_files` |
| 13 (labels, `@` symbols) | `@` starts a symbol in labels; `@@` for a literal `@`. | `common.html#common_labels` |
| 13 (line styles) | Reset the line style to solid after drawing; dashes come in pairs. | `drawing.html#drawing_lines` |
| 13 (scaling, env vars) | `FLTK_SCALING_FACTOR`, Ctrl/Cmd +/-/0 rescale; `fltk-options`. | `drawing.html#drawing_DrawingUnit`, `events.html#events_fl_shortcut`, `fltk-options.html` |
| 13 (macOS Ctrl-click) | Ctrl-click is a right click on macOS. | `osissues.html#osissues_macos` |
| 13 (idle callbacks) | Idle callbacks run when nothing else happens; they make `Fl::wait` return at once. | `classFl.html#a4e7a1b5d18c2f073238a8466a62a3e7a` |
| versions.md | 1.4 timers need the event loop; `Fl_Preferences` `_L` roots. | `migration_1_4.html#migration_1_4_timeout`, `#migration_1_4_preferences` |
| Image `release()` | Use `release()`, not `delete`, on images. cfltk image delete calls `release()` (`[CF]/src/cfl_image.cpp:87-88`, verified). | `classFl__Image.html#ab422d461c36baf0f27c29e79ef25b754` |
| Tooltips | cfltk uses `copy_tooltip` (`[CF]/include/cfltk/cfl_macros.h:178-179`, verified), so tooltips are safe. | `classFl__Widget.html#a794140ed451d427e9990ea01c06ac390` |

## 3. Contradictions and nuances

| # | Ours | Manual | Source 1.4.5 supports | Suggested change |
|---|---|---|---|---|
| a | FINDINGS 1.2 and `docs/manual/concepts-threading.md` (Rule 1): never call `Fl::lock()` twice on the GUI thread. | Recursive locking in `main()` "is benign" if each `lock()` is balanced by `unlock()` (`advanced.html#advanced_multithreading_lock`; `[FL]/documentation/src/advanced.dox:70`). | **The manual.** FLTK's lock is a recursive pthread mutex (`[FL]/src/drivers/Posix/Fl_Posix_System_Driver.cxx:350-367, 399-433`). cfltk's `LOCK(x)` takes and releases it around almost every call (`[CF]/src/cfl_lock.cpp:6-14`), and `tools/bindgen/Bindgen.scala:44-49` already says so. The hazard is an *unbalanced* extra lock (reasoned, not run): the GUI thread would keep the mutex while it sleeps in `Fl::wait`, and workers would block. | Reword 1.2 to "never leave an extra, unbalanced `Fl::lock()` on the GUI thread". The advice (don't do it) stays. |
| b | FINDINGS 1.3 and `concepts-threading.md:78`: the ring holds 1024 entries. | "over a thousand" (`group__fl__multithread.html#ga22a404bcaf6641369e0725627d881556`). | **1023 usable.** `AWAKE_RING_SIZE` is 1024, but the full test is `next_head == tail`, so one slot is always empty (`[FL]/src/Fl_lock.cxx:84-91`). `UpstreamBugs.scala` asserts `accepted <= 1024`, which still passes. | Say 1023. Tighten the test if wanted. |
| c | FINDINGS 3.1 and `concepts-ownership.md:121-125`: setting an image gives FLTK a copy, so closing or changing yours is fine. | `Fl_Shared_Image::copy()` returns a shared, pooled object (`classFl__Shared__Image.html#a6455f59e6900f0787ead588af121e18f`). | **The manual.** `copy()` calls `copy(w(),h())` (`[FL]/FL/Fl_Image.H:266`); for a shared image that is `get(name,W,H)`, which returns *the same object* with its refcount raised (`[FL]/src/Fl_Shared_Image.cxx:374-379, 579-586`). The widget later calls `release()` (`[FL]/src/Fl_Widget.cxx:315-317`). Refcounting keeps widgets safe, but it is not a copy: changes to the shared image show in every widget. See also new item N2. | Add "except `SharedImage`: the widget shares the pooled image" to 3.1 and the ownership chapter. |
| d | FINDINGS 10: "There is no flush: the file is written only when the root is deleted." | `Fl_Preferences::flush()` exists (`classFl__Preferences.html#abc2e8744ccf075f633cad706b81d0d9e`). | **The manual** for FLTK (`[FL]/FL/Fl_Preferences.H:270`). cfltk has no binding for it. | Move to section 9 ("missing from cfltk"). |
| e | FINDINGS 13: style buffers need a style byte for every byte, including each byte of a UTF-8 character. | Continuation bytes of a UTF-8 character "should" be 0 (`classFl__Text__Display.html#ae09d61739b737a32868ffe0295a25dec`). | **Both work.** The display reads the style at the first byte of each character only (`[FL]/src/Fl_Text_Display.cxx:2122-2126`, `position_style` at 2666-2700). The length must still match byte for byte. | Say: one style byte per text byte; only the first byte of a character is read. |
| f | Our core defers `delete()` inside callbacks (FINDINGS 8.7). | The manual contradicts itself: "You cannot delete a widget inside a callback" (`common.html#common_callbacks`) versus "It is legal to delete the widget in the callback" with a `Fl_Widget_Tracker` (`classFl__Widget.html#a6eb54e06a2655a2d459d2383b3df1115`). | Both are consistent with deferring. `do_callback` checks a tracker after the callback, so immediate deletion of the *calling* widget is survivable in plain C++; other widgets on the call stack are not protected. | Keep deferring; cite both. |
| g | FINDINGS 3.7 calls zero alpha on macOS "FLTK behaviour". | `fl_read_image`'s alpha argument is the value written to the alpha channel (`drawing.html#drawing_direct_image_reading`). | Not re-checked here. | Call 3.7 a deviation from documented behaviour (FLTK macOS bug). |

> **Status (2026-12-19):** suggestions a, b, c, d, e and g are applied in FINDINGS (1.2, 1.3, 3.1, 10,
> 13 and 3.7) and in the manual's threading and ownership chapters. f needed no change.

## 4. New items not yet in FINDINGS

Rating is for a garbage-collected binding. "Here" says what the code did on 2026-12-18.

> **Status (2026-12-19):** every item below is now in FINDINGS: N1 → 8.11, N2 → 3.15, N3 → 1.1 and
> section 11, N4 → 5.5, N5 → 1.12, N6 → 8.8, N7 → 6.5, N8 → 5.6, N9 → 8.9, N11 → 4.6, N13 → 8.10,
> N14 → 10, and N10, N12, N15, N16, N17 → 13. N2 to N6 and N13 are fixed in the core, with tests.

### N1. cfltk `Fl_watch_widget_pointer` / `Fl_release_widget_pointer` register a stack slot (cfltk bug, HIGH, verified 1.4.5)

- **Where:** `[CF]/src/cfl.cpp:895-905` passes its by-value parameter `w` to
  `Fl::watch_widget_pointer(Fl_Widget *&w)` (`[FL]/FL/Fl.H:1388-1389`). FLTK stores the address of
  that parameter (`[FL]/src/Fl.cxx:1925-1936`). When the widget dies, `clear_widget_pointer` writes
  NULL through a dead stack address (`[FL]/src/Fl.cxx:1996-2004`), and `release` can never match.
- **Doc:** `classFl.html` (`watch_widget_pointer`) requires the address of a long-lived pointer.
- **Here:** exposed raw in `modules/fltk-sys/src/main/scala/fltk/sys/fl.scala:196`; the core does
  not call it and uses `Fl_Widget_Tracker_new` instead. Same bug class as
  [other-bindings B7](other-bindings.md) (fltkhs). Add to FINDINGS and never call it.

### N2. cfltk frees tree icons and window shapes with `delete`, which breaks shared images; tree open/close icons leak (cfltk bug, HIGH, verified 1.4.5)

- **Where:** `Fl_Tree_set_usericon` (`[CF]/src/cfl_tree.cpp:410-414`), `Fl_Tree_Item_set_usericon`
  (`[CF]/src/cfl_tree.cpp:1059-1063`) and the window `set_shape` macro
  (`[CF]/src/cfl_window.cpp:192-196`) store `img->copy()` and later `delete old`.
  For an `Fl_Shared_Image`, `copy()` is the pooled object itself (contradiction c), and
  `~Fl_Shared_Image` does not remove it from the pool (`[FL]/src/Fl_Shared_Image.cxx:209-212`,
  compare `release()` at 220-242). Replacing the icon frees an image the pool and other widgets
  still use: a use-after-free.
- `Fl_Tree_set_openicon` and `Fl_Tree_set_closeicon` (`[CF]/src/cfl_tree.cpp:424-438`) store a
  copy and never free the previous one: a leak per call.
- **Doc:** tree item icons: "No internal copy is made, caller must manage"
  (`classFl__Tree__Item.html#a36253e554fa4bd6132851b63bd9be99d`).
- **Fix:** in `Tree.setUserIcon` / `setOpenIcon` / window `shape`, convert a `SharedImage` to an
  RGB image first, or reject it. Not yet tested here.

> **Status (2026-12-19):** fixed: those setters pass a `SharedImage` as an RGB copy
> (`regress/research_fixes`: SIGSEGV without the fix). See FINDINGS 3.15.

### N3. Text file loads can open a modal alert from a non-`@blocking` call (FLTK behaviour, HIGH/MED, verified 1.4.5)

- **Where:** `loadfile`, `insertfile` and `appendfile` call `transcoding_warning_action` when the
  file was not UTF-8 (`[FL]/src/Fl_Text_Buffer.cxx:2037-2038`). The default action is
  `fl_alert(...)` (`:199-202`, set at `:233`): a nested event loop that waits for the user.
- **Doc:** `classFl__Text__Buffer.html#a11241a972d065c3914ce6645216511d2`.
- **Here:** `TextBuffer.loadFile` / `insertFile` / `appendFile` call these, and they are not in the
  `@blocking` set (`tools/bindgen/Bindgen.scala:37-55`). cfltk has no setter for the warning action.
  Reasoned, not run: a GC started by a worker thread would wait until the user dismisses the alert.
- **Fix:** add the three functions to the `@blocking` set, or check that the file is UTF-8 first.

> **Status (2026-12-19):** fixed: the three loaders (and every `*_handle_event`) are `@blocking`
> (`regress/gc_during_nested_loop`). See FINDINGS 1.1 and section 11.

### N4. Don't change a menu from its own callback (FLTK rule, MED-HIGH, doc text in source)

- **Where:** the doc comments of `Fl_Menu_::add`, `insert`, `clear`, `clear_submenu`
  (`[FL]/src/Fl_Menu_add.cxx:236, 440`; `[FL]/src/Fl_Menu_.cxx:560`). `picked()` stores
  `value_ = v` and uses it after the callback returns (`[FL]/src/Fl_Menu_.cxx:385-410`); a
  reallocation inside the callback leaves `value()`/`mvalue()` and the popup's result dangling.
- **Doc:** `classFl__Menu__.html#a67b693829c184e98bb9b9cd0eb165a84`,
  `#ac380c9009765c4288577f01af9a3e4d5`, `#a0e96567cab88c6b60e0be3dfcda00a99`.
- **Here:** `regress/MenuPitfalls.scala:96` rebuilds outside a callback only. The core does not
  guard this. **Fix:** defer the rebuild (`App.execute` or a 0-second timeout), document it, and
  consider deferring automatically like `delete()`.

> **Status (2026-12-19):** fixed: the menu mutators throw `IllegalStateException` from the menu's own
> callback (`regress/research_fixes`, `regress/review_fixes`). See FINDINGS 5.5.

### N5. `App.runUntilQuit` ignores Cmd-Q (binding gap, MED, verified 1.4.5)

- **Where:** on macOS, Quit sends `FL_CLOSE` to each window and, if all closed, sets
  `Fl::program_should_quit(1)` (`[FL]/src/Fl_cocoa.mm:1611-1627`). Our `loop`
  (`modules/fltk-core/src/main/scala/fltk/App.scala`, around lines 104-116) never checks it, so a
  program using `runUntilQuit` keeps running with no windows. `App.run` (until no windows) is fine.
- **Doc:** the recommended loop is `while (!Fl::program_should_quit()) Fl::wait(1e20);`
  (`classFl.html#a7a3b1236b41800d24267288c564b187a`, `#a2e47798ab952686bc084e061a4a88da7`).
- **Fix:** also stop when `Fl_should_program_quit()` is nonzero (`AppExtras.scala:208-209` has it).

> **Status (2026-12-19):** fixed: `run`, `runUntilQuit` and `waitEvent` check the flag
> (`regress/program_should_quit`). See FINDINGS 1.12.

### N6. `show()` resets the current group (FLTK behaviour, MED, verified 1.4.5)

- **Where:** `[FL]/src/Fl_cocoa.mm:3088` (`Fl_Group::current(0)` while making the window); the
  `Fl_Window(w,h)` constructor resets it too (`[FL]/src/Fl_Window.cxx:81-82`).
- **Doc:** `classFl__Window.html#aa773a3f4d474e4f91d62064c1c829c1b`.
- **Effect:** calling `show()` (or a modal dialog) inside `group.within { ... }` makes widgets
  created afterwards parentless, and `end()` then sets the current group to the group's parent.
  Worth a gotcha entry and a regression test.

> **Status (2026-12-19):** fixed: `show()` puts the current group back (`regress/research_fixes`).
> See FINDINGS 8.8.

### N7. Modify callbacks fire on selection changes (FLTK behaviour, MED, verified 1.4.5)

- **Where:** selecting text calls modify callbacks with `inserted = deleted = 0` and `restyled > 0`
  (`[FL]/src/Fl_Text_Buffer.cxx:1678-1704`). A "dirty" flag must test `inserted || deleted`.
- **Doc:** the editor tutorial does exactly this (`editor.html#editor_text_widget`). Buffers must
  not be changed from a modify callback (`classFl__Text__Display.html#a517a780e90c5e8bdfd63590dd42feaee`).
- **Here:** check `docs/manual/tutorial-text-editor.md` and `TextBuffer.addModifyCallback` examples.

### N8. macOS system menu bar needs `update()` after item setters (FLTK behaviour, MED, verified 1.4.5)

- **Where:** `[FL]/FL/Fl_Sys_Menu_Bar.H:55`. Changing an item through `Fl_Menu_Item` setters
  (`activate`, `set`, `label`) does not reach the native menu. The driver refreshes only in its own
  mutators (`add`, `insert`, `remove`, `replace`, `mode`, `shortcut`, `setonly`, `clear_submenu`:
  `[FL]/src/Fl_MacOS_Sys_Menu_Bar.mm:470-530`).
- **Here:** cfltk has no `update` binding, and our FINDINGS 5.1 workaround sets item flags directly,
  so a `SysMenuBar` won't show those changes. `Fl_Sys_Menu_Bar::mode()` would call `update()`, but
  cfltk's `set_mode` is broken (FINDINGS 5.1); no tested workaround yet.

### N9. Moving children by hand needs `init_sizes()` (FLTK behaviour, MED, verified 1.4.5)

- **Where:** a group caches child positions on its first resize (`[FL]/src/Fl_Group.cxx:692-770`).
  After moving or resizing a child yourself, the next window resize puts it back unless you call
  `init_sizes()`.
- **Doc:** `classFl__Group.html#ad6b50dddf8f0914dc6a7b89ab3663930`; diagrams in `resize.html`.
- **Here:** `Group.initSizes` exists (`Group.scala:54`); the manual doesn't mention it.

### N10. Setters don't redraw (FLTK rule, MED, doc only)

- Most setters do not call `redraw()`; `value()` and `label()` do (`basics.html#basics_redrawing`).
  After changing size or position of a shown widget, redraw the parent
  (`common.html#common_sizeposition`). Not in our manual.

### N11. Drawing state must be balanced, including on exceptions (FLTK rule, MED, doc only)

- The clip stack (`drawing.html#drawing_clipping`), the matrix stack (max 32 levels) and
  `push_current` (max 16, `classFl__Surface__Device.html#a7d900af6e878df0a392bd2b4dbfa1172`) must be
  balanced before returning to FLTK. The current font is not kept between draws; set it before
  measuring text (`drawing.html#drawing_fonts`).
- **Here:** FINDINGS 8.5 catches exceptions in hooks but does not restore these stacks.
  `docs/manual/concepts-drawing.md` lists the rule; a hook that throws mid-`pushClip` still leaves
  the stack unbalanced. `Draw.clipped` and `Surface.drawing` use try/finally and are fine.

### N12. Pairs of box types (FLTK rule, MED, doc only)

- `fl_down()` and `fl_frame()` rely on box types coming in up/down pairs (and quads for custom
  types) (`common.html#common_fl_down`, `#common_custom_boxtypes`). Adds to other-bindings H5.

### N13. Deleting a parent and then its child in one callback (binding pitfall, MED, reasoned)

- FLTK says delete only the top group (`group__fl__del__widget.html#ga609413ac47ba433d1e7da8678a27164f`).
  Our `Widget.delete()` (`Widget.scala:266-277`) first removes the widget from its parent; when the
  parent's deletion is pending, the parent handle is already marked deleted and `remove` throws
  `WidgetDeletedException`. Safe, but the message is confusing. Not run.

> **Status (2026-12-19):** fixed: deleting a child whose parent's deletion is pending only marks the
> handle dead (`regress/research_fixes`). See FINDINGS 8.10.

### N14. `Fl_Preferences_from_path` uses the deprecated constructor (cfltk, MED, verified 1.4.5)

- `[CF]/src/cfl_prefs.cpp:22-26` calls the 3-argument path constructor, which 1.4 deprecates as
  locale-dependent (`classFl__Preferences.html#a7e2ec1496b7eb3cc5b2b9e8f6584c979`). Preferences are
  not thread-safe. Recipes should use `Preferences(UserL, ...)`.

### N15. Flex and Grid (FLTK rule, LOW-MED, doc only)

- `Fl_Grid` needs `layout()` after children are added, and the children must already belong to the
  grid. Below their minimum size, Flex and Grid layout is undefined; set `size_range`
  (`classFl__Flex.html#details`, `classFl__Grid.html#details`, `#a3548f30178ce3a43b4d70e04ed368274`).

### N16. Window sizing (FLTK rule, LOW-MED, doc only)

- Call `size_range` after `resizable` and before `show` (`classFl__Window.html#a42b397597e3d0004792f3bf2baacaf8c`).
- `maximize()` works only on a shown, resizable top-level window
  (`classFl__Window.html#a90422bd1ad22aa61599ed4bcf2b38068`). This is the "maximized window" recipe.

### N17. Smaller items (LOW unless stated)

| Item | Source |
|---|---|
| `event_text()` may contain NUL bytes; use `event_length()`. | `group__fl__events.html#gae5cf69191d2381f0333dbc83bdd32f75` |
| `event_button()` is only valid for push/release events. | `group__fl__events.html#ga7ae6d99ceb1a2afb8a1dc4455ac941cd` |
| `event_inside(widget)` only works for widgets in the same window. | `group__fl__events.html#ga143c28ca9e41cb919be1c4c72227a475` |
| `FL_DND_*` events can't be used in widgets derived from `Fl_Group`/`Fl_Window`; `Fl_Group` returns 0 after `belowmouse(this)` (`[FL]/src/Fl_Group.cxx:205-219`, verified). A cfltk handle hook that returns 1 may change this (untested). | `events.html#events_dnd` |
| `FL_KEYUP` may go to a different widget than the key down. | `events.html#events_fl_keyup` |
| Timeouts may be added from a worker holding `Fl::lock()` since 1.4. | `classFl.html#aa5c07bd72650c71f4863a50c681cad69` |
| `has_timeout(cb, NULL)` doesn't treat NULL as a wildcard. | `classFl.html#a6a227105cdfc2acde46070114a360370` |
| `remove_next_timeout` returns the data pointer (not in cfltk). | `classFl.html#a6c8645681c8f203fe978c07407ac20d0` |
| Idle callbacks are never called recursively. | `classFl.html#a4e7a1b5d18c2f073238a8466a62a3e7a` |
| `Fl::lock()` returns nonzero if threads are unavailable; `App.init` ignores the result (`App.scala:46`). | `classFl.html` (`lock`) |
| `Fl::flush()` only from the main thread. | `classFl.html#a08d29d807ea3874b8bb16f7457f64bdc` |
| `Fl::check()` and `add_check()` semantics. | `classFl.html#a1dbb83f1d52001c152ccf8415e3ee6f0`, `#a7b689a9e42582fe6e87f7c7eb1dce94f` |
| `wait_for_expose()` before drawing into a just-shown window. | `classFl__Window.html#aafbec14ca8ff8abdaff77a35ebb23dd8` |
| The copy of a GIF image is an `Fl_Pixmap`. | `classFl__Image.html#aceff9719ed8049b1dd52ed1d0804f6e6` |
| Invalid UTF-8 is shown as CP1252 by default; menu shortcuts are BMP only; no bidi/RTL editing. | `unicode.html#unicode_illegals` |
| `Fl_Tabs` children should be the same size and leave room for the tabs. | `classFl__Tabs.html#details` |
| `Fl_Table` needs `when(FL_WHEN_CHANGED)` to report row/column resizes. | `classFl__Table.html` |
| `Fl_Scroll::resize` doesn't resize its children. | `classFl__Scroll.html` |
| `child(n)` returns NULL out of range since 1.4. | `classFl__Group.html` |
| `clear()` resets `resizable` to the group itself. | `classFl__Group.html#ab498768e4d1b9f4c63414ebc1a8ad9ed` |
| `Fl_Double_Window` is the same as `Fl_Window` on macOS. | `osissues.html#double_window` |
| Options worth pinning in test harnesses (`OPTION_VISIBLE_FOCUS`, `OPTION_SHOW_TOOLTIPS`, `OPTION_SHOW_SCALING`) via `Fl::option`. | `classFl.html#a9b040cad5d6fc04bb139877015091c16` |
| cfltk `Fl_disable_wayland` does nothing (`[CF]/src/cfl.cpp:788-790`, verified). Linux only. | - |

## 5. Material for our manual

### Diagrams and images worth linking (all under `https://www.fltk.org/doc-1.4/`)

| Topic | Page | Images |
|---|---|---|
| How resizing works | `resize.html` | `resize-example1.png` ... `resize-example5c.png` |
| Coordinates and layout groups | `coordinates.html` | `coordinates.png`, `Fl_Flex_simple.png`, `Fl_Grid.png`, `pack.png`, `Fl_Scroll.png`, `tabs.png`, `Fl_Tile.png`, `wizard.png` |
| Box, button, valuator, symbol galleries | `common.html` | `boxtypes.png`, `buttons.png`, `valuators.png`, `symbols.png`, `symbol-examples.png`; tables of `align` and label types |
| Drawing | `drawing.html` | `fl_line_style.png`, `fl_pie_arc_diagram.png`, `fl_arc_xyr_diagram.png`, `fltk-colormap.png` |
| Table | `classFl__Table.html` | `table-dimensions.png`, `table-simple.png`, `table-as-container.png` |
| Tree | `classFl__Tree.html` | `tree-dimensions.png`, `tree-elements.png`, `tree-simple.png` |
| Tabs | `classFl__Tabs.html` | `tabs_default.png`, `tabs_selection.png`, `tabs_uniform.png` |
| Text editor | `classFl__Text__Display.html` | `editor.png`, `editor-linenumbers.png` |
| Grid | `classFl__Grid.html` | `Fl_Grid_show_grid_1.png` |
| macOS app menu | `classFl__Sys__Menu__Bar.html` | `mac-app-menu-preferences.png` |
| Tooltips | `classFl__Tooltip.html` | `tooltip-options.png` |
| Browsers | `classFl__Browser.html` | `fl_hold_browser.png`, `fl_multi_browser.png` |
| Dialogs | `group__group__comdlg.html` | `fl_alert.png`, `fl_ask.png`, `fl_choice*.png`, `fl_input.png`, `fl_password.png`, `fl_message.png` |
| Widget gallery (one per class page) | class pages | `adjuster1`, `charts`, `clock`, `round_clock`, `counter`, `dial`, `slider`, `value_slider`, `scrollbar`, `positioner`, `Fl_Roller`, `Fl_Spinner`, `Fl_Value_Input`, `Fl_Value_Output`, `Fl_Check_Button`, `Fl_Light_Button`, `Fl_Round_Button`, `Fl_Return_Button`, `choice`, `input_choice`, `menu`, `menubar`, `menu_button`, `Fl_Help_Dialog`, `Fl_File_Chooser.jpg`, `fl_color_chooser.jpg`, `Fl_Terminal-*`, `compact_buttons_*` |

Reference tables: `enumerations.html` anchors `#enumerations_events`, `_when`, `_event_key`,
`_event_state`, `_alignment`, `_fonts`, `_colors`, `_cursors`, `_damage`.

### Keyboard and focus conventions

- Escape closes the top window via its callback; shortcuts try the other letter case
  (`events.html#events_propagation`).
- Arrow keys move focus only with `OPTION_ARROW_FOCUS`; the focus box shows with
  `OPTION_VISIBLE_FOCUS` (`classFl.html#a9b040cad5d6fc04bb139877015091c16`).
- Tab moves focus between inputs (`classFl__Input__.html`); a text editor takes Tab unless
  `tab_nav` is on (`classFl__Text__Editor.html`).

### Tutorials and recipes

- `editor.html` is a good model for a step-by-step tutorial (dirty flag, file menu, syntax
  highlighting). Ours already follows it.
- `FAQ.html#faq_escape` gives the "confirm before exit" pattern.
- Pending FLTK programs that make good recipes (see `docs/PENDING-EXAMPLES.md`): `test/ask`,
  `boxtype`, `label`, `input`, `menubar`, `browser`, `table`, `threads`, `offscreen`, `subwindow`,
  `line_style`, `mandelbrot` (idle callbacks), `flex_demo`, `grid_dialog`, `grid_alignment`,
  `preferences`; games for tutorials: `sudoku`, `blocks`, `checkers`. From `examples/`:
  `howto-drag-and-drop`, `howto-menu-with-images`, `howto-browser-with-icons`, `table-sort`,
  `table-with-keynav`, `callbacks`. Read each whole before porting (CLAUDE.md safety rule).

## 6. Deprecated or changed in 1.4: avoid in a binding

| Avoid | Use | Source |
|---|---|---|
| `fl_clip()` | `fl_push_clip()` | `drawing.html#drawing_clipping` |
| `Fl::release()` | `Fl::grab(0)` | `classFl.html` |
| `Fl_Image::label(Fl_Menu_Item*)` | `Fl_Menu_Item::image()` | `classFl__Image.html` |
| `Fl_Menu_Item::check()` / `checked()` | `set()` / `value()` | `structFl__Menu__Item.html` |
| `FL/x.H` | `FL/platform.H` | `migration_1_4.html` |
| `fl_mac_set_about()` | `Fl_Sys_Menu_Bar::about()` | `classFl__Sys__Menu__Bar.html` |
| `Fl_Window::icon(const void*)` | `icon(const Fl_RGB_Image*)` | `classFl__Window.html` |
| Preference roots `USER`, `SYSTEM`; 3-argument path constructor | `USER_L`, `SYSTEM_L`; the 4-argument constructor with `C_LOCALE` | `migration_1_4.html#migration_1_4_preferences` |
| `Fl_Group::sizes()` | `init_sizes()` / layout widgets | `classFl__Group.html` |
| `Fl_Surface_Device::set_current()` | `push_current()` / `pop_current()` | `classFl__Surface__Device.html` |
| `Fl::insertion_point_location()`, `draw_scaled()`, `fltk_cairo` library | (see migration page) | `migration_1_4.html` |
| `Fl_Pack` for new layouts | `Fl_Flex`, `Fl_Grid` | `classFl__Pack.html` |
| Timers without an event loop | run the loop | `migration_1_4.html#migration_1_4_timeout` |

Changed behaviour to remember: `Fl_Image::copy()` is now `const`; `Fl_Tabs::which()`/`find()`
return -1 for "none"; `child(n)` out of range returns NULL. New ownership helpers worth exposing:
`bind_image()`, `copy_tooltip()`, and callbacks with `auto_free` user data.
