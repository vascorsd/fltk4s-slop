<!--
Research notes, written by an AI agent on 2026-12-18. It read the source code of the projects in
section 1, at the commits listed there, and compared them with this repo's fltk-effect layer.
All downloaded sources were treated as untrusted data: read, never built or run.
Nothing here was checked by running a program: claims about other projects come from reading their
code (links at the pinned commit), claims about this repo carry a file:line.
Projects and commits read: flemish efcce8eb, fltk-evented 3a7adbd1, fltk-observe 88fa175a,
fltk-decl c33e0924, reactif e23a6ac5, HeroUI f1feffd4, MoosicBox (hyperchad FLTK renderer) 457b067a,
Lightfast 38df2965, fltk-experiments db0691fe, commonfl 3669a8fb, fltkhs 71af56f7, Calico fc14a2c9,
Tyrian 10da68e3, Airstream a298d66f, Outwatch 2c80d4ce, iced 1778a675 (futures/ and runtime/ only),
Relm4 8ce78391 (relm4/src only).
Licenses: MIT (flemish, fltk-evented, fltk-observe, fltk-decl, reactif, fltkhs, Tyrian, Airstream,
iced), MIT OR Apache-2.0 (HeroUI, Relm4), Apache-2.0 (Calico, Outwatch), MPL-2.0 (MoosicBox),
"Configurable Open Lisp License" file with MIT in its .asd (Lightfast), MIT in .asd only
(fltk-experiments), none stated (commonfl). No code is copied here; short identifiers are quoted
for reference only.
-->

# Functional architectures over FLTK, compared with fltk-effect

Date: 2026-12-18.

> Line numbers into `modules/` are as of commit 743982f (the `App.scala` ones in 4.4 were updated
> on 2026-12-19). "HANDOFF item 2" in the original text meant the item now numbered 1 (the handle
> hook of observed widgets); it is still open.

