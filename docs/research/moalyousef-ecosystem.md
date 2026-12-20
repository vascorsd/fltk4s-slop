<!--
Research notes, written by an AI agent on 2026-12-18. Nothing here was built or run: every
downloaded repository was treated as untrusted data and only read. No human has reviewed it.
Sources read (shallow clones, commit = HEAD on 2026-12-18 unless stated):
  fltk-rs organisation: flemish efcce8e, fltk-evented 3a7adbd, fltk-observe 88fa175, fltk-decl c33e092,
  fltk-form c5f6378, fltk-extras 3ef70c2, fltk-theme 12cd2ee, fltk-anchor 85bd2ef, fltk-table fb9adad,
  fltk-calendar 551ebc1, fltk-flow a69389c, fltk-grid f309786, fltk-flex 53e6744, fltk-term 05902bc,
  fltk-accesskit aa2b9b5, fltk-webview 746a962, fltk-egui 1936d80, fl2rust c35d822, fluid f103524,
  fltk-book e5d0e9f, demos f408add, flandres e6288e9, fltk-build aa3554d, fltk-check-env 678ad19,
  fl2rust-template 14839b5; fltk-rs itself at the pinned 1.5.24 commit fbc13b49.
  MoAlyousef: FLMH 41ad965, reactif e23a6ac, fltk-richtext 8fdbfa1, fltk-listview 76ece07,
  fltk7guis 0056f04, sysinfo-gui cdab0d8, red ced10ad, tada 8aac925, Fl_Theme 55d0784,
  fltk_theme_demo 8676f3c, FLTK_Dockable_Group c3bef50, Fl_WebView 1b3004e, fltk-scintilla 6454186,
  fluid-parser f7e5d27, fl2json e983ab9, ufb 3109271, erco-fltk-examples fae40a1, fltk-imgui 64936b1,
  fleet 7a511bb, blog a237e2c, and a few small ones listed in section 1.
  Issue trackers: fltk-rs issues and PRs (titles of all 1170; 76 threads read), fltk-rs discussions
  (titles of 431; 32 threads read), cfltk issues after #262 and commits after the 1.5.24 tag.
Licenses: almost all MIT; fltk-extras, fltk-listview and FLTK_Dockable_Group have no license file
(do not copy their code); fleet is BSD-3-Clause. Short quotes only; code belongs to its authors.
-->

# The cfltk/fltk-rs author's ecosystem: what to learn and what to port

