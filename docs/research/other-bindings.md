<!--
Research notes, written by an AI agent that read the source code and issue trackers of other FLTK
bindings at the commits listed in section 1. Kept here so that others writing FLTK bindings can use it.
Section 3 is a snapshot taken before most of this repo's core was written; see ../FINDINGS.md for
what was later confirmed, fixed or worked around here.
Quoted code fragments belong to their projects (licenses: ../../examples/upstream/licenses/).
-->

# Lessons from other FLTK bindings, for a Scala Native binding over cfltk 1.5.24

Date: 2026-12-15. All downloaded sources were treated as untrusted data. They were read, never built or run.

> It cites no line numbers into `modules/`; what it says about this repo (section 3) is a snapshot
> of 2026-12-15, older than commit 743982f. See the **Status (2026-12-19)** note there.

**Path conventions**
- Evidence paths such as `go-fltk/widget.go:12` are relative to each project's source tree at the
  commit listed in section 1. Prepend the project's GitHub URL at that commit to follow them.
- Paths starting with `cfltk/` mean the cfltk 1.5.24 sources, as vendored in the `fltk-sys` 1.5.24
  crate (`native/fltk-sys-1.5.24/cfltk/` after `native/fetch.sh`). Claims marked "verified 1.5.24"
  were checked against that copy.
- The raw issue dumps and per-project notes the agent worked from were scratch files and are not
  part of this repository.

**Relevance tags.** Each finding is rated for a GC'd-language binding over cfltk:
- **HIGH**: likely to bite us.
- **MED**: worth handling or testing.
- **LOW**: background.

## 1. Projects examined

| Project | Language | URL | Version or commit | What it binds | GC? | Notes |
|---|---|---|---|---|---|---|
| zfltk | Zig | https://github.com/MoAlyousef/zfltk | e73965b6 (0.0.5, Zig 0.15) | **cfltk** (`@cImport`) | no | By the cfltk author. Thin wrapper: the widget struct pointer *is* the FLTK pointer. Callbacks are plain function pointers; "Ex" variants take heap user data. 35 issues read. |
| PasFLTK | Free Pascal/Delphi | https://github.com/dibok/PasFLTK | 9190f18f (1.5.23.6) | **cfltk** 1.5.23, FLTK 1.4.5 | no | Raw 1:1 `external` layer of about 28k lines, plus a Fusion theme library and heavy static-link work. Contributed `Fl_set_box_type_with_focus_cb` to cfltk (#258). |
| FLTKSharp | C# | https://github.com/ktwrd/FLTKSharp | d36e901c (WIP 2024) | **cfltk** (generated P/Invoke) | yes | The only GC'd cfltk binding found. Unfinished; mainly useful as a set of anti-patterns. |
| vfltk | V | https://github.com/chipnetics/vfltk | f285cf94 (2022) | cfltk | yes (V autofree) | Proof of concept: one example. |
| fltk-odin | Odin | https://github.com/EmpezoElJuego/fltk-odin | d5d6ee74 | **cfltk2** (different API) | no | Stub with 9 procs. |
| cfltk-c3-binding | C3 | https://github.com/LukyGuyLucky/cfltk-c3-binding- | d892e854 | **cfltk2** | no | 106 examples, mostly ports of the FreeBASIC "FLTK-C" examples, plus copies of cfltk's own C examples. |
| cfltk issues | C | https://github.com/MoAlyousef/cfltk/issues | 261 issues and PRs read | the C API we bind | | Each one was checked for whether it still applies to 1.5.24. |
| fltkhs | Haskell | https://github.com/deech/fltkhs (+ `fltkhs-demos`, `fltkhs-fluid-demos`) | 71af56f7 (0.8.0.3, 2022), demos 64ed6dfd, fluid-demos 7c0d81ca | FLTK 1.4 C++ via its own C shim (`c-src/`) + c2hs | yes (GHC) | The architectural ancestor of cfltk (Derived subclass + struct of overrides + callback trampoline). 170 issues read. |
| go-fltk | Go | https://github.com/pwiecz/go-fltk | 3e944122 (2026-05) | FLTK 1.4.5 C++ via its own `extern "C"` shim + cgo | yes (Go) | Most battle-tested GC'd binding: id registries, trackers, deletion tests. 147 issues read. |
| pyFltk | Python | https://sourceforge.net/projects/pyfltk/ (PyPI `pyfltk`) | sdist 1.4.5.0 | FLTK 1.4 C++ via SWIG directors | yes (refcount) | `CHANGES` covers 1999 to 2025. Only 3 public tracker tickets, all about the build. |
| fltk4lua | Lua | https://github.com/siffiejoe/lua-fltk4lua | d8f740d4 (2020) | FLTK 1.3 C++ | yes | The Lua GC owns widgets. 13 issues read. |
| MoonFLTK | Lua | https://github.com/stetre/moonfltk | 8c63723d (2022) | FLTK 1.3/1.4 C++ | yes | Registry-anchored objects; menu and tree items addressed by path. 33 issues read. |
| FLTK.jl | Julia | https://github.com/pjabardo/FLTK.jl | 3958fec8 (2026-11) | FLTK 1.4.5 C++ via its own flat C shim + `ccall` | yes | Closest design to ours: FLTK owns widgets, a deletion hook invalidates handles, finalizers only enqueue. |
| Lightfast (cl-fltk) | Common Lisp | https://github.com/lambda-symbolics/lightfast | 38df2965 (2026-12) | FLTK 1.4 C++ via its own C++17 bridge (integer ids) | yes (SBCL) | Very detailed notes on macOS and threading. |
| nimFLTK | Nim | https://github.com/Balans097/libFLTK | fc690ae9 (2026) | FLTK C++ via `importcpp` | (manual) | Thin; only shows pitfalls. |

Not found or not substantial: a D binding (`fldtk` is a port of FLTK to D, not a binding), OCaml, Crystal, Ruby (only a 2009 FFI binding for FLTK 1.1, and an mruby binding for 1.3.2), and Dart (2018). No Go binding over cfltk exists. `zot/go-fltk` (2010) is obsolete.

## 2. Consolidated findings (deduplicated)

### A. Callbacks, closures and user data

**A1. Never put GC object pointers in FLTK's `void*`. Use integer ids, a registry, and one static trampoline per C signature.** [HIGH]
- **Problem:** C keeps the `void*` indefinitely. A GC'd or moved object behind it gives a use-after-free.
- **Projects and handling:**
  - go-fltk keeps a global `id -> closure` map. Ids only count up and are never reused. An unknown id is a no-op, so stale ids left inside C++ objects are harmless (`go-fltk/go-fltk-main/callbacks.go:12-52`, `widget.cxx:30-32`).
  - FLTK.jl installs 5 fixed `@cfunction`s. Widgets are looked up by pointer; menu items and timeouts carry an integer id (`FLTK.jl/FLTK.jl-main/deps/fltkjl/fltkjl.cpp:105-181`, `src/core.jl:93-150`).
  - Lightfast uses widget ids plus tokens in a Lisp hash table (`lightfast/lightfast-master/src/bridge.lisp:147-163`).
  - FLTKSharp is the anti-example. It stores only the `IntPtr` from `Marshal.GetFunctionPointerForDelegate`, never the delegate, so the GC frees the thunk and FLTK calls freed memory (`FLTKSharp/FLTKSharp-main/FLTKSharp.Core/BaseFltkEventedObject.cs:14`, `FunctionPointer.cs:10-13`).
  - pyFltk INCREFs Python objects into C (browser data, callbacks) and creates cycles and leaks (`pyfltk/pyfltk-1.4.5.0/swig/macros.i:150-176`).
