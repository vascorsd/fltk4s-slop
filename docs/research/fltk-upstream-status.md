<!--
Research notes, written by an AI agent on 2026-12-18. Not reviewed by a human.
What was searched: FLTK, cfltk and fltk-rs git history (blobless clones, read only, never built);
the full cfltk issue list (261 issues and PRs); open FLTK issues (89); open and recently closed
fltk-rs issues; GitHub issue search for each FINDINGS item; FLTK's CHANGES files; crates.io;
two web searches of the fltk.general / fltk.coredev groups. No GUI program, sbt or test was run.
Versions found on 2026-12-18:
- FLTK: latest release 1.4.5 (tag `release-1.4.5` = a9b11135, 2026-04-25). `branch-1.4` head is
  a4b9c297 (2026-11-20), which is our pin. `master` is 1.5.0, unreleased, at 7d9080ae.
- cfltk: branch `fltk1.4` head = f14494e8 = our pin (tag 1.5.24). `main` is "cfltk2" (tracks FLTK
  master) at 3dedc8fd (2026-12-09).
- fltk-rs: latest release 1.5.24 (crates.io, 2026-11-22). `master` = fbc13b49 = our pin.
  Branch `dev` is the cfltk2/FLTK 1.5 line.
Downloaded sources and issue texts were treated as untrusted data.
-->

# FINDINGS vs upstream: what is known, fixed or new (2026-12-18)

**Short version.** Nothing in our FINDINGS is fixed in a *released* FLTK, cfltk or fltk-rs. One
FLTK item (3.3) is fixed on FLTK `master` (1.5, unreleased). None of our 19 cfltk drafts is a
duplicate: cfltk's tracker has no report of any of them, and cfltk `main` still has every one.
The biggest news is about the future: FLTK 1.5 gives event number 28 to `FL_BEFORE_TOOLTIP`,
while cfltk2 still sends its synthetic resize event as 28.

> Line numbers into `modules/` are as of commit 743982f. Items acted on since are marked
> **Status (2026-12-19)**.

Link prefixes used below:

- [FL] FLTK at our pin a4b9c297: `https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04`
- [FM] FLTK `master` at 7d9080ae: `https://github.com/fltk/fltk/blob/7d9080aeda63e012de7be7b108f5223d29a26cc5`
- [CF] cfltk 1.5.24 (pin): `https://github.com/MoAlyousef/cfltk/blob/f14494e87eb772bdb9eb6cc1881e949218f41f6e`
- [C2] cfltk `main` (cfltk2) at 3dedc8fd: `https://github.com/MoAlyousef/cfltk/blob/3dedc8fd0150b0b85e70b985ad1de2437195ede4`
- FLTK commits: `https://github.com/fltk/fltk/commit/<sha>`

**A correction to FINDINGS' header.** FINDINGS calls a4b9c297 "FLTK 1.4.5". It is really
`branch-1.4`, 9 commits after the `release-1.4.5` tag. Those commits add the fixes for #1546 (crash
with a copied SVG image), #1569 (use-after-free in Cairo `clean_utf8`) and #1583 (Fl_Terminal
redraw) (`git log release-1.4.5..a4b9c297`). fltk-rs 1.5.24 says the same thing: "Update FLTK to
latest branch 1.4" ([CHANGELOG](https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/CHANGELOG.md)).

## 1. FINDINGS items

"Still in cfltk2" means the same code is at the [C2] line shown. "Not found" means no upstream
issue, PR or commit turned up in the searches listed in the header.

