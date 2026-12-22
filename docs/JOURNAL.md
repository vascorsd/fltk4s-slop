# Journal: why and how this was built

Written so the work can be picked up later, and so that anyone doing the same thing (FLTK from a
GC'd language, Scala Native FFI, or a new cfltk binding) can reuse the reasoning. Bugs and quirks
are in [FINDINGS.md](FINDINGS.md). This file covers the process and the decisions.

All of it was done by AI agents (Claude) driven by one person's prompts over about five days
(2026-12-15 to 2026-12-19). No human edited the code.

## Why

- To learn whether Scala Native can drive a real native GUI toolkit comfortably. That covers its
  FFI, its GC and threads, and a cats-effect/fs2 layer on top.
- FLTK is small, statically linkable and fast to build. **cfltk** gives it a flat C API, and
  **fltk-rs** shows a mature, safe binding over that C API. The Rust crates were treated as the
  reference: "we know the Rust part is solid".

## How, in phases

The tags and commits are listed in the README's "History" section.

1. **First window** (`exp/01-first-window`)
   - scala-cli with hand-written `@extern` declarations, linked against cfltk's prebuilt static
     libraries for macOS arm64.
   - `native/fetch.sh` downloads them, pinned by sha256.
2. **Toolchain pinned to latest:** Scala Native 0.5.13, Scala 3.10.1, JDK 25, later sbt 2.1.3.
3. **cats-effect prototype** (`exp/02`)
   - The FLTK event loop runs on the main thread as an `ExecutionContext`.
   - The first GC stress test showed that a thread blocked in C must be `@blocking` (FINDINGS 1.1).
4. **Layers** (`exp/03`): sbt modules.
   - `fltk-sys` is generated from the cfltk headers.
   - `fltk-core` is the synchronous, typed layer.
   - `fltk-effect` uses IO, Resource and fs2 Streams.
   - Each layer depends only on the one below it.
5. **Bindgen matched to Rust**
   - `tools/bindgen` parses cfltk's headers.
   - Its output was diffed against Rust's `fltk-sys` until the signatures were identical, about
     10.4k functions.
   - Long-running C calls (event loops, dialogs, menu popups) are marked `@blocking`.
6. **Core redesign**
   - The generator also emits:
     - per-type `ops` objects that implement family traits (Rust's `WidgetExt`, `GroupExt`, …)
     - widget and image classes
     - enums as opaque `Int`s, checked against FLTK's `Enumerations.H` through clang
   - Hand-written `trait XMethods` / `XStatics` are mixed in automatically.
7. **Parallel agents**
   - About four agents, each in its own git worktree, filled in API areas:
     - browsers, tree and tables
     - menus, text, terminal and file dialogs
     - dialogs, groups, misc widgets, app extras and preferences
     - images, drawing, surfaces and custom widgets
   - Each one also ported the matching upstream examples and wrote regression tests.
   - Their branches were merged one by one, with a full smoke run after each merge.
8. **Surveying other bindings**
   - An agent read the code and issue trackers of 14 other FLTK bindings (zfltk, PasFLTK, fltkhs,
     go-fltk, pyFltk, MoonFLTK, FLTK.jl, Lightfast, …), several hundred issues in total.
   - The result is [research/other-bindings.md](research/other-bindings.md). Each finding was then
     checked against this code or turned into a regression test.
9. **Provenance pass**
   - Every example names its exact upstream file at a pinned commit, with copyright and license.
   - Regression tests link their evidence.
   - The catalog [EXAMPLES.md](EXAMPLES.md), screenshots, [NOTICE.md](../NOTICE.md), this journal,
     [FINDINGS.md](FINDINGS.md) and the [draft upstream reports](upstream-reports.md) were added.

10. **Hardening round**
    - `upstreambugs/`: 9 tests that show cfltk/FLTK bugs from FINDINGS are still present. Each fails
      once upstream fixes its bug.
    - `examples/soak`: 5 minutes of building and deleting windows while workers post work. It found
      the macOS last-window hang (FINDINGS 1.10, fixed) and the deferred-delete trap (8.7).
    - Core consistency: `x_=` for every single-value property, plus `fltk.Diagnostics`.
    - An agent audited `fltk-effect` and fixed it, and added `examples/fp`: the 7GUIs and two fltk-rs
      examples written with IO/Resource/fs2, next to their core versions, plus effect regression
      tests. The comparison is in [FP-VS-CORE.md](FP-VS-CORE.md).
    - Timing-sensitive checks (`go/timeout`, `regress/channel_many_threads`) no longer depend on
      machine load. (An unexplained `go/timeout` failure was seen once since; HANDOFF lists it.)

11. **FLTK's own programs**
    - `docs/gen-pending.py` lists FLTK's `test/` and `examples/` programs and sorts them into ported,
      covered by an existing port, blocked (OpenGL, Cairo, `add_fd`, `Fl::args`), not a program, and
      pending.
    - Three agents ported the short ones in parallel worktrees: 42 into `fltktest/` and 15 into
      `fltkexamples/`, with the FLTK assets they load. 8 more were marked as covered by earlier ports.
    - What they ran into is in [FINDINGS §12](FINDINGS.md#12-seen-while-porting-fltks-own-test-and-examples-programs):
      one FLTK example bug and a handful of core gaps worked around with raw calls.
    - `fltkexamples/tree_as_container` failed once in a full run because the tree had not drawn yet.
      Its `finalCheck` now draws the window offscreen first.
    - Two bigger ones followed (`table_spreadsheet`, `draggable_group`), picked after a scan for
      file, process, network, clipboard and argv use.
    - The catalog records each example's memory and CPU, and screenshots became baselines that are
      not regenerated.
    - [FINDINGS §13](FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation) collects gotchas from the
      FLTK manual and the fltk-rs book.

12. **Everything in fp style too**
    - FINDINGS §13 gotchas got tests (`regress/ManualGotchas.scala`) and, where it made sense, code:
      `Window(w, h, title)` is always top-level, `setLineStyle` rejects odd dash lists,
      `Labels.escape`.
    - Four agents wrote fp versions of every core port except `cfltk/` (139), with every core check.
      `examples/fp/fp-compare.sh` runs both versions in the same session and compares their
      screenshots byte for byte.
    - Comparing them found real bugs: two in `fltk-effect` (`child` and subwindows, `child` and the
      macOS system menu bar) and one in the core `rs/editor` port (Save with no file open). The layer
      gained claimed events, `Emitter`, `owned` and menu streams. Details in [FP-VS-CORE.md](FP-VS-CORE.md).
    - Lesson: screenshots of focus-dependent things (text cursor, focus box) only compare reliably
      when both sides are captured in the same session, with no other GUI programs running.

13. **Handoff, manual, fp soak**
    - [HANDOFF.md](HANDOFF.md) and `CLAUDE.md` hold the purpose, process and open work for whoever
      picks this up next. The manual ([book/index.html](book/index.html)) is generated from the
      sources by `tools/gen-book.py`.
    - Screenshots no longer depend on focus or hover: both harnesses clear them before capturing.
    - `fltk-effect`: one owner per handle hook, and streams end when their subscription is released.
    - An fp soak test (`fp --soak`) found a real leak in core: on macOS, tasks queued with
      `App.execute` ran outside FLTK's autorelease pool, so every window shown and deleted from a
      task leaked about 0.5 MB (FINDINGS 1.11). The timer-driven core soak could not see it, and RSS
      hid it in noise. Measuring malloc's bytes in use and bisecting with soak variants found it.
      Both soaks now check native memory in use.

14. **Research round: rechecking the assumptions** (2026-12-18/19)
    - Five notes in [research/](research/README.md): FLTK's manual read whole and compared with our
      claims, each finding looked up in FLTK's, cfltk's and fltk-rs's trackers, the cfltk author's
      other projects, functional UI architectures, and how other GC'd languages bind C++ toolkits.
    - They corrected FINDINGS in a dozen places (fltk-rs does not defer deletion; balanced recursive
      locks are fine; `SharedImage` is shared, not copied; several "cfltk gaps" are our core's) and
      pointed at seven real bugs, each now fixed with a test that fails without the fix: handles of
      dead objects equal to new ones at the same address, `Group.clear()` inside a child's callback,
      `Tabs.value` on the selected tab, measuring text before any font was set (crash), nested-loop
      functions not `@blocking` (GCs from other threads stalled during dialogs), a non-RGB cursor
      image (crash), and a nested loop ended by a queued task sleeping until the next event (the
      intermittent fp `fltktest/message` hang).
    - Lesson: the last one hid in a dialog-based test, because hiding a window makes Cocoa send
      events that happen to wake the loop. A loop waiting on a plain flag reproduces it every time.
    - The manual gained "How it works, from first principles" with diagrams, four complete recipe
      programs and a seven-step tic-tac-toe tutorial; `tools/gen-book.py` refuses code in the
      manual that differs from the tested program it is copied from.

15. **Fixing what the research found; standalone learning programs** (2026-12-19)
    - Core fixes, each with a test in `regress/` that fails without it: `run`/`runUntilQuit` stop on
      macOS Quit (`program_should_quit`); `show()` inside `group.within` no longer leaves later
      widgets without a parent, a shared image as a tree icon or window shape no longer crashes, a
      menu refuses changes from its own item callback, deleting a group then its child in one
      callback no longer throws (`research_fixes`); `TextBuffer.copyFrom` from itself copies through
      a temporary buffer.
    - Typed APIs instead of raw calls in the examples: `App.option`/`setOption`, overlay drawing,
      `BoxType.dx/dy/dw/dh`; every raw clip push/pop pair became `Draw.clipped`.
    - Recipes and tutorial steps moved out of the example harness into `examples/learn`: plain
      programs that use only fltk-core, checked from outside by upstream's `learn` package.
    - A review of the tutorial found that looking back in tic-tac-toe's move list (against the
      computer) erased the later moves; the list now shows rounds and looking never changes the game.

16. **Reviewing everything written** (2026-12-19)
    - Five review agents read the docs, the manual, the research notes, every example and the
      test harnesses against the code and FLTK's sources; fix agents then worked through their
      findings in disjoint sets of files.
    - Library bugs found by the review, each with a regression test (`regress/review_fixes`,
      `effect_program_should_quit`): a browser's own callback could free the line FLTK uses next;
      `App.setFont` overwrote Zapf Dingbats and gave slots wrong faces; `Font.count` read past
      FLTK's table; `selectedItems` missed lines; fltk-effect's loop spun after macOS Quit.
    - Example bugs (FINDINGS §11): `go/TextEditor` saving to "", the 7GUIs timer jumping when the
      duration was raised, UTF-8 styles in the fp dynamic-colors editor, `Dialog.choice` with "Yes"
      as button 0, Cut/Copy/Paste in self-tests overwriting the user's clipboard.
    - Tests that could not fail were made to: several self-tests checked their own setup; the smoke
      scripts accepted an exit 0 without `SMOKE OK`; fp background errors after the last check were
      dropped; the core deadline counted from process start (the likely cause of the one `go/timeout`
      failure). Each fixed test was run against the old code where possible, to see it fail.
    - The research notes kept their analysis and gained dated status notes instead of being
      rewritten.

17. **Recipes as complete programs** (2026-12-20)
    - 24 new recipes, written by three agents in parallel (one per group of categories, no builds),
      then compiled, run and reviewed here: every screenshot looked at, and four checks shown to
      fail against a deliberately broken program (wrong factor, always-active button, a sort on
      both push and release, a timer left running).
    - The checks send real keys and clicks through FLTK's dispatch, so they test what a user does,
      not the callbacks directly. recipes.md gained an index, and FINDINGS §14 what writing them
      taught (`@` in labels, Scroll's origin, a table's two callbacks per click).

18. **The ports as standalone programs** (2026-12-20)
    - Each of the 146 ports was one file holding both the program and its test. Now the program is
      a plain `object X: def main` in `examples/ports` that uses only fltk-core, and its check
      (`XCheck` in `examples/upstream`) runs it and drives it from outside through `harness.Find`,
      the way the recipes' checks do. Someone copying an example gets no test code with it.
    - Done by six agents in parallel, one per group of packages, in separate worktrees, without
      running GUI programs; merged and run here. Git's directory-rename detection moved some files
      to the wrong project during the merges, so they were merged with it off.
    - Checks that used to call a program's private state now look at what the user sees, which
      found a few things: a system menu bar isn't in any window's tree (`Find.sysMenuBar`), an
      `Fl_Table`'s child widgets live in its internal scroll, and `Fl_Tree::item_pathname` includes
      the root while it is shown. Some checks lost coverage they had from inside (listed in the
      commit messages of the merges).
    - Two screenshots already published showed machine paths (the tree example showed the current
      directory, the preferences example its temp file); both programs now hide them, and the
      screenshots were retaken. `Window.shape` turned out to return a copy that was never freed.

19. **Only cfltk** (2026-12-20)
    - The rule was made explicit: Scala calls cfltk's C API and nothing else, in the library, the
      examples and the tests. Two examples and the check harness had gone around cfltk, writing
      FLTK's C++ statics by their mangled names (event data, `Fl_GIF_Image::animate`) and reading
      the `fl_sys_menu_bar` global.
    - The checks now drive widgets through their API (`Find.press`, `Find.enter`,
      `Find.pickMenuItem`); what only a key or the mouse reaches is no longer checked, and each
      check says so where it stopped. The numpad example types the digit into the focused input
      itself, and help_dialog's GIF no longer animates. Nine screenshots were retaken, and four fp
      examples left the screenshot comparison: their self-tests still reach the program's state.
    - `App.setEventDispatch` (cfltk's `Fl_event_dispatch`) was added first, as a typed wrapper for
      what cfltk does have.
    - The library must also stay portable (macOS and Linux), so core lost its Objective-C call: the
      autorelease pool around each queued task (FINDINGS 1.11) became unnecessary once tasks run
      from an FLTK awake callback, inside `Fl::wait` and its pool. The tests' memory probes moved
      into one isolated test helper, `harness.NativeMemory`, linked only on macOS; both leak tests
      were rerun against the leaking code to see them still fail (48 MB, 406 MB).

20. **Three builds** (2026-12-20)
    - `FLTK_LINK` picks how cfltk gets into a program: `bundled` links cfltk's static release
      libraries (macOS, or Linux x86_64/aarch64, fetched and sha256-checked by `native/fetch.sh`),
      `system` links a shared libcfltk found with pkg-config, such as a distribution package built
      against its own FLTK.
    - `tools/linux/test.sh` builds the repo in a container and runs examples under Xvfb: Ubuntu
      for `bundled`, Arch Linux for `system`, with cfltk 1.5.24 built from source against Arch's FLTK.
    - Two build quirks came out (FINDINGS §15): the Linux release libraries reference a function
      their FLTK doesn't have, which only `--exclude-libs` gets rid of, since Scala Native exports
      everything; and cfltk's CMake links FLTK's static targets even for a shared libcfltk.

21. **Gaps and open items** (2026-12-21)
    - The examples' last raw calls that cfltk can serve got typed wrappers: custom box drawing
      (`App.setFrameTypeCb`, through 32 fixed C functions since FLTK passes the function nothing to
      tell box types apart), `setSystemScheme`, `setVisual`, `clearFocus`, `clearBelowMouse`,
      `Screen.scalingPerScreen`. Porting the box type showed that zfltk passed a negative border.
    - A planned change turned out to rest on a wrong claim: fltk-rs doesn't reject strings with a
      NUL, it cuts them as this binding does; its FAQ says otherwise. The docs now follow its code.
    - `events` gives a widget's handle hook back when its last subscriber leaves, so the widget can
      be claimed afterwards.
    - A draw hook that throws no longer leaves clip or matrix pushes behind: `Draw` counts them and
      the trampolines' guard pops them. Each fix has a test that was seen failing without it.
    - Tutorial T2, a calculator in six steps (`tutorial-calculator.md`): a display and one key, a
      `Grid` built from data, a pure `Calc` model, the keyboard through a `handle` hook, resizing,
      a dark theme.
    - Tutorial T3, the 7GUIs (`tutorial-7guis.md`): tasks 1 to 5 were already ported from go-fltk
      and are explained and linked; 6 (Circle Drawer: snapshot undo, a modal slider window) and 7
      (Cells: a formula parser, recomputing only the dependents of a change, cycles) were written
      from the task descriptions as `examples/learn` programs, as classes whose methods are the
      actions, since a check can't click.
    - Tutorial T4, an address book in 8 steps (`tutorial-address-book.md`): a `Grid` form, a
      `Contact` model with validation, a list with search in a `Tile`, questions before losing
      changes, a menu bar, `Preferences` storage, a sortable `TableRow`. Writing it ran into two
      guards and gotchas the library already documents (clearing a browser from its own callback is
      refused; `@` in a label starts a symbol), and showed that a check can answer a real question
      dialog by pressing its button from a timer.
    - Tutorial T5, a drawing program in 8 steps (`tutorial-paint.md`): a `CustomWidget` canvas,
      strokes, shapes as data with a tool bar, colour and width, a generic `History` for undo, a
      status bar and cursor, an `Offscreen` buffer (the check proves it isn't redrawn during a
      drag), SVG export with the same drawing code.
    - `Mvu`, `Loop` and `View` moved into `fltk-effect` (fp-architectures proposals 1 to 3).
    - Tutorial T6, model / update / view in fp (`tutorial-mvu.md`): tic-tac-toe in 4 steps (a pure
      update tested without a window, a view that writes only what changed, the computer's move as
      a timed message, questions in a `Loop`) and the address book in 3 (the form, the list and
      menus as messages, saving in the background). The background saver's messages exposed a
      race in `syncValue`: a view written for every message put old text back over keystrokes
      still queued. `syncValue(prev, next)(select)` fixed it, with a check that failed before. A
      flaky dialog answer in the fp checks was fixed too (FINDINGS §11).
    - The rest of the fp-architectures proposals: `Drawing.PerBatch`, `fltk-effect-testkit`,
      `Buffering` for high-rate subscriptions, `Mvu.sync`, `Mvu.withSubscriptions`,
      `keyedChildren`, each with a regression test.
    - Eight more recipes: a splash screen, hover effects, an Open Recent submenu, a to-do list, a
      million-row table, text that fits its box, the Game of Life, a debounced search. Two FLTK
      quirks came up (FINDINGS §14): `row_height_all` takes time proportional to rows² (the
      million-row table hung until it set one row's height before raising `rows`), and a menu
      path given to `find_index` has no escapes.
    - Four fp recipes, showing `debounce`, `Mvu.withSubscriptions`, `Mvu.sync` and
      `keyedChildren` in programs. The to-do list's first version drew no rows: an `Fl_Pack` with a
      box draws it over its children (FINDINGS §14); its check now reads the pixels.
    - The first FLTK programs ported from FLUID files, translated by hand (fast_slow, resize,
      radio, fluid-callback). cfltk has no `set_output()` and no setter for `Fl::pushed()`
      (FINDINGS §9); FastSlow emulates an output-only slider with a handle hook.
    - Porting `test/line_style_docs.cxx` showed `LineStyle`'s cap and join values were cfltk's
      decimal ones, not FLTK's hex: round caps had never been round. The enum generator now
      checks `fl_draw.H` too (FINDINGS 4.7); the paint tutorial's screenshots were redrawn.
    - More FLTK programs: inactive, callbacks, line_style, table-as-container, flex_demo, input.
      cfltk has no setter for an input's own shortcut, so input's F1/F2 are left out (FINDINGS §9).
    - ask, grid_dialog, subwindow. cfltk can't center a dialog over a window or limit a password
      dialog's length (FINDINGS §9). A cfltk handle hook can't see whether the base handler took an
      event; subwindow's window asks `Fl::pushed()` whether a child took the click.
      table-with-keynav, howto-browser-with-icons, boxtype. cfltk has no text font setter for a
      plain `Fl_Browser` (FINDINGS §9).
      tree-custom-draw-items: cfltk's custom tree items draw FLTK's content first, then the
      callback's; the protected draw colors are computed in Scala (FINDINGS §9).
      grid_alignment (its check computes row heights by Fl_Grid's weight rule) and rotated_text
      (read from an SVG; `draw_label()` is protected, so the label is drawn first).
      howto-menu-with-images, with a new `MenuItem.setImage` (cfltk's `Fl_Menu_Item_image`; FLTK
      keeps the image, so it gets a copy). Finding a menu path reads image labels as text (FINDINGS
      §14). `test/list_visuals.cxx` is X11-only Xlib code: now listed as blocked.
      label: cfltk has no label margins or image spacing (FINDINGS §9), so those sliders do nothing.
      browser (shows its own source; `topline()` only changes when the browser draws, so its check
      flushes first).
      `test/forms.cxx` is blocked: 4 of the 18 Forms objects it shows aren't in cfltk.
      native-filechooser, with a new `Image.loadSystemIcons` (cfltk's `Fl_load_system_icons`); its
      check tests the choosers' setup and the reports without opening the native dialog.
      The three `examples/animgifimage*.cxx` are blocked: cfltk has no frame access or `canvas()` setter.
      offscreen: its check reads the offscreen and the window back; line edges are antialiased, so
      only the lines' solid middles are compared with the color map.
      pixmap_browser: cfltk has no `fl_file_chooser_callback`, so the picked file shows when the
      chooser closes (FINDINGS §9); the check saves the SVG to a temp file, never through the dialog.
      howto-drag-and-drop: the check sends the receiver the drag events, which carry no data, and
      never presses the sender (that would start a real drag).
      threads: widgets belong to the GUI thread, so the prime threads queue their lines (bounded) and
      the GUI empties the queues in batches. It peaks at about 370 MB and stays there (sampled for 30 s):
      about 90 MB with no threads started, about 230 MB with the threads not allocating, and the
      48 MB heap cap changes nothing; the per-thread cost wasn't looked into further.
      menubar: its check switched to the window's menu bar and back to the system one in one
      callback, and crashed later: FLTK only queues a widget deleted in a callback, and a new
      `Fl_Sys_Menu_Bar` deletes the old one at once, so it was freed twice. `SysMenuBar(...)` now
      refuses while the old one is queued (FINDINGS 8.12, `regress/sys_menu_bar_recreate`).
      colbrowser: reads FLTK's `rgb.txt` from `assets/` (the original takes the name from the
      command line); cfltk has no `textfont` for its browser, so the lines aren't in Courier.
      table-spreadsheet-with-keyboard-nav: its check reads the cells' colors back from the window
      (the selection yellow, totals included); clicks and keys on cells stay unchecked, as for
      table-spreadsheet (cfltk can't set event data).
      fonts, with a new `Font.fontNameAndStyle` (cfltk's `Fl_get_font_name2`, the bold and italic
      flags). Its check reads the sample's font and size from an SVG drawing of it, writes Save's
      output to a temp file without the dialog, and reads the editor's letter back from the screen:
      that needed an event-loop turn after showing the editor, or the read-back was empty and the
      pixel check silently skipped (a sabotage showed it).
      handle_keys: its terminal subclass refuses key events; cfltk's hooks can't refuse one without
      FLTK's handler running, so the port's terminal keeps the keys `Fl_Terminal` uses. Its check
      sends events with no key data and never presses Copy (the clipboard).
      file_chooser, without its PDF and PostScript previews (they run Ghostscript). The pending
      list's safety scan missed that: its pattern for `system(` didn't match `fl_system(`; fixed.
      Its "Extra Group" choice and browse icon need `add_extra` and `Fl_File_Icon`, not in cfltk.
      The check answers the chooser with its own Cancel and OK buttons.
      contrast, with new core `App.contrastMode` and `App.setContrastFunction` (cfltk's
      `Fl_set_contrast_mode`, `Fl_set_contrast_function`). Its check computes FLTK's CIELAB
      contrast independently and compares all 256 label colors in each mode; cfltk has no
      `fl_lightness`, so the port computes it in Scala.
      table (test/table.cxx, exercisetablerow): its check drives every input, check button and
      choice, reads the cells' colors back from the screen, and expects the callback FLTK runs
      for each resized row or column (`CONTEXT_RC_RESIZE`, the table being `FL_WHEN_CHANGED`).
      utf8, without its command-line starting point (argv). cfltk has none of FLTK's UTF-8
      helpers; the port uses Scala's, checked against FLTK's own case tables for its string.
      device, without its clipboard copy (safety) and its PostScript, PDF and mask operations
      (not in cfltk). Core's `Draw.drawTextBox` takes an image, so a draw hook can draw its
      widget's label and image as `draw_label()` would. The check reads the drawing back, opens and
      closes the image windows, and writes the SVG to a temp dir; it never prints.
      blocks, silent (its sound is OS audio calls) and with its high score in a temp dir. The
      check lays blocks out itself and calls the click with its coordinates (cfltk can't set event
      data); a sabotage survived until the vanishing column was one the others had to shift into.
      editor, the Programmer's Guide tutorial at its last chapter, without loading files from argv
      or the desktop; the check never opens a file chooser or picks Cut, Copy or Paste. New core
      `unsetHighlightData` turns styling off. The check's expected styles were worked out by hand
      and compared with the original C++ functions, compiled against FLTK and run on the same
      edits: removing a "/*" leaves its comment style behind, in both. Two of the check's first
      failures were FLTK's behaviour, not the port's: an insert where the last one ended joins its
      undo step, and `Fl_Flex` lays out at its first draw.
      sudoku, silent and with its game in a temp dir's preferences. Porting it found a bug in the
      original: starting a grid over doesn't leave the loop, so the remaining numbers are placed
      outside the grid (FINDINGS §12, measured on a copy of the loop); the port leaves the box. Its
      reading found one here too: `Color.average` rounded where FLTK truncates (FINDINGS §11).
      The generator starts over thousands of times per game, so the check gets a longer deadline.
      valuators (test/valuators.fl, FLUID): its check reads each log line back from the
      terminal's cells, the value in bold and formatted as C's `%g`.
      tabs (test/tabs.fl, FLUID); the check never presses "cancel" or "OK", which exit. Its pixel
      checks of the overflow modes found that drag and pulldown scroll the selected tab into view
      when drawing, and drag sits a pixel right of clip. cfltk's `do_callback` takes no reason, so a
      tab's close can't be run (FINDINGS §9). The screenshots now skip subwindows inside hidden
      groups: FLTK's list of shown windows has subwindows too, despite its comments.
      keyboard (test/keyboard.cxx with keyboard_ui.fl). Its check compares every widget with a
      table a script took from the .fl file, and the key names with the original code compiled
      against FLTK: for FL_KP itself C's `%c` writes a NUL, which ends the name. The original
      window's handle() returns 0 without passing events on; the port's hook has to run first
      (`superHandleFirst(false)`) and take mouse and focus events, or an output got the focus.
      mandelbrot (test/mandelbrot.cxx with mandelbrot_ui.fl), computing and drawing a line per idle
      call. Its check compares whole images with hashes from the original computing loop compiled
      against FLTK (gray, color, other sliders, Julia, resized), and never prints or closes the
      window, which exits. Comparing them showed an original bug: the Julia window's first lines
      are computed before its first draw, at the size with the border (FINDINGS §12).
      preferences (test/preferences.fl), its settings in a temp dir. The check reads the file
      back with a fresh object (FLTK escapes control characters in it), and starts the program
      over, as a new run would, to see the settings come back in German and in English.
      tree (test/tree.fl, FLUID), without "Load Database...", which reads a file the user picks
      (and cfltk has no `Fl_Tree::load`). cfltk binds the tree's open, close, select and deselect
      of an item by path only, can't set the default collapse icons back or give an item a
      deactivated icon (FINDINGS §9). Its check found `Tree.callbackItem` handing out an item that
      `clear()` had freed: FLTK doesn't reset it (FINDINGS 7.7, fixed in core). The original's
      "When" choice sets the opposite of its first two items (§12).
      checkers (test/checkers.cxx, its pieces from checkers_pieces.fl as PNG assets). The search
      is checked against the original's: its algorithm, compiled with a driver that plays the
      computer against itself (with ASan and UBSan, which found nothing), gave the games the check
      replays, move by move. cfltk has no `Fl::test_shortcut` (FINDINGS §9), so the port matches
      its menus' shortcuts with FLTK's rules written in Scala. The game's own "Copyright" text
      speaks of the GPL; FLTK ships the file under its LGPL header, which the port keeps.
     - The full core smoke on Linux (bundled build, Xvfb in a container), last, as planned: 315 of
        321 at first. Two were core bugs: reading back a double window FLTK hadn't drawn yet
        dereferences NULL on X11, and measuring at FLTK's starting font size, 0, gave width -1
        (each fixed with a regression test that crashed or failed on Linux before). The rest were
        checks that assumed macOS: the backend's name, alpha in read-back images, the overlay
        (X11 doesn't read it back), and a dial set far out of range, which hangs cairo (FINDINGS
        15.3-15.5). The second run found a flaky check (offscreen_test, from random lines and
        cairo's antialiasing). The system build, emulated and many times slower, found a real
        one: threads queueing GUI tasks faster than they ran starved the event loop (the queue
        drained until empty, and FLTK runs awake callbacks until its ring is), and the drain when
        a loop ends never returned. Drains are now bounded to 20 ms. The smoke harness now waits
        for windows to be exposed, and says when a deadline cut a check short. Final: 323 of 323
        bundled; 313 of 323 emulated, every failure a slow check.
     - The fp smoke and the stress test on Linux too (`SUITES` in `tools/linux/test.sh`). Stress
        found a lost wake-up, older than the drain changes: a task queued while a wake-up was
        pending relied on that drain, and when the drain's first task ran a nested loop (a modal
        dialog), the task waited behind it while the loop slept. A drain now posts a wake-up
        before a task with others queued behind it (`regress/task_behind_nested_loop`, which
        fails without it). One fp check had never run off macOS and expected the wrong layout.
        Final: bundled, everything passes; emulated, core 316 of 324, fp 168 of 169, stress
        passes, every failure a slow check.

## Key decisions, and why

| Decision | Why | Alternatives rejected |
|---|---|---|
| Bind **cfltk** (C) rather than FLTK's C++ | Scala Native's FFI is C-only. cfltk is maintained, versioned with fltk-rs, and ships prebuilt static libraries. | Our own C++ shim (more work, a second thing to maintain) |
| Use **fltk-rs as the design reference** | It solves the same problems over the same C API: ownership, callbacks, threading. Following it gives the same mental model and makes ports nearly mechanical. | Designing from scratch |
| **Generate** `fltk-sys` and the per-type ops | About 10k functions. Generation keeps them exact, and a diff against Rust's `fltk-sys` catches mistakes. | Hand-written bindings (exp/01 only) |
| **C++ owns widgets.** Handles are looked up by pointer; a deletion callback or `Fl_Widget_Tracker` marks them dead | FLTK deletes children with their parent. A GC-owned model would have to fight that. go-fltk, FLTK.jl and fltk-rs converged on the same model (research B1). | GC finalizers that delete widgets (they run on the wrong thread and race FLTK) |
| **No Scala object pointers in C.** Integer ids and registries, one static trampoline per C signature | The Scala Native GC moves nothing, but it can't see C references. Ids make stale callbacks harmless. | Passing `Ptr`s to boxed closures (zfltk-style), which leak or dangle |
| Foreign widgets wrapped by their **real class**, with hooks refused | cfltk's hook setters cast without checking (FINDINGS 8.2) | Treating every widget as `Widget` |
| **Enums are opaque `Int`s** with named constants | Conversions must be total (event 28, unknown keys). Checked against FLTK headers at generation time. | Scala `enum` (crashes on unknown values) |
| **`@blocking` on `Fl_lock` and every blocking call; lock once** | GC safepoints (FINDINGS 1.1, 1.2) | |
| **One GUI thread.** Other threads use `App.execute` / `Channel` / `gui.exec` | FLTK isn't thread-safe, and macOS requires the main thread | Locking around every call from any thread (it works, but is slow and fragile) |
| Effect layer as a **thin shell** over core | Every effectful call goes `IO` → GUI thread → core. Event data is snapshotted when a callback starts, because nested loops change it. | A separate binding |
| Examples as **ports with self-checks**, run headless-ish by a smoke driver | Every example runs in CI-like conditions, and each one asserts its own result (`selfTest`, `finalCheck`). Screenshots come from FLTK's own image surface. | Manual clicking |
| **Pinned commits everywhere** | Links never rot, and line numbers stay valid | Linking `main` |

## How to verify the whole thing

```sh
native/fetch.sh                  # prebuilt libs + fltk-sys crate (headers for bindgen)
sbt --batch "clean; compile"     # clean, because sbt 2's cache once hid a compile error
examples/upstream/smoke.sh       # 208 programs (ports, regression tests, learn checks), each self-checking
SCALANATIVE_MAX_HEAP_SIZE=32m sbt --batch stress/run   # GC + threads stress
docs/gen-examples.sh             # docs/EXAMPLES.md, plus screenshots for new examples only
```

A fresh clone was tested the same way, and regenerating the bindings gave no diff.

## Lessons about the process

- **Check incremental builds with a clean build.** A duplicate enum compiled incrementally for
  hours and broke `sbt clean compile`.
- **Use worktrees for agents.** Parallel agents in separate git worktrees, merged one at a time
  with a smoke run in between, gave very few conflicts. The one real conflict, `Draw.drawTextBox`,
  turned out to be two independent fixes of the same cfltk bug.
- **Regression tests from other people's bug trackers are cheap and valuable.** Most of the early
  regression tests (27 at the time; 42 now) come from bugs that other bindings hit. Several exposed real issues here:
  - the menu callback leak
  - the timer registry leak
  - the `Font.set` dangling string
- **Screenshots find what self-checks don't.** The first full screenshot run showed `go/crud` laid out
  sideways: Rust and FLTK disagree on `Flex` defaults (FINDINGS 8.6). Its self-test passed anyway.
- **Soak the way users run code.** The core soak drove everything from timers, the one path that
  was always inside an autorelease pool. The leak only showed when the fp layer did the same work
  from tasks. Measure native memory with the allocator's own statistics, not RSS.
- **Read the C code, not the header docs.** Most cfltk bugs in FINDINGS are visible in a few lines
  of `src/cfl_*.cpp`, but not from the headers.

## Picking this up later

Decided out of scope for now:
- Windows. Linux is built and run in containers (phase 20), all but fp-compare and the soaks;
  macOS arm64 is the one platform everything runs on.
- CI.
- Publishing.
- Reporting anything upstream. [upstream-reports.md](upstream-reports.md) stays a set of drafts.

Open ends:
- More examples. [PENDING-EXAMPLES.md](PENDING-EXAMPLES.md) has no FLTK program left pending. The
  easy ones are done; what is left is longer (over about 150 lines) or built with FLUID. Before porting
  a bigger one, read it whole and skip anything that touches files, processes, the network, the
  clipboard or argv: the examples run unconstrained on a real desktop.
- The gaps in FINDINGS §9 and §12 that cfltk has no function for (settable event data, animated
  GIF loading, among others) stay gaps until cfltk adds them.
- The fp layer covers what the 139 fp ports use. See [FP-VS-CORE.md](FP-VS-CORE.md) for its known
  limits: cancelling a dialog hides the topmost modal window, and `events` needs widgets created
  from Scala.