- **For us:** `CFuncPtr` cannot capture, so this is the natural design: the `void*` is a registry id, and an unknown id does nothing.

**A2. Free closure registrations from the C++ destructor path, not only from the binding's own `delete()`.** [HIGH]
- **Problem:** `Fl_Group` deletes its children, and the wrappers never hear about it. Every closure attached to those children leaks, and the wrappers dangle.
- **Handling:**
  - fltkhs: `~Fl_DerivedWidget()` collects every override and callback FunPtr and calls back into Haskell to free them (`fltkhs/fltkhs-master/c-src/Fl_WidgetC.cpp:11-31`, `src/Graphics/UI/FLTK/LowLevel/Base/Widget.chs:177-191`, PRs #103/#104).
  - go-fltk: the `EventHandler<T>` destructor fires deletion handlers, and `onDelete` unregisters every closure (`go-fltk/go-fltk-main/event_handler.h:33-37`, `widget.go:102-125`). Its tests assert that **every global map is empty** after parent deletion (`widget_deletion_test.go`, `testGlobalMapsEmpty`).
  - FLTK.jl: the `JlW<T>` destructor calls `g_on_delete`, which drops the registry entry and sets the handle to `C_NULL` (`fltkjl.cpp:140-170`, `src/core.jl:56-67`).
  - zfltk never frees its per-callback heap containers (`zfltk/zfltk-main/src/widget.zig:90-110,291-340`, `menu.zig:117-122`; issue https://github.com/MoAlyousef/zfltk/issues/36).
- **cfltk specifics (verified 1.5.24):**
  - `X_set_deletion_callback` is a **single slot** (`cfltk/include/cfltk/cfl_macros.h:415-420`). The binding should own it and fan out to user listeners itself.
  - It fires from `~Widget_Derived` **before** `~Fl_Group` destroys the children (`cfltk/include/cfltk/cfl_widget.hpp:105-109`), so the children fire their own deleters afterwards.
  - `resize_data` now has a getter (cfltk #260) but no deleter, so free it from the deletion callback.

**A3. Replacing a callback: release the old one safely, and use one registry.** [HIGH]
- fltkhs frees the old FunPtr immediately. A callback that replaces itself frees the code that is currently running (`Base/Widget.chs:528-535`). The C++ side also leaks the previous `C_to_Fl_Callback` on every `setCallback` (`c-src/Fl_WidgetC.cpp:304-316`).
- go-fltk bug: `onDelete` unregisters the draw handler id from the plain-callback map. The draw closure leaks, and an unrelated callback with the same numeric id could be removed (`go-fltk/go-fltk-main/widget.go:115-117` vs `:135-137`).
- **Lesson:**
  - Release lazily if the callback is replaced during its own dispatch.
  - Use a single registry, or typed handles, so cleanup cannot hit the wrong table.
  - Test that the registry is empty after teardown.

**A4. Timeouts: FLTK identifies them by `(cb, data)`; free, repeat and remove are easy to get wrong.** [HIGH]
- **FLTK behaviour:**
  - `Fl::remove_timeout(cb, NULL)` removes **every** timeout using `cb`. With a single trampoline, always pass a unique non-NULL `data`. MoonFLTK uses one FLTK timer plus a wheel on the Lua side because of this (`moonfltk/moonfltk-master/src/handlers.cc:30-66`).
- **zfltk:**
  - Leaked one container per timeout (#42).
  - The fix frees it after it fires (`zfltk/zfltk-main/src/app.zig:228-247`, PR #43).
  - The fix still leaks on `remove_timeout`, and it frees data that a `repeat_timeout` from inside the callback still uses.
- **fltkhs:** each add or repeat allocates a new FunPtr that the user must free. The official `threads.hs` calls `repeatTimeout` every 25 ms and leaks 40 adjustors per second (`fltkhs/fltkhs-master/src/Graphics/UI/FLTK/LowLevel/FL.chs:369-421`, `fltkhs-demos/fltkhs-demos-master/src/Examples/threads.hs:53,69`).
- **pyFltk:** `remove_timeout` never matched, because a new struct was allocated per add. It was fixed by keeping a `{func, data}` list (`pyfltk/pyfltk-1.4.5.0/swig/Fl.i:150-345`, `fltk/test/timeout_bug.py`, `CHANGES:417`).
- **go-fltk:** has no `RemoveTimeout`/`HasTimeout` at all (`go-fltk/go-fltk-main/fltk.go:213-234`, TODO).
- **Good patterns:**
  - FLTK.jl calls `repeat_timeout` **before** running the user function, so an exception cannot kill the repetition (`src/core.jl:131-147`).
  - Lightfast **looks the timer id up again after** the user callback, because the callback may have removed it, and only then repeats (`native/cl_fltk_bridge_events.cpp:47-68`).
- **Lesson:** one tracked handle per logical timer. Free it on fire without repeat, or on explicit removal; never on repeat. Pass the same handle to `Fl_repeat_timeout`/`Fl_remove_timeout`.

**A5. C callbacks with no user data (box types, text-editor key functions) need tables of static trampolines.** [HIGH]
- go-fltk macro-generates `_go_drawBox0` to `_go_drawBox255` (`go-fltk/go-fltk-main/fltk.cxx:34-124`, `fltk.go:44-61`).
  - History: PR #14 (only the first 18 box types could be styled), PR #143 (256 entries), and issue #138 (256 exported symbols bloat the linker command line).
  - Off-by-one at `fltk.go:54` (`> 256`).
- fltkhs reimplemented the `Fl_Text_Editor` key-binding table to attach closures (`c-src/DerivedText_Editor.h:1-80`).
- PasFLTK's Fusion theme uses global state for box draw functions.
- **cfltk:** `Fl_set_box_type_cb` and `Fl_set_box_type_with_focus_cb` (`cfltk/include/cfltk/cfl.h:328`) and the text-editor key functions take no data. A Scala `CFuncPtr` cannot capture, so we need a fixed set of trampolines indexed by box type, or a `(editor, key) -> closure` map.

**A6. Exceptions and errors must never unwind through FLTK frames.** [HIGH]
- pyFltk throws `Swig::DirectorMethodException` through FLTK dispatch (`swig/macros.i:126-134`).
- fltk4lua and MoonFLTK `longjmp` via `lua_error` from draw, handle and callbacks (`lua-fltk4lua/lua-fltk4lua-master/src/f4l_widget.cxx:36-41`, `moonfltk/moonfltk-master/src/subclass.cc:45-58`).
- go-fltk tests deliberately panic through `Run()` (`text_test.go:8-35`).
- FLTK internal state (pushed, grabbed or focused widget, event number) is left half-updated.
- fltkhs: an uncaught exception from a partial enum conversion on the Fn/brightness key killed apps (https://github.com/deech/fltkhs/issues/148, PR #153).
- **Good pattern:** FLTK.jl catches and logs everything ("must never unwind through C++"), and its CI fails when the output contains "Error in FLTK" (`src/core.jl:69-150`, `CLAUDE.md`).
- **For us:** Scala Native exceptions use the C++ unwinder, so wrap every trampoline in a catch-all and report or rethrow after `Fl_run` returns.

**A7. All int-to-enum conversions must be total.** [HIGH]
- **Event 28:** cfltk sends synthetic event 28 to a top-level window on resize (`cfltk/include/cfltk/cfl_widget.hpp:58-65`; FLTK's enum ends at 27). zfltk crashed on it and added a `FILLER` member (`zfltk/zfltk-main/src/enums.zig:328-331`).
- **Custom events:** apps send their own event numbers, e.g. PasFLTK `Fl_handle(31, win)` (`PasFLTK/PasFLTK-main/examples/handler2/handler2.lpr:28`).
- **Keys:** unrecognised keys and code points (fltkhs #148, fixed with a `Kb_Unrecognized` fallback, `src/Graphics/UI/FLTK/LowLevel/Utils.hs:308-318`).
- **Mouse buttons:** a hand-written enum had middle and right swapped (fltkhs #133).
- **For us:** keep events, keys, colours and box types as opaque ints with named constants, and add a few tests that compare constants with the cfltk headers.

**A8. The binding must be the sole owner of the `user_data` slot. Never decode `user_data` of widgets you didn't create.** [HIGH]
- fltkhs keeps its callback context in `user_data`. Setting user data with no callback attached, followed by `get_callback`/destructor, casts the user's pointer to `C_to_Fl_Callback*` and frees garbage (`c-src/Fl_WidgetC.cpp:333-351`, `Fl_CallbackC.cpp:6-15`).
- pyFltk's `Fl_Group::child` typemap reads any child's `user_data` as a `CallbackStruct*` to recover the Python type (`swig/Fl_Group.i:39-50`).
- pyFltk's `Fl_Browser` data stores the C pointer of SWIG objects and casts it back to `PyObject*` (`swig/Fl_Browser.i:59-130`), which is type confusion.
- **Lesson:** keep user-level data in a side table keyed by native pointer. Do not expose raw `set_user_data` next to closure callbacks.

**A9. Do not capture per-thread or per-fiber context in C callbacks.** [MED]
- MoonFLTK issue #5: a callback registered inside a coroutine stored that coroutine's `lua_State`, which was then collected (https://github.com/stetre/moonfltk/issues/5).
- fltk4lua silently drops callbacks fired outside `run`/`wait`/`check`, such as `do_callback` from plain code (`src/fltk4lua.hxx:78-112`).
- **For us:** callbacks must resolve their context through a global registry, never a fiber-local.

### B. Widget ownership, deletion and identity

**B1. Choose one ownership model. "FLTK owns widgets, a delete hook invalidates the wrapper" works best.** [HIGH]
- **FLTK owns:**
  - FLTK.jl: stale handles raise `ArgumentError` instead of crashing (`src/core.jl:24-29,56-67`).
  - go-fltk: `Fl_Widget_Tracker` per wrapper, and `ptr()` panics with `ErrDestroyed` (`widget.go:13-52`).
  - fltkhs.
- **GC owns:** fltk4lua and MoonFLTK. The parent's table references its children. The group finalizer `remove()`s its children before deleting itself, so there is no double delete (`lua-fltk4lua/lua-fltk4lua-master/src/fltk4lua.cxx:292-304`, `moonfltk/moonfltk-master/src/group.cc:28-43,179-188`).
- **Toggle ownership:** pyFltk flips SWIG `thisown` on add/remove (`swig/macros.i:48-81`, `swig/Fl_Group.i:18-22`). Children deleted by FLTK leave proxies that dangle undetected (`fltk/test/child_bug.py`, `test/delwin.py`).
- **For cfltk:** the deletion callback and `Fl_Widget_Tracker` give us the FLTK.jl/go-fltk model directly.

**B2. Liveness and identity need one canonical handle per native pointer, or pointer-based equality.** [HIGH]
- fltkhs allocates a new malloc'd box every time a pointer comes back from C. `destroy` nulls only the box it was called through, so all other handles dangle (`src/Graphics/UI/FLTK/LowLevel/Fl_Types.chs:270,536-539`, `Utils.hs:183-191`). Only 34 of 56 `Destroy` instances null even that box.
- Equality compares box addresses, so `FL.modal == myWindow` never matched (https://github.com/deech/fltkhs/issues/142, still open; the correct `refPtrEquals` exists but is not the default).
- pyFltk `child(i)` returns a fresh proxy each time (`test/child_bug.py`).
- **For us:** wrappers returned from `parent()`, `child(i)`, `Fl_focus`, `Fl_modal` and callback arguments need `equals`/`hashCode` on the native pointer, or canonicalisation through the registry. Liveness must come from a tracker or the deletion hook, not a per-wrapper flag.

**B3. Deleting a widget from inside its own callback: use deferred `Fl_delete_widget`, and flush before exit.** [HIGH]
- cfltk `X_delete` is an immediate, unlocked `delete` (`cfltk/include/cfltk/cfl_macros.h:250-252`).
- PasFLTK's `deleter` example deletes the button from its own callback (`PasFLTK/PasFLTK-main/examples/deleter/deleter.lpr:20-27`), and the c3 port does the same. It works only by luck. pyFltk's `test/delwin.py` and Lightfast's `clfl_widget_destroy` (`native/api_core.cpp:212-226`) do the same plain delete.
- **Good patterns:**
  - fltk4lua switches to `Fl::delete_widget` when a finalizer runs while a callback is active, and runs `Fl::check()` in an atexit hook to flush deferred deletes (`src/fltk4lua.cxx:279-297,508`).
  - FLTK.jl and go-fltk always use `Fl::delete_widget` (`fltkjl.cpp:263`, `go-fltk/go-fltk-main/widget.cxx:24-26`).
- **Subtlety (go-fltk):** after a deferred delete the tracker still reports "exists" until the next `wait`. Mark the wrapper dead yourself if you want immediate semantics (`widget.go:126-144`, `widget_deletion_test.go:238-240`).

**B4. GC finalizers or cleaners must never call FLTK. Queue the work and drain it on the GUI thread.** [HIGH]
- FLTK.jl's image and text-buffer finalizers only push the pointer onto a queue, using `trylock` on a spin lock and re-registering themselves if the lock is busy, so they never block inside the GC (`src/core.jl:152-190`). The queue is drained after every `fl_run` iteration, `fl_wait` and `fl_check` (`src/app.jl:13-34`).
- go-fltk uses no finalizers at all. Its tracker-only "borrowed" wrappers leak one `Fl_Widget_Tracker` each (`widget.go:33-36`, `group.go:42-61`). That is a place where a finalizer would be safe, because freeing a tracker is fine at any time.

**B5. "Foreign" widgets that FLTK created internally must not get cfltk hooks: the unchecked cast corrupts memory.** [HIGH]
- **Problem (verified 1.5.24):** these cfltk functions cast to `X_Derived*` without checking: `X_handle`, `X_draw`, `X_resize_callback`, `X_set_deletion_callback`, `X_super_*`, `X_delete` and `X_resize` (`cfltk/include/cfltk/cfl_macros.h:250-287,415-435`).
- **Affected widgets:**
  - `Fl_Input_Choice`'s input and menu button (cfltk PR #85)
  - `Fl_Scroll` and `Fl_Browser` scrollbars
  - dialog windows
  - any `Fl_Group_child` the binding didn't create
- **Handling elsewhere:**
  - FLTK.jl returns a `ForeignWidget` with no callbacks and no tracking (`src/core.jl:31-45`).
  - go-fltk uses `initUnownedWidget`, plus a `dynamic_cast` that returns 0 so Go panics with "this widget does not support ..." (`widget.cxx:33-67`, `input_choice.go:21-24`).
  - zfltk re-types `child()` results and allows hooks on them (`zfltk/zfltk-main/src/widget.zig:237`: "TODO: fix, this causes pointer issues").
- **For us:** check with `X_from_derived_dyn_ptr` (`cfl_widget.hpp:50-52`) before enabling hooks. Otherwise return a foreign wrapper.

**B6. Always call the concrete class's hook symbol (`Fl_Button_handle`, not `Fl_Widget_handle`).** [HIGH]
- `Widget_Derived<T>` puts its hook fields after `T`, so their offsets depend on `T`.
- `Fl_Widget_handle` on an `Fl_Button*` writes at `Fl_Widget` offsets, which is memory corruption.
- zfltk resolves the symbol at compile time (`@field(c, ptr_name ++ "_handle")`, `zfltk/zfltk-main/src/widget.zig:284,298,313,328`).
- The same applies to `_delete`, `_set_deletion_callback`, `_super_*` and `_resize_callback`.
- `Fl_Widget_set_callback` is fine, because it uses the non-virtual `Fl_Widget::callback`.

**B7. Widget tracking details.** [MED-HIGH]
- fltkhs registers **the address of a stack local** with `Fl::watch_widget_pointer`, so FLTK later writes NULL into a dead stack frame (`fltkhs/fltkhs-master/c-src/Fl_C.cpp:597-606`). Watched slots must be stable native memory, never stack or GC memory.
- FLTK scans its watch list linearly on every widget deletion. go-fltk creates one tracker per widget, which makes mass deletion O(n²). Worth measuring with thousands of widgets.

**B8. Child iteration pitfalls.** [MED]
- `Fl_Group::remove(i)` shifts later children down, and when the count goes from 2 to 1 it frees `array_` and stores the child inline, so a cached `array()` pointer dangles (MoonFLTK PR #10, "bugfix memory corruption", https://github.com/stetre/moonfltk/pull/10). Remove by index **backwards** (`moonfltk/.../src/group.cc:28-43`, `lua-fltk4lua/.../src/fltk4lua.cxx:300-304`).
- `Fl_Scroll` counts its two scrollbars as its last children. Removing all children by index removed them too (https://github.com/pwiecz/go-fltk/issues/105). MoonFLTK skips `&scrollbar`/`&hscrollbar` (`group.cc:45-62`). Use `Fl_Scroll::clear()`, which keeps them.

**B9. Implicit parenting through `Fl_Group::current()`.** [MED]
- A widget created while some group is still open (left open by a callback or dialog) lands in that group.
- Lightfast saves `current()`, sets it to null, constructs the widget, restores `current()`, then adds the widget to an explicit parent (`native/api_core.cpp:127-151`).
- FLTK.jl always calls `end()` after each do-block.
- Relevant to effect-driven UI construction.

### C. Strings

**C1. Returned `char*` is either caller-frees or borrowed. Classify every function.** [HIGH]
- **Caller-frees (malloc'd):** `Fl_Text_Buffer_text`, `text_range`, `selection_text`, `line_text` and similar (`cfltk/src/cfl_text.cpp:345-348`). Free them with `Fl_free_str` (`cfltk/src/cfl_term.cpp:922-924`).
  - Leaked by zfltk (`zfltk/zfltk-main/src/text.zig:57-59,76-78`), fltkhs (`c-src/Fl_Text_BufferC.cpp:47-55`) and nimFLTK (`src/nimFLTK.nim:862`).
  - Fixed in go-fltk PR #78 (`text.go:139-177`).
- **Borrowed, invalidated by the next mutation:** `label`, `tooltip`, `Fl_Input_value`, `Fl_Browser_text`, `Fl_Menu_Item_label`, `event_text`.
- **Static buffer, copy immediately:** `Fl_input`/`Fl_password` results.
- **For us:** encode "owned vs borrowed" per function in the generator.

**C2. Setters that keep the caller's pointer.** [HIGH]
- **cfltk 1.5.24, borrowing (no copy):**
  - `X_new(x,y,w,h,label)` (`cfltk/include/cfltk/cfl_macros.h:117-124`)
  - `Fl_Menu_Item_set_label` (`cfltk/src/cfl_menu.cpp:276-278`)
  - `Fl_Menu_Item_new(char**, n)` (`cfl_menu.cpp:201-209`)
- **cfltk 1.5.24, copying:** `X_set_label` and `set_tooltip` (`cfl_macros.h:145-147,178-180`), and menu `X_add` (`cfl_menu.cpp:17-25`).
- **FLTK-level borrowing setters:**
  - `Fl::set_font`
  - `Fl_Tooltip::enter_area`
  - `Fl_File_Chooser` constructor strings
  - `Fl_Spinner::format`
  - `Fl_Browser::column_widths`
  - `Fl_Window::iconlabel`
  - `Fl_Menu_::copy`, which copies items but not label strings
  - `Fl_Window::show(argc, argv)`
- **How others handled it:**
  - go-fltk deliberately leaks constructor labels and `set_font` names, and keeps `enter_area` and file-chooser strings alive (`fltk.go:82-89,113-118`, `tooltip.go:31-41`, `file_chooser.go:13-62`).
  - fltkhs `strdup`s and sets `FL_COPIED_LABEL` so FLTK frees the string (`Base/Widget.chs:196-218`).
  - FLTK.jl keeps per-widget `strbuf` and `colw` (`fltkjl.cpp:143-146,467,556-562`).
  - pyFltk keeps `self.my_label` to "cheat garbage collection" (`CHANGES:487`, bug 1783049; `swig/Fl_Widget.i:26-40`).
  - pyFltk `strdup`s menu labels: "Yes, this is a memory leak" (`swig/setMenu.i:44-56`).
  - zfltk `MenuItem.setLabel` passes temporaries through, which dangles (`zfltk/zfltk-main/src/menu.zig:190-192`).
  - FLTKSharp allocates a new HGlobal on every label set (`FLButton.cs:265-270`).
- **For us:** construct with a NULL label and then call `X_set_label`. Menu-item labels set after creation need storage owned by the binding.

**C3. NULL returns.** [HIGH]
- `Fl_Native_File_Chooser_filename(s)` returns NULL for empty or cancelled results (`cfltk/src/cfl_dialog.cpp:29-44`, PR #251, after GTK crashed in `strcmp`). zfltk `span`s it unchecked (`zfltk/zfltk-main/src/dialog.zig:62-67`).
- Browsers are **1-based**: `Fl_Browser_text(b, 0)` is NULL. The c3 example comments that "the app will crash if line=0" (`c3-cfltk/cfltk-c3-binding--main/examples/fl_file_browser01.c3:16-17`).
- The `deletedText` argument of text-buffer modify callbacks may be NULL (`go-fltk/go-fltk-main/text.cxx:184-187`).
- **For us:** null-check every `const char*` return and map it to `Option` or an empty string.

**C4. Encoding.** [MED]
- Always encode as UTF-8 explicitly.
- fltkhs `setLabel` used the locale encoding (`Base/Widget.chs:332-334`).
- FLTKSharp marshals with ANSI/Auto (UTF-16 on Windows) and declares `StdCall` (`InternalHelper.cs:30-52`, `CFltkNative.Generated.cs:9`).
- Decode leniently. fltkhs `decodeUtf8'` + `error` threw on invalid bytes from inside callbacks (`Utils.hs:348-354`).
- FLTK `Fl_Menu_::add` limits labels to fewer than 1024 bytes (`lua-fltk4lua/.../src/f4l_menu.cxx:343-346`).

**C5. Dialog formatting and arguments.** [MED]
- **Format injection:** passing user text as the printf format of `fl_alert`/`fl_choice`/`fl_input` crashes on `%` (fltkhs #140, PRs #139/#141; go-fltk uses `"%s"`, `dialogs.cxx:7-12`). **Verified 1.5.24:** cfltk already formats with `"%s"` in `Fl_message`/`Fl_alert`/`Fl_choice*`/`Fl_input*` (`cfltk/src/cfl_dialog.cpp:111-182`), so we must *not* escape `%` ourselves.
- **New observation (1.5.24):** `Fl_choice`, `Fl_choice_n`, `Fl_choice2` and `Fl_choice2_n` call `strlen(b2)` unconditionally (`cfl_dialog.cpp:135,149,158,167`). Passing NULL for the third button crashes; pass `""` instead.
- go-fltk off-by-one: `ChoiceDialog` panics with 3 options (`dialogs.go:18-21`).

### D. Images

**D1. cfltk `set_image`, `set_deimage` and browser `set_icon` COPY the image; the caller keeps the original.** [HIGH]
- **Verified 1.5.24:** `bind_image(image ? image->copy() : nullptr)` (`cfltk/include/cfltk/cfl_macros.h:253-255,384-387`; `cfltk/src/cfl_browser.cpp:75-79`).
- A finalizer or explicit close on our image is therefore safe after `set_image`.
- `X_image()` returns the widget's own copy, so it must be wrapped as non-owning.
- Bindings over raw FLTK must keep the image alive instead: go-fltk dangles (`widget.go:184-189`), FLTK.jl keeps `_refs[:image]` (`src/widget.jl:181-195`).
- zfltk's `image.zig` example leaks the original.

**D2. Copying a scaled image resamples it to the drawing size, which loses HiDPI data.** [MED]
- `Fl_Image::copy()` is `copy(w(), h())` (`cfltk/fltk/FL/Fl_Image.H:266`).
- After `scale()`, `w()`/`h()` is the drawing size, so `img.scale(...)` followed by `set_image(img)` stores a downsampled bitmap. The Retina pattern "load at 2x, scale to 1x" goes blurry.
- **Workaround:** scale the widget's copy after `set_image`.
- This comes from reading the source, not from an issue report. Test it on Retina.

**D3. Pixel buffers: `Fl_RGB_Image_new` copies, `Fl_RGB_Image_from_data` borrows.** [HIGH]
- **Verified 1.5.24:** `cfltk/src/cfl_image.cpp:143-169`. The copy behaviour came from cfltk PRs #137/#171.
- Never pass GC-heap array storage to `_from_data`.
- **Elsewhere:**
  - fltkhs pins a Vector, constructs the image and `copy()`s it, leaking the temporary (`src/Graphics/UI/FLTK/LowLevel/RGBImage.chs:29-42`).
  - FLTK.jl copies and sets `alloc_array = 1` (`fltkjl.cpp:693-700`).
  - go-fltk does the same (`image.cxx:102-109`).
  - pyFltk releases the Python buffer immediately and keeps the raw pointer, which dangles (`swig/Fl_Image.i:24-34`).
- **Reading pixels:** image data contains NUL bytes, so copy it by explicit length using `data_w()*data_h()*d()`, not `w`/`h` (MoonFLTK PR #20, https://github.com/stetre/moonfltk/pull/20).

**D4. Shared images are released, not deleted. Release them deterministically.** [HIGH]
- **Verified 1.5.24:** `image##_delete` is `self->release()` (`cfltk/src/cfl_image.cpp:87-89`), and the browser releases its icons (cfltk #262, fltk-rs#1701).
- A double close (finalizer plus explicit close) is still a double release. Guard it with an idempotent closed flag.
- MoonFLTK issue #23: assigning a new PNG to a box every frame grew memory until GC ran, and X server memory dropped only after `uncache()` (https://github.com/stetre/moonfltk/issues/23). Animated or replaced images need prompt release, not GC timing.
- FLTK.jl releases when `Fl_Shared_Image::get()` reports `fail()` (`fltkjl.cpp:688-705`).

**D5. Window icons.** [MED]
- Setting an icon froze or hid the app on Windows. fltkhs now copies the image before `icon()` (https://github.com/deech/fltkhs/issues/152, PR #155, `Base/Window.chs:324-333`). Test icons on Windows.

**D6. Offscreens and OpenGL on HiDPI.** [MED]
- `fl_create_offscreen` needs `fl_open_display()` first (`go-fltk/go-fltk-main/drawings.cxx:437-440`), and offscreens must be rescaled when the scale changes (`fl_rescale_offscreen` replaces the handle).
- go-fltk's OpenGL example forces every screen scale to 1.0 and disables Ctrl+/- scaling "as we don't handle it well" (`examples/opengl/main.go:32-36`).
- **For us:** expose `pixel_w`/`pixel_h`/`pixels_per_unit` for `glViewport`. `Fl_init_all` already calls `use_high_res_GL(1)`.

### E. Menus

**E1. Menu item callbacks leak on `remove`/`clear`.** [HIGH]
- go-fltk unregisters only on widget deletion (`menu.go:24-40,87-94`) and leaks the icon `Fl_Multi_Label` (`menu.cxx:18-29`).
- fltkhs never frees per-item contexts (`c-src/Fl_Menu_C.cpp:508-552`).
- pyFltk allocates a `CallbackStruct` per item and never frees it (`swig/Fl_Menu_.i:92-98`).
- zfltk `addEx` leaks (`menu.zig:117-122`).
- FLTK.jl frees per-item callback ids in the widget delete hook (`src/core.jl:58-64`).
- **For us:** keep a per-menu registry and release it on `remove`, `clear` and delete.

**E2. `Fl_Menu_Item*` pointers and indices shift on add/insert/remove.** [HIGH]
- MoonFLTK has no item objects at all: menu items and tree items are addressed by **path** (`moonfltk/moonfltk-master/doc/menu.adoc:12-19`, `doc/tree.adoc:9-14`).
- fltk4lua:
  - keeps a mirror table that includes the auto-created submenu items and terminators;
  - finds the callback by `value()` index;
  - makes the menu **read-only while one of its callbacks runs**, because a reallocation would invalidate the item being dispatched (`src/f4l_menu.cxx:35-45,215-265`).
- fltkhs `addAndGetMenuItem` re-marshals the whole menu on each add: 32k calls for 8k items (https://github.com/deech/fltkhs/issues/166).
- `Fl_Menu_Item_delete` is `delete[]` and only valid for arrays from `Fl_Menu_Item_new`, never for items obtained from a menu widget (`cfltk/src/cfl_menu.cpp:243-245`).

**E3. FLTK does not bounds-check menu indices; menu crashes and fixes.** [MED]
- `Fl_Menu_::mode(-1)` reads out of bounds; FLTK.jl guards it (`fltkjl.cpp:495-505`).
- `popup()` on an empty `Fl_Menu_Button` segfaults (https://github.com/pwiecz/go-fltk/issues/64; guarded with `size() > 0`, `menu.go:179-185`).
- Rebuilding a submenu and then navigating it with the keyboard crashed (https://github.com/pwiecz/go-fltk/issues/95).
- Don't process the terminator item (MoonFLTK PR #19).
- An item with no callback should fall through to the widget callback (MoonFLTK PR #17; FLTK.jl uses id 0 for "none").

**E4. macOS system menu bar.** [MED]
- A second `Fl_Sys_Menu_Bar` deletes the first, which leaves a registry entry pointing at a dead widget.
- Call `fl_open_display()` before creating it.
- FLTK adds the Window menu when the first window is shown, so fill the bar before that.
- Source: Lightfast `README.md` "macOS" and `native/api_core.cpp:157-210`.

### F. Text widgets

**F1. `Fl_Text_Display` does not own its buffer but uses it in its destructor.** [HIGH]
- The buffer must outlive every display attached to it. Detach with `set_buffer(null)` before deleting the buffer.
- **Handling:**
  - FLTK.jl stores the buffer in `_refs[:buffer]` and queues buffer finalization to the GUI thread (`src/widgets.jl:452-506`).
  - pyFltk disowns the buffer forever, which leaks but is safe (`swig/Fl_Text_Display.i:38-44`).
  - go-fltk keeps no reference, and `Buffer()` returns a fresh wrapper that has lost its handler ids (`text.go:298-329`).
  - zfltk auto-creates a buffer per display and leaks it (`text.zig:197-214`).

**F2. Style tables: `set_highlight_data` allocates a new `Style_Table_Entry[]` on every call and never frees the old one.** [MED]
- Verified 1.5.24: `cfltk/src/cfl_text.cpp:88-108`. The first style char is always `'A'`.
- zfltk copies into fixed 28-entry stack arrays with no bounds check, so more than 28 styles overflows (`zfltk/zfltk-main/src/text.zig:260-277`).
- go-fltk and pyFltk leak the table on purpose (`go-fltk/go-fltk-main/text.cxx:320-329`, `pyfltk/.../swig/Fl_Text_Display.i:71-75`).
- **For us:** set it once per display, and keep the style buffer alive while it is attached.

**F3. Keep modify and predelete callback registrations in our own registry.** [HIGH if we support removal]
- FLTK's internal lists also hold `Fl_Text_Display`'s own C++ callbacks. fltkhs frees *all* of them as Haskell FunPtrs, including FLTK's (`c-src/Fl_Text_BufferC.cpp:3-31`; https://github.com/deech/fltkhs/issues/146 shows a constructor self-assignment bug).
- pyFltk keeps a linked list keyed by `(func, data, buffer)` (`swig/Fl_Text_Buffer.i:24-125`).

**F4. Regression candidates.** [MED]
- Ctrl+Z on an editor with empty undo history crashed (https://github.com/pwiecz/go-fltk/issues/92).
- A trivial custom `handle` on `Fl_Text_Display` broke drag-selection, while the same handler on `Fl_Text_Editor` worked (https://github.com/deech/fltkhs/issues/98).

### G. Browsers, tables and trees

**G1. Tree items are raw pointers owned by the tree.** [MED]
- `remove`, `clear` and `clear_children` silently invalidate them (`go-fltk/go-fltk-main/tree.go:28-50`). MoonFLTK uses paths instead.
- Right-click does not select a tree item, so context menus need `find_clicked` in a custom handle (https://github.com/deech/fltkhs/issues/167). The make-tree demo showed only the root (fltkhs #11).

**G2. Browser per-line data.** [MED]
- go-fltk stores ids as `void*` data (`browser.go:20-74`), but its `icons` map is keyed by line number and goes stale after insert/remove (`:15,119,153-160`).
- **For us:** key Scala-side data by a stable handle, not by line index.

**G3. Hand-maintained "free list" drifted from the struct it mirrors.** [LOW-MED]
- fltkhs's table destructor passes an uninitialised slot (`set_rows`) to `freeHaskellFunPtr` (`c-src/Fl_CallbackC.cpp:217-231` vs `Fl_Types.h:545-563`).
- **For us:** generate such lists, or use a per-widget registry.

**G4. `Fl_Box` never calls its callback on click.** [LOW]
- Users need a handle override (https://github.com/pwiecz/go-fltk/issues/23).

### H. Custom draw and handle, look and feel

**H1. cfltk `handle` semantics.** [HIGH]
- By default the built-in `T::handle` runs first, then the user handler, and the results are OR'ed. Returning true does **not** suppress default behaviour.
- `X_super_handle_first(w, 0)` switches to "user first; if it returns 1, skip `T::handle`".
- Verified 1.5.24: `cfltk/include/cfltk/cfl_widget.hpp:70-89`, defaults at `:26-28`. PR #231 changed the default and PR #232 reverted it to a flag.
- go-fltk chose "user first" (`event_handler.h:39-47`). Its users were surprised that a window handler only saw keys the focused `Fl_Input` didn't consume (https://github.com/pwiecz/go-fltk/issues/65).

**H2. cfltk `draw` semantics.** [MED]
- With the defaults (`super_draw = true`, `super_draw_first = true`) the base draw runs and the user draws on top.
- `super_draw_first(0)` makes the user draw run first; `super_draw(0)` replaces the base draw entirely (cfltk #218, `cfl_widget.hpp:90-103`).
- go-fltk originally painted the base over the custom drawing. It switched to "replace", passing a `drawBase` thunk to the user (PR #79, `event_handler.h:49-59`).
- **For us:** expose all three modes: underlay, overlay and replace.

**H3. Calling the base implementation must not re-enter the trampoline.** [LOW]
- pyFltk had a stack overflow from a director override calling the base method through the proxy (`CHANGES`, 2003).
- FLTK.jl's `super_draw` calls `T::draw` directly (`fltkjl.cpp:150-166`).

**H4. Lazily registered box and label types must be forced before use.** [HIGH]
- `FL_ROUND_UP_BOX`, `FL_GTK_*`, `FL_PLASTIC_*`, `FL_SHADOW_LABEL`, `FL_MULTI_LABEL` and others are macros that call `fl_define_FL_*()`. Passing the bare enum value draws nothing or garbage.
- FLTK.jl forces them all in `fljl_init` (`fltkjl.cpp:125-136`). cfltk has `Fl_init_all` (`cfltk/src/cfl.cpp:458-475`).
- cfltk issues #259/#261 (open) report that `Fl_init_all` called `fl_define_*` functions FLTK had removed, causing link errors. Keep a link test.

**H5. Custom box types come in up/down pairs.** [MED]
- PasFLTK: "If you set custom BoxType for button then it expect custom DownBox with ID +1 otherwise there is SIGSEGV" (`PasFLTK/PasFLTK-main/src/pfl_fusion_style.pas:949`).
- PasFLTK's patch for the focus-callback variant differs from cfltk 1.5.24's final signature: the first parameter is `int` in cfltk.

**H6. Black is not RGB 0.** [MED]
- `Fl_Color` 0 is the `FL_FOREGROUND_COLOR` index, and RGB black (`0x00000000`) is the same value, so "black" follows foreground changes.
- zfltk maps RGB(0,0,0) to `FL_BLACK` (56) (`zfltk/zfltk-main/src/enums.zig:109-148`, PR #8). A closed colour enum also broke custom RGB values (zfltk #4).

### I. Threads, event loop and re-entrancy (most relevant to the cats-effect/fs2 layer)

**I1. Call `Fl::lock()` exactly once, on the main thread, before `run`.** [HIGH]
- `Fl::awake` does nothing before that.
- go-fltk users saw no updates from goroutines until `Lock()` was called first (https://github.com/pwiecz/go-fltk/issues/9; `examples/7GUIs/timer/main.go:23`).
- Lightfast: a second lock taken on the GUI thread is never released (`native/api_runtime.cpp:26-48`).

**I2. Awake queue semantics.** [HIGH]
- The `Fl::awake(cb, data)` ring holds **1024** entries (`cfltk/fltk/src/Fl_lock.cxx:67`). When it is full the call returns an error and the item is dropped, and the caller must free the payload.
  - MoonFLTK PR #3 frees on failure (`moonfltk/moonfltk-master/src/fl.cc:101-190`).
  - go-fltk leaks the registry entry (`fltk.go:156-159`).
- `Fl_awake_msg`/`Fl_thread_msg`: NULL means "no message", so a message of value 0 is lost. zfltk examples all note "Can't begin with Zero!" (`zfltk/zfltk-main/examples/channels.zig:8-12`).
- On POSIX the message is a single static slot that each pipe read overwrites (`cfltk/fltk/src/drivers/Posix/Fl_Posix_System_Driver.cxx:370-392`). A message not drained after every `wait` is lost.
- **Good pattern:** Lightfast coalesces bursts with an atomic `pending` flag, "so a burst of wakes costs one callback rather than filling FLTK's awake ring". It **never frees an entry that may still be queued** (`native/api_runtime.cpp:11-24,137-165`).
- **For us:** keep payloads in our own thread-safe queue and use awake only as a wake-up.

**I3. cfltk takes `Fl::lock()` on nearly every call (verified 1.5.24, `cfltk/include/cfltk/cfl_lock.h`).** [HIGH]
- The first cfltk call implicitly creates FLTK's awake pipe.
- Each call is atomic but **sequences are not**. zfltk's `threadawake.zig` reads and then writes a colour from a worker with no outer lock (`examples/threadawake.zig:11-41`).
- `cfl_draw.cpp` takes **no** lock, so drawing calls belong on the main thread inside draw callbacks only.
- `X_delete` and the `super_*` setters are unlocked.
- `CFLTK_SINGLE_THREADED` removes the locking.
- PasFLTK does it right: `Fl_lock; set_label; Fl_unlock; Fl_awake` (`examples/threads/threads.lpr:62-69`).
- **For us:** marshal UI mutations to the main thread rather than relying on per-call locks.

**I4. Deadlock: blocking the UI thread on a worker that needs the FLTK lock.** [HIGH]
- PasFLTK `threads.lpr` joins its worker (`Terminate; WaitFor`) from a button callback and again after `Fl_run`. The main thread holds the FLTK lock during callbacks, and `Fl_run` returns with the lock held. A worker blocked in `Fl_lock` therefore never finishes (`:41-46,88-95`).
- This was found by reading the code. The example usually works because the worker mostly sleeps.
- **For cats-effect:** no `join`, `unsafeRunSync` or blocking `Resource` release on the UI thread while workers may call FLTK. Release the lock before joining at shutdown.

**I5. macOS: everything must run on the process main thread.** [HIGH]
- go-fltk issue #126 (still open): "nextEventMatchingMask should only be called from the Main Thread!", because the Go runtime moved the main goroutine. The library never calls `runtime.LockOSThread`; only two examples do (`examples/icons/main.go:23`, `examples/opengl/main.go:31`).
- Lightfast: a SLIME/Sly REPL thread cannot open windows, and `quit` from another thread is routed through `Fl::awake(quit_dispatch)`, because hiding windows off the main thread ends the process on macOS (`native/api_runtime.cpp:167-184`, README "macOS").
- **For us:** enforce this in the binding (assert the thread), not in examples.

**I6. On macOS, closing the last window from a timer leaves `Fl::wait` asleep.** [MED]
- A window going away sends no event, so `Fl::run` does not notice.
- Lightfast adds a zero-delay no-op timeout plus `Fl::awake()` after destroying a window or requesting quit (`native/api_runtime.cpp:71-86`, `native/api_core.cpp:224-228`).
- Relevant to effect-driven `hide()`.

**I7. Nested event loops and re-entrancy.** [HIGH]
- Modal dialogs, `fl_choice`, `fl_show_colormap`, menu `popup` and `Fl::wait`/`check` inside a callback all re-enter event dispatch. Other callbacks, including deletion of the current widget, can then run in the middle of a callback.
- Nested loops **overwrite `Fl::event_*`**. Lightfast snapshots key, state, length and text at callback entry (`native/api_core.cpp:314-321`).
- The c3 `fl_timesharing01.c3` example disables its own button during a long `Fl_check` loop and guards window close with "stuff callback are running!" (`examples/fl_timesharing01.c3:20-30`).
- fltkhs users build modal dialogs as `while shown: FL.wait` (fltkhs #142).
- **For us:** read event data synchronously at callback entry. Re-check widgets with a tracker after any nested loop (`Fl_Widget_Tracker_*`, `cfltk/src/cfl.cpp:445-452`).

**I8. Polling event loops.** [MED]
- fltkhs's REPL loop `forever (wait 0.01)` used 100% CPU, grew memory, and did not exit when the last window closed (https://github.com/deech/fltkhs/issues/125, #127, #130; `FL.chs:1098-1120`).
- FLTK.jl's `fl_run` = `Fl::wait(0.01)` + `yield()`, which costs about 10 ms of latency (`src/app.jl:1-64`). Its REPL mode drives `Fl::check()` from a Julia `Timer`.
- fltkhs's threads demo polls a TChan from a 25 ms timer instead of using awake.
- **For us:** exit when `Fl_first_window() == null`, avoid polling below 10 ms, and wake with awake instead.

**I9. File-descriptor handlers.** [MED]
- `Fl::remove_fd` crashes when removing events that were never registered. fltk4lua tracks registered events per fd (`src/fltk4lua.cxx:230-275`, PR #1).
- On Windows the fd type is `FL_SOCKET`, which is 64-bit (MoonFLTK #25).

**I10. Host-runtime interactions.** [LOW]
- SIGINT is swallowed while blocked in `Fl::run`. pyFltk restores the default handler around it (`swig/Fl.i:729-778`).
- Lightfast masks FP traps around every bridge call, because Cocoa, CoreText and GTK file choosers compute with NaN and Inf (`src/bridge.lisp:88-115`).

### J. Platform, build and exit

**J1. Exit and teardown.** [MED]
- **Windows:** FLTK's `Fl_Win32_At_Exit` destructor crashed after the Go runtime had already exited (https://github.com/pwiecz/go-fltk/issues/135). go-fltk patches FLTK to skip it (`lib/fltk-1.4.patch`, `fltk-build.go:113-122`).
- **pyFltk:** wraps `sys.exit` to hide all windows and run `Fl::check()` first (`swig/fltk.i:116-136`).
- **MoonFLTK issue #6 (open):** crash at exit after using the GTK native file chooser, because `dlclose` unloaded libraries that an atexit handler still needed (https://github.com/stetre/moonfltk/issues/6).
- **For us:** hide windows and flush deferred deletes before exit, and never unload the native lib.

**J2. Link and build checklist (cfltk and zfltk issues).** [MED]
- **macOS:**
  - FLTK 1.4+ needs the `ScreenCaptureKit` and `UniformTypeIdentifiers` frameworks (https://github.com/MoAlyousef/zfltk/issues/38).
- **Linux:**
  - Wayland detection pulls in libdecor, wayland-*, xkbcommon and dbus. Use `-DFLTK_BACKEND_WAYLAND=OFF` to force X11 (zfltk #39; cfltk PR #249).
  - Link order is `libcfltk` before `libfltk`, plus `-ldl` (cfltk #209).
  - A cfltk built with GL needs `fltk_gl` linked even if GL is unused (zfltk #44).
  - On NetBSD the X11 headers are in `/usr/X11R7` (cfltk #241/#242).
- **Windows:**
  - CRT mismatches (zfltk #26).
  - `CFLTK_MSVC_CRT_STATIC` does not reach FLTK (cfltk #254/#255).
  - Windows are about 10% larger due to the screen scale (cfltk #214).
- **Shared builds:** need `CFLTK_USE_FPIC` (cfltk #222/#245).
- **Static linking:** when FPC links statically, C++ global constructors don't run and `fl_file_chooser` crashes. PasFLTK runs `.init_array` manually (`PasFLTK/PasFLTK-main/README.md:246-264`, `src/static_patches.pas`). Not expected with clang/Scala Native, but `fl_file_chooser` and drag-and-drop are good canaries for a custom entry point.

**J3. Linux identity and backend.** [MED]
- Set `xclass`/`default_xclass`, otherwise the task switcher shows "FLTK" (https://github.com/pwiecz/go-fltk/issues/97, PR #96).
- go-fltk picks X11 vs Wayland handles at compile time (TODO at `window.cxx:86-99`), while FLTK 1.4 hybrid builds decide at runtime.
- FLTK.jl's screenshot harness needs `FLTK_BACKEND=x11` on Wayland, and window sizes times `screen_scale` (`CLAUDE.md`).

**J4. cfltk vs cfltk2 and symbol drift.** [MED]
- fltk-odin and the c3 binding target cfltk2, which has different signatures, e.g. `Fl_Flex_new(x,y,w,h,type)` (`fltk-odin/fltk-odin-main/fltk.odin:49`). Don't mix their docs.
- Header/source mismatches caused link errors (cfltk #221, #243, #259/#261).
- `Fl_FlexType` values were reversed at one point (cfltk #247); 1.5.24 is correct (`cfltk/include/cfltk/cfl_enums.h:615-617`).
- **For us:** add a smoke test that every generated symbol resolves at link time.

**J5. Layout expectations from go-fltk users.** [LOW]
- `Fl_Pack` lays out inside `draw()`; prefer `Fl_Flex`/`Fl_Grid` (go-fltk #84).
- Call `Fl_Flex::layout()`/`init_sizes()` after hiding children (#93).
- `Fl_Tile` children must exactly tile its area (#111).
- Tab label height grows on resize (#53).

### K. Testing ideas worth copying

- **FLTK.jl smoke-test harness** (`CLAUDE.md`):
  - Every example runs under `xvfb-run` with a repeating 1 s timeout that hides all windows, so chains of dialogs also close.
  - The output is grepped for "Error in FLTK".
  - Caveat: `fl_show_colormap` cannot be closed by hiding windows.
- **go-fltk `widget_deletion_test.go`:**
  - Accessing a deleted widget, a child of a deleted widget, and a widget deleted via its parent all fail cleanly.
  - All registries are empty afterwards.
  - Tests call `Wait()` after a deferred `Destroy()`.
- **Regression scenarios from the issues:**
  - `popup()` on an empty menu
  - rebuilding a submenu and navigating it with the keyboard
  - undo on a fresh editor
  - `Fl_Choice` with an empty third button
  - a label containing `%`
  - a key with no mapping (Fn/brightness)
  - event 28 on window resize
  - deleting a button inside its own callback
  - 2000+ timers
  - more than 1024 awakes from a worker burst
  - image replaced every frame (memory flat?)
  - `Fl_Scroll` clear keeps its scrollbars
  - `Fl_Text_Display` with a custom handle still drag-selects

## 3. Grep-level cross-check against our repo (not an audit)

> **Status (2026-12-19):** this snapshot is stale; for the current state see FINDINGS. Corrections:
> the `Fl_Widget_Tracker` is created in `Widget.scala` (`Callbacks.scala` only describes it); `ops`
> is `modules/fltk-core/src/main/scala/fltk/ops/ops.scala`; `Fl_free_str` is used by
> `NativeStrings.takeMalloced` (C1 applied); `Fl_awake_callback` is still not used (`App.execute`
> keeps its own queue and only wakes the loop); and constructors pass NULL to `X_new` and then set
> the label with `copy_label` (`Widget.create`), so the C2 question is answered (FINDINGS 2.1).

A quick grep of `modules/fltk-core` shows the following:
- **Already applied:**
  - `App.scala` calls `Fl_init_all` (H4) and `Fl_lock` once (I1).
  - `App.scala` coalesces `Fl_awake` with a CAS `wakePending` flag (I2, the Lightfast pattern).
  - `Widget.scala` uses `Fl_delete_widget` (B3).
  - `Callbacks.scala` uses `Fl_Widget_Tracker` (B1/B7).
  - `ops.scala` exposes `super_handle_first`/`super_draw`, `set_deletion_callback` and `from_derived_dyn_ptr` (H1/H2/A2/B5).
- **Not seen yet:**
  - `Fl_free_str` (no text-buffer wrapper yet; C1 applies once one is added).
  - `Fl_awake_callback`.
- **Worth verifying:**
  - The idiomatic layer passes `title` to `X_new` (`ops.scala`). Check that it is never a `Zone`-allocated or temporary string (C2).
  - The B6 concrete-symbol dispatch.
  - The I7 re-entrancy behaviour.