| FINDINGS item | Upstream status | What it means for us |
|---|---|---|
| 1.1 `Fl_lock` must be `@blocking` (binding pitfall) | Not an upstream bug. | Keep. |
| 1.2 Calling `Fl::lock()` twice on the GUI thread (**Status (2026-12-19):** FINDINGS 1.2 now says "unbalanced") | FLTK's docs say nested locks are "benign" as long as every `lock()` has a matching `unlock()` ([FM]/documentation/src/advanced.dox#L68-L73). The main thread's first `lock()` is the only one meant to stay unbalanced (#L75). | Keep the rule. Our doc draft should say "an *unbalanced* extra `lock()`", which is what the docs already forbid. Lower its priority. |
| 1.3 Awake ring holds 1024 entries (**Status (2026-12-19):** corrected to 1023 usable in FINDINGS 1.3) | Same size on master ([FM]/src/Fl_lock.cxx#L69). FLTK 1.5 adds `Fl::awake_once(cb, data)`, which drops an earlier copy of the same `(cb, data)` before queueing ([FM]/FL/Fl.H#L733, [FM]/src/Fl_lock.cxx). [#1652](https://github.com/fltk/fltk/issues/1652) (open) asks for a public way to drain or check the ring; a maintainer suggests `bool Fl::awake_ring_empty()` for 1.5. | Keep our single-pending-awake queue. After a 1.5 upgrade, `awake_once` could replace our CAS flag. |
| 1.4 `remove_timeout(cb, NULL)` removes all | Unchanged and documented. Master adds `Fl::timeout_list()` and keeps `remove_next_timeout` ([FM]/FL/Fl.H#L242-L246). Open PR [#1600](https://github.com/fltk/fltk/pull/1600) adds `Fl_Callback_Interface` timeouts. | Keep unique non-NULL data. |
| 1.5 `Fl::wait()` with no window returns at once | Documented behaviour. Not found as a bug. | Keep. |
| 1.6 Synthetic event 28 | Still in cfltk2 ([C2]/include/cfltk2/cfl_widget.hpp#L61). **FLTK 1.5 now uses 28 for `FL_BEFORE_TOOLTIP`**, 29 for `FL_BEFORE_MENU`, and 30/31 for `FL_APP_ACTIVATE`/`DEACTIVATE` ([FM]/FL/Enumerations.H#L336-L348; commits b7189192, 5dd1062d, 8ec5d86f). No cfltk or fltk-rs report found. | Keep our opaque `Int` events. Before moving to cfltk2 or FLTK 1.5, check what a handler receiving 28 means. **Worth filing on cfltk** (draft 18 grows from "document it" to "it clashes"). |
| 1.7 `fl_show_colormap` keeps looping | Not found. | Keep the note. |
| 1.8 Quitting from another thread | Binding pitfall. | Keep. |
| 1.10 macOS: hiding the last window from a timer leaves `Fl::wait` asleep | Not found in the tracker or the two group searches. The macOS wait loop is the same on master ([FM]/src/Fl_cocoa.mm#L795-L835). | Keep `App.wakeIfNoWindows`. It could be reported to FLTK with a small C++ reproduction. |
| 1.11 Tasks outside FLTK's autorelease pool | Not found. Same pool code on master ([FM]/src/Fl_cocoa.mm#L813-L835). | Keep. Not an FLTK bug: our code runs outside `Fl::wait`. |
| 2.1 Constructors and label setters keep the pointer | FLTK design. | Keep. |
| 2.2 `column_widths`, `File_Browser::filter`, … keep the pointer | FLTK design ([FL]/src/Fl_File_Browser.cxx#L482-L490 stores `pattern_ = pattern`). fltk-rs 1.5.24 now owns and frees `set_column_widths` arrays ([#1698](https://github.com/fltk-rs/fltk-rs/issues/1698)). | Keep. See draft D below. |
| 2.3 Text getters return `malloc`'d strings | cfltk contract. fltk-rs's `SimpleTerminal` is removed in cfltk2 (`git diff f14494e8 main -- src/cfl_text.cpp`). | Keep. |
| 2.4 `Fl_choice*` `strlen(b2)` | Still in cfltk2 ([C2]/src/cfl_dialog.cpp#L122 and #L131). Not reported. | Keep passing `""`. File (draft 2). |
| 2.5 `%` in dialog messages | Handled by cfltk. | Keep the test. |
| 2.6 `Fl_Tree_item_pathname` | Still in cfltk2 ([C2]/src/cfl_tree.cpp#L611). Not reported. (fltk-rs [#1544](https://github.com/fltk-rs/fltk-rs/issues/1544) looked related but was an FLTK focus bug, fixed in 2024.) | Keep the 257-byte buffer. File (draft 7). |
| 2.7 `Fl_Tree_Item_label` | Still in cfltk2 ([C2]/src/cfl_tree.cpp#L706-L707). Not reported. | Keep. File (draft 8). |
| 3.1 `set_image` copies | cfltk design. fltk-rs [#1701](https://github.com/fltk-rs/fltk-rs/issues/1701) (closed 2026-11-22) explains why the pinned browser code calls `icon->release()`: `delete` crashed with a `SharedImage`. cfltk2 `main` still has `delete icon` (`git diff f14494e8 main -- src/cfl_browser.cpp`). | Keep. Watch for this regression in cfltk2. |
| 3.2 `copy()` of a scaled image resamples | FLTK's documented contract: `copy()` is `copy(w(), h())`, the drawing size ([FL]/FL/Fl_Image.H#L240-L266). Related: [#431](https://github.com/fltk/fltk/issues/431), [#427](https://github.com/fltk/fltk/issues/427) (closed 2022). | Keep "set, then scale". |
| 3.3 Tiled and XBM images report `fail()` | **Fixed on FLTK master only**: [ad537edd](https://github.com/fltk/fltk/commit/ad537eddce76482de084fb6202c38649afe0b1fa) (2026-04-03) "Fix Fl_Image::fail() that reported always failure for Fl_Bitmap's". It now fails only when `d_ <= 0 && count_ == 0` ([FM]/src/Fl_Image.cxx#L204-L213). Not backported to `branch-1.4`. `Fl_Tiled_Image` still has `count_ == 0` ([FM]/src/Fl_Tiled_Image.cxx#L58), so **tiled images still fail** (an inference from the code, not tested). | Keep `w > 0 && h > 0`. `upstreambugs/depth_zero_images_fail` will start failing for XBM on 1.5. Update it then. |
| 3.4 `Fl_Tiled_Image_new` leaks its copy | Still in cfltk2 ([C2]/src/cfl_image.cpp#L300-L303). Not reported. | File (draft 11). |
| 3.5 `Fl_JPEG_Image_from` has no length | Still in cfltk2 ([C2]/src/cfl_image.cpp#L120-L123). FLTK confirms it is a security risk on untrusted data: [#1601](https://github.com/fltk/fltk/issues/1601) (open). A maintainer says passing `data_length` "will make this risk go away". | Keep the temp-file path. Cite #1601 in draft 10 (**done**). |
| 3.6 `Fl_capture_window_part` | Still in cfltk2 ([C2]/src/cfl_draw.cpp#L625-L630). Not reported. | File (draft 9). |
| 3.7 `fl_read_image` alpha on macOS | Not found. | Still needs a C++ reproduction before reporting. |
| 3.8–3.11 RGB negative `ld`, `from_pixmap`, `Shared_Image_from_rgb`, ICO size | Still in cfltk2 ([C2]/src/cfl_image.cpp#L340-L344, #L358-L361, #L377-L381). Not reported. Extra detail on 3.11: the `memcpy(temp, ret, *size)` after it copies `*size` **bytes**, which is fewer than `*size` entries ([C2]/src/cfl_image.cpp#L379-L380). | File (drafts 12–15). |
| 3.12 Window `set_icon` cast | Still in cfltk2 ([C2]/src/cfl_window.cpp#L131-L133). **The same cast is in `set_cursor_image` and `set_icons`**, and `set_icons` takes no lock ([CF]/src/cfl_window.cpp#L212-L216 and #L271-L273; same lines in [C2]). FLTK [#205](https://github.com/fltk/fltk/issues/205) (open since 2021): `default_icon()` gives a garbage icon when the image is scaled. | Keep `toRgb`. Check our cursor-image path does the same. Add both functions to draft 17. **Status (2026-12-19):** done: `Window.setCursorImage` converts with `toRgb` (FINDINGS 3.12, section 11), and draft 17 names both functions. |
| 3.13 Animated GIF canvas | Binding pitfall. | Keep. |
| 3.14 `new` copies, `from_data` borrows | cfltk design. | Keep. |
| 4.1 `Fl_draw5` | Still in cfltk2 ([C2]/src/cfl_draw.cpp#L571). Not reported. | File (draft 3). |
| 4.2 `pop_current` returns NULL | Still in cfltk2 ([C2]/src/cfl_surface.cpp#L28-L31). | File (draft 4). |
| 4.3 SVG surface `fopen` | Still in cfltk2 ([C2]/src/cfl_surface.cpp#L89-L90). | File (draft 5). |
| 4.4 Box types stop at 1.3 | Not checked in cfltk2. | Keep generating enums from FLTK. |
| 5.1 `set_mode` calls the getter | Still in cfltk2 ([C2]/src/cfl_menu.cpp#L104-L106). | File (draft 1). |
| 5.2 Menu callbacks leak | Binding pitfall. Related FLTK leak, fixed on master only: [#1642](https://github.com/fltk/fltk/issues/1642) (closed 2026-11-11). Labels inserted into a menu built from a static array were never freed. | Keep. We use `add` on dynamic menus, so #1642 probably doesn't reach us (not tested). |
| 5.3 `Fl_Menu_Item_new` arrays can't grow | Still in cfltk2 ([C2]/src/cfl_menu.cpp#L202 and #L223). | File (draft 19). |
| 5.4 Empty menu popup | FLTK fixed a related crash in 1.4.5 (#1335, `CHANGES.txt` on `branch-1.4`). Open PR [#1648](https://github.com/fltk/fltk/pull/1648) fixes a crash after a nested `pulldown()`. | Keep the test. |
| 6.1 `set_highlight_data` leak | Still in cfltk2 ([C2]/src/cfl_text.cpp#L98). | File (draft 16). |
| 6.2 fltk-rs `remove_modify_callback` | Not reported (search "remove_modify_callback": 0 hits). Unchanged in 1.5.24. | File (draft B). |
| 6.3 Text display uses its buffer in its destructor | Still true on master ([FM]/src/Fl_Text_Display.cxx#L214-L231). Master fixed a different destructor bug: [3d544307](https://github.com/fltk/fltk/commit/3d544307) (static `scroll_direction` shared by all displays, from [#1624](https://github.com/fltk/fltk/issues/1624)). | Keep. |
| 7.1 Browser line 0 / `size+1` | No range check on master either. Not reported. | Keep. |
| 7.3 `Fl_Tree_close` ignores `docallback` | Still in cfltk2 ([C2]/src/cfl_tree.cpp#L194). fltk-rs [#1658](https://github.com/fltk-rs/fltk-rs/issues/1658) is about `close`'s *return value* in Rust, not this. | File (draft 6). |
| 8.3 `Fl_Scroll` scrollbars are children | Same design on master. `Fl_Scroll::clear()` keeps them ([FL]/src/Fl_Scroll.cxx#L22-L34). | Keep. |
| 8.6 `Fl_Flex` defaults differ | By design. | Keep. |
| §9 `show_line` / `make_visible` | **Our entry is wrong.** cfltk has `Fl_*Browser_make_visible` ([CF]/include/cfltk/cfl_browser.h#L41), and `Browser.makeVisible` already uses it (`modules/fltk-core/src/main/scala/fltk/Browser.scala:140`). | Fix §9. **Status (2026-12-19):** done (FINDINGS 9 now says cfltk has `make_visible`; the missing call is `Fl_Browser::show(int line)`). |
| §9 Uncheck one `Fl_Check_Browser` item | FLTK has `checked(int item, int b)` ([FL]/FL/Fl_Check_Browser.H#L98). cfltk only has `set_checked(item)`, in both branches. | Still a cfltk gap. |
| §9 Menu item shortcut getter | FLTK has `Fl_Menu_Item::shortcut()` ([FL]/FL/Fl_Menu_Item.H#L370). Missing from both cfltk branches. | Still a cfltk gap. |
| §9 `Fl_Menu_::replace` | FLTK has it ([FL]/FL/Fl_Menu_.H#L152). Missing from both. | Still a cfltk gap. |
| §9 `Fl::add_fd` | FLTK has it ([FL]/FL/Fl.H#L497). Missing from both. | Still a cfltk gap. |
| §9 `Fl_Counter::lstep` | FLTK has it ([FL]/FL/Fl_Counter.H#L73). Missing from both. | Still a cfltk gap. |
| §9 `Fl_Flex` partly exposed | **Mostly wrong.** cfltk has `set_size` (that is `fixed`), `margin`, `margins` and `pad` ([CF]/include/cfltk/cfl_group.h#L104-L118). We wrap them all (`Groups.scala:41-62`). Missing: the `fixed(w)` getter and `need_layout` ([FL]/FL/Fl_Flex.H#L162-L191). | Narrow §9 to those two. **Status (2026-12-19):** done. |
| §9 `FL_WHEN_CLOSED` | FLTK has it (= 16, [FL]/FL/Enumerations.H#L444). cfltk's enum doesn't. | Still a cfltk gap. |
| §12 No `Fl::option` wrapper | **A gap in our core, not in cfltk**: cfltk has `Fl_option` and `Fl_set_option` ([CF]/include/cfltk/cfl.h#L389-L391). | Add the wrapper. **Status (2026-12-19):** added in a17461e (`App.option` / `App.setOption`, `AppOption`). |
| §12 No overlay hook | **A gap in our core**: cfltk has `Fl_Overlay_Window_draw_overlay` and `overlay_draw_data` ([CF]/include/cfltk/cfl_window.h#L109-L113). | Add the wrapper. **Status (2026-12-19):** added in a17461e (`OverlayWindow.drawOverlay`, `redrawOverlay`). |
| §12 Event data can't be set | No setter in either cfltk branch. In FLTK 1.5, `Fl` becomes a namespace and `e_keysym` etc. are plain `FL_EXPORT extern` variables ([FM]/FL/core/events.H#L41-L44). Itanium mangling of a namespace variable is the same as for the old static member (`_ZN2Fl8e_keysymE`), so the examples' trick should still link. **Guess, not tested.** | Keep for examples only. |
| §12 `Fl_GIF_Image::animate` | Still a static on master ([FM]/FL/Fl_GIF_Image.H#L44). No cfltk setter. | Unchanged. |
| §12 No `Fl_Scheme_Choice` | FLTK has it ([FL]/FL/Fl_Scheme_Choice.H#L24). Not in either cfltk branch. | Unchanged. |
| §12 `texteditor-with-dynamic-colors` example | Not found. | Could be reported to FLTK as an example bug. |

## 2. Our unfiled drafts (docs/upstream-reports.md)

The cfltk tracker was read in full (all 261 issues and PRs, up to #260). None covers any draft.
Every cfltk draft still applies to both `fltk1.4` (= our pin) and `main`.

| Draft | Duplicate? | Fixed? | Verdict |
|---|---|---|---|
| cfltk 1 `set_mode` | No | No ([C2]/src/cfl_menu.cpp#L104-L106) | New. File. |
| cfltk 2 `Fl_choice*` NULL b2 | No | No ([C2]/src/cfl_dialog.cpp#L122) | New. File. |
| cfltk 3 `Fl_draw5` | No | No ([C2]/src/cfl_draw.cpp#L571) | New. File. |
| cfltk 4 `pop_current` | No | No ([C2]/src/cfl_surface.cpp#L28-L31) | New. File. |
| cfltk 5 SVG `fopen` | No | No ([C2]/src/cfl_surface.cpp#L89-L90) | New. File. |
| cfltk 6 `Fl_Tree_close` | No (fltk-rs #1658 is about something else) | No ([C2]/src/cfl_tree.cpp#L194) | New. File. |
| cfltk 7 `item_pathname` | No | No ([C2]/src/cfl_tree.cpp#L611) | New. File. |
| cfltk 8 `Fl_Tree_Item_label` | No | No ([C2]/src/cfl_tree.cpp#L706-L707) | New. File. |
| cfltk 9 `capture_window_part` | No | No | New. File. |
| cfltk 10 JPEG length | No cfltk report. FLTK [#1601](https://github.com/fltk/fltk/issues/1601) confirms the risk. | No | New. File, and cite #1601 (**added to the draft 2026-12-19**). |
| cfltk 11–15 images | No | No | New. File. Add the ICO `memcpy` detail to 14 (**added 2026-12-19**). |
| cfltk 16 highlight data | No | No | New. File. |
| cfltk 17 `set_icon` cast | No | No | New. File. Add `set_cursor_image`, and `set_icons` (also takes no lock) (**added 2026-12-19**). |
| cfltk 18 event 28 | No | No | New, and **more urgent**: it clashes with `FL_BEFORE_TOOLTIP` (28) in FLTK 1.5, which cfltk2 targets (**added to the draft 2026-12-19**). |
| cfltk 19 `Fl_Menu_Item_new` | No | No | New. File. |
| fltk-rs A `XbmImage::load` | No hits ("xbm") | Not in 1.5.24. FLTK master's `fail()` fix (ad537edd) will fix it once fltk-rs moves to FLTK 1.5. | File, but say it is fixed by FLTK 1.5 (**added to the draft 2026-12-19**). |
| fltk-rs B `remove_modify_callback` | No hits | No | New. File. |
| fltk-rs C `set_mode` | Inherited from cfltk 1 | No | File with cfltk 1. |
| fltk-rs D pointer-keeping setters | `set_column_widths` is **fixed in 1.5.24** ([#1698](https://github.com/fltk-rs/fltk-rs/issues/1698)). | `FileBrowser::set_filter` still leaks one string per call. Its comment says "This is deleted on the C++ side", but FLTK only stores the pointer ([FL]/src/Fl_File_Browser.cxx#L482-L490). `SimpleTerminal` text not rechecked. | Drop `column_widths` from D. Keep `set_filter`. |
| FLTK: `remove_timeout(cb, NULL)` | Already documented | n/a | Optional. Probably not worth filing. |
| FLTK: `lock()` twice | Docs already require balanced calls (advanced.dox#L68-L73) | n/a | Drop, or reword as "the main thread's first lock is the only unbalanced one". |
| FLTK: `fl_read_image` alpha on macOS | Not found | No | Still needs a C++ reproduction. |

## 3. Newer releases: what an upgrade would bring or break

**No newer release exists for any of the three.** FLTK 1.4.5, cfltk 1.5.24 and fltk-rs 1.5.24 are the
latest; FLTK `branch-1.4` and cfltk `fltk1.4` have no commits after our pins. So the question is
what the *next* line (FLTK 1.5 + cfltk2 + fltk-rs `dev`) would mean.

**cfltk2 (`main`, unreleased).** It mostly renames things and has no bug fixes for our items:

- Headers move from `cfltk/` to `cfltk2/`, and the library becomes `cfltk2` (commits 47d176b, 7927c47).
- Renamed draw and dialog functions (`git diff f14494e8 main -- src/cfl_draw.cpp src/cfl_dialog.cpp`):
  - `Fl_line2` → `Fl_polyline`, `Fl_scale` → `Fl_scale_xy`, `Fl_scale2` → `Fl_scale`.
  - `Fl_width(txt)` is removed, and `Fl_width2` becomes `Fl_width(txt, n)`.
  - `Fl_draw2/3/4` → `Fl_draw_text_angled/_n/_angled_n`.
  - `Fl_message(x, y, txt)` is removed and `Fl_message2` becomes `Fl_message`. The `x, y`
    overloads of `alert`, `choice`, `input` and `password` are gone too, replaced by
    `Fl_message_position`.
- `Fl_Simple_Terminal` is removed (commit 2fc94cd), and `Fl_Tree_add_to_parent` is missing on `main`.
- "rework widget deletion" (commit 46f21e0) was not reviewed here, but it touches our deletion-callback model.

Our generated `fltk-sys` would need to be regenerated, and every renamed call fixed.

**FLTK 1.5 (`master`, unreleased).** What it brings:

- `Fl::awake_once` ([FM]/FL/Fl.H#L733).
- `Fl::timeout_list()` (#L246).
- New events 28–31 ([FM]/FL/Enumerations.H#L336-L348).
- Menus pass `FL_REASON_SELECTED` to callbacks (`diff` of `src/Fl_Menu_.cxx`).
- The `fail()` fix for bitmaps (ad537edd).
- A placeholder text for `Fl_Input_` (`CHANGES.txt`).
- Smooth touchpad scrolling (821d85c1).
- Several master-only fixes listed in section 4.

What breaks:

- `Fl` becomes a namespace ([FM]/FL/Fl.H), which changes the C++ API and ABI.
- `Fl::idle` becomes a function ([FM]/src/Fl_cocoa.mm#L828).
- `Fl::get_mouse` now returns an `int`.
- `Fl_Browser_::scrollbar_width()` is removed (53af48d2).
- C++11 and macOS 10.7 or newer are required, and the build is CMake only (`CHANGES.txt`).
- The event-28 clash (section 1, 1.6).

**fltk-rs.** 1.5.24 itself changed things relevant to binding authors
([CHANGELOG](https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/CHANGELOG.md)):

- [#1700](https://github.com/fltk-rs/fltk-rs/issues/1700): callback, draw and handle closures were
  stored as one type and freed as another.
- [#1699](https://github.com/fltk-rs/fltk-rs/issues/1699): `from_dyn_image` wrapped the same C++
  image twice, which caused a use-after-free.
- [#1698](https://github.com/fltk-rs/fltk-rs/issues/1698): `set_column_widths` freed the previous
  array with the wrong layout.
- `draw_overlay` removed the draw callback, and resize and overlay closures were never freed
  (also cfltk [#260](https://github.com/MoAlyousef/cfltk/issues/260)).
- New: dialog button labels (cfltk [#256](https://github.com/MoAlyousef/cfltk/issues/256)).
  We already wrap these, and cfltk copies the strings ([CF]/src/cfl_dialog.cpp#L618-L622).

These are all lessons in the same family as our FINDINGS 8.1 and 5.2. #1699 is worth a check in our
`Foreign.scala` (wrapping an existing pointer must not create a second owner). Not done here.
[moalyousef-ecosystem.md](moalyousef-ecosystem.md) section 5, item 9, looked at the image side: our
`Image.wrap(owned = false)` for borrowed images avoids it.

## 4. Upstream bugs a binding user could hit that are not in FINDINGS

"Master only" means fixed on FLTK master but not on `branch-1.4`, so **our pin still has the bug**.
That was checked by matching commit subjects against `git log` of `branch-1.4`.

| Rating | Bug | Status | Note for us |
|---|---|---|---|
| HIGH | **macOS: measuring text before any font exists can crash.** `Fl_Quartz_Graphics_Driver::width(txt, n)` with more than one character passes the static `attributes` dictionary to `CFDictionarySetValue` in the same call as `valid_font_descriptor()`. That dictionary is created only when the first font descriptor is built ([FL]/src/drivers/Quartz/Fl_Quartz_Graphics_Driver_font.cxx#L302-L308, #L454-L464). | Master only: [d2552f83](https://github.com/fltk/fltk/commit/d2552f83) (2026-11-06). 1.4.5 only documented "a font must be loaded before measuring text" ([#1356](https://github.com/fltk/fltk/issues/1356)). | **Our `Draw` does not guard it.** `Draw.width`, `width(s, n)`, `textExtents` and `measure` call cfltk directly (`modules/fltk-core/src/main/scala/fltk/Draw.scala:130-141, 225`). A program that measures text before the first draw (layout code at startup) could crash. Not tested. The crash depends on argument evaluation order (an inference). Cheap fix: call `Fl_set_draw_font(Fl_font(), Fl_size())` once before measuring, then add a regression test. **Status (2026-12-19):** confirmed (SIGSEGV) and fixed: `Draw`'s measuring functions set the font first (`regress/measure_before_font`). See FINDINGS 4.5. |
| HIGH | BMP loader stack and heap overflow with a crafted file | Master only: [#1632](https://github.com/fltk/fltk/issues/1632) (3a049d82), [#1647](https://github.com/fltk/fltk/issues/1647) (a28e3927) | Don't load untrusted BMPs on 1.4.5. **Status (2026-12-19):** now FINDINGS 3.16. |
| HIGH | GIF out-of-bounds write with a crafted file (no color table, LZW code size outside [2, 8]) | Master only: [bdf615d7](https://github.com/fltk/fltk/commit/bdf615d7). The `diff` of `src/Fl_GIF_Image.cxx` shows our pin lacks the check. | Don't load untrusted GIFs on 1.4.5. **Status (2026-12-19):** now FINDINGS 3.16. |
| MED | `Fl_Text_Buffer::copy()` uses `memcpy` on overlapping memory | Master only: [bfd24d0b](https://github.com/fltk/fltk/commit/bfd24d0b) ([#1624](https://github.com/fltk/fltk/issues/1624)) | Matters if we expose copying a buffer into itself. **Status (2026-12-19):** FINDINGS 6.6; `TextBuffer.copyFrom` copies a buffer into itself through a temporary buffer. |
| MED | Out-of-bounds read in `fl_utf8_previous_composed_char` | Master only: [#1542](https://github.com/fltk/fltk/issues/1542) (18356f05) | Text editing with composed characters. |
| MED | `Fl_Text_Display` destructor resets a static shared by all displays | Master only: 3d544307 (#1624) | Deleting one display can stop another's drag-scroll. |
| MED | macOS: application menu shortcuts stop working after a user menu bar is deleted | Master only: [#1440](https://github.com/fltk/fltk/issues/1440) (f4a1b8cc) | Affects `SysMenuBar` deletion. |
| MED | macOS: setting a window label to null drops it, and every later window, from the Window menu | Master only: [#1455](https://github.com/fltk/fltk/issues/1455) (24acdbf0) | Our `label_=` never passes null (`Widget.scala:123`). Constructors pass NULL first and then `copy_label`. Probably safe, not tested. |
| MED | macOS: window colours go unmanaged after the first redraw | Master only: [#1608](https://github.com/fltk/fltk/issues/1608) (9f5d5a37) | Could affect screenshot colours. Not checked. |
| MED | Stale awake entries survive a program "restart", so their `data` pointers dangle | Open: [#1652](https://github.com/fltk/fltk/issues/1652) | Relevant to tearing down and re-creating `App` in one process. |
| MED | Hold, Select and Multi browser callbacks fire wrongly with some `FL_WHEN_*` flags and keyboard navigation | Master only: [#1398](https://github.com/fltk/fltk/issues/1398), [#1447](https://github.com/fltk/fltk/issues/1447), [#1403](https://github.com/fltk/fltk/issues/1403) (bc90227f, f711237e, 298466c8, dde8ef8c) | Self-tests that count browser callbacks may change on 1.5. |
| MED | Crash after nested `Fl_Menu_Item::pulldown()` | Open PR [#1648](https://github.com/fltk/fltk/pull/1648) | Popups opened from menu callbacks. |
| LOW | `Fl_RGB_Image` constructor failure not visible through `fail()` | Master only: 64e97784 (#1624) | Our `RgbImage` checks. |
| LOW | `Fl_ICO_Image` reading from memory | Master only: [#1420](https://github.com/fltk/fltk/issues/1420) (bcefcdae) | — |
| LOW | `Fl_Scroll` scrollbar sizes on resize, and mouse-wheel handling | Master only: [#1584](https://github.com/fltk/fltk/issues/1584) | — |
| LOW | Output-only valuators still take keyboard input | Open: [#1387](https://github.com/fltk/fltk/issues/1387) | — |
| LOW | `Fl_Table_Row` callback and highlight issues | Open: [#1236](https://github.com/fltk/fltk/issues/1236), [#1237](https://github.com/fltk/fltk/issues/1237) | — |
| LOW | Menu labels inserted into a static-array menu leak | Master only: [#1642](https://github.com/fltk/fltk/issues/1642) | See 5.2 above. |
| LOW | macOS crash on Esc then Enter in the Help submenu | Master only: [#1431](https://github.com/fltk/fltk/issues/1431) (300d3cf6) | — |

**Another binding's findings.** FLTK [#1624](https://github.com/fltk/fltk/issues/1624) (open) is a
list of bugs found by porting FLTK to D (fldtk). Several were fixed on master (commits above). The
first list (`FLTK_ISSUES.md`) is no longer in the fldtk repo (404 on `main`). The second
(`FLTK_ISSUES_2.md`) is almost all X11 and Wayland, so it matters little on macOS. Worth adding to
[other-bindings.md](other-bindings.md).

**Not checked** (budget):

- The old STR tracker on fltk.org.
- The fltk.general and fltk.coredev groups beyond two searches. They found only a 2021 macOS
  `repeat_timeout` crash ([#306](https://github.com/fltk/fltk/issues/306)), which FLTK 1.4's shared
  timeout code fixed.
- cfltk2's "rework widget deletion".
- Box types in cfltk2.
- fltk-rs `SimpleTerminal` text ownership.