The question: what functional or reactive designs have others built over FLTK, and over other
toolkits, and what should `fltk-effect` take from them? The short answer is in
[section 5](#5-proposals-ranked-by-value-and-effort).

**Conventions**
- Links to other projects point at the commit in section 1, with line anchors.
- Paths such as `modules/fltk-effect/.../Hub.scala:54` are this repo's, relative to its root.
- `cfltk/...` means the cfltk 1.5.24 sources and `fltk/src/...` the FLTK 1.4.5 sources vendored
  with them (`native/fltk-sys-1.5.24/cfltk/` after `native/fetch.sh`).
- "By reading" marks a conclusion drawn from the code that was not confirmed by running it.

## 1. Projects

How they were found: GitHub repository search for "fltk" with lisp, sbcl, ecl, cffi, elm, mvu,
reactive, frp, signal, declarative, functional, haskell, ocaml, racket, clojure, elixir, fsharp,
scheme, chicken and guile; the crates.io search and the 78 crates that depend on `fltk`; the
[fltk-rs book's State management page](https://fltk-rs.github.io/fltk-book/State-Management.html);
web searches. **No FLTK binding was found for OCaml, Racket, Clojure, Elixir, F#, Scheme or Guile.**

### 1.1 Over FLTK

| Project | Lang | Architecture | How it treats C++-owned mutable widgets | Maturity |
|---|---|---|---|---|
| [flemish](https://github.com/fltk-rs/flemish) (fltk-rs org, by the cfltk author) | Rust | MVU with a virtual tree, diffed against the previous tree; iced-like `Subscription` and `Task` | Keeps a map from node id to widget; patches changed properties; positional child diff; deletes removed subtrees | 0.7.0 (2025-09), 26 stars, no tests |
| [HeroUI](https://github.com/HeroineOS/HeroUI) | Rust (fltk-rs) | MVU without a diff: `view` runs once and registers **bindings** (`State => value`), re-run after every batch of messages | A binding writes a widget only when its value changed; inputs compare with the widget's own text | 0.1.20 (2026-12), active, Linux-only features |
| [reactif](https://github.com/MoAlyousef/reactif) (by the cfltk author) | C++ | MVU, rebuild-and-diff of a typed widget tree | Positional diff; replaces a child whose type changed | 2024, small, header-only |
| [fltk-observe](https://github.com/fltk-rs/fltk-observe) | Rust | Global state + observer: a custom event number makes widgets re-read the state | Each widget's `handle` hook re-runs its view function | 0.1.7 (2025-04) |
| [fltk-evented](https://github.com/fltk-rs/fltk-evented) | Rust | Polling ("immediate-mode style"): flags set by callbacks, read in the user's `wait()` loop | Wraps each widget; installs callback and handle hook at creation, for good | 0.5.3 (2024-11) |
| [fltk-decl](https://github.com/fltk-rs/fltk-decl) | Rust | Declarative UI from JSON/YAML/XML/TOML/S-expr files, hot reload | Clears the window and rebuilds the tree on every file change | 0.2.7 (2023-09) |
| [hyperchad FLTK renderer](https://github.com/MoosicBox/MoosicBox/tree/457b067a17fdbd62ceb57097354be0794d504aee/packages/hyperchad/renderer/fltk) | Rust | One backend of an HTML-like, server-driven UI: full re-render of a container tree | Removes the old root, builds a new one | 0.5.0, part of a large app |
| [Lightfast](https://github.com/lambda-symbolics/lightfast) | Common Lisp (SBCL) | Imperative + callbacks; a **pure** layout engine | C++ bridge with integer ids; one permanent C++ handler per widget looks up a Lisp callback by (widget, event) | 2026-12, active, smoke tests |
| [fltk-experiments](https://github.com/luciusmagn/fltk-experiments) | Common Lisp | Same bridge as Lightfast (its predecessor), plus apps (CRM, time tracker, music player) and design notes | As Lightfast | 2026-08, experiments |
| [commonfl](https://github.com/sanel/commonfl) | Common Lisp | SWIG + CLOS wrappers, FLTK 1.3 | Raw pointers | 2013, abandoned |
| [cl-fltk](https://cliki.net/cl-fltk) | Common Lisp | CFFI bindings to FLTK 2.0 | | Marked obsolete on CLiki (FLTK 2.0 was abandoned); not read |
| [fltkhs](https://github.com/deech/fltkhs) | Haskell | Imperative `IO`; no FRP layer was found ([search](https://hackage.haskell.org/package/fltkhs)) | Own C shim; `handle` override fixed at construction | 0.8.0.3, last commit 2020 |
| [hs-fltk](https://hackage.haskell.org/package/hs-fltk) | Haskell | "Quite high-level", work in progress | | 0.2.5, 2008; not read |

**The Common Lisp binding "that did some weird things"** is most likely Lightfast or its
predecessor fltk-experiments (same bridge, same author, both 2026). Their unusual choices are in
§2.8: integer ids instead of pointers, FP traps masked around every call, a pure layout engine,
callbacks suppressed during layout, and "consume" decided by a flag set inside the callback.
commonfl (2013) has one genuinely odd pattern too (§2.8).

**The FP-style architecture over FLTK** is flemish (Elm architecture, the one listed in the
fltk-rs book). reactif is its C++ sibling by the same author, and HeroUI is a later, independent
and more careful design.

### 1.2 Functional UI libraries elsewhere

| Project | Lang | Architecture | Widgets |
|---|---|---|---|
| [Calico](https://github.com/armanbilge/calico) | Scala.js | cats-effect + fs2: `Resource`-scoped DOM nodes, `Signal`s bound to properties | DOM, mutable, owned by the browser |
| [Tyrian](https://github.com/PurpleKingdomGames/tyrian) | Scala.js | Elm architecture on cats-effect, virtual DOM (snabbdom) | DOM |
| [Airstream](https://github.com/raquo/Airstream) (Laminar's FRP) | Scala.js | Synchronous FRP with transactions and owners | DOM |
| [Outwatch](https://github.com/outwatch/outwatch) | Scala.js | Streams embedded in a virtual DOM | DOM |
| [iced](https://github.com/iced-rs/iced) | Rust | Elm architecture; own renderer | Its own retained tree |
| [Relm4](https://github.com/Relm4/Relm4) | Rust | Elm-like components over GTK4 | GTK widgets, mutable, ref-counted by GObject |
| Elm, re-frame, Fabulous | Elm, ClojureScript, F# | Read only in their documentation | |

Not examined: Halogen, Elmish (other than Fabulous), SwiftUI.

## 2. FP layers over FLTK, one by one

### 2.1 flemish (Elm architecture, virtual tree)

Base: `https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/`

- **State and loop.** The user's struct, `update(&mut T, Message) -> Task` and
  `view(&T) -> View<Message>`. The loop runs on the GUI thread inside `rt.block_on` (a tokio
  runtime): `while a.wait() { if let Some(msg) = r.recv() { update; view; patch; redraw } }`
  ([application.rs#L197-L243](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/application.rs#L197-L243)).
  **Everything happens synchronously on the GUI thread**, one message per `wait()`.
- **View updates.** Each node has an id (assigned top-down after every `view`) and the tree keeps
  `node id → widget` ([vdom.rs](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/vdom.rs#L7-L58)).
  `patch` compares old and new properties and writes only the changed ones
  ([utils/macros.rs#L56-L92](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/utils/macros.rs#L56-L92)).
  Children are diffed **by position**: common prefix patched, extra children mounted inside
  `begin()/end()`, missing ones removed
  ([view/group.rs#L8-L42](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/view/group.rs#L8-L42)).
  A node whose type changed is replaced, but the replacement is mounted without making its parent
  group current ([utils/subtree.rs#L5-L14](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/utils/subtree.rs#L5-L14)),
  so where it lands depends on FLTK's current group (by reading).
- **Inputs write back what the user typed.** An input's patch compares the old and new *virtual*
  values and calls `set_value` when they differ
  ([view/input.rs#L83-L109](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/view/input.rs#L83-L109)).
  With `on_input` feeding the model, that happens on every keystroke. FLTK's
  `Fl_Input_::value()` clears the undo history before it checks whether the text changed
  (`fltk/src/Fl_Input_.cxx:1378-1393`), so by reading, undo never works in such a field. When the
  text does differ it also moves the cursor to the end (`Fl_Input_.cxx:1406`).
- **Widget lifetime.** Removing a subtree deletes its widgets and drops the subscriptions they own
  ([utils/subtree.rs#L16-L33](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/utils/subtree.rs#L16-L33)).
- **Imperative escape.** Some widgets subscribe to every dispatched message, keyed by node, to run
  commands such as copy/cut/paste on the real widget
  ([view/text.rs#L106-L129](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/view/text.rs#L106-L129)).
  This is their answer to "MVU can't express imperative widget operations"; ours is `exec`.
- **Subscriptions** are iced-style recipes identified by a hash
  ([subscription.rs#L28-L45](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/subscription.rs#L28-L45)).
  By reading, **an old subscription is never cancelled**: `spawn_new_subscription` returns
  `Subscription::None` ([#L126-L154](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/subscription.rs#L126-L154)),
  that is what the loop stores as the current one
  ([application.rs#L203-L205](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/application.rs#L203-L205)),
  and `cancel_subscription` only acts on a `Recipe` with a cancel flag
  ([#L156-L167](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/subscription.rs#L156-L167)).
- **Low-level events are polled.** `Subscription::events()` wakes every 8 ms and emits FLTK's
  last event number if it changed
  ([#L208-L243](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/subscription.rs#L208-L243)),
  fed by a window `handle` hook that stores it in an atomic
  ([application.rs#L155-L179](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/application.rs#L155-L179)).
  Events between two polls are lost, and so are repeats of the same event (two clicks).
- **Effects.** `Task::perform` runs on a new thread, `perform_async` on tokio, and the result
  comes back through the fltk-rs channel
  ([task.rs](https://github.com/fltk-rs/flemish/blob/efcce8eb224eb5aeaf80caa66a5a39a0c22c86a3/src/task.rs#L40-L198)).
- **Testing:** none (no `#[test]` in `src/`).

### 2.2 HeroUI (bindings instead of a diff)

Base: `https://github.com/HeroineOS/HeroUI/blob/f1feffd480bb85d6d64d69bafddbfd659b75c5bc/`

The closest design to what fltk-effect needs, and the most thought-through of the FLTK ones.

- **State and loop.** `App { update(&mut self, Msg) -> Task; view(&self) -> Element }`
  ([lib.rs#L84-L119](https://github.com/HeroineOS/HeroUI/blob/f1feffd480bb85d6d64d69bafddbfd659b75c5bc/src/lib.rs#L84-L119)).
  Callbacks push messages onto a GUI-thread `VecDeque` and wake the loop once per batch; worker
  results arrive over an `mpsc` channel ([#L430-L447](https://github.com/HeroineOS/HeroUI/blob/f1feffd480bb85d6d64d69bafddbfd659b75c5bc/src/lib.rs#L430-L447)).
  After each `wait()` the loop **handles every queued message, then runs the bindings once**
  ([#L571-L601](https://github.com/HeroineOS/HeroUI/blob/f1feffd480bb85d6d64d69bafddbfd659b75c5bc/src/lib.rs#L571-L601)):
  messages are never dropped, views are conflated.
- **View updates.** "`view` runs once. State-dependent parts are bindings that update only the
  widgets whose value changed; nothing is rebuilt or diffed"
  ([lib.rs#L8-L9](https://github.com/HeroineOS/HeroUI/blob/f1feffd480bb85d6d64d69bafddbfd659b75c5bc/src/lib.rs#L8-L9)).
  A binding is `Box<dyn FnMut(&S)>` registered with `ctx.bind`
  ([element.rs#L17-L46](https://github.com/HeroineOS/HeroUI/blob/f1feffd480bb85d6d64d69bafddbfd659b75c5bc/src/element.rs#L17-L46)).
  Each keeps its last value and writes only on change
  ([element.rs#L218-L225](https://github.com/HeroineOS/HeroUI/blob/f1feffd480bb85d6d64d69bafddbfd659b75c5bc/src/element.rs#L218-L225)).
- **Inputs compare with the widget, not with the last model.** `if w.value() != v { w.set_value(&v) }`
  ([widgets.rs#L641-L649](https://github.com/HeroineOS/HeroUI/blob/f1feffd480bb85d6d64d69bafddbfd659b75c5bc/src/widgets.rs#L641-L649)),
  documented as "the field is only overwritten when the state differs from what's typed, so the
  cursor doesn't jump" ([#L582-L584](https://github.com/HeroineOS/HeroUI/blob/f1feffd480bb85d6d64d69bafddbfd659b75c5bc/src/widgets.rs#L582-L584)).
  Given `Fl_Input_.cxx:1379-1382` (undo cleared on every `value()` call), this is the right rule.
- **Dynamic lists** rebuild all items when the count changes; items read their data by index
  ([widgets.rs#L150-L200](https://github.com/HeroineOS/HeroUI/blob/f1feffd480bb85d6d64d69bafddbfd659b75c5bc/src/widgets.rs#L150-L200)).
  Not keyed.
- **Components** are elements over their own state and messages, plugged in with a lens and a
  message map, Elm's `Html.map` ([element.rs#L350-L380](https://github.com/HeroineOS/HeroUI/blob/f1feffd480bb85d6d64d69bafddbfd659b75c5bc/src/element.rs#L350-L380)).
- **Close requests** become a message the app may refuse
  ([lib.rs#L107-L113](https://github.com/HeroineOS/HeroUI/blob/f1feffd480bb85d6d64d69bafddbfd659b75c5bc/src/lib.rs#L107-L113)),
  as our `closeRequests` does.
- **Threading.** No async runtime by default: blocking work runs on a short-lived thread and posts
  a message back, waking FLTK with `awake()`
  ([README.md#L8-L11](https://github.com/HeroineOS/HeroUI/blob/f1feffd480bb85d6d64d69bafddbfd659b75c5bc/README.md#L8-L11),
  [lib.rs#L673-L700](https://github.com/HeroineOS/HeroUI/blob/f1feffd480bb85d6d64d69bafddbfd659b75c5bc/src/lib.rs#L673-L700)).
- **Testing:** 16 unit tests of helpers (theme, animation, tasks); none of the loop or bindings.

### 2.3 reactif (C++, by the cfltk author)

Base: `https://github.com/MoAlyousef/reactif/blob/e23a6ac5945e6a943bb88ddd68b8b479e53e52b7/`

- **Loop.** `while (Fl::wait()) { msg = Fl::thread_message(); update; view(); widget->update(widget2) }`
  ([reactif.hpp#L142-L165](https://github.com/MoAlyousef/reactif/blob/e23a6ac5945e6a943bb88ddd68b8b479e53e52b7/include/reactif/reactif.hpp#L142-L165)).
  Synchronous on the GUI thread. If the root's type changes, the window is cleared and rebuilt.
- **Messages travel through `Fl::awake(void*)`** as a raw pointer to a `std::function<Message()>`
  ([button.hpp#L29-L32](https://github.com/MoAlyousef/reactif/blob/e23a6ac5945e6a943bb88ddd68b8b479e53e52b7/include/reactif/button.hpp#L29-L32)).
  On POSIX FLTK writes that pointer into a pipe and `Fl::thread_message()` returns one at a time
  (`fltk/src/drivers/Posix/Fl_Posix_System_Driver.cxx:371-385`). The pointee must outlive the
  trip; Lightfast's notes warn about exactly that ([other-bindings.md](other-bindings.md), "never
  frees an entry that may still be queued").
- **The first view's trigger stays.** `on_trigger` is set in `view()` and `update()` never
  replaces it ([button.hpp#L22-L52](https://github.com/MoAlyousef/reactif/blob/e23a6ac5945e6a943bb88ddd68b8b479e53e52b7/include/reactif/button.hpp#L22-L52)),
  so a trigger that captured a local value keeps the first one (by reading).
- **Uncontrolled inputs.** An input bound to a `shared_ptr<string>` writes every edit into it
  without a message, and sends a message only on Enter
  ([input.hpp#L70-L91](https://github.com/MoAlyousef/reactif/blob/e23a6ac5945e6a943bb88ddd68b8b479e53e52b7/include/reactif/input.hpp#L70-L91)).
  The view writes the field only if a *different* cell is bound (pointer comparison,
  [#L32-L39](https://github.com/MoAlyousef/reactif/blob/e23a6ac5945e6a943bb88ddd68b8b479e53e52b7/include/reactif/input.hpp#L32-L39)).
  This is React's "uncontrolled component", another way around the write-back problem.
- **Children** are diffed by position; when the list shrinks, the loop removes `child(i)` for
  increasing `i` from the same group ([group.hpp#L31-L60](https://github.com/MoAlyousef/reactif/blob/e23a6ac5945e6a943bb88ddd68b8b479e53e52b7/include/reactif/group.hpp#L31-L60)),
  so indices shift under it (by reading: every other child is skipped).

### 2.4 fltk-observe (global state, custom event)

Base: `https://github.com/fltk-rs/fltk-observe/blob/88fa175a988a74558d8171f551bd1544857ccc26/`

- One global `Mutex<Box<dyn Any>>` holds the state
  ([lib.rs#L16](https://github.com/fltk-rs/fltk-observe/blob/88fa175a988a74558d8171f551bd1544857ccc26/src/lib.rs#L16)).
- `set_action` wraps the callback: mutate the state, then send the custom event `100`
  (`STATE_CHANGED`) to the window ([#L43](https://github.com/fltk-rs/fltk-observe/blob/88fa175a988a74558d8171f551bd1544857ccc26/src/lib.rs#L43),
  [#L70-L76](https://github.com/fltk-rs/fltk-observe/blob/88fa175a988a74558d8171f551bd1544857ccc26/src/lib.rs#L70-L76)).
- `set_view` installs a `handle` hook that re-runs the view function on that event and returns
  false ([#L78-L91](https://github.com/fltk-rs/fltk-observe/blob/88fa175a988a74558d8171f551bd1544857ccc26/src/lib.rs#L78-L91)).
  FLTK's `Fl_Group::handle` passes an unknown event only to children that `takesevents()`
  (visible and active) and stops at the first that returns 1 (`fltk/src/Fl_Group.cxx:285-298`).
  So, by reading, **hidden or inactive widgets are not refreshed**.
- Clever reuse of FLTK's own dispatch, but the hook is owned for good, and state is global.

### 2.5 fltk-evented (polling)

Base: `https://github.com/fltk-rs/fltk-evented/blob/3a7adbd16b7b843174b7877691088aa0dbb05455/`

- `Listener::from(widget)` installs the callback and the `handle` hook at once, for good
  ([blocking.rs#L22-L58](https://github.com/fltk-rs/fltk-evented/blob/3a7adbd16b7b843174b7877691088aa0dbb05455/src/blocking.rs#L22-L58)).
- The callback sets a flag; `triggered()` reads and clears it
  ([#L64-L67](https://github.com/fltk-rs/fltk-evented/blob/3a7adbd16b7b843174b7877691088aa0dbb05455/src/blocking.rs#L64-L67)).
  Two callbacks between polls count once.
- **One hook serves both observing and claiming.** `on(ev, cb)` puts a closure in a per-event map;
  the hook runs it and returns true for those events, and only records the event (returning false)
  while the map is empty ([#L34-L52](https://github.com/fltk-rs/fltk-evented/blob/3a7adbd16b7b843174b7877691088aa0dbb05455/src/blocking.rs#L34-L52),
  [#L76-L80](https://github.com/fltk-rs/fltk-evented/blob/3a7adbd16b7b843174b7877691088aa0dbb05455/src/blocking.rs#L76-L80)).
  So once any `on` is registered, `event()` stops reporting.
- The async variant spawns a task per callback and per event just to store an atomic
  ([asynch.rs#L26-L55](https://github.com/fltk-rs/fltk-evented/blob/3a7adbd16b7b843174b7877691088aa0dbb05455/src/asynch.rs#L26-L55)).

### 2.6 fltk-decl (declarative files, hot reload)

Base: `https://github.com/fltk-rs/fltk-decl/blob/c33e0924ad3a9eecd961682601e6019ec9e19926/`

On a file change it clears the window and rebuilds everything, then re-runs the user's wiring
callback, which finds widgets by id ([lib.rs#L152-L227](https://github.com/fltk-rs/fltk-decl/blob/c33e0924ad3a9eecd961682601e6019ec9e19926/src/lib.rs#L152-L227)).
The rebuild runs inside the file watcher's callback
([#L187-L213](https://github.com/fltk-rs/fltk-decl/blob/c33e0924ad3a9eecd961682601e6019ec9e19926/src/lib.rs#L187-L213)),
which the `notify` crate calls on its own thread, not the GUI thread (by reading). Our core would
throw `NotOnGuiThreadException` there.

### 2.7 hyperchad FLTK renderer

Base: `https://github.com/MoosicBox/MoosicBox/blob/457b067a17fdbd62ceb57097354be0794d504aee/packages/hyperchad/renderer/fltk/src/`

An HTML-like container tree, laid out by its own calculator, rendered to FLTK by removing the old
root and building a new one ([lib.rs#L474-L554](https://github.com/MoosicBox/MoosicBox/blob/457b067a17fdbd62ceb57097354be0794d504aee/packages/hyperchad/renderer/fltk/src/lib.rs#L474-L554)).
`render` calls that through `spawn_blocking`, a worker thread
([#L1614-L1632](https://github.com/MoosicBox/MoosicBox/blob/457b067a17fdbd62ceb57097354be0794d504aee/packages/hyperchad/renderer/fltk/src/lib.rs#L1614-L1632)),
and the old root is removed but, in the code shown, not deleted. User actions go out as
`(String, Option<Value>)` on a channel ([#L198](https://github.com/MoosicBox/MoosicBox/blob/457b067a17fdbd62ceb57097354be0794d504aee/packages/hyperchad/renderer/fltk/src/lib.rs#L198)).
Its unit tests cover only the sizing arithmetic
([#L1937-L2310](https://github.com/MoosicBox/MoosicBox/blob/457b067a17fdbd62ceb57097354be0794d504aee/packages/hyperchad/renderer/fltk/src/lib.rs#L1937-L2310)).
Useful as a counter-example: full rebuilds off the GUI thread.

### 2.8 Common Lisp: Lightfast, fltk-experiments, commonfl

Lightfast base: `https://github.com/lambda-symbolics/lightfast/blob/38df29651a63cf20a6e2f8bd8b3b24ecd1a6423b/`
([other-bindings.md](other-bindings.md) covers its memory, threading and macOS notes; here only the event model.)

- **One permanent C++ handler, a table of Lisp callbacks.** Widgets are C++ subclasses whose
  `handle` always asks `dispatch_input_callback(widget, event)`, which looks up
  `entry->callbacks[event]` and calls it if present
  ([native/cl_fltk_bridge_events.cpp#L158-L182](https://github.com/lambda-symbolics/lightfast/blob/38df29651a63cf20a6e2f8bd8b3b24ecd1a6423b/native/cl_fltk_bridge_events.cpp#L158-L182),
  [native/cl_fltk_bridge_text.cpp#L137-L160](https://github.com/lambda-symbolics/lightfast/blob/38df29651a63cf20a6e2f8bd8b3b24ecd1a6423b/native/cl_fltk_bridge_text.cpp#L137-L160)).
  Subscribing is a table insert; there is no hook to install or remove. Registering another
  callback for the same widget and event replaces the first
  ([README.md#L143-L144](https://github.com/lambda-symbolics/lightfast/blob/38df29651a63cf20a6e2f8bd8b3b24ecd1a6423b/README.md#L143-L144),
  [src/runtime.lisp#L204-L217](https://github.com/lambda-symbolics/lightfast/blob/38df29651a63cf20a6e2f8bd8b3b24ecd1a6423b/src/runtime.lisp#L204-L217)).
- **Claiming is a flag set during the callback.** `consume-event` sets `g_event_consumed`, and the
  handler returns 1 if it was set ([cl_fltk_bridge_events.cpp#L244-L251](https://github.com/lambda-symbolics/lightfast/blob/38df29651a63cf20a6e2f8bd8b3b24ecd1a6423b/native/cl_fltk_bridge_events.cpp#L244-L251),
  [src/runtime.lisp#L59-L67](https://github.com/lambda-symbolics/lightfast/blob/38df29651a63cf20a6e2f8bd8b3b24ecd1a6423b/src/runtime.lisp#L59-L67)).
  The decision is made synchronously, as our `subscribeHandledEvents` claim predicate is.
- **Cleanup by tree walk.** Destroying a widget walks its subtree and drops ids, callbacks and
  menu callbacks ([native/cl_fltk_bridge_state.cpp#L70-L99](https://github.com/lambda-symbolics/lightfast/blob/38df29651a63cf20a6e2f8bd8b3b24ecd1a6423b/native/cl_fltk_bridge_state.cpp#L70-L99)).
- **Pure layout.** "Layout calculation is pure. Applying it to FLTK widgets is a separate
  operation" ([README.md#L158-L193](https://github.com/lambda-symbolics/lightfast/blob/38df29651a63cf20a6e2f8bd8b3b24ecd1a6423b/README.md#L158-L193)),
  which is what lets its `check-headless` target test layout without a display
  ([README.md#L14](https://github.com/lambda-symbolics/lightfast/blob/38df29651a63cf20a6e2f8bd8b3b24ecd1a6423b/README.md#L14)).

fltk-experiments (`https://github.com/luciusmagn/fltk-experiments/blob/db0691fe8e62eb060801562a82d0dcd8620ebf25/`)
holds the same bridge plus written design advice
([docs/fltk-notes.org#L107-L200](https://github.com/luciusmagn/fltk-experiments/blob/db0691fe8e62eb060801562a82d0dcd8620ebf25/docs/fltk-notes.org#L107-L200),
[docs/gui-guide.org#L55-L95](https://github.com/luciusmagn/fltk-experiments/blob/db0691fe8e62eb060801562a82d0dcd8620ebf25/docs/gui-guide.org#L55-L95)):
- callbacks caused by the program's own `resize-widget` are suppressed, so a layout pass doesn't
  call back into Lisp for every panel;
- resize work is coalesced onto a timer, one layout pass per frame;
- stale background results are rejected with **generation tokens**;
- "Controls read from the model in one synchronization pass and callbacks write through public
  model operations": MVU in all but name.

commonfl (`https://github.com/sanel/commonfl/blob/3669a8fb96a6c7e62959b5c1a10dfaab0dd87d26/`):
its sample defines a CFFI callback with `cffi:defcallback cb` *inside* the function that
registers a widget's handler ([test/sample.lisp#L10-L13](https://github.com/sanel/commonfl/blob/3669a8fb96a6c7e62959b5c1a10dfaab0dd87d26/test/sample.lisp#L10-L13)).
`defcallback` defines one global named callback, so by reading, every widget registered this way
shares it, and which Lisp closure runs depends on the CFFI implementation. A reminder of why
cfltk's `(callback, user data)` pairs, and our registry, exist.

### 2.9 Haskell: fltkhs

Base: `https://github.com/deech/fltkhs/blob/71af56f7194946a495e0d9d6457470f97988f754/`

- `handle` overrides are part of `CustomWidgetFuncs`, passed when the widget is **created**, so
  they can't be added or removed later. The handler's result is typed:
  `Ref a -> Event -> IO (Either UnknownEvent ())`, `Right ()` meaning "handled"
  ([src/Graphics/UI/FLTK/LowLevel/Base/Widget.chs#L118-L142](https://github.com/deech/fltkhs/blob/71af56f7194946a495e0d9d6457470f97988f754/src/Graphics/UI/FLTK/LowLevel/Base/Widget.chs#L118-L142)).
- `setCallback` frees the previous `FunPtr` it replaces
  ([#L528-L535](https://github.com/deech/fltkhs/blob/71af56f7194946a495e0d9d6457470f97988f754/src/Graphics/UI/FLTK/LowLevel/Base/Widget.chs#L528-L535)).
- No reactive layer.

## 3. Functional UI libraries elsewhere

These were read for one question: what carries over to a retained-mode C++ toolkit whose widgets
are mutable and owned by C++, with one callback and one `handle` hook per widget?

### 3.1 Calico (cats-effect + fs2, Scala.js)

Base: `https://github.com/armanbilge/calico/blob/fc14a2c9d741a7aebe090ef6be761addf366d845/`

- **Lifetime is `Resource`.** `HtmlTag.apply` creates the element and `flatTap`s its modifiers,
  each `Modifier.modify(a, e): Resource[F, Unit]`
  ([calico/src/main/scala/calico/html/HtmlTag.scala#L31-L37](https://github.com/armanbilge/calico/blob/fc14a2c9d741a7aebe090ef6be761addf366d845/calico/src/main/scala/calico/html/HtmlTag.scala#L31-L37),
  [Modifier.scala#L32-L35](https://github.com/armanbilge/calico/blob/fc14a2c9d741a7aebe090ef6be761addf366d845/calico/src/main/scala/calico/html/Modifier.scala#L32-L35)).
  Same model as our `group.child(create)`.
- **Signals are bound to properties** by a background fiber that consumes
  `signal.getAndDiscreteUpdates` and writes each value
  ([Modifier.scala#L70-L86](https://github.com/armanbilge/calico/blob/fc14a2c9d741a7aebe090ef6be761addf366d845/calico/src/main/scala/calico/html/Modifier.scala#L70-L86)).
  No diff. `discrete` skips intermediate values when the writer lags.
- **Events:** each `onX --> pipe` starts its own listener as a `.background` resource; release
  cancels it ([Prop.scala#L189-L194](https://github.com/armanbilge/calico/blob/fc14a2c9d741a7aebe090ef6be761addf366d845/calico/src/main/scala/calico/html/Prop.scala#L189-L194)).
  The DOM allows many listeners per element, so no sharing or counting is needed. FLTK has one
  hook per widget, so we can't copy this part as is.
- **Keyed children.** `KeyedChildren` keeps `Map[K, (node, finalizer)]`, reuses nodes for kept
  keys, allocates new keys, re-inserts in key order before a sentinel, and finalizes the dropped
  ones ([Children.scala#L119-L182](https://github.com/armanbilge/calico/blob/fc14a2c9d741a7aebe090ef6be761addf366d845/calico/src/main/scala/calico/html/Children.scala#L119-L182)).
  Unkeyed `children <--` swaps the whole list each time
  ([#L57-L107](https://github.com/armanbilge/calico/blob/fc14a2c9d741a7aebe090ef6be761addf366d845/calico/src/main/scala/calico/html/Children.scala#L57-L107)).
- **Glitches:** its JS runtime never auto-cedes, "to prevent glitchy rendering"
  ([calico/src/main/scala/calico/unsafe/runtime.scala#L22-L30](https://github.com/armanbilge/calico/blob/fc14a2c9d741a7aebe090ef6be761addf366d845/calico/src/main/scala/calico/unsafe/runtime.scala#L22-L30)).
- **Testing:** Signal laws under `TestControl`
  ([frp/src/test/scala/calico/frp/SignalSuite.scala#L37-L76](https://github.com/armanbilge/calico/blob/fc14a2c9d741a7aebe090ef6be761addf366d845/frp/src/test/scala/calico/frp/SignalSuite.scala#L37-L76));
  no DOM tests.

### 3.2 Tyrian (Elm on cats-effect)

Base: `https://github.com/PurpleKingdomGames/tyrian/blob/10da68e3119230d01821b720c5a9fe4d841bfdf4/`

- `update: Model => Msg => (Model, Cmd)`, `view: Model => Html`, messages in `Queue.unbounded`,
  model in a `Ref` ([tyrian/src-js/tyrian/runtime/TyrianRuntime.scala#L20-L69](https://github.com/PurpleKingdomGames/tyrian/blob/10da68e3119230d01821b720c5a9fe4d841bfdf4/tyrian/src-js/tyrian/runtime/TyrianRuntime.scala#L20-L69)).
  Rendering reads the latest model on `requestAnimationFrame`: several messages, one render
  ([Renderer.scala#L25-L90](https://github.com/PurpleKingdomGames/tyrian/blob/10da68e3119230d01821b720c5a9fe4d841bfdf4/tyrian/src-js/tyrian/runtime/Renderer.scala#L25-L90)).
- **Subscriptions are a function of the model, diffed by id.** After each update,
  `subscriptions(model)` is compared with the running set; new ids are started as resources and
  gone ids cancelled ([TyrianRuntime.scala#L80-L100](https://github.com/PurpleKingdomGames/tyrian/blob/10da68e3119230d01821b720c5a9fe4d841bfdf4/tyrian/src-js/tyrian/runtime/TyrianRuntime.scala#L80-L100),
  [SubHelper.scala#L35-L63](https://github.com/PurpleKingdomGames/tyrian/blob/10da68e3119230d01821b720c5a9fe4d841bfdf4/tyrian/src-js/tyrian/runtime/SubHelper.scala#L35-L63)).
  `Sub.fromEvent` adds the DOM listener on acquire and removes it on release
  ([tyrian/src-js/tyrian/Sub.scala#L209-L220](https://github.com/PurpleKingdomGames/tyrian/blob/10da68e3119230d01821b720c5a9fe4d841bfdf4/tyrian/src-js/tyrian/Sub.scala#L209-L220)).
- `Cmd` tasks run as fibers and their result is offered to the queue
  ([TyrianRuntime.scala#L75-L78](https://github.com/PurpleKingdomGames/tyrian/blob/10da68e3119230d01821b720c5a9fe4d841bfdf4/tyrian/src-js/tyrian/runtime/TyrianRuntime.scala#L75-L78)).
- **Testing:** pure `update`, plus law tests for `Cmd` and `Sub`
  ([tyrian/test/src-js/tyrian/SubTests.scala#L12-L58](https://github.com/PurpleKingdomGames/tyrian/blob/10da68e3119230d01821b720c5a9fe4d841bfdf4/tyrian/test/src-js/tyrian/SubTests.scala#L12-L58)).

### 3.3 Airstream (Laminar)

Base: `https://github.com/raquo/Airstream/blob/a298d66f1a174c41089882847d5b58aa1e225279/src/main/scala/com/raquo/airstream/`

- **Reference-counted sources.** An observable's `onStart` runs when its observer count goes
  0 → 1 and `onStop` when it goes 1 → 0
  ([core/WritableObservable.scala#L58-L133](https://github.com/raquo/Airstream/blob/a298d66f1a174c41089882847d5b58aa1e225279/src/main/scala/com/raquo/airstream/core/WritableObservable.scala#L58-L133)).
  `DomEventStream` adds its one listener in `onStart` and removes the same function in `onStop`
  ([web/DomEventStream.scala#L24-L41](https://github.com/raquo/Airstream/blob/a298d66f1a174c41089882847d5b58aa1e225279/src/main/scala/com/raquo/airstream/web/DomEventStream.scala#L24-L41)).
  **This is exactly the mechanism our HANDOFF item 1 asks for**: one native hook shared by many
  subscribers, removed when the last one leaves.
- **Owners.** Subscriptions belong to an `Owner` that kills them together; `DynamicOwner`
  activates and deactivates them on mount and unmount
  ([ownership/Owner.scala#L21-L68](https://github.com/raquo/Airstream/blob/a298d66f1a174c41089882847d5b58aa1e225279/src/main/scala/com/raquo/airstream/ownership/Owner.scala#L21-L68),
  [ownership/DynamicOwner.scala#L19-L120](https://github.com/raquo/Airstream/blob/a298d66f1a174c41089882847d5b58aa1e225279/src/main/scala/com/raquo/airstream/ownership/DynamicOwner.scala#L19-L120)).
  In cats-effect, `Resource` scopes play this role.
- **No glitches by construction:** each transaction fires observables in topological order
  ([core/Transaction.scala#L26-L90](https://github.com/raquo/Airstream/blob/a298d66f1a174c41089882847d5b58aa1e225279/src/main/scala/com/raquo/airstream/core/Transaction.scala#L26-L90)),
  and is synchronous. No back-pressure at all.

### 3.4 Outwatch

Base: `https://github.com/outwatch/outwatch/blob/2c80d4cea162c877b9b266e61d57097579788e28/`

Subscriptions start on insert and stop on unmount hooks
([outwatch/src/main/scala/outwatch/interpreter/SnabbdomOps.scala#L163-L194](https://github.com/outwatch/outwatch/blob/2c80d4cea162c877b9b266e61d57097579788e28/outwatch/src/main/scala/outwatch/interpreter/SnabbdomOps.scala#L163-L194)).
Each emission schedules a patch on the microtask queue and cancels a pending one, so bursts
collapse into one patch ([#L129-L161](https://github.com/outwatch/outwatch/blob/2c80d4cea162c877b9b266e61d57097579788e28/outwatch/src/main/scala/outwatch/interpreter/SnabbdomOps.scala#L129-L161)).

### 3.5 iced

Base: `https://github.com/iced-rs/iced/blob/1778a675d3183f40c2e7cc2ab3234fe03cdba734/`

- A subscription recipe's identity is a hash of its type and data
  ([futures/src/subscription.rs#L490-L506](https://github.com/iced-rs/iced/blob/1778a675d3183f40c2e7cc2ab3234fe03cdba734/futures/src/subscription.rs#L490-L506));
  the tracker starts new ids and drops gone ones, which cancels their streams
  ([futures/src/subscription/tracker.rs#L55-L123](https://github.com/iced-rs/iced/blob/1778a675d3183f40c2e7cc2ab3234fe03cdba734/futures/src/subscription/tracker.rs#L55-L123)).
  flemish copied this design (§2.1) but lost the cancellation.
- **iced drops events under load.** Runtime events reach each subscription through a channel of
  capacity 100 with `try_send`; when it is full the event is dropped with a log warning
  ([tracker.rs#L86](https://github.com/iced-rs/iced/blob/1778a675d3183f40c2e7cc2ab3234fe03cdba734/futures/src/subscription/tracker.rs#L86),
  [#L135-L144](https://github.com/iced-rs/iced/blob/1778a675d3183f40c2e7cc2ab3234fe03cdba734/futures/src/subscription/tracker.rs#L135-L144)).

### 3.6 Relm4 (Elm over GTK, the closest analogue)

Base: `https://github.com/Relm4/Relm4/blob/8ce783911554d96a5815f306dd892b07fdd85808/`

- Mutable model plus a struct of widgets; `update_with_view` runs `update` then `update_view`,
  which calls setters; no diff ([relm4/src/component/sync/traits.rs#L80-L117](https://github.com/Relm4/Relm4/blob/8ce783911554d96a5815f306dd892b07fdd85808/relm4/src/component/sync/traits.rs#L80-L117)).
  `#[watch]` setters re-run after every update; one built-in setter had to be made idempotent
  because of that ([relm4/src/extensions/widget_ext.rs#L93-L119](https://github.com/Relm4/Relm4/blob/8ce783911554d96a5815f306dd892b07fdd85808/relm4/src/extensions/widget_ext.rs#L93-L119)).
  (The `view!` macro and `#[track]` live in `relm4-macros`, not read.)
- Factory lists keep per-item "changed" flags and uid-keyed state, update only changed items and
  move only reordered ones ([relm4/src/factory/sync/collections/vec_deque.rs#L570-L662](https://github.com/Relm4/Relm4/blob/8ce783911554d96a5815f306dd892b07fdd85808/relm4/src/factory/sync/collections/vec_deque.rs#L570-L662)).
- Component loops are futures on GLib's main context; commands run on a tokio runtime; dropping a
  `Controller` sends a shutdown that runs `shutdown(widgets, output)` and drops the model and
  widgets ([relm4/src/runtime_util.rs#L28-L105](https://github.com/Relm4/Relm4/blob/8ce783911554d96a5815f306dd892b07fdd85808/relm4/src/runtime_util.rs#L28-L105)).
  Channels are unbounded ([relm4/src/channel/mod.rs#L14-L20](https://github.com/Relm4/Relm4/blob/8ce783911554d96a5815f306dd892b07fdd85808/relm4/src/channel/mod.rs#L14-L20)).

### 3.7 From documentation only

- **Elm**: `subscriptions` is a function of the model returning `Sub Msg`
  ([guide: Time](https://guide.elm-lang.org/effects/time.html)). Tyrian and iced implement the
  "start new, stop gone" runtime behind it.
- **re-frame**: subscriptions form a signal graph; a node whose output equals its previous one
  doesn't re-run its dependants, and a sub-graph no view uses is destroyed
  ([Subscriptions](https://day8.github.io/re-frame/subscriptions/)). Again: reference counting.
- **Fabulous** "reconciles successive widget descriptions with the native UI"
  ([README](https://github.com/fabulous-dev/Fabulous)). (Its documentation domain currently
  redirects to an unrelated site; not followed.)

## 4. fltk-effect compared, point by point

### 4.1 Summary

| Point | fltk-effect today | Others | Verdict |
|---|---|---|---|
| Widget lifetime | `Resource` per widget, children released before parents (`modules/fltk-effect/.../Widget.scala:143-162`, `Gui.scala:61-68`); streams end on delete (`Widget.scala:35`) | Calico: same model. flemish, reactif, hyperchad: rebuild or diff, with the gaps listed in §2. HeroUI: view built once | **Stronger** than every FLTK layer; equal to Calico |
| Threading | Program on cats-effect threads, every GUI touch through `gui.exec` (`Gui.scala:33-38`); quits and dead loops handled (`Gui.scala:128-145`) | FLTK layers run update and view **on the GUI thread, synchronously**; hyperchad and fltk-decl touch FLTK from other threads | Stronger on safety, **weaker on latency**: our view is one async hop behind (`docs/FP-VS-CORE.md:67-71, 85-87, 154-156`). No FLTK MVU has that race |
| Events in | One `Hub` per widget and source, any number of subscribers, each with its own unbounded queue, snapshot taken in the callback (`Hub.scala:10-26`) | Polling flags (fltk-evented, flemish events): lossy. Lightfast: table lookup. Airstream: refcounted source | **Stronger** than every FLTK layer (lossless, ordered, snapshot at the right moment) |
| Unsubscribe | Stream ends on release, but the `handle` hook stays installed for good (`Widget.scala:119-130`) | Airstream, Tyrian, iced, re-frame: native listener removed when the last user leaves | **Weaker**: HANDOFF item 1 (§4.2) |
| State + view | Not in the library. `harness.Mvu`/`Loop` in examples (`examples/fp/.../harness/Mvu.scala:28-37`, `Loop.scala:28-34`), used by 34 and 14 of 146 fp example files; 44 use `harness.Logic` (recounted 2026-12-19: of 146 files outside `harness`, 33 build an `Mvu`, 12 a `Loop` and 44 use `harness.Logic`) | Every FP layer found ships its loop in the library | **Weaker**: the pattern is proven but not offered (§4.3) |
| View writes | Hand-written `if prev.forall(_.x != m.x)` (10 occurrences in fp examples; e.g. `examples/fp/.../go/Crud.scala:89-101`); `Demo` issues four separate `exec`s per view (`examples/demo/.../Demo.scala:55-62`) | HeroUI: per-binding memo, compare with the widget for inputs. Relm4: setters every time. flemish: writes inputs back | Ours is correct where written, but by hand. No helper (§4.3) |
| Dynamic children | By hand in `exec` (clear and refill) | Calico and Relm4: keyed. HeroUI, flemish, reactif: rebuild or positional | Same as FLTK layers, **weaker** than Calico and Relm4 |
| Back-pressure | Never drops; unbounded per-subscriber queues; `Mvu` draws every message (`Mvu.scala:14-16`); the demo conflates with `discrete` (`Demo.scala:101-103`) | HeroUI, Tyrian, Outwatch: all messages, one view per batch. iced: drops when full | Lossless is right for messages. **Missing: conflated drawing and bounded buffers for high-rate events** (§4.4) |
| Testing | Pure `update`; `mvu.after(action)` waits until the message is drawn (`Loop.scala:20-26`); offscreen pixels (`harness/Kit.scala:34-48`); fp vs core screenshots byte-identical | Tyrian/Calico: law tests. Lightfast: headless layout tests. FLTK MVU layers: none | **Stronger** than every FLTK layer; helpers live in the examples, not the library (§4.5) |

### 4.2 (a) The hook problem, and how others subscribe and unsubscribe

What we do. `events`, `subscribeEvents` and `subscribeEventsWith` call `installHandle()`
(`modules/fltk-effect/src/main/scala/fltk/effect/Widget.scala:101-113`). It sets `handleSet`,
switches cfltk to "our hook first" with `superHandleFirst(false)` and installs a hook that
publishes while `eventHub.hasSubscribers` (`Widget.scala:119-130`). Nothing ever undoes that:
`Hub`'s release only removes the subscriber (`Hub.scala:67-71`), and nothing tells the widget the
hub is empty. `subscribeHandledEvents` then refuses the widget for good (`Claim.scala:46-48`).

Why FLTK makes this harder than the DOM. A widget has exactly one `handle` hook, and cfltk runs it
either before FLTK's own handling or after it (`cfltk/include/cfltk/cfl_widget.hpp:70-89`; the
default is "FLTK first", `cfl_widget.hpp:28`). Observers need "ours first", so they snapshot event
state before a nested loop (a popup) changes it (`docs/FP-VS-CORE.md`, table row 1). Claimers need
"FLTK first, then OR the results", because returning 1 from a first-running hook skips FLTK's own
handling. One hook can't serve both orders at once.

How others do it:
- **Airstream** (3.3) and **re-frame** (3.7): share one native listener; start on 0 → 1, stop on 1 → 0.
- **Tyrian** and **iced** (3.2, 3.5): subscriptions identified by id; the runtime starts new ids
  and releases gone ones.
- **Calico** (3.1): one native listener per subscriber, released with its resource. Possible only
  because the DOM allows many listeners.
- **Lightfast** (2.8): the hook is permanent C++ code; subscribing edits a table keyed by event
  type; claiming is a flag set during the callback.
- **fltk-evented** (2.5): one permanent hook with a per-event table: claimed events return true,
  others are observed. But observing stops once anything is claimed.
- **fltk-observe**, **flemish**, **fltkhs**: hooks set once and never removed (fltkhs can't even
  add one after construction).

Conclusion: **Airstream's reference counting is the right model for us**, because FLTK forces
sharing one hook. The fix is small (proposal 1). A Lightfast-style single router that also lets
observers and a claimer coexist is possible later, but with "FLTK first" order the observers would
snapshot after FLTK's handling, which is the bug fixed earlier. Not worth it until a program needs
both on one widget.

### 4.3 (b) Should MVU, or Calico-style signal binding, be in the library?

**MVU: yes.** The reason it was kept out, "it isn't GUI-specific"
(`docs/FP-VS-CORE.md:195`, `docs/manual/concepts-fp-rules.md:178-184`), no longer holds:
- Its semantics are GUI-specific: `view(previous, next)` exists because a view over stateful
  widgets must not write back what the user types (`Mvu.scala:10-12`), and "each message drawn
  before the next" exists so tests can wait for a message to be on screen (`Mvu.scala:14-16`).
- 48 of 146 fp example files use `Mvu` or `Loop` (45 on 2026-12-19, by a stricter count: files that call `Mvu(` or `Loop(`). Every FP layer over FLTK found (flemish,
  HeroUI, reactif) and every Elm-like library (Tyrian, iced, Relm4) ships its loop.

**Signal binding: yes, but small.** Calico's lifetime model is already ours (`child` is a
`Resource`). What we lack is the *write* side: a helper that turns a model or `Signal` into
property writes with HeroUI's two rules:
1. write a property only when the selected value changed (memo per binding);
2. for stateful widgets (inputs, sliders, browsers' selection), compare with the widget's
   current value on the GUI thread, never with the previous model. `Fl_Input_::value()` clears
   undo even when the text is the same (`fltk/src/Fl_Input_.cxx:1379-1393`); flemish loses undo
   because it compares virtual values (§2.1).

And one rule of our own, from Calico's "never auto-cede to avoid glitchy rendering": **one view,
one `gui.exec`**. The demo's view is four `IO`s, each its own hop to the GUI thread
(`examples/demo/src/main/scala/Demo.scala:55-62`); FLTK may draw between them and show a
half-applied model. `go/Crud.scala:89` does it right with one `exec`.

A full Calico-style DSL (the whole widget tree as signals) is **not** recommended. FLTK layouts are
coordinates and `Flex` calls made in a group, and core code inside `exec` already builds them
better (`docs/FP-VS-CORE.md`, CRUD notes). Keyed dynamic children are the one structural piece
worth having (proposal 6).

**The async hop.** Every FLTK MVU layer runs `update` and the view synchronously on the GUI
thread (flemish, HeroUI, reactif). That is why none of them has the races documented in
`docs/FP-VS-CORE.md:67-71` and `:85-87`. A pure `update` and a core-code view could run inside
the callback, on the GUI thread, with effects sent to fibers afterwards. That keeps the fp
benefits (pure, testable update; effects as `IO`) and removes the hop (proposal 4).

### 4.4 (c) Back-pressure and dropped events

- **Ours drops nothing.** Each subscriber has its own unbounded queue, filled with a non-blocking
  `unsafeOffer` (`Hub.scala:14-23, 29-33`); `Emitter` likewise (`Emitter.scala:8-22`). Waking the
  GUI thread is coalesced (`modules/fltk-core/src/main/scala/fltk/App.scala:31, 141, 182`: the flag, `execute`, the reset in `drain`, the
  Lightfast pattern). This is right for clicks, edits and menu picks, and better than flemish's
  8 ms polling, fltk-evented's single flags, and iced's capacity-100 `try_send`.
- **The risk is memory, not loss.** A stalled consumer of `Move`/`Drag` events or a fast timer
  grows its queue without bound. Nobody else bounds this either (Tyrian, Relm4 and HeroUI are
  unbounded too); iced bounds by dropping.
- **Drawing should conflate.** `Mvu` draws after every message (`Mvu.scala:32-36`). Under a burst
  it falls behind the user by the whole queue. HeroUI handles all queued messages and then runs
  the bindings once (§2.2); Tyrian renders once per animation frame (§3.2); Outwatch cancels a
  pending patch (§3.4). The demo already does this with `discrete` (`Demo.scala:101-103`). fs2
  gives the batch for free: one `update` per element of a chunk, one view per chunk.

### 4.5 (d) Testing UIs functionally

- **What we have that others don't:** `mvu.after(action)` (wait until that message is drawn,
  `Loop.scala:20-26`); `Check.eventually` (`examples/fp/.../harness/FpExample.scala:50-56`);
  offscreen pixel checks (`harness/Kit.scala:34-48`); the fp-vs-core byte-identical screenshot
  comparison; regression tests for the layer (`examples/fp/src/main/scala/regress/`). None of the
  FLTK MVU layers has any test of its loop.
- **What others have that we don't:** law tests for the composition types (Calico's Signal suite,
  Tyrian's `Cmd`/`Sub` suites under `TestControl`); Lightfast's headless layout tests, possible
  because its layout is a pure function; Airstream's deterministic glitch specs.
- **Gaps:** the helpers live in `examples/fp/.../harness`, not in a test kit users can depend on;
  `Mvu` and `Loop` themselves have no direct tests (they are tested through 48 examples).

## 5. Proposals, ranked by value and effort

Each has a sketch (types only) and the test that would prove it. "Small" is under a day.

### 1. Release the `handle` hook when the last observer leaves (HANDOFF item 1). High value, small.

> **Status (2026-12-21): done** (commit cb95dcf): `Hub.whenEmpty` gives the hook back; tested by
> `regress/effect_handle_hook_owner`.

```scala
private[effect] final class Hub[E](gui: Gui, onIdle: () => Unit = () => ()):
  // release: gui.exec { subs -= s; s.end(); if subs.isEmpty && !closed then onIdle() }
  def subscribe[A](snapshot: E => A)(install: => Unit): Resource[IO, Stream[IO, A]]

// Widget: eventHub = Hub[Event](gui, onIdle = () => uninstallHandle())
private def uninstallHandle(): Unit // if handleSet && !w.isDeleted: clearHandle(); superHandleFirst(true); handleSet = false
```

`superHandleFirst(true)` restores cfltk's default (`cfl_widget.hpp:28`). `install` already runs on
every subscribe and is idempotent (`Hub.scala:62`, `Widget.scala:122`), so 0 → 1 reinstalls.
Tests (new `regress/effect_events_release`):
- `subscribeEvents.use(_ => …)` then `subscribeClaimedEvents` succeeds (fails today with
  IllegalStateException);
- two observers, one leaves, events still arrive; both leave, a third subscribes, events arrive;
- after the last observer leaves, a `Push` sent with `handleEvent` returns the same result as on a
  widget that was never observed;
- release from inside a nested loop (a `gui.modal` dialog opened by an event handler) doesn't
  crash.

### 2. Put `Loop` and `Mvu` in the library. High value, small.

> **Status (2026-12-21): done.** `fltk.effect.Loop` and `fltk.effect.Mvu`, with an `onError`
> observer; the harness passes its error record. Tested by `regress/effect_mvu`; the fp smoke run
> (152) passes unchanged.

```scala
package fltk.effect.mvu
final class Loop[S]:
  def state: IO[S]
  def failed: IO[Nothing]
  def after(action: IO[Unit]): IO[S]
object Loop:
  def apply[S, Msg](init: S, messages: Stream[IO, Msg])(step: (S, Msg) => IO[S]): Resource[IO, Loop[S]]
object Mvu:
  def apply[M, Msg](init: M, messages: Stream[IO, Msg])(update: (M, Msg) => M)(
      view: (Option[M], M) => IO[Unit]): Resource[IO, Mvu[M]]
```

Same code as `examples/fp/.../harness/{Loop,Mvu}.scala`; the harness re-exports it. Tests: the
48 examples compile against it unchanged; unit tests (no GUI) for ordering, "one message, one
view", and `after` failing when the loop fails.

### 3. View helpers: memoised writes, read-before-write for stateful widgets, one `exec` per view. High value, small to medium.

> **Status (2026-12-21): done, without `bind`.** `fltk.effect.View` (`field`, `apply`), `Writes`,
> and `syncValue` for inputs; tested by `regress/effect_view` (undo kept by `syncValue`, cleared by
> a plain `value =`; unchanged fields not written). `bind` (Calico-style signal binding) is not done:
> `Mvu` with `View.field` covers the examples.

```scala
/** Writes to widgets, collected and applied in one gui.exec. */
final class Writes private (/* GUI-thread actions */)
object View:
  /** `write` runs only if `select(next)` differs from `select(prev)` (always on the first view). */
  def field[M, A](prev: Option[M], next: M)(select: M => A)(write: A => Unit): Writes
  def apply(gui: Gui)(writes: Writes*): IO[Unit]   // one gui.exec

extension [I <: fltk.InputExt](i: Widget[I])
  /** Sets the text only if it differs from the widget's own (keeps undo and the cursor). */
  def syncValue(s: String): Writes
extension [W <: fltk.Widget](w: Widget[W])
  /** Calico-style: writes every distinct value of `s`; skips stale ones. */
  def bind[A](s: fs2.concurrent.Signal[IO, A])(set: (W, A) => Unit): Resource[IO, Unit]
```

Tests:
- type into an input with `handleEvent`, run a view that "writes back" the same text, then undo
  still restores the previous text (it doesn't after a plain `value = …`, `Fl_Input_.cxx:1380`);
- the cursor position is kept;
- a counter of writes shows unchanged fields aren't written;
- the demo's view as one `View(gui)(…)` makes one `exec` (count tasks run by `App.drain`).

### 4. A GUI-thread MVU: update and view inside the callback, effects on fibers. High value, medium.

> **Status (2026-12-21): done**, as `Mvu.sync(gui, init, onError)(update)(view)` giving a
> `SyncMvu` (`dispatch` on the GUI thread, `send` from fibers, `model`, `handled`, `failed`), and
> `Cmd` (`none`, `perform`, `run`, `batch`, `++`). Messages dispatched while one is handled are
> queued and handled after it, so views never nest. A throwing update, view or effect stops the
> loop. `regress/effect_sync_mvu`: a button is inactive when the invalid edit's callback returns;
> a view that calls a callback doesn't nest (it failed, 2 deep, without the queue); effects' messages
> come back; a failure runs `onError` once and later messages are ignored; `dispatch` after release
> does nothing. No example uses it yet.

```scala
object Mvu:
  /** `update` and `view` run on the GUI thread, in the callback that produced the message,
    * before FLTK draws: no async hop. `Cmd`s run as fibers; their messages come back the same way. */
  def sync[M, Msg](gui: Gui, init: M)(update: (M, Msg) => (M, Cmd[Msg]))(
      view: (Option[M], M) => Unit): Resource[IO, SyncMvu[M, Msg]]
final class SyncMvu[M, Msg]:
  def dispatch: Msg => Unit        // GUI thread, for core callbacks
  def send(msg: Msg): IO[Unit]     // from fibers
  def model: IO[M]
opaque type Cmd[+Msg] // none, perform(IO[Msg]), batch
```

This is what flemish, HeroUI and reactif do, plus cats-effect for effects. Re-entrancy (a view that
triggers a callback) needs a GUI-thread queue drained after the view, as HeroUI's loop does.
Tests: the flight booker "Book is still active right after an invalid edit" window
(`docs/FP-VS-CORE.md:85-87`) disappears: after `doCallback()` returns, the button is already
inactive, with no waiting; the temperature race (`:67-71`) can't be produced by two
back-to-back `handleEvent` calls.

### 5. Conflated drawing for `Mvu`. Medium value, small.

> **Status (2026-12-21): done.** `Mvu(..., drawing = Drawing.PerBatch)`: the messages a stream has
> ready (`chunks`) are updated together, then drawn once; a batch counts as its messages, so
> `after` and the new `Mvu.handled` are unchanged. `regress/effect_mvu`: 10 000 messages sent at
> once with a 5 ms view are all updated, drawn a handful of times, then one message gives one view.
> Named `Drawing` rather than `Draw`, which is core's drawing API.

```scala
enum Draw:
  case EveryMessage   // today: each message drawn before the next
  case PerBatch       // update every queued message, then one view (HeroUI, Tyrian)
object Mvu:
  def apply[M, Msg](init: M, messages: Stream[IO, Msg], draw: Draw = Draw.EveryMessage)(...)
```

With `PerBatch`, `after(action)` still works because the counter advances by the batch size.
Tests: 10 000 messages emitted at once give the right final model, far fewer views, and the UI
catches up within one view; existing examples unchanged with the default.

### 6. Keyed dynamic children. Medium value, medium to high effort.

> **Status (2026-12-21): done**, as `group.keyedChildren(keys)(item)`, giving `KeyedChildren`
> (`applied`, the keys last applied, and `failed`). Each change is applied uncancelably: gone
> keys released, new keys acquired, then every child moved to its index with `Fl_Group::insert`
> and a `Flex` laid out, in one `gui.exec`. Key lists are compared with `==`. Duplicate keys fail.
> `regress/effect_keyed_children`: a reorder keeps each key's core widget and the focus, and lays
> the column out in the new order; a removed key's widget is deleted; release deletes all. It
> failed when every change rebuilt the children.

```scala
extension [G <: fltk.GroupExt](g: Widget[G])
  /** Keeps one child per key, in key order: new keys acquired, gone keys released,
    * kept keys keep their widget (focus, selection, scroll position). */
  def children[K](keys: fs2.concurrent.Signal[IO, List[K]])(item: K => Resource[IO, Widget[fltk.Widget]]): Resource[IO, Unit]
```

Calico's `KeyedChildren` is the model (§3.1); FLTK has `insert(child, index)` and `remove`.
No FLTK layer found does this (HeroUI rebuilds, flemish and reactif diff by position). Tests:
reordering keeps each key's core widget (same pointer) and its focus; removed keys are deleted
(`Widget.liveCount`); a `Flex` parent is laid out once per change.

### 7. Subscriptions as a function of the model. Medium value, medium.

> **Status (2026-12-21): done**, as `Mvu.withSubscriptions(init, messages, onError, drawing)(update)(view)(subscriptions)`.
> After each view the keys are compared: new keys' streams start as fibers, gone keys' fibers are
> cancelled (uncancelably recorded, so release cancels every one). A key that stays keeps its
> stream. A failing stream fails the loop. A message sent just before a cancel can still arrive
> after the message that stopped it, as in Elm and iced, so the update should ignore it.
> `regress/effect_subscriptions`: a 20 ms timer ticks only while running, its finaliser runs on
> Stop and on release, nothing is emitted after Stop (it kept emitting with the cancel removed).

```scala
object Mvu:
  def withSubscriptions[M, Msg](init: M, messages: Stream[IO, Msg])(update: (M, Msg) => M)(
      view: (Option[M], M) => IO[Unit])(subscriptions: M => Map[String, Stream[IO, Msg]]): Resource[IO, Mvu[M]]
```

After each update, start streams for new ids and cancel those whose id is gone (Tyrian, iced;
flemish's version never cancels, §2.1). Covers "tick only while running" (7GUIs timer) and
"listen to mouse moves only while dragging" without hand-written fibers. With proposal 1, the
second case also releases the widget's hook. Tests: a timer subscription present for exactly the
models that ask for it (count ticks); the stream's finaliser runs when its id disappears.

### 8. Bounded buffers for high-rate event streams. Medium value, medium.

> **Status (2026-12-21): done**, named `Buffering` (`Unbounded`, `Latest`, `DropOldest(n)`), a
> parameter of `subscribeCallbacks` and `subscribeEventsWith` (default `Unbounded`, as before).
> The bounded kinds keep a ring guarded by a lock, filled on the GUI thread without blocking, and a
> wake-up queue holding at most one pending signal; an error in a snapshot is kept apart and fails
> the stream after the values before it. `regress/effect_buffering`: 100 000 moves to consumers that
> don't pull leave 1 (`Latest`) and the last 10 in order (`DropOldest(10)`); `Unbounded` delivers all;
> clicks on their own subscription all arrive. It failed with the ring's capacity ignored.

```scala
enum Buffer:
  case Unbounded          // today
  case Latest             // keep only the newest (mouse moves, resizes)
  case DropOldest(n: Int)
extension [W <: fltk.Widget](w: Widget[W])
  def subscribeEventsWith[A](snapshot: EventInfo => A, buffer: Buffer): Resource[IO, Stream[IO, A]]
```

The callback side must stay non-blocking (`unsafeOffer`); `Latest` can be an atomic slot plus a
wake-up. Tests: 100 000 `Move` events to a stalled consumer keep memory flat and deliver the last
one; clicks on the same widget are still all delivered on their own stream.

### 9. A test kit. Medium value, small.

> **Status (2026-12-21): done.** `modules/fltk-effect-testkit` (`fltk.effect.testkit`): `Check`
> (`eventually`), `Pixels` (`of`, `render`, `Rendered.at`), and `User` (`typeAtEnd`, `replace`,
> `pick` with FLTK's toggle and radio rules, `select`, `answer` searching only the modal window),
> plus cats-effect-testkit for `TestControl` (scalacheck excluded: its test-interface conflicts
> with Scala Native's). The fp harness re-exports `Check` and delegates `Kit`'s pixels; the
> tutorial checks use `User`; `learn/fptictactoe/step3` checks the computer's delay in virtual
> time. `withUi` wasn't added: an `FltkApp` is the runner. Tested by `regress/effect_testkit`.

Move `Check.eventually`, `Kit.render`/`pixel`/`at` and a `withUi(resource)(test)` runner into a
`fltk-effect-testkit` module, so users can test their UIs as the examples do. Add direct tests for
`Mvu`/`Loop` with `TestControl` where no GUI is involved. Test: the fp examples' harness re-exports
the kit and `examples/fp/smoke.sh` passes unchanged.

### Not recommended

- Polling events (flemish, fltk-evented): lossy.
- Global mutable state (fltk-observe).
- Rebuilding widget trees on every change (fltk-decl, hyperchad): loses focus, selection, undo.
- Touching FLTK from worker threads (fltk-decl, hyperchad): our core refuses it, rightly.
- Sending raw pointers through `Fl::awake(void*)` (reactif).
- A full declarative widget DSL over FLTK: core code in `exec` builds layouts better.