Date: 2026-12-18. Complements [other-bindings.md](other-bindings.md) (which covers zfltk and the
cfltk tracker up to #262) and is not a repeat of it.

> Line numbers into `modules/` are as of commit 743982f. Items acted on since are marked
> **Status (2026-12-19)**.

**Path conventions.** `repo/path:12` means that file and line at the commit in the header, in
`https://github.com/<owner>/<repo>/blob/<commit>/<path>`. Short names:

| Short | Repository at commit |
|---|---|
| `fltk-rs/` | [fltk-rs/fltk-rs@fbc13b49](https://github.com/fltk-rs/fltk-rs/tree/fbc13b491ac5a4d2030cefde61d6659f714cedc4) (the 1.5.24 we model) |
| `[CF]` | [MoAlyousef/cfltk@f14494e8](https://github.com/MoAlyousef/cfltk/tree/f14494e87eb772bdb9eb6cc1881e949218f41f6e) (1.5.24) |
| `[FL]` | [fltk/fltk@a4b9c297](https://github.com/fltk/fltk/tree/a4b9c2975a2d67435300e3f96a02c751dc458a04) (1.4.5) |
| others | `https://github.com/fltk-rs/<name>` or `https://github.com/MoAlyousef/<name>` at the commit in the header |

Paths starting with `../../` are files in this repository.

**Ratings:** HIGH = should change code, tests or docs here; MED = worth a recipe, test or note;
LOW = background.

## 1. Repositories

Stars and last push are from the GitHub API on 2026-12-18.

### fltk-rs organisation

| Repository | Purpose | Last commit, stars | License | Relevance |
|---|---|---|---|---|
| fltk-rs | The Rust binding we model | 2026-11-22, ~1880 | MIT | HIGH: issues and discussions in section 5 |
| flemish | Elm/Iced-style architecture: view → virtual tree → diff → FLTK | 2025-09-22, 26 | MIT | HIGH (P1, P2, P3) |
| fltk-theme | Colour themes, widget schemes (custom box drawing), widget themes | 2026-11-30, 134 | MIT | HIGH (P8) |
| fl2rust + MoAlyousef/fluid-parser | FLUID `.fl` → Rust code generator, and its parser | 2025-08-02, 56 / 2 | MIT | HIGH (P12) |
| fltk-book | The fltk-rs book | 2025-04-15, 20 | MIT | HIGH as a recipe map. Gotchas already in [FINDINGS §13](../FINDINGS.md) |
| demos | 34 demos, mostly interop with other Rust crates | 2025-04-01, 148 | MIT | MED (section 4) |
| fltk-evented | "Listener" widgets: poll `triggered()` in the loop, or `on_<event>` | 2024-11-02, 15 | MIT | MED (P4) |
| fltk-observe | Global state + custom-event broadcast | 2025-04-02, 0 | MIT | MED (P5) |
| fltk-form | Derive a form from a struct | 2023-04-01, 4 | MIT | MED (P6) |
| fltk-decl | UI from JSON/YAML/XML/TOML, hot reload | 2023-09-09, 23 | MIT | MED (P2, anti-pattern A2) |
| fltk-extras | Toggle switches, cards, dials made from primitives | 2023-09-05, 5 | **none** | MED (P7); rewrite, don't copy |
| fltk-table | `SmartTable`: data-backed, editable table | 2025-08-10, 22 | MIT | MED (P10) |
| fltk-calendar | Date-picker dialog built on a table | 2024-10-26, 10 | MIT | MED (P11) |
| fltk-anchor | Anchored resizing | 2023-04-01, 3 | MIT | MED (P9) |
| fltk-accesskit | Screen-reader support through AccessKit | 2025-09-22, 13 | MIT | MED-LOW (P14) |
| fltk-flow | Wraps the C++ `Fl_Flow` layout | 2024-07-18, 3 | MIT | LOW (needs a C++ module) |
| fltk-grid, fltk-flex | Superseded by `Fl_Grid`/`Fl_Flex` | 2024-12-10 / 2021-09-24 | MIT | LOW |
| fltk-term | PTY terminal widget | 2026-11-30, 2 | MIT | LOW; examples SKIP (processes) |
| fltk-webview, fltk-egui | Webview / egui inside an FLTK window | 2026-11-30 / 2024-12-17 | MIT | LOW |
| fluid, fltk-build, fltk-check-env, flandres, fl2rust-template(-multiwin) | Tooling, Android experiments, templates | 2021–2024 | MIT / none | LOW |

### MoAlyousef (besides cfltk and zfltk)

| Repository | Purpose | Last commit, stars | License | Relevance |
|---|---|---|---|---|
| fltk7guis | 7GUIs in fltk-rs, **including Circle Drawer and Cells** | 2021-03-17, 0 | MIT | HIGH (tutorials, section 4) |
| FLMH | Single-header C++ helper: lambdas, handle/draw without subclassing, channels | 2025-11-03, 7 | MIT | MED (A1, handle order) |
| reactif | Elm-like layer over FLTK in C++ | 2024-06-24, 1 | MIT | MED-LOW (A1) |
| fltk-richtext | Builder for styled `TextDisplay` text | 2022-11-01, 2 | MIT | MED (P13) |
| sysinfo-gui | Real app: sidebar of views, dials, SVG buttons | 2025-10-15, 36 | MIT | MED as design reference; port SKIP (kills processes, writes files) |
| tada | Todo app in x86-64 assembly over cfltk | 2025-10-23, 0 | MIT | MED (smallest tutorial target) |
| Fl_Theme, fltk_theme_demo | C++ themes (precursor of fltk-theme); OS-look demo | 2022 / 2026-12-09 | MIT | LOW |
| red | Tabbed editor with file tree and terminal | 2025-10-02, 6 | MIT | LOW; SKIP (processes, files) |
| fltk-listview | Table-based list view | 2025-01-14, 0 | **none** | LOW |
| FLTK_Dockable_Group | Dockable toolbars | 2022-09-27, 5 | **none** | LOW |
| fl2json, fltk-scintilla, Fl_WebView, ufb, fltk-imgui, fleet (fork, BSD-3), erco-fltk-examples (fork, 4 examples, all covered here) | Experiments and forks | 2021–2025 | MIT / BSD-3 | LOW |
| blog | Posts: "fltk-rs in 2022", FLTK on the web, ObjC runtime from Rust | 2025-10-09 | none | LOW: no post on FFI ownership design |
| diskfmt, resters, focusmon, wv, red | Apps (disk formatting, REST tester, Windows focus monitor, webview) | 2022–2026 | MIT | LOW; all SKIP |

Not cloned (listed only): `fltk_prebuilds`, `fltk-gha`, `fltk_arm64_linux`, `fltk_arm64_macos`,
`test-fltk-fluid`, `test_wayland`, `fluid-prebuilds`, `fltk_emscripten`, `fltk_wasm`,
`fltk-rs-emscripten-example`, `cfltk-android`, and forks `go-fltk`, `FL_Flex`, `dillo`,
`tablecruncher`, `egui-fltk-frontend`, `fltk_wasm32_emscripten`. Non-FLTK (floui, soloud-rs, …) skipped.

**cfltk after 1.5.24.** The `fltk1.4` branch is identical to the `1.5.24` tag (GitHub compare:
0 ahead, 0 behind). No issue or PR after #262. The `main` branch is "cfltk2" (FLTK 1.5), 61 commits
ahead; its widget hook header has the same `handle`/deletion code as 1.5.24. zfltk HEAD is still
e73965b6, the commit other-bindings.md read.

## 2. Patterns worth adopting

| # | Pattern | Source | What it solves | Where it maps |
|---|---|---|---|---|
| P1 | **Callbacks only send messages; the tree is rebuilt outside callbacks** | flemish `src/application.rs:192-243` (one loop: `recv` → `update` → `view` → `patch`); fltk-rs discussion [#1398](https://github.com/fltk-rs/fltk-rs/discussions/1398) (users defer rebuilds with a 0 s timeout); sysinfo-gui `src/gui/app.rs:126-139` (stop the view's timer, then `clear()`, then build) | Deleting the widget whose callback is running | Core: a deferred `Group.clear()` (section 5, item 1). fltk-effect: already the `Mvu` shape |
| P2 | **Declarative view with property diffing** | flemish `src/utils/macros.rs:56-92` (same node type → patch, else replace subtree), `src/props.rs:160+` (`update_wprops` sets only changed props), `src/view/group.rs:8-43` (children diffed by position) | No redundant FLTK calls; stable widgets, so focus and typed text survive | A possible fltk-effect `View` DSL above `Mvu`. Two flemish flaws to avoid: children have no keys, and `replace_subtree` (`src/utils/subtree.rs:5-14`) mounts the new widget without `begin()` on the parent, so it lands in whatever `Fl_Group::current()` is (by reading, not run) |
| P3 | **Subscriptions keyed by identity** | flemish `src/subscription.rs:126-178`: hash each subscription; restart it only when the hash changes | Timers and streams that survive re-renders | fltk-effect: keyed `switchMap` over a `Stream` of subscription keys |
| P4 | **Immediate-mode "listener" latch** | fltk-evented `src/blocking.rs:22-73`: the callback sets a flag; `triggered()` reads and clears it in `while app.wait()` | Small programs without closures | Core helper for `while App.waitEvent() do …`. Its `on(event)` returns true and can swallow events (`:37-49`) |
| P5 | **State observers through a custom event** | fltk-observe `src/lib.rs:43,70-91,131-155`: `app::handle(STATE_CHANGED, win)`; each view's handle hook redraws from the state | One state, many views | Don't copy the transport: FLTK only passes an unknown event to children that `takesevents()` ([FL] `src/Fl_Group.cxx:286-298`, `FL/Fl_Widget.H:976`), so **hidden or inactive views miss updates**. Prefer a registry of observers (fltk-effect `Hub`) |
| P6 | **Forms derived from a type** | fltk-form `fltk-form/src/lib.rs:414-417` (trait), derive `fltk-form-derive/src/implementation.rs:13-110` (enum → `Choice`, struct → labelled `Pack`) | A settings form in one line | Scala 3 `Mirror`-derived `Form[A]` with **typed** read-back. fltk-form reads values back as strings found by label (`lib.rs:273-316`) |
| P7 | **Composite widgets that act like one widget** | fltk-extras `src/button.rs:7-68` (toggle switch = `ToggleButton` + symbol label `@+6square` moved left/right); fltk-rs `widget_extends!` (used at `:68`) | Reusable custom widgets | Core: a `Composite` base delegating geometry/label to its outer group. Recipes: toggle switch, card, hover button. No license: reimplement |
| P8 | **Themes as data plus box-drawing functions** | fltk-theme `src/lib.rs:59,117,175` (`apply`), `src/widget_schemes/clean.rs:39-47` (`app::set_frame_type_cb` per box type) | Modern looks without subclassing | Core gap: no typed wrapper for `Fl_set_box_type_cb` (only `setFrameType2`, `../../modules/fltk-core/src/main/scala/fltk/AppExtras.scala:334`; `zfltk/CustomSwitch` calls fltk-sys directly). The C callback gets no user data and no box id, so a typed API needs one static `CFuncPtr5` per box slot. Colour themes are tables of `(index, r, g, b)`: easy to port as data. Avoid `svg_based.rs:4-11`, which parses a new SVG on every box draw |
| P9 | **Anchors** | fltk-anchor `src/lib.rs:80-110` (handle cfltk's synthetic resize event 28) | Resizing beyond FLTK's `resizable()` rule | Our `examples/shared/.../ResizeRule.scala` already does this. Event 28 also reaches only `takesevents()` children, and a handler returning true stops it (fltk-rs [#1211](https://github.com/fltk-rs/fltk-rs/issues/1211)) |
| P10 | **Data-backed editable table** | fltk-table `src/lib.rs:196-290`: `draw_cell` from a matrix; one `Input` added to the window, moved over the cell on click, Esc hides it | A spreadsheet-like grid in few lines | Recipe or core helper (we have `rs/Spreadsheet`, `fltkexamples/table_spreadsheet`) |
| P11 | **Dialog widget with a nested loop** | fltk-calendar `src/calendar.rs:54-131` (`make_modal`, `while wind.shown() { app::wait() }`) | Date picker returning a value | fltk-effect: a cancelable `IO[Option[LocalDate]]` like our modal dialogs. Note it hides the window and never deletes it |
| P12 | **FLUID → code** | fl2rust `fl2rust/src/gen.rs` (741 lines; callbacks copied verbatim at `:99-100`), fluid-parser `src/parser.rs` (643 lines) | 49 FLTK programs are pending, many FLUID-based ([HANDOFF](../HANDOFF.md) item 8). **Status (2026-12-19):** "many" was wrong: the list then counted no FLUID-based program. It now also lists FLUID-only programs and C++ programs that include a FLUID UI: 12 of 53 pending ([PENDING-EXAMPLES.md](../PENDING-EXAMPLES.md)) | A `tools/fl2scala` would generate layout code; C++ callback bodies still need hand porting |
| P13 | **Rich-text builder** | fltk-richtext `src/lib.rs:28-127` (append text with a style; builds text, style buffer and table) | The "one style byte per text byte" rule ([FINDINGS §13](../FINDINGS.md)) | Core helper counting UTF-8 bytes. Each `set_highlight_data` leaks a table in cfltk ([FINDINGS 6.1](../FINDINGS.md)), so set the table once |
| P14 | **Accessibility adapter** | fltk-accesskit (README, 1570 lines) | FLTK has no screen-reader support | Future: AccessKit has a C API. Not needed now |

Anti-patterns seen in the same ecosystem (useful as "don't" notes in the manual):

- **A1. Messages as raw pointers through `Fl::awake(void*)` / `Fl::thread_message()`**: FLMH
  `include/flmh.hpp:39-57`, reactif `include/reactif/button.hpp:29-31` and `reactif.hpp:142-165`.
  On POSIX the message is one slot that each wake overwrites (other-bindings I2), so messages are lost and
  their `new T` leaks. reactif also sends pointers into closures owned by a view that may be replaced.
  Our `Channel` keeps its own queue and uses awake only to wake (`AppExtras.scala:42-54`).
- **A2. GUI calls from a non-GUI thread**: fltk-decl's hot reload runs `win.clear()` and builds widgets
  inside the file-watcher callback, on the watcher's thread (`src/lib.rs:186-221`). The fltk-book's
  "Spawning threads" animation resizes a button from a worker thread (`src/Animations.md:46-80`).
  Our core throws `NotOnGuiThreadException` instead; ports must move such code into `App.execute` or a timer.
- **A3. Liveness panics as thread cancellation**: sysinfo-gui installs a panic hook that hides panics
  containing `self.was_deleted`, "to end spawned threads" (`src/gui/app.rs:18-30`). In fltk-effect,
  releasing the `Resource` cancels the fibers.
- **Three handler orders from one author**: cfltk runs FLTK's `handle` first and ORs the results
  ([CF] `include/cfltk/cfl_widget.hpp:70-89`); FLMH runs the user's first and FLTK's always
  (`include/flmh.hpp:76-87`); cfltk's `super_handle_first(false)` runs FLTK's only if the user's returns 0.
  Discussion [#1501](https://github.com/fltk-rs/fltk-rs/discussions/1501) explains why FLTK's must
  usually run (otherwise buttons stop calling back). Recipes should say which order they assume.

## 3. Repositories not studied in depth

Read only from their README and file list: fltk-webview, fltk-egui, fltk-term, fltk-flow,
fltk-accesskit (beyond its README), Fl_WebView, fltk-scintilla, fltk-imgui, fleet, wv, red,
diskfmt, focusmon, resters, FLTK_Dockable_Group, Fl_Theme. The fltk-book chapters were mapped by
heading only (their gotchas are already in FINDINGS §13). Most of the 34 demos were only checked for
size, dependencies and risky APIs.

## 4. Examples and demos not ported yet (recipe and tutorial candidates)

All fltk-rs 1.5.24 examples are already ported (50 of 50 under `examples/*/src/main/scala/rs/`).
Safety marks follow [CLAUDE.md](../../CLAUDE.md): **SKIP** = runs processes, uses network or
clipboard, reads argv, or writes outside a temp dir. "Drop argv" = it only passes argv to `show()`,
so a port can simply not do that.

| Name | Source | What it shows | Use | Safety |
|---|---|---|---|---|
| 7GUIs Circle Drawer | fltk7guis `examples/circledrawer.rs` (231 lines) | Custom drawing, click hit-testing, undo/redo, popup menu, adjust dialog | Intermediate tutorial; completes our 7GUIs set (we have counter, temperature, flight booker, timer, CRUD) | Safe |
| 7GUIs Cells | fltk7guis `examples/cells.rs` (167) | Spreadsheet with formulas on `Fl_Table` | Advanced tutorial (formula parser instead of the regex crate) | Safe |
| flemish examples | `examples/{counter,dynamic,toggle_children,input,valuator,menu,table,timer,progress,task,events,custom,image,colors}.rs` (28–180 lines) | The same small apps written Elm-style | fp recipes and an fp-vs-core comparison | Safe; `editor.rs` SKIP (process, argv, file writes); `http_server`, `client` SKIP (network) |
| fltk-observe examples | `examples/{counter,mvc,mvvm,decoupled,handle,menu,menu2,combined}.rs` (37–99) | One counter as observer, MVC and MVVM | "Architectures compared" recipe | Safe; `client`, `server` SKIP |
| fltk-evented examples | `examples/{evented,on_event,triggered}.rs` (35–62) | Immediate-mode event loop | Recipe "no callbacks" | Safe; `async_examples/*` SKIP (network) |
| fltk-form examples | `fltk-form/examples/{basic,vec,rename,generic,form_widget,image}.rs` (44–118) | Form from a struct, renamed fields, read-back | Recipe "a settings form from a case class" (P6) | Safe (`image.rs` reads a bundled image) |
| fltk-extras examples | `examples/{buttons,sliders,dials,radiogroup}.rs` (19–25 + widgets) | Toggle switches, styled sliders and dials | Recipes "toggle switch", "dial with a value" | Safe, but **no license**: reimplement from the screenshots' idea only |
| SmartTable | fltk-table README example | Editable grid | Recipe | Safe |
| Calendar | fltk-calendar README; also `demos/calendar` | Date-picker dialog | Recipe "pick a date" | Safe |
| Anchors | fltk-anchor README | Anchored layout on resize | Recipe "keep the buttons bottom-right" | Safe |
| Declarative UI | fltk-decl `examples/{basic,counter_json,counter_all,inline,menu}.rs` | UI described in JSON/TOML | Recipe without hot reload | Reads files in the repo; hot reload SKIP (watcher thread touches the GUI, A2) |
| Framebuffer | demos `framebuffer/src/main.rs` (92) | Animating a pixel buffer every frame | Recipe "draw pixels"; use a timer instead of its busy `wait`/`awake` loop (`:39-46`) and mind [FINDINGS 3.14](../FINDINGS.md) | Safe |
| CSV plot | demos `csv/` (130) | Loads CSV files from a folder and draws a chart | Intermediate tutorial with bundled data | Reads files only; needs a CSV reader |
| Todo app | MoAlyousef `tada/src/main.S`; reactif `examples/todo.cpp` (82) | Input + list of check buttons that remove themselves | Beginner tutorial | Drop argv; removing an item from its own callback needs P1 |
| reactif greeter, counter, flutter-like, custom_widgets | `examples/*.cpp` (49–107) | Elm-like C++ versions of small apps | fp recipes | Drop argv |
| Event inspector | FLMH README "custom handling" example | Label shows `fl_eventnames[event]` for each event | Recipe "see which events a widget gets" | Safe |
| fltk-book chapter code | `src/{Buttons,Dialogs,Layouts,Animations,Drag-&-Drop,Menus,Trees,Tables,Valuators,Styling,State-Management,Events}.md` | One topic per chapter | A table of contents for recipes | Safe; the threaded animation must become a timer (A2) |
| Dashboard | sysinfo-gui `src/view/*.rs` | Sidebar navigation between views, dials, SVG buttons | Tutorial "dashboard" with fake data | Port SKIP (`procs.rs` kills processes, `app.rs` writes files); design only |
| Other demos | demos `terminal`, `xterm` (SKIP: processes), `web-todo*` (SKIP: network; the UI could be reused with a fake service), `systray` (Windows), `musicplayer` (audio), `glyphmap`, `plotters`, `raqote`, `tinyskia`, GL/wgpu ones | Interop with Rust crates | LOW | As marked |

## 5. fltk-rs issues and discussions not covered in FINDINGS or other-bindings.md

| # | Item | Source | What it means here | Rating |
|---|---|---|---|---|
| 1 | **Rebuilding a group from one of its children's callbacks** | Discussion [#1398](https://github.com/fltk-rs/fltk-rs/discussions/1398) ("nasty failure"; workaround: 0 s timeout) | Our `Group.clear()` calls `Fl_Group::clear` at once, even inside a callback (`../../modules/fltk-core/src/main/scala/fltk/Group.scala:38`); only `Widget.delete()` defers (`Widget.scala:266-272`). FLTK's own `do_callback` survives the deletion ([FL] `src/Fl_Widget.cxx:379-387`), but cfltk's `Widget_Derived::handle` reads `inner_handler` from `this` **after** `T::handle` returns ([CF] `include/cfltk/cfl_widget.hpp:70-79`): a read of freed memory. If the callback then creates widgets, the address may be reused and our pointer-keyed registry could dispatch the stale event to a new widget. Found by reading, not run. Needs a regression test, then `clear()` should defer (remove and `Fl_delete_widget` each child) while `Callbacks.depth > 0`. **Status (2026-12-19):** fixed: inside callbacks `clear()` defers like `delete()` (`regress/research_findings`, which failed before; FINDINGS section 11) | HIGH |
| 2 | **`Tabs::set_value` fails outside callbacks** | Issue [#1355](https://github.com/fltk-rs/fltk-rs/issues/1355); fltk-rs `fltk/src/group.rs:272-280` returns `Err` on 0 | FLTK returns 0 when the tab was **already** selected, not when it isn't a child ([FL] `src/Fl_Tabs.cxx:740-760`). Before `show()` every child is visible, so selecting the first tab returns 0. Our `value_=` throws "is not a tab" on 0 (`../../modules/fltk-core/src/main/scala/fltk/Groups.scala:171-172`). Bug by reading; check membership with `find` instead. **Status (2026-12-19):** fixed that way (`regress/research_findings`; FINDINGS section 11) | HIGH |
| 3 | `while app.wait()` message loops stall while a menu or dialog runs its own loop | Discussions [#1619](https://github.com/fltk-rs/fltk-rs/discussions/1619), [#1631](https://github.com/fltk-rs/fltk-rs/discussions/1631) | Our tasks also run from an `Fl::add_check` callback, so they keep flowing in nested loops (`../../modules/fltk-core/src/main/scala/fltk/App.scala:47,118-127`). Worth a regression test ("a task updates a label while a Choice popup is open") | MED |
| 4 | Spurious awakes gave 100% CPU while a popup menu was open | Issue [#822](https://github.com/fltk-rs/fltk-rs/issues/822) | We coalesce awakes; a CPU check during a popup would prove it | MED |
| 5 | `NoBox` widgets don't erase their old drawing: redraw the parent | Issues [#866](https://github.com/fltk-rs/fltk-rs/issues/866) (links fltk/fltk#263), [#1607](https://github.com/fltk-rs/fltk-rs/issues/1607) | Not in FINDINGS. Recipe note: give changing widgets a real box, or redraw the parent | MED |
| 6 | Leave and resize-event propagation | Issues [#1440](https://github.com/fltk-rs/fltk-rs/issues/1440) (leaving the window sends Leave to children), [#1211](https://github.com/fltk-rs/fltk-rs/issues/1211) (returning true stops event 28) | Notes for event recipes | MED |
| 7 | Some widget calls only work once the window is shown | [#1355](https://github.com/fltk-rs/fltk-rs/issues/1355) (tabs), [#1129](https://github.com/fltk-rs/fltk-rs/issues/1129) (`Tree::show_item_*`), [#1484](https://github.com/fltk-rs/fltk-rs/issues/1484) (macOS crash handling events of an unshown window; the check is now commented out, fltk-rs `fltk/src/macros/widget.rs:889-891`) | Recipes should show windows before scrolling trees or selecting tabs | MED |
| 8 | Closures stored as one type, freed as another (UB) | Issue [#1700](https://github.com/fltk-rs/fltk-rs/issues/1700), fixed in 1.5.24 | Rust-specific. Our registry keeps one closure object per slot | LOW |
| 9 | `from_dyn_image` gave two owners to one C++ image | Issue [#1699](https://github.com/fltk-rs/fltk-rs/issues/1699) (methods removed) | Our `Image.wrap(owned = false)` for borrowed images avoids it; keep it that way | LOW |
| 10 | `wait_for` treated poll counts > 1 as errors (Linux) | Issue [#1697](https://github.com/fltk-rs/fltk-rs/issues/1697) | Ours uses `>= 0` (`App.scala:222`). Confirmed fine | LOW |
| 11 | `Event` as a closed `repr(i32)` enum broke on custom events in release builds | Issue [#704](https://github.com/fltk-rs/fltk-rs/issues/704) | Confirms our opaque `Int` enums ([FINDINGS 1.6](../FINDINGS.md)) | LOW |
| 12 | Widget tracker moved to Rust in 1.5.18, back to FLTK in 1.5.19 "since it needs a stable address" | fltk-rs `CHANGELOG.md:39,44`; issue [#1452](https://github.com/fltk-rs/fltk-rs/issues/1452) (a leak from the tracker rewrite) | Confirms other-bindings B7 and our native `Fl_Widget_Tracker` | LOW |
| 13 | A `TextBuffer` given to a display can never be dropped safely | Issue [#1454](https://github.com/fltk-rs/fltk-rs/issues/1454) | Ours is stricter: `TextBuffer.close` throws while in use ([FINDINGS 8.7](../FINDINGS.md)) | LOW |
| 14 | `Tooltip::enter_area` keeps the string pointer | Issue [#1402](https://github.com/fltk-rs/fltk-rs/issues/1402) | Not wrapped in our core; if added, own the string like [FINDINGS 2.2](../FINDINGS.md) | LOW |
| 15 | Overlay and resize closures leaked until 1.5.24 | fltk-rs `CHANGELOG.md:12` | When the overlay hook (FINDINGS §12) is added, free its closure on replace and on deletion; cfltk's overlay destructor frees nothing ([CF] `src/cfl_window.cpp:436-441`). **Status (2026-12-19):** done in a17461e: `OverlayWindow.drawOverlay` keeps the closure on the window's handle and gives cfltk one static callback with no data, so nothing native can leak (FINDINGS §12) | LOW |
| 16 | Callbacks never released at exit, because windows are hidden, not deleted | Issue [#1480](https://github.com/fltk-rs/fltk-rs/issues/1480) | Known (FINDINGS §13, parentless widgets) | LOW |
| 17 | Others read, platform-specific or fixed upstream | [#757](https://github.com/fltk-rs/fltk-rs/issues/757) (Windows drops awake messages of hidden windows), [#1471](https://github.com/fltk-rs/fltk-rs/issues/1471) (scroll bug fixed in FLTK, fltk/fltk#811), [#1555](https://github.com/fltk-rs/fltk-rs/issues/1555) (0×0 borderless window at 100% CPU), [#1568](https://github.com/fltk-rs/fltk-rs/issues/1568) (wheel scrolls the other editor; FLTK behaviour), [#1499](https://github.com/fltk-rs/fltk-rs/issues/1499) (`TransparentBg` colour index crash), [#1580](https://github.com/fltk-rs/fltk-rs/issues/1580) (rebuild in a timeout not drawn until an event; on macOS `Fl::wait` flushes after timers, [FL] `src/Fl_cocoa.mm:861-866`) | LOW |

## 6. Contradictions with this repository

| # | Here | There | Verdict |
|---|---|---|---|
| C1 | [FINDINGS 8.7](../FINDINGS.md): deletion in callbacks is deferred, "fltk-rs does the same" | fltk-rs `WidgetBase::delete` calls cfltk's `X_delete`, a plain `delete` (fltk-rs `fltk/src/macros/widget.rs:861-868`, [CF] `include/cfltk/cfl_macros.h:250-252`); `app::delete_widget` just calls it (`fltk/src/app/widget.rs:143-146`). fltk-rs never uses `Fl::delete_widget` | FINDINGS is wrong about fltk-rs; our deferral is our own choice. Fix the sentence. **Status (2026-12-19):** fixed in FINDINGS 8.7 |
| C2 | FINDINGS 8.7 implies deleting inside callbacks is safe | `Group.clear()` is not deferred (section 5, item 1) | Gap in our core. **Status (2026-12-19):** fixed (section 5, item 1) |
| C3 | Our `Tabs.value_=` treats 0 as "not a child" | FLTK documents 0 as "no change" ([FL] `src/Fl_Tabs.cxx:745-751`) | Bug here (section 5, item 2). **Status (2026-12-19):** fixed |
| C4 | `Channel` is documented as "Rust's `app::channel`" (`AppExtras.scala:20,191`) | fltk-rs has **one global queue** for every channel; `recv` pops a message and **drops it** if it has another type (`fltk/src/app/channel.rs:11-14,94-104`); every `send` calls `awake` (`:63-68`). Ours is one queue per channel | Ours is safer. Document the difference; Rust programs using two channel types lose messages, ports here don't. **Status (2026-12-19):** documented in the manual (`tutorial-timers-threads.md`, `versions.md`) and in the `Channel` scaladoc (`AppExtras.scala`) |
| C5 | [FINDINGS 2.2](../FINDINGS.md): fltk-rs "leaks deliberately (`Box::leak`)" column widths | At 1.5.24 it frees the previous array on replace (fltk-rs `fltk/src/macros/browser.rs:247-272`, issue [#1698](https://github.com/fltk-rs/fltk-rs/issues/1698)); still not on widget deletion | Outdated wording. **Status (2026-12-19):** fixed in FINDINGS 2.2 |
| C6 | Core forbids FLTK calls off the GUI thread | The fltk-book teaches mutating widgets from worker threads plus `awake` (`src/Animations.md:46-80`); fltk-rs maintainers suggest the same ([#1580](https://github.com/fltk-rs/fltk-rs/issues/1580), discussion [#1585](https://github.com/fltk-rs/fltk-rs/discussions/1585)) | Design difference, not an error here. Ported book code must move into `App.execute` or timers |
