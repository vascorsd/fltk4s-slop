# Findings: FLTK / cfltk bugs, quirks and binding pitfalls

This is written for **anyone binding FLTK**, through cfltk or through their own C shim, in any
language, not only for this repo. Each entry gives:

- **Where**: a link to the exact line, at a pinned commit.
- **Effect**: what goes wrong.
- **Others**: which other bindings hit it or are exposed to it.
- **Here**: how this repo deals with it.
- **Test**: the example or regression test that checks it.
- **Upstream**: whether an upstream report exists, as far as we know.

Pinned sources:
- cfltk 1.5.24 = [`f14494e8`](https://github.com/MoAlyousef/cfltk/tree/f14494e87eb772bdb9eb6cc1881e949218f41f6e). This is identical to the copy vendored in the `fltk-sys` 1.5.24 crate.
- FLTK 1.4.5 = [`a4b9c297`](https://github.com/fltk/fltk/tree/a4b9c2975a2d67435300e3f96a02c751dc458a04). Strictly, this is the head of `branch-1.4`, 9 commits after the `release-1.4.5` tag (`a9b11135`). Those commits add the fixes for FLTK #1546 (crash with a copied SVG image), #1569 (use-after-free in Cairo `clean_utf8`) and #1583 (`Fl_Terminal` redraw) (`git log release-1.4.5..a4b9c297`); fltk-rs 1.5.24 says the same: "Update FLTK to latest branch 1.4" ([CHANGELOG](https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/CHANGELOG.md)). "FLTK 1.4.5" below means this commit. cfltk builds it with `fltk.patch` applied, but that patch only touches `src/Fl_win32.cxx`, so the line links are exact.
- fltk-rs 1.5.24 = [`fbc13b49`](https://github.com/fltk-rs/fltk-rs/tree/fbc13b491ac5a4d2030cefde61d6659f714cedc4).

Every entry was verified by reading those sources. Behaviour notes were also verified by running code
on macOS 15/arm64. On Linux, only the builds (§15) and a few examples were run, in containers
(`tools/linux/test.sh`); nothing was checked on Windows.

For the survey of other bindings behind the **Others** lines (zfltk, go-fltk, fltkhs, pyFltk, MoonFLTK,
FLTK.jl, Lightfast, …), with links to their issues, see
[research/other-bindings.md](research/other-bindings.md).

> **Confidence.** All of this was found and written by AI agents, and no human has reviewed it.
> Each claim links to its source so it can be checked. Treat every entry as a lead to verify, not
> as an established fact. Drafts of upstream reports, which have **not** been filed, are in
> [upstream-reports.md](upstream-reports.md).

**"Still present" tests.** `examples/upstream/src/main/scala/upstreambugs/` holds small tests that
call the raw C API and assert the buggy behaviour, so a cfltk/FLTK upgrade that fixes one fails its
test. Only bugs that can be shown safely in-process have one; crashes and memory corruption don't.

Status legend: **cfltk bug** (worth reporting), **FLTK behaviour** (by design, but surprising),
**binding pitfall** (easy to get wrong in any binding), **fixed here** (a bug in our own code).

[CF]: https://github.com/MoAlyousef/cfltk/blob/f14494e87eb772bdb9eb6cc1881e949218f41f6e
[FL]: https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04

---

## 1. Threads, locking and the event loop

### 1.1 `Fl_lock` must be "blocking" for any GC that stops the world (binding pitfall, HIGH)

- **Where:** cfltk takes `Fl::lock()` inside almost every function: 1376 `LOCK(...)` sites (macro in `include/cfltk/cfl_lock.h`).
- **Effect:**
  1. A worker thread blocks in `Fl_lock` while it waits for the GUI thread.
  2. The GUI thread allocates, and the GC needs every thread to reach a safepoint.
  3. The worker is stuck in C and never gets there, so the process deadlocks.
  - This happens with Scala Native's GC, and with any runtime whose GC waits for threads in native code to check in.
- **Here:** `Fl_lock`, `Fl_mutex_lock`, `Fl_wait` and every modal dialog call are declared `@blocking` in `fltk-sys`. That marks the thread as "in native code", and the GC does not wait for it.
  - The same goes for any call from Scala that can start a nested event loop: menu popups, `*_handle_event` and `Fl_handle` (`FL_PUSH` on a menu runs its pulldown), and the text-file loaders (FLTK's transcoding alert). Scala Native switches the GC state only around `@blocking` calls; a call back from C into Scala enters the managed state and restores the previous one on return (`externalThreads.c` in Scala Native 0.5.13), so loops FLTK starts from inside the `@blocking` `Fl_wait` are fine (`regress/gc_during_nested_loop`, section 11).
- **Test:** `examples/stress` (GC under worker load), `cfltk/cthreads`, `regress/channel_many_threads`.
- **Upstream:** not a cfltk bug. Worth documenting for Go/Java/.NET/Julia-style bindings.

### 1.2 Never leave an extra, unbalanced `Fl::lock()` on the GUI thread (FLTK behaviour, HIGH)

- **Where:** the FLTK lock is a recursive pthread mutex ([FL]/src/drivers/Posix/Fl_Posix_System_Driver.cxx#L350-L367, #L399-L433). `Fl::wait` releases it **once** before sleeping ([FL]/src/Fl_cocoa.mm#L839 `fl_unlock_function()`). Nested locks are fine as long as each `lock()` is balanced by an `unlock()`: FLTK's manual calls recursive locking "benign" ([advanced.html#advanced_multithreading_lock](https://www.fltk.org/doc-1.4/advanced.html#advanced_multithreading_lock), [FL]/documentation/src/advanced.dox#L70), and cfltk's `LOCK(x)` itself takes and releases the lock around almost every call ([CF]/src/cfl_lock.cpp#L6-L14). The main thread's first `lock()` is the only one meant to stay unbalanced.
- **Effect:** the GUI thread already holds the lock from `App.init` and calls `Fl_lock()` again without a matching `Fl_unlock()`, for example in a "safe" wrapper. While the GUI sleeps in `Fl::wait`, the lock count is still 1, so workers starve. The symptom is a hang that looks like a deadlock in worker code. (This mechanism is reasoned from the source; the hang below is what was seen.)
- **Here:** `App.init` takes the lock exactly once. Raw-layer code must not take it on the GUI thread. The smoke driver uses raw `Fl_add_timeout` for this reason. Documented in the README ("GUI rules").
- **Test:** `cfltk/cthreads` hung under the first smoke driver until this was fixed.
- **Upstream:** not an FLTK bug: the documentation already requires balanced calls. Sources: [research/fltk-docs.md](research/fltk-docs.md) §3 a, [research/fltk-upstream-status.md](research/fltk-upstream-status.md) §1.

### 1.3 The awake ring holds 1023 entries; extra awakes are dropped (FLTK behaviour)
- **Still present:** `upstreambugs/awake_ring_limit` (it asserts `accepted <= 1024`, which still holds).

- **Where:** [FL]/src/Fl_lock.cxx#L67 `AWAKE_RING_SIZE = 1024`, but the ring counts as full when `next_head == tail`, so one slot always stays empty: 1023 usable entries ([FL]/src/Fl_lock.cxx#L84-L91). FLTK's manual says "over a thousand" ([fl_multithread](https://www.fltk.org/doc-1.4/group__fl__multithread.html#ga22a404bcaf6641369e0725627d881556)).
- **Effect:** when the ring is full, `Fl::awake(cb, data)` returns -1 and the item is lost, so the payload leaks unless the caller frees it.
- **Here:** `App.execute` keeps its own queue and coalesces wakeups with a CAS flag: at most one `Fl_awake` is pending at a time. This is the Lightfast pattern.
- **Test:** `regress/awake_burst` (10k posts from 8 threads), `regress/channel_many_threads`.

### 1.4 `Fl::remove_timeout(cb, NULL)` removes every timeout using `cb` (FLTK behaviour)
- **Still present:** `upstreambugs/remove_timeout_wildcard`.

- **Where:** [FL]/src/Fl_timeout.cxx#L294 `t->callback == cb && (t->data == data || !data)`.
- **Effect:** a binding that uses one trampoline for every timer, with NULL data, cancels all timers when it means to cancel one.
- **Others:** pyFltk (fixed, `CHANGES:417`). MoonFLTK uses a single FLTK timer for this reason.
- **Here:** every timer has a unique non-NULL integer id as its `data`.
- **Test:** `regress/many_timeouts` (2000+ timers, cancel half).

### 1.5 `Fl::wait()` with no window shown returns immediately (FLTK behaviour)

- **Effect:** `while (Fl::wait()) ...` spins at 100% CPU before the first window appears.
- **Here:** `App` uses `Fl::wait(1e20)`.

### 1.6 Synthetic event 28 on window resize (cfltk quirk)

- **Where:** `include/cfltk/cfl_widget.hpp` line 61: `Fl::handle(28, this->top_window())`. FLTK's event enum ends at 27 (`FL_ZOOM_EVENT`).
- **Effect:** a binding that converts event numbers to a closed enum crashes, as zfltk did and added a `FILLER` member for. Unknown key codes crashed fltkhs the same way.
- **Here:** all generated enums are opaque `Int`s with named constants, so any value is accepted.
- **Test:** `regress/resize_event28`.
- **Upgrade hazard:** FLTK 1.5 (master, unreleased) gives 28 to `FL_BEFORE_TOOLTIP` (29 `FL_BEFORE_MENU`, 30/31 `FL_APP_ACTIVATE`/`DEACTIVATE`; [FLTK master Enumerations.H#L336-L348](https://github.com/fltk/fltk/blob/7d9080aeda63e012de7be7b108f5223d29a26cc5/FL/Enumerations.H#L336-L348)), while cfltk2 still sends its synthetic resize as 28 ([cfltk main cfl_widget.hpp#L61](https://github.com/MoAlyousef/cfltk/blob/3dedc8fd0150b0b85e70b985ad1de2437195ede4/include/cfltk2/cfl_widget.hpp#L61)). After moving to cfltk2/FLTK 1.5, a handler can't tell the two apart. No cfltk or fltk-rs report found ([research/fltk-upstream-status.md](research/fltk-upstream-status.md) §1, §3).

### 1.7 `fl_show_colormap` keeps looping after its window is hidden (FLTK behaviour)

- **Effect:** the call can't be cancelled by hiding windows from a timer. It returns only when the user picks a color.
- **Here:** documented. No example calls it.

### 1.8 Quitting from another thread (binding pitfall)

- **Effect:** hiding windows from a worker is a race, and on macOS it is illegal.
- **Here:** `App.quit` posts to the GUI thread.
- **Test:** `regress/quit_from_thread`.

### 1.9 Channel / awake throughput (measurement)

- About 10k messages/s through `Channel` (awake plus queue) on an M-series Mac. Enough for UI updates; don't stream data through it.

### 1.10 On macOS, hiding the last window from a timer leaves `Fl::wait` asleep (FLTK behaviour, macOS)

- **Where:** [FL]/src/Fl_cocoa.mm#L835-L842. `wait` runs due timers first, then sleeps in `nextEventMatchingMask` until the next event or timer. A window going away is not an event.
- **Effect:** `App.run()` / `Fl::run()` sleeps forever after a one-shot timer hides or deletes the last window. If the window was in front, macOS activation events often wake it, which is why it's easy to miss.
- **Others:** Lightfast adds a zero-delay timeout plus `Fl::awake()` after destroying a window (research note I6).
- **Fixed here:** `hide()` and `delete()` call `Fl::awake()` when no window is left (`App.wakeIfNoWindows`).
- **Test:** `examples/soak`. Its final check hides the last window from a one-shot timer. Without the fix, 2 of 2 runs hung; with it, 2 of 2 exited. A small in-process test didn't reproduce it, because the window being hidden was in front.

### 1.11 Tasks run outside FLTK's autorelease pool: about 0.5 MB leaked per window shown and deleted (fixed here, macOS)

- **Where:** FLTK pushes an autorelease pool around each wait and pops it at the end
  ([FL]/src/Fl_cocoa.mm#L853-L877), so callbacks, timers and handlers run inside it. At startup it
  also creates an outer pool that is "never released" ([FL]/src/Fl_cocoa.mm#L1902-L1903). Our
  `App` loop runs queued tasks (`App.execute`, so all of `fltk-effect`'s `gui.exec`) *between*
  waits ([`App.scala`](../modules/fltk-core/src/main/scala/fltk/App.scala), `loop` and `drain`).
  Cocoa objects a task autoreleased went into the outer pool and were never freed.
- **Effect:** about 0.5 MB of native memory per window shown and then deleted from a task. A program
  that builds dialogs as windows from tasks grew without bound. Callbacks and timers were never
  affected, which is why `examples/soak` (timer driven) stayed flat.
- **Fixed here:** tasks run from an FLTK awake callback (`Fl_awake_callback`), which FLTK calls
  inside `Fl::wait`, so inside its pool, nested loops included (on macOS from the event its select
  thread posts for the wake-up pipe, `DataReady` in Fl_cocoa.mm; on Linux from the pipe's fd
  callback, `thread_awake_cb` in Fl_Posix_System_Driver.cxx). The first fix pushed an Objective-C
  pool around each task; that bound the Objective-C runtime, which the library mustn't (it stays
  portable and calls only cfltk).
- **Test:** `regress/window_show_delete_in_task` shows and deletes 100 windows from tasks, with the
  event loop running in between. Native memory in use (`malloc_zone_statistics`; RSS is useless
  here, it swings by hundreds of MB as the allocator caches freed memory) grew 48 MB without the
  fix and 0 MB with it. The fp soak (`fp --soak`) found it. Its `FP_SOAK_VARIANT=core` cycle grew
  293 → 702 MB in 30 s before; after, it stayed at 8–9 MB over 72,808 cycles, and the full fp cycle
  (`all`) stayed at 134–135 MB.
- **How it was narrowed down** (`FP_SOAK_VARIANT`): never showing the window (`core-noshow`) was flat;
  every variant that showed one grew, whatever else changed (no child widgets, no text widgets,
  `Window(x, y, w, h)`, hide before delete, delete in a later task); the fp layer added nothing.
  Wrapping the cycle in an autorelease pool (an experiment, since removed) made it flat.
- **For tests:** chained `App.execute` tasks run back to back in one drain, with no wait in between,
  and Cocoa frees some things only when the loop runs. A memory test has to let the loop run
  between steps (the regression test queues each step from a timer), or it measures that backlog.

### 1.12 `App.runUntilQuit` ignored Cmd-Q (binding gap, MED, fixed)

- **Where:** on macOS, Quit sends `FL_CLOSE` to each window and, if all closed, sets
  `Fl::program_should_quit(1)` ([FL]/src/Fl_cocoa.mm#L1611-L1627). FLTK's recommended loop is
  `while (!Fl::program_should_quit()) Fl::wait(1e20);`
  ([Fl](https://www.fltk.org/doc-1.4/classFl.html#a7a3b1236b41800d24267288c564b187a)).
- **Effect (before the fix):** `App.runUntilQuit` (`loop` in [`App.scala`](../modules/fltk-core/src/main/scala/fltk/App.scala))
  never checked that flag, so a program using it kept running with no windows after Cmd-Q.
  `App.run` (until no window is left) usually stopped anyway, because Quit closes the windows.
- **Here:** fixed: `run`, `runUntilQuit` and `waitEvent` also stop when `Fl_should_program_quit()`
  is nonzero. The flag stays set, as in FLTK, so a later `run()` returns at once. `regress/program_should_quit` sets it the way Quit
  does (a real Cmd-Q isn't sent to the desktop); without the fix the loop never returned.
- **Source:** [research/fltk-docs.md](research/fltk-docs.md) N5.

## 2. Strings and pointers

### 2.1 Constructors and label setters keep the caller's pointer (cfltk/FLTK behaviour, HIGH)
- **Still present:** `upstreambugs/pointers_kept`.

- **Where:** cfltk's `X_new(x, y, w, h, title)` passes `title` to the FLTK constructor, which stores the pointer and does not copy it. `Fl_Menu_Item_set_label` also stores it. FLTK **frees** menu labels on remove when they were added through `Fl_Menu_::add`.
- **Effect:** passing a temporary or arena-allocated string (Scala Native `Zone`, Go `C.CString` freed with defer, Rust `CString` dropped) gives a dangling label.
- **Here:** the core layer passes `NULL` to constructors and then calls `copy_label`. Menu labels go through `add`, which copies.
- **Fixed here:** `Font.set` passed a `Zone` string that FLTK keeps.

### 2.2 Setters that keep pointers: `Browser::column_widths`, `File_Browser::filter`, `File_Chooser` strings, `fl_add_symbol` names (FLTK behaviour)
- **Still present:** `upstreambugs/pointers_kept`.

- **Where:** [CF]/src/cfl_browser.cpp#L124 `self->column_widths(arr)`; [CF]/src/cfl_browser.cpp#L221; [CF]/src/cfl_dialog.cpp#L277; [CF]/src/cfl_draw.cpp#L785.
- **Effect:** the caller's array or string must outlive the widget. fltk-rs 1.5.24 frees the previous `set_column_widths` array when it is replaced, but not when the widget is deleted ([fltk-rs browser.rs#L247-L272](https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/src/macros/browser.rs#L247-L272), [fltk-rs#1698](https://github.com/fltk-rs/fltk-rs/issues/1698)). Its `FileBrowser::set_filter` still leaks one string per call; its comment says "This is deleted on the C++ side", but FLTK only stores the pointer ([FL]/src/Fl_File_Browser.cxx#L482-L490). Sources: [research/moalyousef-ecosystem.md](research/moalyousef-ecosystem.md) C5, [research/fltk-upstream-status.md](research/fltk-upstream-status.md) §2 draft D.
- **Here:** the memory is owned by a per-widget registry entry and freed in the widget's deletion callback.

### 2.3 Text getters return `malloc`'d strings that the caller must free (cfltk API contract)

- **Where:** `Fl_Text_Buffer_text`, `selection_text`, `line_text`, `text_range`, and the terminal `text` functions.
- **Effect:** a leak per call if not freed with `Fl_free_str`. fltk-rs leaks the `SimpleTerminal` one.
- **Here:** copied into a Scala `String`, then freed.
- **Test:** `regress/text_buffer_text_freed`.

### 2.4 `Fl_choice*` calls `strlen` on button 2 unconditionally (cfltk bug)

- **Where:** [CF]/src/cfl_dialog.cpp#L135 (also lines 148 and 156).
- **Effect:** passing `NULL` for "no third button" crashes. Passing `""` hides the button.
- **Here:** `Dialog.choice` passes `""`.
- **Test:** `regress/dialog_choice_empty`.

### 2.5 `%` in dialog messages (FLTK behaviour)

- `fl_message` and friends are printf-style. cfltk already passes the text as `"%s"`, so bindings over cfltk **must not** escape `%` themselves; fltkhs #140 is the bug that results.
- **Test:** `regress/message_percent`.

### 2.6 `Fl_Tree_item_pathname` ignores the caller's buffer length and doesn't terminate (cfltk bug)
- **Still present:** `upstreambugs/tree_pathname_unterminated`. The path includes the root label (`ROOT/a/b`) while the root is shown.

- **Where:** [CF]/src/cfl_tree.cpp#L609-L619. It copies `strlen(temp)` bytes with `strncpy`: no terminator, and `pathnamelen` is ignored.
- **Effect:** an unterminated string, or an overflow when the caller's buffer is shorter than the path.
- **Here:** `TreeItem.pathname` passes a zeroed 257-byte buffer (`Tree.scala`).

### 2.7 `Fl_Tree_Item_label` returns `new[]` memory and crashes on an item with no label (cfltk bug)

- **Where:** [CF]/src/cfl_tree.cpp#L710-L715. It calls `strlen(label)` with no null check, and the result must be freed with `delete[]`, not `free`.
- **Here:** not reachable through our API. Every way it creates or relabels an item (`add`, `insert`, `TreeItem(...)`, `label_=`) passes a non-null label, and FLTK's own intermediate and root items have labels. `TreeItem.label` frees the copy with `Fl_free_str` (`free`). That is a `new[]`/`free` mismatch, which works with the macOS allocator but is technically undefined (fltk-rs leaks it instead).

---

## 3. Images

### 3.1 `set_image` / `set_deimage` / browser `set_icon` copy the image (cfltk design)

- **Where:** [CF]/src/cfl_browser.cpp#L75-L81 (`icon->copy()`). Widget `set_image` works the same way.
- **Effect:** the caller still owns the original and must free it. Changing the original afterwards doesn't affect the widget.
- **Except `Fl_Shared_Image`:** its `copy()` is `copy(w(), h())` ([FL]/FL/Fl_Image.H#L266), which for a shared image is `get(name, W, H)`: it returns *the same pooled object* with its reference count raised ([FL]/src/Fl_Shared_Image.cxx#L374-L379, #L579-L586; [manual](https://www.fltk.org/doc-1.4/classFl__Shared__Image.html#a6455f59e6900f0787ead588af121e18f)). The widget later calls `release()` ([FL]/src/Fl_Widget.cxx#L315-L317). Reference counting keeps the widget safe, but it is not a copy: a change to the shared image shows in every widget that uses it. Where cfltk frees such a "copy" with `delete` instead, it breaks (3.15). Source: [research/fltk-docs.md](research/fltk-docs.md) §3 c.
- **Test:** `regress/set_image_copies`, `regress/image_replace_loop` (an image replaced every frame keeps memory flat).

### 3.2 `copy()` of a scaled image resamples to the drawing size (FLTK behaviour)

- **Effect:** `img.scale(w, h)` followed by `widget.set_image(img)` hands the widget a resampled bitmap. HiDPI detail is lost, and so is the scaling.
- **Fixed here:** `setImageScaled` used to scale and then set. It now sets first and then scales the widget's own copy.

### 3.3 Tiled and XBM images report `fail()` (FLTK behaviour, affects fltk-rs)
- **Still present:** `upstreambugs/depth_zero_images_fail`.

- **Where:** [FL]/src/Fl_Image.cxx#L203-L210. `fail()` returns `ERR_NO_IMAGE` when the depth is 0. `Fl_Tiled_Image` and `Fl_Bitmap`/`Fl_XBM_Image` are built with depth 0 ([FL]/src/Fl_Tiled_Image.cxx#L58).
- **Effect:** fltk-rs `XbmImage::load` checks `fail() < 0` ([fltk-rs image.rs#L720](https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/src/image.rs#L720)), so it **always** returns an error for valid XBM files.
- **Here:** bitmap and tiled loaders check `w > 0 && h > 0` instead of `fail()` (`ImageTypes.scala`).
- **Test:** `regress/image_loaders`.
- **Upstream:** fixed for bitmaps on FLTK master only (1.5, unreleased): [ad537edd](https://github.com/fltk/fltk/commit/ad537eddce76482de084fb6202c38649afe0b1fa) "Fix Fl_Image::fail() that reported always failure for Fl_Bitmap's"; `fail()` now fails only when `d_ <= 0 && count_ == 0`. Not backported to `branch-1.4`. `Fl_Tiled_Image` still has `count_ == 0` on master, so tiled images would still fail (an inference from the code, not tested). After an upgrade to 1.5, `upstreambugs/depth_zero_images_fail` will fail for XBM. Source: [research/fltk-upstream-status.md](research/fltk-upstream-status.md) §1.

### 3.4 `Fl_Tiled_Image_new` copies the image and the copy leaks (cfltk bug)

- **Where:** [CF]/src/cfl_image.cpp#L135-L137: `new Fl_Tiled_Image(i->copy(), w, h)`. `alloc_image_` stays 0, so the copy is never freed.
- **Here:** documented; the leak is small and happens once per tiled image.

### 3.5 `Fl_JPEG_Image_from` takes no length (cfltk API bug)

- **Where:** [CF]/src/cfl_image.cpp#L225. FLTK's `Fl_JPEG_Image(name, data)` reads until the JPEG decoder stops, so a truncated buffer is read past its end.
- **Here:** in-memory JPEGs are written to a temp file and loaded from there.

### 3.6 `Fl_capture_window_part` returns the wrong thing and leaks (cfltk bug)

- **Where:** [CF]/src/cfl_draw.cpp#L623-L629. It returns `tmp->data()` of an `Fl_RGB_Image` that is never freed. The data is an array of row pointers (`const char* const*`), not the pixels the caller expects.
- **Here:** not exposed. Use `ImageSurface` readback.

### 3.7 `fl_read_image` leaves alpha at 0 on macOS RGBA reads (FLTK bug, macOS)
- **Still present:** `upstreambugs/read_image_alpha`.

- **Where:** FLTK documents `fl_read_image`'s alpha argument as the value written to the alpha
  channel ([drawing.html#drawing_direct_image_reading](https://www.fltk.org/doc-1.4/drawing.html#drawing_direct_image_reading)),
  so zero alpha on macOS deviates from the documented behaviour. The macOS driver source was not
  re-checked for this ([research/fltk-docs.md](research/fltk-docs.md) §3 g). Not reported upstream;
  a report would need a C++ reproduction. On Linux (X11, under Xvfb) the alpha is the one asked
  for, and the test checks that there.

- **Here:** `Draw.readImage(..., alpha)` overwrites every alpha byte with the requested value.
- **Test:** `regress/offscreen_readback`.

### 3.8 `Fl_RGB_Image_new` with a negative `ld` (cfltk bug)

- **Where:** [CF]/src/cfl_image.cpp#L143-L151. It uses `abs(ld)` to size the buffer and copies as if the data were top-down, so bottom-up data (negative stride) comes out with its rows in the wrong order.
- **Here:** we pass only positive strides.

### 3.9 `Fl_RGB_Image_from_pixmap` dereferences before its null check (cfltk bug)

- **Where:** [CF]/src/cfl_image.cpp#L175-L177. It calls `pxm->data_w()` before the `if (pxm && ...)`.

### 3.10 `Fl_Shared_Image_from_rgb(rgb, own_it=0)` leaks (cfltk bug)

- **Where:** [CF]/src/cfl_image.cpp#L368-L370. It always passes `rgb->copy()`, so with `own_it=0` nobody owns the copy.

### 3.11 `Fl_ICO_Image_icondirentry` reports the entry count as a byte size

- **Where:** [CF]/src/cfl_image.cpp#L387-L388. `*size = idcount()`, which is a count of entries, not bytes.

### 3.12 Window `set_icon` casts any `Fl_Image*` to `Fl_RGB_Image*` (cfltk bug)

- **Where:** [CF]/src/cfl_window.cpp#L131-L133. Lines 134-136: the `icon()` getter returns FLTK's legacy platform icon data, not an image.
- **Effect:** passing a PNG/SVG/XPM image is undefined behaviour.
- **Others:** fltkhs had icon freezes on Windows (deech/fltkhs#152).
- **Here:** non-RGB images are converted with `toRgb` first. No getter is exposed.
- **Same cast elsewhere:** `set_cursor_image` ([CF]/src/cfl_window.cpp#L212-L216) and `set_icons`, which also takes no lock ([CF]/src/cfl_window.cpp#L271-L273) ([research/fltk-upstream-status.md](research/fltk-upstream-status.md) §1). `Window.setCursorImage` passed the image unconverted; it now converts like `setIcon` (FLTK copies the pixels, [FL]/src/Fl_cocoa.mm#L4080-L4100). With an XPM image the process died with SIGILL before the fix (`regress/research_findings`). `set_icons` isn't wrapped.

### 3.13 Animated GIF canvas lifetime (binding pitfall)

- **Effect:** `Fl_Anim_GIF_Image` and its canvas widget point at each other with raw pointers. The image's timer redraws the canvas. Closing the image must take it off the canvas, and deleting the canvas must stop the image.
- **Test:** `regress/anim_gif_canvas`.

### 3.14 Pixel buffers: `Fl_RGB_Image_new` copies, `Fl_RGB_Image_from_data` borrows (cfltk design)

- **Effect:** a borrowed buffer must outlive the image. In a GC'd language that means pinned or native memory, never a managed array.
- **Here:** `RgbImage.apply` copies. `fromBuffer` borrows a native `PixelBuffer`, and closing the buffer closes every image attached to it.
- **Test:** `regress/rgb_data_lifetime`.

### 3.15 Tree icons and window shapes are freed with `delete`, which breaks shared images; tree open/close icons leak (cfltk bug, HIGH)

- **Where:** `Fl_Tree_set_usericon` ([CF]/src/cfl_tree.cpp#L410-L414), `Fl_Tree_Item_set_usericon`
  ([CF]/src/cfl_tree.cpp#L1059-L1063) and the window `set_shape` macro ([CF]/src/cfl_window.cpp#L192-L196)
  store `img->copy()` and later `delete` the old one. For an `Fl_Shared_Image`, `copy()` is the pooled
  object itself (3.1), and `~Fl_Shared_Image` doesn't take it out of the pool
  ([FL]/src/Fl_Shared_Image.cxx#L209-L212; compare `release()` at #L220-L242). Replacing the icon frees
  an image the pool and other widgets still use: a use-after-free.
  `Fl_Tree_set_openicon` / `set_closeicon` ([CF]/src/cfl_tree.cpp#L424-L438) store a copy and never
  free the previous one: a leak per call.
- **Doc:** tree item icons: "No internal copy is made, caller must manage"
  ([Fl_Tree_Item](https://www.fltk.org/doc-1.4/classFl__Tree__Item.html#a36253e554fa4bd6132851b63bd9be99d)).
- **Here:** fixed: `Tree.setUserIcon` / `setOpenIcon` / `setCloseIcon`, `TreeItem.setUserIcon` and
  `Window.shape_=` pass a `SharedImage` as an RGB copy (`Image.unshared`). `regress/research_fixes`
  replaces a tree icon and a window shape with the same shared image twice: SIGSEGV without the fix.
  The open/close icon leak is cfltk's and stays (one copy per call).
- **Source:** [research/fltk-docs.md](research/fltk-docs.md) N2; reproduced by `regress/research_fixes`.

### 3.16 BMP and GIF loaders overflow on crafted files (FLTK bug, fixed on master only, HIGH)

- **Where:** BMP stack and heap overflow: FLTK [#1632](https://github.com/fltk/fltk/issues/1632)
  (3a049d82) and [#1647](https://github.com/fltk/fltk/issues/1647) (a28e3927). GIF out-of-bounds write
  when there is no colour table and the LZW code size is outside [2, 8]:
  [bdf615d7](https://github.com/fltk/fltk/commit/bdf615d7); the diff of `src/Fl_GIF_Image.cxx` shows our
  pin lacks the check. All on FLTK master only, not on `branch-1.4`.
- **Effect:** loading an untrusted BMP or GIF can corrupt memory.
- **Here:** nothing guards it. Don't load untrusted BMP or GIF files with FLTK 1.4.5.
- **Source:** [research/fltk-upstream-status.md](research/fltk-upstream-status.md) §4.

---

## 4. Drawing and surfaces

### 4.1 `Fl_draw5` (text in a box with an image) always dereferences its image argument (cfltk bug)

- **Where:** [CF]/src/cfl_draw.cpp#L556-L566: `(Fl_Image *)*img`. The parameter is `void **img`.
- **Effect:** passing `NULL` crashes. You must pass a pointer **to** a null pointer.
- **Fixed here:** `Draw.drawTextBox` used to crash until this was understood.

### 4.2 `Fl_Surface_Device_pop_current` always returns NULL (cfltk bug)
- **Still present:** `upstreambugs/pop_current_returns_null`.

- **Where:** [CF]/src/cfl_surface.cpp#L28-L31. The result of `pop_current()` is discarded.

### 4.3 `Fl_SVG_File_Surface_new` doesn't check `fopen` (cfltk bug)

- **Where:** [CF]/src/cfl_surface.cpp#L91. An unwritable path gives an `Fl_SVG_File_Surface` with a NULL `FILE*`.
- **Here:** `SvgFileSurface` opens the path for writing itself first and throws `IOException` if that fails.

### 4.4 Box types stop at FLTK 1.3 in cfltk and fltk-rs

- FLTK 1.4 box types (`FL_OXY_*`, `FL_ROUNDED_FRAME` variants, …) are reachable only by number.
- **Here:** enum values are generated from FLTK's `Enumerations.H` (and `fl_draw.H`, 4.7) through clang and checked against it.

### 4.5 Measuring text before any font is set crashes on macOS (FLTK bug, fixed on master, HIGH)

- **Where:** FLTK 1.4.5's Quartz driver measures through a font descriptor that is created when a
  font is first set (`src/drivers/Quartz/Fl_Quartz_Graphics_Driver_font.cxx`). Measuring before that,
  as layout code does at startup, dereferences NULL. FLTK fixed it after 1.4.5 (master `d2552f83`).
- **Effect:** `Draw.width("hello, world")` before any window was drawn: SIGSEGV, `si_addr=0x0`.
- **Here:** `Draw`'s measuring functions (`width`, `width2`, `charWidth`, `textExtents`, `measure`,
  `height`, `descent`) set the current font once before the first measurement. FLTK's drivers
  start with size 0 ([FL]/src/Fl_Graphics_Driver.cxx#L49), and the X11 driver sets no font for
  size 0, so `width` was -1 on Linux: when no size is set, the measuring functions use FLTK's
  default size, `FL_NORMAL_SIZE` (14 unless changed, [FL]/src/Fl_Widget.cxx#L107).
- **Test:** `regress/measure_before_font` (crashed before the fix on macOS; -1 on Linux before the
  second).
- **Source:** found by [research/fltk-upstream-status.md](research/fltk-upstream-status.md).

### 4.6 Drawing state must be balanced before returning to FLTK, also when a hook throws (FLTK rule, binding pitfall)

- **Where:** the clip stack ([drawing.html#drawing_clipping](https://www.fltk.org/doc-1.4/drawing.html#drawing_clipping)),
  the matrix stack (at most 32 levels) and `Fl_Surface_Device::push_current` (at most 16,
  [Fl_Surface_Device](https://www.fltk.org/doc-1.4/classFl__Surface__Device.html#a7d900af6e878df0a392bd2b4dbfa1172))
  must be balanced when a draw returns. The current font is not kept between draws
  ([drawing.html#drawing_fonts](https://www.fltk.org/doc-1.4/drawing.html#drawing_fonts)).
- **Effect:** a draw hook that throws between a push and its pop leaves the stack unbalanced for
  every later draw.
- **Here:** fixed. FLTK has no getter for these depths, so `Draw` counts the clip and matrix pushes
  made through it and `SurfaceDevice` its drawing targets. When a hook throws, the trampoline's guard
  (8.5) pops what that hook left pushed, back to the depths it started with, so nested draws restore
  only their own. Pushes made through `fltk.sys` directly aren't counted. `Draw.clipped`,
  `Draw.withMatrix` and `Surface.drawing` still pop in `finally`, and the examples use them.
- **Test:** `regress/draw_stacks_after_throw` (a later draw on the same surface came out clipped and
  scaled before the fix).
- **Source:** [research/fltk-docs.md](research/fltk-docs.md) N11 (manual only).

### 4.7 Line cap and join styles have the wrong values in cfltk's enum (cfltk bug, fixed here)

- **Where:** cfltk's `Fl_LineStyle` gives `CapFlat = 100`, `CapRound = 200`, `CapSquare = 300`,
  `JoinMiter = 1000`, `JoinRound = 2000`, `JoinBevel = 3000`, in decimal
  ([CF]/include/cfltk/cfl_enums.h#L99-L111). FLTK's are hex, `0x100` to `0x3000`
  ([FL]/FL/fl_draw.H#L262-L274), and `fl_line_style` reads them as bit fields.
- **Effect:** a cap or join asked for with cfltk's values is another one, sometimes with stray dash
  bits: `CapSquare` (300 = 0x12C) draws a flat cap. fltk-core had cfltk's values until
  2026-12-21, so `LineStyle.CapRound | LineStyle.JoinRound` in the paint tutorial and the sketch pad
  recipe didn't give round ends. (fltk-rs not checked.)
- **Fixed here:** the enum generator (`tools/bindgen/Enums.scala`) also reads `FL/fl_draw.H` and
  replaces the six values with FLTK's. **Test:** `regress/line_style_values` draws a thick line with
  a square and a flat cap and reads the pixels past its end; with the old values it fails.

---

## 5. Menus

### 5.1 `Fl_Menu_X_set_mode` calls the getter (cfltk bug)
- **Still present:** `upstreambugs/menu_set_mode_noop`.

- **Where:** [CF]/src/cfl_menu.cpp#L104-L106: `self->mode(fl)`, i.e. `mode(int i)` with the flags used as an index. The setter is `mode(i, fl)`.
- **Effect:** setting a menu item's mode (toggle/radio/inactive) by index does nothing, and can read out of bounds.
- **Here:** item flags are set through `Fl_Menu_Item_set_*` on the item pointer.
- **Others:** fltk-rs `MenuExt::set_mode` inherits this.

### 5.2 Menu item callbacks leak on `remove` / `clear` / re-`add` (binding pitfall)

- **Effect:** FLTK frees the item without telling anyone, so the closure stays in the registry. Re-adding an existing path replaces the callback data **in place**, and the old one leaks.
- **Others:** go-fltk and fltk-rs leak here.
- **Here:** menu callbacks use integer ids. Every mutation sweeps ids that are no longer present.
- **Test:** `regress/menu_callbacks_freed`, `regress/rebuild_submenu`.

### 5.3 Adding to a menu array made by `Fl_Menu_Item_new` overflows it (cfltk bug)

- **Where:** [CF]/src/cfl_menu.cpp#L201-L209 allocates exactly `sz + 1` items. `Fl_Menu_Item_add` / `insert` ([CF]/src/cfl_menu.cpp#L451) assume FLTK's growable array.
- **Here:** not exposed.

### 5.4 Popup of an empty menu (FLTK behaviour)

- **Test:** `regress/empty_menu_popup` checks that it returns null and doesn't crash.

### 5.5 Don't change a menu from its own callback (FLTK rule, MED-HIGH)

- **Where:** the doc comments of `Fl_Menu_::add`, `insert`, `clear` and `clear_submenu`
  ([FL]/src/Fl_Menu_add.cxx#L236, #L440; [FL]/src/Fl_Menu_.cxx#L560;
  [Fl_Menu_](https://www.fltk.org/doc-1.4/classFl__Menu__.html#a67b693829c184e98bb9b9cd0eb165a84)).
  `picked()` stores `value_ = v` and uses it after the callback returns ([FL]/src/Fl_Menu_.cxx#L385-L410).
- **Effect:** a reallocation inside the callback leaves `value()`/`mvalue()` and the popup's result
  dangling.
- **Here:** `add`, `addItem`, `insert`, `addChoice`, `remove`, `clear` and `clearSubmenu` throw
  `IllegalStateException` when called from a callback of the same menu, an item's or the menu
  widget's own (used for items without one); do it after the callback with `App.execute`
  (`regress/research_fixes`, `regress/review_fixes`). Relabeling items doesn't move them and is
  allowed. The `go/choice` port did this and now defers.
- **Source:** [research/fltk-docs.md](research/fltk-docs.md) N4 (doc text in the source).

### 5.6 The macOS system menu bar needs `update()` after item setters (FLTK behaviour, MED)

- **Where:** [FL]/FL/Fl_Sys_Menu_Bar.H#L55. Changes through `Fl_Menu_Item` setters (`activate`, `set`,
  `label`) don't reach the native menu; the driver refreshes only in its own mutators (`add`, `insert`,
  `remove`, `replace`, `mode`, `shortcut`, `setonly`, `clear_submenu`:
  [FL]/src/Fl_MacOS_Sys_Menu_Bar.mm#L470-L530).
- **Effect:** a `SysMenuBar` item changed through its `MenuItem` keeps its old state on screen.
- **Here:** cfltk has no `update` binding (section 9), and the 5.1 workaround sets item flags
  directly, so those changes don't show in a `SysMenuBar`. `mode()` would call `update()`, but cfltk's
  `set_mode` is broken (5.1). No tested workaround yet.
- **Source:** [research/fltk-docs.md](research/fltk-docs.md) N8 (read in the source, not run).

---

## 6. Text widgets

### 6.1 `set_highlight_data` leaks a style table per call (cfltk bug)

- **Where:** [CF]/src/cfl_text.cpp#L98-L107 (`new Style_Table_Entry[sz]`). The table is never freed, because `Fl_Text_Display` does not own it.
- **Here:** documented; call it once per display.

### 6.2 Rust's `remove_modify_callback` can never remove anything (fltk-rs bug)

- **Where:** [fltk-rs text.rs#L658-L667](https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/src/text.rs#L658-L667). It boxes a *new* closure and passes the new pointer as `data`. FLTK matches on `(cb, data)`, so nothing ever matches.
- **Here:** modify callbacks are registered under integer ids, and removal uses the same id.

### 6.3 A text display uses its buffer in its destructor (FLTK behaviour)

- **Effect:** closing the buffer first gives a use-after-free.
- **Here:** a `TextBuffer` can't be closed while attached.
- **Test:** `regress/close_attached_buffer`.

### 6.4 `undo` on a fresh editor

- **Test:** `regress/undo_fresh_editor`.

### 6.5 Modify callbacks also fire when the selection changes (FLTK behaviour, MED)

- **Where:** selecting text calls the modify callbacks with `inserted = deleted = 0` and
  `restyled > 0` ([FL]/src/Fl_Text_Buffer.cxx#L1678-L1704). FLTK's editor tutorial tests for this
  ([editor.html#editor_text_widget](https://www.fltk.org/doc-1.4/editor.html#editor_text_widget)).
- **Effect:** a "modified" flag set in every modify callback turns on when the user only selects.
  Test `inserted != 0 || deleted != 0`. The buffer must not be changed from a modify callback
  ([Fl_Text_Display](https://www.fltk.org/doc-1.4/classFl__Text__Display.html#a517a780e90c5e8bdfd63590dd42feaee)).
- **Source:** [research/fltk-docs.md](research/fltk-docs.md) N7.

### 6.6 `Fl_Text_Buffer::copy()` uses `memcpy` on overlapping memory (FLTK bug, fixed on master only)

- **Where:** fixed on FLTK master only: [bfd24d0b](https://github.com/fltk/fltk/commit/bfd24d0b)
  (from [#1624](https://github.com/fltk/fltk/issues/1624)); our pin still has it.
- **Effect:** copying part of a buffer into the same buffer is undefined behaviour.
- **Here:** `TextBuffer.copyFrom` with the buffer itself as source goes through a temporary buffer.
  `regress/research_fixes` checks the result, but couldn't show the bug: the overlapping copy happened
  to give the right text on macOS arm64 without the fix.
- **Source:** [research/fltk-upstream-status.md](research/fltk-upstream-status.md) §4.

---

## 7. Browsers, trees, tables

### 7.1 Browser line numbers are 1-based. Line 0 and `size+1` crash in `hide`/`show`/icon calls (FLTK/cfltk)

- **Where:** [CF]/src/cfl_browser.cpp#L180 and others. No range checks.
- **Here:** range checks in `Browser`.
- **Test:** `regress/browser_line_range`.

### 7.2 Browser per-line data must be freed on remove/clear/load

- **Test:** `regress/browser_data`.

### 7.3 `Fl_Tree_close` always runs the callback (cfltk bug)
- **Still present:** `upstreambugs/tree_close_ignores_docallback`.

- **Where:** [CF]/src/cfl_tree.cpp#L199-L201: `self->close(path, 1)`, which ignores `docallback`.

### 7.4 Tree item handles after removal (binding pitfall)

- **Effect:** `Fl_Tree_Item*` is owned by the tree, and removing an item frees it.
- **Test:** `regress/tree_item_after_remove`.

### 7.5 Table `draw_cell` hooks that throw

- **Test:** `regress/table_draw_cell_throws`.

### 7.6 A browser's top line reads back stale until the browser draws (FLTK)

- **Effect:** after `topLine = n` (or `bottomLine`, `middleLine`, `makeVisible`, `position = p`),
  `topLine` still returns the old line. `position` returns the new pixel position at once.
- **Where:** the setters only set `position_` ([FL]/src/Fl_Browser_.cxx#L195-L199); `topline()` is
  `lineno(top())` ([FL]/src/Fl_Browser.cxx#L645-L647), and `top_` follows `position_` only in
  `update_top()`, called from `draw()`, `display()` and `find_item()` (#L132, #L247, #L330, #L583).
- **Here:** documented on `Browser.topLine`; call `App.flush()` (or let the loop draw) before reading it.
  A window shown a moment ago may not be drawn by `App.flush()` yet: let the loop turn (`fltktest/utf8`).
- **Test:** `fltktest/browser_test`.

### 7.7 `Fl_Tree::callback_item()` keeps pointing at a deleted item (FLTK)

- **Effect:** `clear()` and `remove()` free items but leave `_callback_item` as it was
  ([FL]/src/Fl_Tree.cxx#L917-L940), so a callback run later through `do_callback()` reads freed
  memory with `callback_item()`. `Tree.callbackItem` wrapped that pointer as a live item: SIGSEGV
  in `fltktest/tree`'s check ("Clear All", then the tree's callback).
- **Here:** fixed: deleting items through `Tree` sets the callback item to none first
  (`forgetSubtree`, `Tree.scala`); `callbackItem` is then None.
- **Test:** `regress/tree_item_after_remove`.

---

## 8. Widget lifecycle

### 8.1 Widgets deleted by their parent (binding pitfall, HIGH)

- **Effect:** closures registered for children leak, and handles dangle.
- **Here:** a deletion callback is installed on every widget we create, and it frees all of the widget's registrations. Widgets that FLTK created get an `Fl_Widget_Tracker`.
- **Test:** `regress/widget_lifecycle`, modelled on go-fltk's `widget_deletion_test.go`.

### 8.2 cfltk hooks on FLTK-created widgets corrupt memory (cfltk design)

- **Effect:** cfltk's `handle`/`draw`/deletion setters `static_cast` to its own `*_Derived` class without checking.
- **Here:** foreign widgets are wrapped as their real class (`dynamic_cast` through `Foreign.scala`), and hook installation on them throws.

### 8.3 `Fl_Scroll` keeps its two scrollbars as its last children (FLTK behaviour)

- **Effect:** removing "all children" by index removes the scrollbars too, after which the scroll crashes or never scrolls again (go-fltk #105).
- **Here:** `clear()` uses `Fl_Scroll::clear`, which keeps them, and `contents` skips them.
- **Test:** `regress/scroll_clear`.

### 8.4 Removing children by index while iterating forward skips every other child

- **Test:** `regress/remove_backwards`.

### 8.5 Exceptions in draw/handle hooks

- **Here:** never unwound through C++. They are reported to `App.onError`.
- **Test:** `regress/draw_hook_throws`.

### 8.6 `Fl_Flex` defaults differ between FLTK and fltk-rs (binding pitfall)

- **Where:** FLTK's `Fl_Flex` defaults to a column with no gap ([FL]/FL/Fl_Flex.H#L43-L45). fltk-rs `Flex::new` sets `FlexType::Row` ([fltk-rs group.rs#L667](https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/src/group.rs#L667)). go-fltk keeps FLTK's defaults.
- **Effect:** code ported from one binding to another silently lays out sideways. Nothing crashes and no check fails.
- **Here:** `Flex(...)` follows Rust (a row with a 5 px gap). The go-fltk ports spell out FLTK's defaults.
- **Test:** caught by the screenshot of `go/crud` in [EXAMPLES.md](EXAMPLES.md), not by any self-test. That alone justifies the screenshots.

### 8.7 `delete()` inside a callback is deferred, so shared resources can't be released right away (binding pitfall)

- **Where:** inside any callback (including timers), deleting a widget goes through `Fl::delete_widget`, which deletes it when the event loop next runs. Deleting immediately would free the widget whose callback is running. This is this library's own choice: fltk-rs does **not** defer. Its `WidgetBase::delete` calls cfltk's `X_delete`, a plain `delete` ([fltk-rs widget.rs#L861-L868](https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/src/macros/widget.rs#L861-L868), [CF]/include/cfltk/cfl_macros.h#L250-L252), and `app::delete_widget` just calls it ([fltk-rs app/widget.rs#L143-L146](https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/src/app/widget.rs#L143-L146)); fltk-rs never uses `Fl::delete_widget` ([research/moalyousef-ecosystem.md](research/moalyousef-ecosystem.md) C1). `Group.clear()` inside a callback is deferred the same way (section 11).
- **FLTK's manual** contradicts itself: "You cannot delete a widget inside a callback" ([common.html#common_callbacks](https://www.fltk.org/doc-1.4/common.html#common_callbacks)) versus "It is legal to delete the widget in the callback" with an `Fl_Widget_Tracker` ([Fl_Widget](https://www.fltk.org/doc-1.4/classFl__Widget.html#a6eb54e06a2655a2d459d2383b3df1115)). Both are consistent with deferring: `do_callback` checks a tracker after the callback, so plain C++ survives deleting the *calling* widget, but other widgets on the call stack are not protected, and cfltk's `Widget_Derived::handle` reads the widget after FLTK's `handle` returns ([research/fltk-docs.md](research/fltk-docs.md) §3 f).
- **Effect:** code that deletes a window with a text editor in it and then closes the editor's buffer fails: the editor still exists and still uses the buffer. Without the check in `TextBuffer.close`, that would be a use-after-free.
- **Here:** `TextBuffer.close` throws while any display uses it. Detach first (`editor.setBuffer(None)`), then delete, then close.
- **Test:** found by `examples/soak` on its first run.

### 8.8 `show()` resets the current group (FLTK behaviour, MED)

- **Where:** on macOS, making the window calls `Fl_Group::current(0)` ([FL]/src/Fl_cocoa.mm#L3088); the
  `Fl_Window(w, h)` constructor does too ([FL]/src/Fl_Window.cxx#L81-L82;
  [Fl_Window](https://www.fltk.org/doc-1.4/classFl__Window.html#aa773a3f4d474e4f91d62064c1c829c1b)).
- **Effect:** calling `show()` on a window for the first time inside `group.within { ... }` makes the
  widgets created afterwards parentless, and `end()` then sets the current group to the group's parent.
- **Here:** fixed: `show()` puts the current group back after FLTK clears it, unless it was the window
  itself or inside it (FLTK's fix for a missing `end()`). FLTK's own message dialogs (`Dialog.message`, `alert`, `choice`,
  `input`) save and restore the current group themselves ([FL]/src/Fl_Message.cxx#L391-L394).
  `regress/research_fixes`: the widget made
  after `show()` inside `within` had no parent without the fix.
- **Source:** [research/fltk-docs.md](research/fltk-docs.md) N6.

### 8.9 Moving or resizing children by hand needs `init_sizes()` (FLTK behaviour, MED)

- **Where:** a group caches its children's positions on its first resize ([FL]/src/Fl_Group.cxx#L692-L770;
  [Fl_Group](https://www.fltk.org/doc-1.4/classFl__Group.html#ad6b50dddf8f0914dc6a7b89ab3663930)).
- **Effect:** after a child is moved or resized by code, the next window resize puts it back.
- **Here:** call `Group.initSizes()` after moving children.
- **Source:** [research/fltk-docs.md](research/fltk-docs.md) N9.

### 8.10 Deleting a parent and then its child in the same callback (binding pitfall, MED)

- **Where:** FLTK says to delete only the top group
  ([fl_del_widget](https://www.fltk.org/doc-1.4/group__fl__del__widget.html#ga609413ac47ba433d1e7da8678a27164f)).
- **Effect here (before the fix):** `Widget.delete()` first removed the widget from its parent. When
  the parent's deferred deletion was pending, the parent's handle was already dead, so `remove` threw
  `WidgetDeletedException`. Safe, but the message was confusing.
- **Fixed:** `delete()` of a widget whose parent was already deleted (deferred) only kills the
  handle: the parent's deletion takes the child with it (`regress/research_fixes`).
- **Source:** [research/fltk-docs.md](research/fltk-docs.md) N13.

### 8.11 `Fl_watch_widget_pointer` / `Fl_release_widget_pointer` watch a stack slot (cfltk bug, HIGH)

- **Where:** [CF]/src/cfl.cpp#L895-L905 passes its by-value parameter `w` to
  `Fl::watch_widget_pointer(Fl_Widget *&w)` ([FL]/FL/Fl.H#L1388-L1389), and FLTK stores the address of
  that parameter ([FL]/src/Fl.cxx#L1925-L1936). FLTK requires the address of a long-lived pointer
  ([Fl](https://www.fltk.org/doc-1.4/classFl.html)).
- **Effect:** when the widget dies, `clear_widget_pointer` writes NULL through a dead stack address
  ([FL]/src/Fl.cxx#L1996-L2004), and `release` can never match.
- **Others:** the same class of bug as fltkhs ([other-bindings B7](research/other-bindings.md)).
- **Here:** exposed raw in `fltk-sys` (`fl.scala`); never call them. The core uses
  `Fl_Widget_Tracker_new` instead (8.1).
- **Source:** [research/fltk-docs.md](research/fltk-docs.md) N1 (read in the source, not run).

### 8.12 A new `SysMenuBar` while the deleted one is queued for deletion (binding pitfall, HIGH)

- **Where:** FLTK keeps one system menu bar: on macOS the `Fl_Sys_Menu_Bar` constructor deletes the
  previous one ([FL]/src/Fl_Sys_Menu_Bar.cxx#L30-L42). Deleting one in a callback (8.7), or one FLTK
  created, goes through `Fl::delete_widget`, which only queues it until the event loop runs
  ([FL]/src/Fl.cxx#L1823-L1851, [FL]/src/Fl_System_Driver.cxx#L357) and doesn't notice that it was
  deleted in between.
- **Effect:** deleting the system menu bar and creating a new one in the same callback deletes the old
  one twice: the program crashed with signal 11 at the next event-loop turn (seen as a crash after
  showing a window again). FLTK's `test/menubar.cxx` does it in two callbacks (its "Use:" choice),
  which is fine; its port's check switched both ways in one.
- **Here:** `SysMenuBar(...)` throws `IllegalStateException` while an earlier one is still queued
  (tracked with `Fl_Widget_Tracker`): create the new one from a later callback, `App.addTimeout(0)`.
  The check is the same on every platform, though only macOS has the driver that deletes
  ([FL]/src/Fl_System_Driver.H#L218).
- **Test:** `regress/sys_menu_bar_recreate`; `fltktest/menubar` switches to the window menu bar and
  back.

## 9. Missing from cfltk 1.5.24 (no C function)

- `Fl_gc` on Linux: see 15.1.
- `Fl_Browser::show(int line)`, which shows a hidden line again ([FL]/FL/Fl_Browser.H#L189); cfltk has only `hide_line` ([CF]/include/cfltk/cfl_browser.h#L55). (`make_visible`, which scrolls a line into view, *is* in cfltk, [CF]/include/cfltk/cfl_browser.h#L41, and `Browser.makeVisible` uses it; an earlier version of this list said otherwise.)
- Unchecking a single `Fl_Check_Browser` item (FLTK's `checked(int item, int b)`, [FL]/FL/Fl_Check_Browser.H#L98; cfltk has only `set_checked(item)`).
- A menu item shortcut getter (`Fl_Menu_Item::shortcut()`, [FL]/FL/Fl_Menu_Item.H#L370).
- `Fl_Menu_::replace` ([FL]/FL/Fl_Menu_.H#L152).
- `Fl::add_fd` ([FL]/FL/Fl.H#L497).
- `Fl_Counter::lstep` ([FL]/FL/Fl_Counter.H#L73).
- `Fl_Flex`: only the `fixed(w)` getter and `need_layout` ([FL]/FL/Fl_Flex.H#L162-L191). `set_size` (FLTK's `fixed`), `margin`, `margins` and `pad` are there ([CF]/include/cfltk/cfl_group.h#L104-L118) and wrapped (`Groups.scala`).
- `FL_WHEN_CLOSED` (= 16, [FL]/FL/Enumerations.H#L444).
- `Fl_Input::cut_menu_text`, `copy_menu_text` and `paste_menu_text` ([FL]/FL/Fl_Input.H#L265-L267),
  the labels of an input's context menu, so they can't be translated: `fltktest/preferences`
  leaves them in English in German mode.
- `Fl_Widget::do_callback(reason)` ([FL]/FL/Fl_Widget.H#L1089): cfltk's `do_callback` takes no reason
  ([CF]/include/cfltk/cfl_macros.h#L300-L301), so a check can't run a callback as FLTK does for a
  closed tab (`FL_REASON_CLOSED`); `fltktest/tabs` checks only that other reasons keep the tab.
- `Fl_Preferences::flush()` ([FL]/FL/Fl_Preferences.H#L270), so the file is written only when the root is deleted (section 10).
- `Fl_Sys_Menu_Bar::update()` ([FL]/FL/Fl_Sys_Menu_Bar.H#L55; see 5.6).
- `Fl_Widget::set_output()` / `clear_output()` / `output()` ([FL]/FL/Fl_Widget.H#L959-L969), and any
  setter of a widget's flags. `fltktest/FastSlow` emulates an output-only slider with a handle hook
  that runs first and takes the input events, plus `visibleFocus = false`.
- A setter for `Fl::pushed()` (cfltk has the getter, [CF]/include/cfltk/cfl.h#L219), so a check
  can't act as if the mouse button were down (`fltktest/FastSlow`'s drag branch).
- `Fl_Input_::shortcut` (getter and setter, [FL]/FL/Fl_Input_.H#L415-L423): an input's shortcut
  other than its label's `&` letter can't be set, so `fltktest/InputTest` has no F1/F2. Nor
  `Fl_Input_::index(i)`, the character at a byte position ([FL]/src/Fl_Input_.cxx#L1560-L1564);
  the port decodes the value's UTF-8 in Scala.
- `Fl_Browser_::textfont` for the browsers other than `Fl_Check_Browser`
  ([FL]/FL/Fl_Browser_.H#L318; cfltk has `text_size` only, [CF]/include/cfltk/cfl_browser.h#L25-L26),
  so `fltkexamples/HowtoBrowserWithIcons` and `fltktest/Colbrowser` show their lines in the default
  font, not Courier. (A
  line's `@f` format code would change the font, and the line's text with it.)
- `Fl_Tree_Item::drawfgcolor()` / `drawbgcolor()`, the colors a custom `draw_item_content`
  should use ([FL]/src/Fl_Tree_Item.cxx#L839-L855). `fltkexamples/TreeCustomDrawItems` computes
  them the same way from bound getters. cfltk's custom items also run FLTK's own
  `draw_item_content` before the callback ([CF]/src/cfl_tree.cpp#L631-L638), so the callback draws
  over a label already drawn.
- `Fl_Widget::draw_label()` (protected, [FL]/FL/Fl_Widget.H#L227), so a draw hook can't draw the
  label at a chosen point of its own drawing; `fltktest/RotatedText` lets the Frame's own draw
  (box, then label) run first and draws over it. A plain label and its image can be drawn the way
  `fl_normal_label` does: label font and color, then `Draw.drawTextBox(..., image = w.image)`
  (`fl_draw` with an image, cfltk's `Fl_draw5`), as `fltktest/Device`'s buttons do.
- `Fl_Widget::horizontal_label_margin`, `vertical_label_margin` and `label_image_spacing`
  (new in FLTK 1.4, [FL]/FL/Fl_Widget.H#L700-L725): `fltktest/Label` shows their three sliders,
  which do nothing.
- `fl_message_position(widget)` and the `center` argument of `fl_message_position(x, y, center)`
  ([FL]/FL/fl_ask.H#L113-L114): cfltk's positioned dialogs pass `center = 0`, so a dialog's top
  left corner can be placed but a dialog can't be centered over a window. Nor the `maxchar` forms
  of `fl_input` and `fl_password` ([FL]/FL/fl_ask.H#L73-L76). Both are left out of `fltktest/Ask`.
- Most of `Fl_Anim_GIF_Image` ([FL]/FL/Fl_Anim_GIF_Image.H#L93-L164): cfltk has loading, `delay`,
  `speed`, `start`/`stop`/`next`, `playing` and `is_animated`
  ([CF]/include/cfltk/cfl_image.h#L85-L115), but not `frames()`, `frame()`/`frame(n)`,
  `image(frame)`, `frame_x/y/w/h`, `frame_uncache`, the static `min_delay`, or `canvas()` to give
  an image (or a copy) a widget to animate. FLTK's three `examples/animgifimage*.cxx` are left
  unported.
- The Forms compatibility widgets `Fl_FormsBitmap`, `Fl_FormsText` and `Fl_Timer`
  ([FL]/FL/forms.H#L389, #L812, #L815), and `Fl_Positioner` ([FL]/FL/Fl_Positioner.H): no
  functions for them in cfltk. FLTK's `test/forms.cxx`, which shows them all, is left unported.
- `fl_file_chooser_callback` ([FL]/FL/Fl_File_Chooser.H#L255), which `fl_file_chooser` calls for
  each file selected while it is open: `fltktest/PixmapBrowser` shows the picked file only once the
  chooser closes.
- `Fl::remove_next_timeout` ([Fl](https://www.fltk.org/doc-1.4/classFl.html#a6c8645681c8f203fe978c07407ac20d0)).
- `Fl_File_Chooser::add_extra` ([FL]/FL/Fl_File_Chooser.H#L249), the extra widgets shown in the
  chooser: `fltktest/FileChooserTest`'s "Extra Group" choice makes them, but they don't appear.
  Nor `Fl_File_Icon` ([FL]/FL/Fl_File_Icon.H#L45; its `find` and `label`), so its browse button
  shows "..", the original's fallback, and the files listed have no icons; nor
  `fl_filename_relative` ([FL]/FL/filename.H#L66), computed in Scala there.
- `fl_lightness` and `fl_luminance` ([FL]/FL/Enumerations.H#L1220-L1221): `fltktest/Contrast` logs
  the lightness computed in Scala with FLTK's formula ([FL]/src/fl_contrast.cxx#L89-L135). Nor
  `Fl_Color_Chooser::mode` ([FL]/FL/Fl_Color_Chooser.H#L139): the port picks "byte" in the
  chooser's own mode choice, as `mode()` does ([FL]/src/Fl_Color_Chooser.cxx#L460-L464).
  cfltk's `Fl_contrast` takes no `context` or `size`; FLTK 1.4's own algorithms ignore both
  ([FL]/src/fl_contrast.cxx#L328-L329, #L397-L398), so only a custom function would see the difference.
- FLTK's UTF-8 helpers `fl_utf8decode`, `fl_utf8encode`, `fl_utf8fromwc`, `fl_utf_tolower` and
  `fl_utf_toupper` ([FL]/FL/fl_utf8.h#L66-L154): Scala strings do the same work, but FLTK's case
  tables ([FL]/src/xutf8/headers/case.h) are their own, so `fltktest/Utf8` changes case with Java's
  per-character mapping (the same result for its string; its check compares with FLTK's tables'
  result) and writes `fl_utf8decode` out, CP1252 fallback included ([FL]/src/fl_utf8.cxx#L724-L796).
- `Fl_PostScript_File_Device` ([FL]/FL/Fl_PostScript.H#L78), `Fl_PDF_File_Surface`
  ([FL]/FL/Fl_PDF_File_Surface.H#L31), `Fl_Image_Surface::mask` ([FL]/FL/Fl_Image_Surface.H#L85) and
  `Fl_Window::default_icon` ([FL]/FL/Fl_Window.H#L383): `fltktest/Device` leaves those operations
  out (their buttons are there, inactive) and sets the main window's own icon. Nor the result of
  `Fl_SVG_File_Surface::close()` ([FL]/FL/Fl_SVG_File_Surface.H#L77): cfltk's `_delete` drops it,
  so a failed write can't be reported.
- `Fl_Bitmap(bits, W, H)` ([FL]/FL/Fl_Bitmap.H#L48): a bitmap can only be loaded from an XBM file.
  `fltktest/Bitmap` and `fltktest/Device` load FLTK's `sorceress.xbm`; `fltktest/Blocks` makes its
  8x8 screen pattern a two-color pixmap (black and transparent), which draws the same pixels.
- `Fl_Window::set_non_modal()` ([FL]/FL/Fl_Window.H#L255) and `Fl::hide_all_windows()`
  ([FL]/FL/Fl.H#L470): `fltktest/Editor`'s replace dialog is an ordinary window (it may go behind
  the editor), and its Quit hides the first window until none is left, as FLTK's own loop does
  ([FL]/src/Fl.cxx#L730-L734). `fltktest/checkers`' Copyright and Intelligence windows are
  ordinary windows too.
- `Fl::test_shortcut` and `Fl_Menu_Item::test_shortcut` ([FL]/FL/Fl.H#L866,
  [FL]/FL/Fl_Menu_Item.H#L485), which match the current key event against a shortcut and a menu
  array's shortcuts. `fltktest/checkers` handles `FL_SHORTCUT` with them; its port has FLTK's rules
  written out in Scala ([FL]/src/fl_shortcut.cxx#L52-L82, [FL]/src/Fl_Menu.cxx#L1244-L1261), and its
  check tests them on their own.
- The `dw`, `dh` and `aspect` arguments of `Fl_Window::size_range` ([FL]/FL/Fl_Window.H#L362):
  cfltk's takes the minimum and maximum size only ([CF]/include/cfltk/cfl_window.h#L29), so
  `fltktest/Sudoku`'s window has no 5-pixel resize steps and no fixed aspect.
- `Fl_Tree`'s `open`, `close`, `select` and `deselect` of an item, with their `docallback` argument
  ([FL]/FL/Fl_Tree.H#L370-L386): cfltk has them by path only ([CF]/include/cfltk/cfl_tree.h#L85-L99).
  `fltktest/tree` passes the item's path from the root, which `find_item` resolves to the same item
  while the labels on the path are unique. Nor `Fl_Tree::load(Fl_Preferences&)`
  ([FL]/FL/Fl_Tree.H#L489), so its "Load Database..." button is left out; nor
  `Fl_Tree_Item::userdeicon` ([FL]/FL/Fl_Tree_Item.H#L454), the icon shown for a deactivated item.
  And a tree's open and close icons can't be set back to FLTK's own: `openicon(0)` means "the
  default" ([FL]/src/Fl_Tree_Prefs.cxx#L61-L73), but cfltk's setters copy their argument without a
  null check ([CF]/src/cfl_tree.cpp#L424-L438), so `Tree.openIcon_=` takes an image only.
- A setter for `Fl_Text_Buffer`'s transcoding warning action, so a non-UTF-8 file load always may show FLTK's `fl_alert` ([FL]/src/Fl_Text_Buffer.cxx#L199-L202, #L2037-L2038; see section 11).

Sources: [research/fltk-upstream-status.md](research/fltk-upstream-status.md) §1 (rechecked each entry
against cfltk `fltk1.4` and `main`), [research/fltk-docs.md](research/fltk-docs.md) §3 d, N3, N8, N17.

## 10. Preferences

- `fromPath` writes `dir/app.prefs` with no vendor folder.
- Group headers read back as `[./Name]`.
- The file is written only when the root is deleted. FLTK has `Fl_Preferences::flush()`
  ([FL]/FL/Fl_Preferences.H#L270), but cfltk doesn't bind it (section 9).
- cfltk's `Fl_Preferences_from_path` uses the 3-argument path constructor ([CF]/src/cfl_prefs.cpp#L22-L26),
  which FLTK 1.4 deprecates as locale-dependent
  ([Fl_Preferences](https://www.fltk.org/doc-1.4/classFl__Preferences.html#a7e2ec1496b7eb3cc5b2b9e8f6584c979)).
  Prefer the `*_L` roots (`Preferences(PrefsRoot.UserL, ...)`). Preferences are not thread-safe.
  Source: [research/fltk-docs.md](research/fltk-docs.md) §3 d, N14.

---

## 11. Bugs found in this repo's own code (fixed)

| Bug | Fix |
|---|---|
| Timer registry entries were never freed for one-shot timers. | Freed on fire, unless the timer repeats. |
| Re-adding a menu path leaked the old callback id. | Sweep after `add`. |
| `Font.set` passed a `Zone` string that FLTK keeps. | A `malloc`'d copy that is never freed: FLTK keeps it for the life of the process. |
| The `rs/shapedwindow_taskbar` example's show/hide ping-pong overflowed the stack while closing (commit `bcc5966`). | Fixed in the example. |
| `Draw.drawTextBox` passed NULL to `Fl_draw5` (4.1). | Pass a pointer to null. |
| `setImageScaled` resampled the copy (3.2). | Set, then scale. |
| A duplicate `RgbScaling` enum compiled only incrementally. | Removed. Verify with `sbt clean` or a fresh clone; sbt 2's cache hid it. |
| `import fltk.*` shadows `scala.sys`. | Use `scala.sys.exit`. |
| `App.run()` slept forever on macOS after a timer hid the last window (1.10). | `hide()`/`delete()` wake the loop when no window is left. Found by `examples/soak`. |
| The `go/crud` port inherited Rust's `Flex` defaults (8.6) and rendered sideways; `sevenguis/timer` had a stray 5 px gap. | Both found by screenshots. The ports now spell out FLTK's defaults, and timer asserts the geometry. |
| `rs/editor`, `rs/editor2`: Java's `Files.exists(Paths.get(""))` is true (the current directory), Rust's `PathBuf::new().exists()` is false, so Save with no file open tried to write over the current directory. | Check for the empty path. Found by the fp port. |
| `fltk-effect` `child` created widgets parentless and then added them. FLTK hides a window created without a parent, so subwindows weren't shown and took the focus. | Create inside the group (`regress/effect_child_window`). Found by an fp-vs-core screenshot. |
| `fltk-effect` `child` put a macOS `SysMenuBar` back into its group after FLTK took it out, so it used 30 px of the window. | Leave it out (`regress/effect_sys_menu_bar`). Found by an fp-vs-core screenshot. |
| Tasks queued with `App.execute` ran outside FLTK's autorelease pool on macOS, leaking about 0.5 MB per window shown and deleted from a task (1.11). | Tasks run from an FLTK awake callback, inside `Fl::wait` and its pool (`regress/window_show_delete_in_task`). Found by the fp soak test. |
| Handles compared C++ addresses in `equals`: a deleted widget's (or closed buffer's, removed tree item's) handle was `==` to a new object malloc placed at the same address. | Widget handles are canonical, so `==` is identity; tree items, menu items and buffers are equal only while both are valid (`regress/handle_address_reuse`, which failed before). Found by [research/gc-cpp-interop.md](research/gc-cpp-interop.md). |
| `Group.clear()` inside a child's callback deleted the child at once; cfltk's `Widget_Derived::handle` reads the widget after FLTK's `handle` returns (`cfl_widget.hpp`): use after free. | Inside callbacks `clear()` defers like `delete()` (`regress/research_findings`, which failed before: 3 C++ objects deleted inside the callback). Found by [research/moalyousef-ecosystem.md](research/moalyousef-ecosystem.md). |
| `Tabs.value = tab` threw when `tab` was already selected: FLTK returns 0 for "no change" (`Fl_Tabs::value`). | Check membership with `find` (`regress/research_findings`). Same source. |
| Native calls that can run a nested event loop weren't all `@blocking`: `TextBuffer.loadFile/insertFile/appendFile` (a non-UTF-8 file shows FLTK's modal transcoding alert) and `handleEvent`/`Fl::handle` (`FL_PUSH` on a menu runs its pulldown). Garbage collections started by other threads waited until the loop ended (1.1). | bindgen marks `*_handle_event`, `Fl_handle`, `Fl_handle_` and the three file loaders `@blocking` (`regress/gc_during_nested_loop`: 2 collections in 0.45 s of alert before, about 1,000 after). Found by [research/gc-cpp-interop.md](research/gc-cpp-interop.md) and [research/fltk-docs.md](research/fltk-docs.md). |
| `App`'s drain check, called by FLTK in nested loops, was the one C callback without `Callbacks.guard`: a fatal error from a task could unwind through FLTK's C++ frames. | `Callbacks.noUnwind`. Found by the same research (code reading; no test can trigger a fatal error safely). |
| A nested event loop (a modal dialog, `gui.modal`) ended by an `App.execute` task could sleep until the next unrelated event: FLTK runs its checks (where tasks drain in nested loops) and then sleeps (`Fl_Darwin_System_Driver::wait`, Fl_cocoa.mm), so the loop looked at its condition again only after something else woke it. The fp `fltktest/message` hung on its last dialog 1 to 4 runs in 5. | The drain check calls `Fl_awake()` when it ran a task. `regress/nested_loop_ended_by_task`: every round took 2.8 s (until a rescue timer) without the fix; fp `fltktest/message` 10/10 with it. |
| `Window.setCursorImage` passed any image to cfltk, which casts it to `Fl_RGB_Image*` (3.12). | Converts with `toRgb` first. `regress/research_findings` died with SIGILL without it. |
| `App.runUntilQuit` ignored macOS Quit (FLTK's `program_should_quit` flag) and kept running with no windows (1.12). | The loops check the flag. `regress/program_should_quit`. |
| `show()` inside `within` made later widgets parentless (8.8); deleting a group then its child threw (8.10); a `SharedImage` as tree icon or window shape was freed while pooled (3.15, SIGSEGV); menus could be changed from their own item callback (5.5); text copied within one buffer used an overlapping memcpy (6.6). | `regress/research_fixes`; `go/choice` now changes its menu after the callback. |
| fltk-effect's loop restarts after a reported quit, but after macOS Quit FLTK's `program_should_quit` flag stayed set, so each restart returned at once: a spin on the main thread until the release. | `Gui` clears the flag once the quit is reported; the fp smoke harness checks it after every quit (`regress/effect_program_should_quit`). |
| A browser's own callback could free the line FLTK uses next: when the keyboard moves the selection, `Fl_Browser_::select_only` calls back inside `select` and then calls `display(item)` on the selected line ([FL]/src/Fl_Browser_.cxx#L671-L686). `remove`, `clear`, `load`, or `setText` with a longer text (`Fl_Browser::text` reallocates the line, [FL]/src/Fl_Browser.cxx#L318-L340) freed it. Same class as 5.5. | `BrowserExt` refuses those four from the browser's own callback with `IllegalStateException`; `add` is allowed (`regress/review_fixes`; reproducing the use-after-free needs a real key press, which the harness can't send). Tic-tac-toe's list only rewrites lines whose text changed, so its callback never does. |
| `App.setFont`, copied from Rust's `app::set_font`, overwrote font 15 (Zapf Dingbats) and, from the second call on, gave the chosen font's slot a wrong face: `Fl::set_font(to, from)` copies `get_font(from)` after slot 0 was already overwritten ([FL]/src/fl_set_font.cxx#L69-L72). fltk-rs has the same code. | Only font 0 changes; `setFont(Font.Helvetica)` restores it (`regress/review_fixes`: Times became Courier, Zapf Dingbats became Courier, without the fix). |
| `Font.count` read FLTK's font names until a null one, past the 16-entry built-in table on macOS (`font_name(int)` has no bounds check, [FL]/src/drivers/Quartz/Fl_Quartz_Graphics_Driver_font.cxx#L366-L369). | Reads only as far as the table is known to reach: 16, or what `set_fonts` returned, or the highest slot set. |
| `Browser.selectedItems` was empty for a MultiBrowser once the line FLTK last touched was removed, even with other lines selected (`value` is that line, not "the first selected"). | Scans every line (`regress/review_fixes`). |
| `rs/editor` (core and fp): "exit without saving?" and "clear the buffer?" used `Dialog.choice`, where Esc or closing the dialog counts as button 0, here "Yes": Esc quit without saving. | `Dialog.choice2(...).contains(0)`: closing gives None. |
| The tic-tac-toe tutorial (step 7): choosing an earlier line of the move list when it was O's turn made the computer play at once and dropped the later moves, so looking back changed the game. | The list shows rounds ("2. X 9, O 3"); choosing a line only shows that board, and play continues from it only when X moves. `learn/tictactoe/step7` checks that looking back changes nothing; it failed before. |
| `go/TextEditor` (core and fp): Save with no file name tried to write to "", and a failed write was ignored and the text marked saved. | Save falls through to Save As; write errors are printed and the text stays changed (test steps for both). |
| `sevenguis/Timer` (core and fp): elapsed time was "now − start", so raising the duration after the bar had stopped made it jump. | Elapsed time adds up the ticks and stops at the duration, as 7GUIs specifies; checked with synthetic ticks. |
| `moonfltk/MenubarAdd`: the test's `pick` ran the callback without flipping the toggle item, which FLTK's `Fl_Menu_::picked` does first. | `pick` flips it; the test expects Toggle 3 off. |
| `fltkexamples/TexteditorWithDynamicColors` (fp): styles were built per character, the text buffer counts bytes, so any non-ASCII character shifted every later style. | One style per UTF-8 byte; core and fp type "é7" and check the lengths match. |
| Several self-tests could not fail: `fltktest/minimum` redrew the slider itself before checking it was damaged, `fltktest/buttons` compared class names with themselves, `go/table` counted cells without clearing the set, `fp DraggableGroup` slept instead of checking. | Each now checks what FLTK did (`Damage.Expose` from `Fl_Valuator::value_damage`, `typeCode`, exactly 12 cells, `Check.eventually`). |
| The core smoke harness counted its deadline from process start, so a slow link or a cold start left the self-test less time than it declared (the likely cause of the rare `go/timeout` failure). The smoke scripts passed when nothing matched, and when a program exited 0 without printing `SMOKE OK`. fp background logic that failed after the self-test's last check was dropped. | The deadline starts when the self-test does; smoke.sh requires `SMOKE OK`, decodes signals and fails on an empty match; fp `Logic`/`Loop` errors are recorded and fail the run (`BackgroundErrors`). |
| `zfltk/editor`, `rs/editor`, `rs/editor2` self-tests ran Cut/Copy/Paste, which overwrote the user's clipboard. | The tests check that the items exist without running them. |
| `Window.shape` wrapped the image it returns as borrowed, but cfltk's `Fl_Window_shape` returns `shape()->copy()` (cfltk `src/cfl_window.cpp#L197`): every call leaked a copy. The other getters that return copies (`Browser.icon`, `Tree.userIcon`) were already owned. | Owned now (the caller closes it); `fltkexamples/shapedwindow` asserts `shape.owned` and closes it. |
| `Table.visibleCells` was documented as (top, left, bottom, right); FLTK's order is `visible_cells(r1, r2, c1, c2)` (FL/Fl_Table.H), which is what it returned. | The doc names the order. |
| Two published screenshots showed machine paths: `rs/tree` lists the current directory, and `rs/prefs` printed its preferences file's temp path. | `rs/prefs` shows only the file name (the full path still goes to stdout, which its check reads); the `rs/tree` check and its fp version fold the directory's subtree before the screenshot. The old images remain in git history. |
| The `fltkexamples/table_with_right_click_menu` check passed by accident: the keys it sent from a timer did end the menu, but `Fl::wait` on macOS doesn't return after a timer, so the menu's loop only saw that when the deadline hid the windows (the same quirk as §1.10). With screenshots on, the harness's output landed in what the check captured. | The check calls `App.awake()` after the keys; 3/3 with screenshots. |
| fltk-effect's `input.syncValue(text)`, used in a view, ran on every message, so the view of a message that didn't come from the input (a timer's, a background save's) put the model's old text back over keystrokes whose own messages were still queued. Found by the fp address book of [tutorial T6](manual/tutorial-mvu.md), whose saver sends messages. | `input.syncValue(prev, next)(select)` writes only when the message changed that text, and only if the input shows something else. `regress/effect_view`; the `learn/fpaddressbook/step3` check calls the view with such a message, and failed with the old form. |
| `learn/fptictactoe/step4` hung 1 run in 5. Its check answered a dialog by searching every window for the button's label, and the main window has a "New game" button too. The likely cause: FLTK's window list puts a window first when it gets an event, except while a modal window is up (`Fl_Window_Driver::find`, [FL]/src/Fl_Window_Driver.cxx#L272-L287), so an event just before the dialog became modal can leave the main window ahead of it. | `Tutorial.answer` searches only `App.modal`'s window, which no event order can change: 10/10 after. |
| `Color.average` blended in Scala and rounded each channel; FLTK's `fl_color_average` truncates ([FL]/src/fl_color.cxx#L146-L161), so half red, half blue was (128, 0, 128), not FLTK's (127, 0, 127). | Calls cfltk's `Fl_color_average` (`regress/color_average`, which failed with the old code). Found reading `test/sudoku.cxx`. |
| `Tree.callbackItem` returned a handle to an item that `clear()` or `remove()` had freed (FLTK doesn't reset it, 7.7): `fltktest/tree`'s check crashed reading its label. | Deleting items through `Tree` sets FLTK's callback item to none (`regress/tree_item_after_remove`, which failed before). |
| `Draw.captureWindowPart` read a double window as soon as it was shown: on X11 that dereferences NULL before FLTK's first draw (15.3), a SIGSEGV in `fltktest/fonts`' check on Linux. | It waits for the window to be exposed and drawn first (`regress/capture_before_draw`, which crashed on Linux before). |
| `Draw`'s measuring functions set the current font before measuring (4.5) with FLTK's starting size, 0, which the X11 driver ignores: `Draw.width` was -1 on Linux before any font was set. | With no size set, they use FLTK's default size, `FL_NORMAL_SIZE` (`regress/measure_before_font`, which failed on Linux before). |
| `App.execute`'s tasks ran until the queue was empty, and FLTK runs awake callbacks until its ring is: threads queueing tasks faster than they ran (each task letting the next be queued, as `fltktest/threads`' panes do) kept `Fl::wait` from returning, so nothing drew and no timer ran. Seen as `fltktest/threads` hanging on Linux under x86 emulation, where the GUI thread is slow; the same happens anywhere the GUI thread falls behind. | A drain from the event loop stops after 20 ms with tasks left and goes on from a zero timeout, and wake-ups do nothing until it runs (`regress/task_flood`: a 10 ms timer fired only after the 3 s flood before; with the budget alone it still did, through the wake-ups). A task that runs a modal dialog from the continuation still has the tasks behind it run inside the dialog's loop (the row below; `regress/effect_dialog_cancel` hung without that). The drain when a loop ends ran until the queue was empty too, so `App.run` didn't return while the threads went on (`fltktest/threads` stops them after it returns): it now runs what was queued when the loop ended, then newer tasks for 20 ms; the rest waits for the next loop (`regress/task_flood`: a loop quit after 100 ms returned after 3 s before). |
| A task queued right behind one running a nested loop (a modal dialog, `gui.modal`) didn't run inside that loop. One wake-up serves a batch: a task queued while one is pending posts nothing and relies on that drain, and the drain was inside the first task, whose loop slept. If the second task was the one ending the loop, it waited for some other event. Found by `examples/stress` on Linux (phase 3, the round trips during a nested loop: 0 in 1 run of 6, before the drain changes of this section too). | `wakePending` now means "a drain is coming", cleared when that drain starts (not before each task), and a drain about to run a task with others queued behind it posts a wake-up unless one is coming, so the nested loop runs them (`regress/task_behind_nested_loop`: the task behind never ran in the 2 s loop; `regress/task_flood` checks that a task queued after a flood runs). |
| `regress/effect_sys_menu_bar` expected the button at y=30 under a 30 px `SysMenuBar` outside macOS, where the bar stays in the Flex: `fltk.Flex` has a 5 px gap (Rust's default), so it is at 35. Never run off macOS before. | Expects 30 plus the Flex's gap. |
| `examples/stress` phase 3 waited in 10 s steps until 2 s were up: the last wait could start just before the round trips stopped, and nothing woke it (a 12 s phase on Linux). | Each wait ends at the 2 s mark at the latest. |
| `examples/fp/fp-compare.sh` paired screenshots by file name, and the name's number is the window's place in FLTK's window list. FLTK moves a window to the front of that list whenever it looks it up for an event ([`Fl_Window_Driver::find`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/src/Fl_Window_Driver.cxx#L272-L287); on X11 for every event), so the order depends on which window had the last one: on Linux the fp and core runs of the five two-window examples numbered their windows the other way round, 10 "different" pictures that were the same two swapped. | Each fp screenshot is matched with any of the same example's core ones, by content. A different picture or a missing window still fails (checked by changing the screenshots). |
| `fltktest/offscreen_test`'s check took any color covering 200 pixels for a line's color. With cairo (Linux) a long antialiased edge can put that many pixels in one blend of a line color and white, so the check failed now and then (2 runs in 25), depending on where the random lines fell. | It takes the colors of pixels whose 8 neighbours share their color, which edges can't have (40 runs in 40 on Linux; lines drawn in grey or in other colors still fail it). |

## 12. Seen while porting FLTK's own `test/` and `examples/` programs

- **FLTK's `examples/texteditor-with-dynamic-colors.cxx` doesn't color replaced text (FLTK example bug).**
  On a replacement (insert and delete at once), its modify callback inserts the new styles and then
  removes the deleted length from the same position. The style buffer ends up the right size, but
  the new characters keep the old ones' styles. The port keeps this behaviour and its `selfTest`
  shows it.
- **FLTK's `test/sudoku.cxx` places numbers outside its grid after starting a grid over (FLTK test
  bug).** When a 3x3 box fails 20 tries, `new_game` sets `k = 9; j = -3` and clears the grid, but
  stays in its loop over the numbers to place ([FL]/test/sudoku.cxx#L1166-L1171), so the remaining
  numbers try rows -3 to -1 and columns 9 to 11 of `grid_values_[9][9]`: reads before the array
  (row -1 lands in row 0, the others in the members declared before it, `seed_` last), and a
  write wherever the byte read is 0. It starts over thousands of times per game: a copy of the loop with checked
  indexes read outside the grid for all 50 seeds tried (750,239 restarts, 6.7 million reads).
  Games still come out valid (a stray number in row 0 makes the next pass fail, and a pass that
  succeeds starts clean), but `seed_`, which Restart Game uses to replay a solved game, can be
  overwritten. `fltktest/Sudoku` leaves the
  box when it starts over.
- **FLTK's `test/mandelbrot.cxx` computes the Julia window's first line at the wrong size (FLTK
  test bug).** A `Drawing_Area` takes its box's border off its size at its first draw
  ([FL]/test/mandelbrot.cxx#L125-L132), but a right click shows the Julia window and starts computing
  at once ([FL]/test/mandelbrot.cxx#L260-L261). FLTK runs idle callbacks before it flushes in each
  wait ([FL]/src/Fl_System_Driver.cxx#L359-L361, then [FL]/src/Fl_cocoa.mm#L866), so at least the
  first line is computed 410 pixels wide instead of 406 and the buffer is allocated for 410 x 430
  ([FL]/test/mandelbrot.cxx#L153); the draw then changes the size but keeps the lines already
  computed. Only the top of the first Julia image is off, and the buffer stays too big until a
  color switch or a resize replaces it. `fltktest/mandelbrot` keeps this, and its check shows the buffer's size.
- **Gaps in `fltk-core` that the ports work around with raw calls.** Each is a candidate for a
  typed wrapper:
  - **Fixed:** `Fl::option` is `App.option` / `App.setOption` with `AppOption` (cfltk has `Fl_option`
    and `Fl_set_option`, [CF]/include/cfltk/cfl.h#L389-L391). `fltktest/navigation` uses it.
  - **Fixed:** `OverlayWindow.drawOverlay { ... }` and `redrawOverlay()` wrap cfltk's
    `Fl_Overlay_Window_draw_overlay` ([CF]/include/cfltk/cfl_window.h#L109-L113). The closure lives
    on the window's handle and cfltk gets one static callback with no data, so its overlay
    destructor, which frees nothing ([CF]/src/cfl_window.cpp#L436-L441), has nothing to leak; fltk-rs
    leaked these closures until 1.5.24. `fltktest/overlay` (core and fp) uses it.
  - **Fixed:** `Fl::box_dx/dy/dw/dh` are `BoxType.dx/dy/dw/dh` (`EnumExtras.scala`).
    `fltkexamples/draggable_group` and `table_with_right_column_stretch_fit` use them.
  - **Fixed:** `Fl::event_dispatch` is `App.setEventDispatch` / `resetEventDispatch`, with
    `App.deliver` for `Fl::handle_` (cfltk's `Fl_event_dispatch`, [CF]/include/cfltk/cfl.h#L317).
    An exception in the dispatcher is reported and the event still delivered.
    `regress/event_dispatch`; `fltkexamples/howto_remap_numpad_keyboard_keys` uses it.
  - **Fixed:** `Fl::set_boxtype` with a drawing function is `App.setFrameTypeCb(box, dx, dy, dw,
    dh)(draw)`. FLTK passes the C function no data and not the box type
    ([FL]/src/fl_boxtype.cxx#L448-L459), so each box type set this way takes one of 32 fixed C
    functions (`AppExtras.boxTrampolines`). `zfltk/custom_switch` uses it; `regress/app_globals`
    fails if two box types share a function.
  - **Fixed:** `Fl::scheme(NULL)` is `App.setSystemScheme()`, `Fl::visual` is `App.setVisual(Mode)`,
    `Fl::screen_scaling_supported() == 2` is `Screen.scalingPerScreen`, and `Fl::focus(NULL)` /
    `Fl::belowmouse(NULL)` are `App.clearFocus()` / `App.clearBelowMouse()` (`regress/app_globals`).
    `Fl::scheme(NULL)` reads `$FLTK_SCHEME`, which FLTK writes on every scheme change
    ([FL]/src/Fl_get_system_colors.cxx#L196-L217): after any `setScheme` it keeps the current
    scheme, so it is for startup only.
  - Event data (`Fl::e_text`, `e_keysym`, `e_x`, …) can be read but not set. So
    `fltkexamples/howto_remap_numpad_keyboard_keys` types the digit into the focused input itself
    instead of rewriting the event, and no check can send a key or a mouse click (below).
  - `Fl_GIF_Image::animate` (load GIFs as animated) has no cfltk setter: `fltktest/help_dialog`
    and `fltktest/pixmap_browser` show a GIF's first frame.
  - No `Fl_Scheme_Choice` in cfltk. `examples/common/src/main/scala/fltktest/FlSchemeChoice.scala` rebuilds it from a `Choice`.
  - Everything here calls FLTK only through cfltk's C API, examples and tests included: nothing
    binds FLTK's C++ symbols or globals directly (it used to, for the two gaps above, the test
    harness's input and `fl_sys_menu_bar`). A gap in cfltk stays a gap.
- **FLTK's `test/tree.fl` "When" choice sets the opposite of its first two items (FLTK test bug).**
  Its items are "Changed", "Released" and "Never", but its callback sets `FL_WHEN_RELEASE` for the
  first and `FL_WHEN_CHANGED` for the second ([FL]/test/tree.fl#L690-L713), while the code after the
  window shows "Changed" for `FL_WHEN_CHANGED` ([FL]/test/tree.fl#L1764-L1766). `fltktest/tree`
  keeps it, and its check shows it.
- **FLTK's `test/checkers.cxx` Undo can turn a king back into a plain piece (FLTK test bug).** A move
  gets the "kings a piece" flag from `!(oldpiece&KING) && n->who ? (j>=36) : (j<=8)`, which C reads
  as `(!(oldpiece&KING) && n->who) ? ...` ([FL]/test/checkers.cxx#L424, #L447): every black move into
  row 1 gets the flag, a king's too, and so does a white king's. Undoing a flagged move clears the
  king bit ([FL]/test/checkers.cxx#L605), so a king that moved into row 1 comes back as a plain
  piece. `fltktest/checkers` keeps it, and its check shows it, with the flags the original's code
  gives.
- **zfltk's `examples/customwidget.zig` passes a negative box border (zfltk example bug).** It
  sets its box type with `4, 4, -8, -8`, but FLTK keeps `dw`/`dh` as unsigned bytes holding the
  total of both sides ([FL]/src/fl_boxtype.cxx#L292-L302), so `Fl::box_dw` reports 248. Nothing in
  the example reads it. The port passes `8, 8`; `App.setFrameTypeCb` rejects values outside 0..255.
- **Harness gap (fixed).** The harness ran `finalCheck` only from its deadline timer, inside the
  event loop. When `run()` returned earlier (5 examples: the example closed its own windows, or, like
  `fltktest/message`, only showed modal dialogs), `finalCheck` was silently skipped. It now runs right
  after `run()` in that case. None of the 5 had a failing check hidden by this.

## 13. From FLTK's and fltk-rs's own documentation

Tips and gotchas collected from the [fltk-rs book](https://fltk-rs.github.io/fltk-book/Home.html) and
its [FAQ](https://github.com/fltk-rs/fltk-rs/blob/master/FAQ.md), the FLTK 1.4 manual
([advanced](https://www.fltk.org/doc-1.4/advanced.html), [events](https://www.fltk.org/doc-1.4/events.html),
[drawing](https://www.fltk.org/doc-1.4/drawing.html), [common widgets](https://www.fltk.org/doc-1.4/common.html),
[OS issues](https://www.fltk.org/doc-1.4/osissues.html)) and
[Greg Ercolano's FLTK cheat page](https://www.seriss.com/people/erco/fltk/). Only items that still apply
to FLTK 1.4.5 / fltk-rs 1.5 and weren't already listed above. "Checked" means the claim was confirmed
in the pinned FLTK or cfltk sources. Items with no mark come from the documentation alone.

Tests and protections (all in `examples/upstream/src/main/scala/regress/ManualGotchas.scala`):

| Item | In code | Test |
|---|---|---|
| Window created inside a current group | `Window(w, h, title)` is always top-level, like `Fl_Window(w, h)`. `Window(x, y, w, h, title)` still embeds, which is how subwindows are made | `regress/window_in_current_group` |
| `delete()` then a nested loop | Using a deleted handle throws `WidgetDeletedException` | `regress/delete_then_nested_loop` |
| Esc / Cmd-Q go through the window callback | Documented on `WindowExt` | `regress/window_callback_close` |
| `@` and `&` in labels | `Labels.escape(text)` | `regress/label_special_chars` |
| Embedded NUL | Documented; the string is cut at the NUL | `regress/nul_in_strings` |
| Odd dash count | `Draw.setLineStyle` rejects it | `regress/line_style_dashes` |
| Environment changes rendering | `smoke.sh` (core and fp) clears `FLTK_SCHEME` and `FLTK_SCALING_FACTOR` | every smoke run |

- **A window created while a group is current becomes a subwindow (checked).** Only
  `Fl_Window(w, h)` resets `Fl_Group::current(0)`. The `(x, y, w, h)` constructor, which cfltk's
  `Fl_Window_new` and so `fltk-core` use, adds the new window to the current group
  (`src/Fl_Window.cxx`). A dialog created in a callback after a forgotten `end()` ends up embedded
  in the other window. fltk-rs documents this as "embedded windows".
- **`delete()` and then a nested event loop in the same callback (checked).** The deferred deletion
  of 8.7 happens at the next `Fl::wait`, `Fl::check`, `Fl::flush` or `fl_ask` call, including one
  made later in the *same* callback. So delete only after any dialog or `App.check()` in that callback.
- **Esc and Cmd-Q go through the window callback.** Setting a window callback replaces the default
  hide. Esc runs the callback of the modal or focused window (reason `Cancelled`). On macOS, Cmd-Q
  sends `FL_CLOSE` to each window and stops at the first one that stays open.
- **Rendering depends on the environment.** `FLTK_SCHEME` and `FLTK_SCALING_FACTOR`, the `Fl::option`
  defaults read from `fltk.org/fltk.prefs`, and Cmd +/−/0 (which rescales every window at runtime)
  all change what is drawn. The screenshot baselines in `docs/screenshots/` assume none of them are set.
- **Idle callbacks keep the loop busy.** With an idle callback, `Fl::wait` returns at once, so the
  process uses a full core unless the callback sleeps or is removed.
- **Drag and drop.**
  - The dropped data is reliable only at the final `FL_PASTE`.
  - A widget must return 1 on `FL_DND_ENTER` to get the later DnD events.
  - Don't open dialogs while handling `FL_DND_RELEASE`.
  - Dropped file names come one per line (URL-encoded `file://` lines on some X11 setups).
  - fltk-rs's book defers loading the dropped file with a 0 s timeout.
- **Special characters in labels.**
  - A leading or trailing `@` draws a symbol (`@@` is a literal `@`).
  - `&` marks a shortcut (`&&` is a literal `&`).
  - In menu paths, `/` makes a submenu and a leading `_` adds a divider.
  - Browser format characters work only at the start of a line or column.

  Labels built from user text need escaping.
- **What `handle` returns matters.**
  - Return true on Push to get Drag and Release, on Enter to get Move and Leave, and on Focus to get
    key events.
  - With cfltk's default `super_handle_first`, the result is FLTK's result OR the hook's, so a hook
    can't suppress FLTK's own handling (checked: `cfl_widget.hpp`).
  - With `superHandleFirst(false)`, the hook runs first and FLTK's handler only if the hook returns false.
- **Widgets with no parent are never freed by FLTK** (8.1 covers only deletion by a parent). That
  covers widgets created with no current group, and children removed from a group and then dropped.
  They need an explicit `delete()`.
- **Strings with an embedded NUL.** `fltk-core` passes C strings, so FLTK sees the text cut at the
  first `\u0000`. fltk-rs does the same: its FAQ says strings are "checked for interal null bytes",
  but `CString::safe_new` keeps the part before the first NUL ([fltk/src/utils/mod.rs#L19-L29](https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/src/utils/mod.rs#L19-L29)),
  and `set_label` and the other setters use it.
- **Line styles.** The dash list must have an even number of entries. On Windows, set the line style
  after the color or it is lost. Reset it with `setLineStyle(LineStyle.Solid)` after drawing.
- **Style buffers** need one style byte per text byte, including newlines and every byte of a
  multi-byte UTF-8 character, so that the lengths match byte for byte. Only the style at the first
  byte of each character is read (checked: [FL]/src/Fl_Text_Display.cxx#L2122-L2126, `position_style`
  at #L2666-L2700); FLTK's documentation says the continuation bytes "should" be 0
  ([Fl_Text_Display](https://www.fltk.org/doc-1.4/classFl__Text__Display.html#ae09d61739b737a32868ffe0295a25dec)),
  but any value works ([research/fltk-docs.md](research/fltk-docs.md) §3 e).
- **macOS: Ctrl-click is not a right click.** Programs must check `Ctrl` + button 1 themselves.

More rules from the FLTK 1.4 manual, collected in [research/fltk-docs.md](research/fltk-docs.md)
(N10, N12, N15–N17). None has a test here; "checked" means it was read in the pinned source.

- **Setters don't redraw.** Most setters don't call `redraw()`; `value()` and `label()` do
  ([basics.html#basics_redrawing](https://www.fltk.org/doc-1.4/basics.html#basics_redrawing)). After
  changing the size or position of a shown widget, redraw its parent
  ([common.html#common_sizeposition](https://www.fltk.org/doc-1.4/common.html#common_sizeposition)).
- **Box types come in pairs.** `fl_down()` and `fl_frame()` rely on up/down pairs (and quads for
  custom box types) ([common.html#common_fl_down](https://www.fltk.org/doc-1.4/common.html#common_fl_down)).
- **Flex and Grid.** `Fl_Grid` needs `layout()` after its children are added, and they must already
  belong to the grid. Below their minimum size, Flex and Grid layout is undefined; set `size_range`
  ([Fl_Flex](https://www.fltk.org/doc-1.4/classFl__Flex.html#details),
  [Fl_Grid](https://www.fltk.org/doc-1.4/classFl__Grid.html#details)).
- **Window sizing.** Call `size_range` after `resizable` and before `show`
  ([Fl_Window](https://www.fltk.org/doc-1.4/classFl__Window.html#a42b397597e3d0004792f3bf2baacaf8c)).
  `maximize()` works only on a shown, resizable top-level window
  ([Fl_Window](https://www.fltk.org/doc-1.4/classFl__Window.html#a90422bd1ad22aa61599ed4bcf2b38068)).
- **Events.** `event_text()` may contain NUL bytes; use `event_length()`. `event_button()` is valid
  only for push and release events. `event_inside(widget)` works only for widgets in the same window.
  `FL_KEYUP` may go to a different widget than the key down
  ([fl_events](https://www.fltk.org/doc-1.4/group__fl__events.html), [events.html](https://www.fltk.org/doc-1.4/events.html)).
  `FL_DND_*` events can't be used in widgets derived from `Fl_Group`/`Fl_Window`: `Fl_Group` returns 0
  after `belowmouse(this)` (checked: [FL]/src/Fl_Group.cxx#L205-L219). Whether a cfltk handle hook that
  returns 1 changes this is untested.
- **Timers.** `has_timeout(cb, NULL)` doesn't treat NULL as a wildcard, unlike `remove_timeout` (see 1.4)
  ([Fl](https://www.fltk.org/doc-1.4/classFl.html#a6a227105cdfc2acde46070114a360370)). Idle callbacks
  are never called recursively. Call `Fl::flush()` only from the main thread
  ([Fl](https://www.fltk.org/doc-1.4/classFl.html#a08d29d807ea3874b8bb16f7457f64bdc)).
- **`Fl::lock()` returns nonzero if threads are unavailable.** `App.init` ignores the result.
- **Groups.** `child(n)` returns NULL out of range since 1.4. `clear()` resets `resizable` to the
  group itself ([Fl_Group](https://www.fltk.org/doc-1.4/classFl__Group.html#ab498768e4d1b9f4c63414ebc1a8ad9ed)).
  `Fl_Scroll::resize` doesn't resize its children. `Fl_Tabs` children should all be the same size
  and leave room for the tabs. `Fl_Table` needs `when(FL_WHEN_CHANGED)` to report row and column
  resizes.
- **Images and text.** The copy of a GIF image is an `Fl_Pixmap`
  ([Fl_Image](https://www.fltk.org/doc-1.4/classFl__Image.html#aceff9719ed8049b1dd52ed1d0804f6e6)).
  Invalid UTF-8 is shown as CP1252 by default; menu shortcuts are limited to the BMP; there is no
  bidirectional (RTL) editing ([unicode.html#unicode_illegals](https://www.fltk.org/doc-1.4/unicode.html#unicode_illegals)).

## 14. Seen while writing the recipes

Each is shown by the recipe check named, in `examples/upstream/src/main/scala/learn/recipes/`.

- **`@` anywhere in a label can start a symbol (FLTK behaviour).** Besides a leading `@`, the last
  single `@` after the second character makes the rest of the label a symbol: `fl_draw` looks for it
  with `strrchr` ([FL]/src/fl_draw.cxx#L239). "Write to ada@example" loses "@example". Escape user
  text with `Labels.escape`. (`ValidatedForm` avoids `@` in its messages.)
- **`Fl_Scroll` takes its origin from its children (FLTK behaviour).** Each time it computes its
  scrollbars, the scroll area starts at the top-left-most child ([FL]/src/Fl_Scroll.cxx#L221-L238),
  and the positions follow from that ([FL]/src/Fl_Scroll.cxx#L419-L423). Children placed straight in
  a Scroll with a margin get a negative position after the first draw, and `scrollTo(0, 0)` then
  puts the first child against the edge. Put the content in one `Group` at the Scroll's corner
  (`ScrollingArea`).
- **A table calls back twice for one click (FLTK behaviour).** `Fl_Table::handle` calls back on the
  push ([FL]/src/Fl_Table.cxx#L891-L893) and again on the release over the same row when `when`
  includes `FL_WHEN_RELEASE` ([FL]/src/Fl_Table.cxx#L1066-L1079). A header click that sorts must
  react to one of them (`PlanetTable` checks `App.event == Event.Push`; it sorts twice without it).
- **`row_height_all` on a big table takes time proportional to rows² (FLTK behaviour).** It calls
  `row_height(r, h)` for each row ([FL]/FL/Fl_Table.H#L689-L693); each change that isn't a no-op
  calls `table_resized()` ([FL]/src/Fl_Table.cxx#L232-L249), which adds up the heights of all rows
  ([FL]/src/Fl_Table.cxx#L79-L92, [FL]/src/Fl_Table.cxx#L633-L634). With a million rows it doesn't
  finish. New rows copy the last row's height ([FL]/src/Fl_Table.cxx#L686-L702), so set the height
  on one row and then raise `rows` (`MillionRows`).
- **An `Fl_Pack` with a box hides its children (FLTK behaviour).** On a full redraw it draws the
  children, then its own box over them ([FL]/src/Fl_Pack.cxx#L117-L118,
  [FL]/src/Fl_Pack.cxx#L155-L157); it also resizes itself to fit them
  ([FL]/src/Fl_Pack.cxx#L148-L154). Leave its box `NoBox` and put the frame on a parent, typically
  a `Scroll` (fp `TodoList`; its check reads a row's pixels, and failed with a boxed Pack).
- **A menu path for finding has no escapes (FLTK behaviour).** `Fl_Menu_::add` reads `\` as an
  escape and `/` as a level ([FL]/src/Fl_Menu_add.cxx#L160-L164), but `find_index` compares the
  plain labels joined with `/` ([FL]/src/Fl_Menu_.cxx#L218-L245): an item added as `Recent/a\/b`
  is found as `Recent/a/b` (`OpenRecent`).
- **Finding a menu path reads image and multi labels as text (FLTK behaviour).** An item whose label
  is an image (`Fl_Menu_Item::image`) or an `Fl_Multi_Label` keeps that object in its `text`
  field, and `find_index` joins `m->label()` into the path with `strlcat` whatever the label type
  ([FL]/src/Fl_Menu_.cxx#L218-L245): it reads the object's bytes up to the first zero. No path
  matches such an item, and `MenuItem.label` on it is garbage. Reach them by index
  (`fltkexamples/HowtoMenuWithImages`'s check). `MenuItem.setImage` (new, cfltk's
  `Fl_Menu_Item_image`) gives FLTK a copy kept for the life of the process: FLTK never frees image
  labels ([FL]/src/Fl_Menu_.cxx#L571-L583).
- **`App.eventClicks` stays set during later key events (FLTK behaviour).** On macOS only a mouse
  down changes `Fl::e_clicks` ([FL]/src/Fl_cocoa.mm#L1102-L1104), so a browser callback caused by an
  arrow key after a double click still sees it. Check `App.event == Event.Released` as well
  (`ContactList`).
- **`Tree.items` starts with the root even when it is hidden (FLTK behaviour).** `Fl_Tree::first()`
  returns the root whatever `showroot` is ([FL]/src/Fl_Tree.cxx#L1133-L1135) (`FolderTree`).
- **No typed way to pick a menu item as a click would, or to send input events (binding gap).**
  cfltk binds neither `Fl_Menu_::picked` nor `Fl_Menu_Item::setonly`, nor setters for FLTK's event
  data. The checks drive widgets through their API instead: `harness.Find.press` (what
  `Fl_Button::handle` does on push and release), `Find.enter` (value and callback) and
  `Find.pickMenuItem` (`picked`'s logic). What only a key or the mouse reaches (a widget's handle
  hook, drags, shortcuts, popup menus opened by a click) isn't checked, and a macOS `SysMenuBar`,
  which FLTK takes out of its window, can't be found by a check.
- **API unevenness (binding, DX). Fixed.** Valuators have `step = s` now, which stores the step as
  FLTK's `step(double)` does (a fraction A / 10^n: a step of 0.1 rounds to exact tenths, which
  `setStep(0.1)` doesn't); menu buttons have `popupType`; `Tile.sizeRangeByIndex/ByChild` default the
  maximum FLTK ignores (`regress/api_additions`, which fails with the plain `setStep`).

## 15. Building on Linux

### 15.1 cfltk's Linux release libraries reference an undefined `fl_x11_gc()` (cfltk build quirk)

- **Where:** `Fl_gc` calls `fl_x11_gc()` ([CF]/src/cfl_window.cpp#L333-L342). The FLTK in cfltk's
  `lib_*-unknown-linux-gnu` archives is built for X11 drawing with cairo, which doesn't define it
  (it lives in the Xlib graphics driver, [FL]/src/drivers/Xlib/Fl_Xlib_Graphics_Driver.cxx#L41).
- **Effect:** linking any program against the archives fails with an undefined reference, unless
  the unused `Fl_gc` is dropped. The archives have a section per function, so `--gc-sections` can
  drop it, as Rust's linker does. Scala Native, though, links with `-rdynamic`, which exports and
  so keeps every global function of the archives.
- **Here:** the Linux link adds `-Wl,--gc-sections -Wl,--exclude-libs,ALL` (`build.sbt`,
  `bundledCfltk`): the archives' symbols become local, so they aren't exported and the unused ones
  are dropped. Calling `fltk.sys.window.Fl_gc` on Linux would still fail to link. Found by reading
  the libraries' symbols (`nm`); checked by `tools/linux/test.sh bundled`.

### 15.2 A shared cfltk built against a distribution's FLTK links FLTK's static targets (cfltk build quirk)

- **Where:** cfltk's `CMakeLists.txt` links `fltk::fltk` and `fltk::images` (cfltk 1.5.24,
  `USE_SYSTEM_FLTK`). FLTK's CMake package names its static libraries that way; the shared ones
  are `fltk::fltk-shared` and `fltk::images-shared`. Arch Linux's `fltk` package installs both.
- **Effect:** `-DCFLTK_BUILD_SHARED=ON -DUSE_SYSTEM_FLTK=ON` fails to link `libcfltk.so`
  (`libfltk.a` isn't position-independent: `relocation R_X86_64_PC32 ... recompile with -fPIC`), or,
  with a PIC `libfltk.a`, would copy FLTK into libcfltk instead of using the system's.
- **Here:** the README's recipe and `tools/linux/Containerfile.system` replace the two target names
  with `sed` before configuring. Checked by `tools/linux/test.sh system` (`ldd` shows
  `libcfltk.so` using the system's `libfltk.so.1.4`).

### 15.3 Reading back a double window that FLTK hasn't drawn yet dereferences NULL (FLTK bug, X11)

- **Where:** on X11, `fl_read_image` reads a double window from its back buffer,
  `other_xid->offscreen()` ([FL]/src/drivers/X11/Fl_X11_Screen_Driver.cxx#L673-L677).
  `other_xid` is made when FLTK first draws the window, so it is NULL for a window shown but not
  yet exposed and drawn.
- **Effect:** SIGSEGV (`si_addr=0x18`) in `fltktest/fonts`' check on Linux, which reads back a
  window it has just shown. macOS reads the window's own pixels and has no such buffer.
- **Here:** `Draw.captureWindowPart` (and `captureWindow`) first waits for the window to be exposed
  (`Fl_Window::wait_for_expose`) and lets FLTK draw it (`Fl::flush`); a hidden or iconized window
  gives None. `Draw.readImage` reads whatever is current, so after `makeCurrent` on a double window
  that was never drawn it still crashes on X11: use `captureWindowPart`.
- **Test:** `regress/capture_before_draw` (SIGSEGV on Linux before the fix); found by the Linux
  full smoke run.

### 15.4 An `Fl_Dial` far outside its range takes minutes to draw with cairo (FLTK and cairo)

- **Where:** `Fl_Dial::draw` turns the value into an angle without clamping it to the range
  ([FL]/src/Fl_Dial.cxx#L37), and `Fl_Valuator::value(v)` doesn't clamp either. A fill dial draws
  that angle with `fl_pie` ([FL]/src/Fl_Dial.cxx#L44-L47); the cairo driver passes it to
  `cairo_arc` ([FL]/src/drivers/Cairo/Fl_Cairo_Graphics_Driver.cxx#L496-L504), which builds the
  arc's full turns, one by one.
- **Effect:** `fltktest/valuators`' check set the fill dial (range 0..1) to 1234567: on Linux the
  next draw stayed in `cairo_fill` until the run's timeout. macOS draws it at once. The program
  itself never does this (a dial moved with the mouse stays in its range).
- **Here:** not wrapped: `Dial.value` sets what FLTK is given. The check keeps the dials' values in
  their range.

### 15.5 What `fl_read_image` returns of an overlay window, on X11 (FLTK behaviour)

- **Where:** without a hardware overlay (none under Xvfb), `Fl_Overlay_Window` draws the overlay on
  the window itself, after copying the back buffer to it; `fl_read_image` reads a double window
  from its back buffer (15.3).
- **Effect:** the overlay is never in what a program reads back on X11; on macOS it is.
  `fltktest/overlay`'s check looks for the overlay in the window's pixels on macOS, and on Linux
  checks that it isn't there.

