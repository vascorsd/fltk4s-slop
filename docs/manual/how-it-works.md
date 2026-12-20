# How it works, from first principles

This chapter builds the whole picture from the bottom: why there is a C layer between Scala and
FLTK, which memory belongs to whom, what a call and a click do on their way through the layers, how
a widget lives and dies, and how threads meet. Each diagram describes code in this repository, and
the text links to that code. The chapters after this one go into each topic in detail.

Every binding of a C++ toolkit to a garbage-collected language meets the same problems. Other
projects' answers, compared with ours, are in [Other FLTK bindings](../research/other-bindings.md).

## Why there is a C layer

FLTK is written in C++. A C++ library can't be called directly from another language in a portable
way: its function names are mangled by each compiler in its own way, its classes are laid out by the
compiler, virtual methods go through tables only the compiler knows, and its exceptions unwind
through frames other languages can't describe. C has none of these problems. Every operating system
defines how a C function is called (its ABI), and every language with a foreign-function interface,
Scala Native included, can call C.

So a binding needs C functions in front of the C++ classes. [cfltk](concepts-names.md) provides
them: one `extern "C"` function per method, such as `Fl_Button_set_label(Fl_Button *self, const char *label)`,
where `Fl_Button` is only an opaque pointer type to C. fltk-rs is built on the same functions.
In Scala Native, an `@extern` object declares them and the linker connects the calls
([fltk-sys](layers.md#fltk-sys-the-c-api-one-to-one)).

cfltk adds one more thing that matters for us. Widgets created through it are instances of a
subclass, `Widget_Derived<T>`, which can call back into the binding: on events (`handle`), on
drawing (`draw`), on resizing, and from its destructor (`cfl_widget.hpp`, after `native/fetch.sh`).
That destructor callback is what lets Scala know a widget is gone.

## Four worlds

![The four worlds](../diagrams/worlds.svg)

Each world has its own memory, and its own rules for freeing it:

- **Scala's heap** belongs to the garbage collector. It frees an object once nothing reaches it, and
  it knows nothing about memory outside its heap. A Scala object can disappear while C still holds
  its address, so C must never hold one.
- **C memory** from `malloc` or a `Zone` is freed by whoever the API says. The library frees what it
  allocates, and frees what cfltk returns to it when cfltk's contract says so.
- **C++ objects** are freed with `delete`. FLTK's rule is that a widget belongs to its parent group,
  and deleting a group deletes everything in it.
- **Cocoa objects** are reference-counted. Objects released "later" sit in an autorelease pool
  until the pool is drained. FLTK pushes and drains a pool each time it waits for events; code
  that runs outside that window needs its own pool
  ([Findings 1.11](../FINDINGS.md#111-tasks-run-outside-fltks-autorelease-pool-about-05-mb-leaked-per-window-shown-and-deleted-fixed-here-macos)).

Two rules follow, and the rest of the library is built on them: **the garbage collector never frees
a C++ object**, and **C never holds a pointer into the Scala heap**.

## A call going down

Here is `button.label = "Hi"`, layer by layer. [The three layers](layers.md#one-call-through-every-layer)
shows the code of each step.

![One call through every layer](../diagrams/call-down.svg)

Step 1 is where the library earns its keep. The C functions below it trust their arguments
completely: a pointer to a deleted widget, or a call from the wrong thread, would corrupt memory with
no error. Every core method checks both first, so the mistake becomes an exception in Scala with a
stack trace.

The string needs care too. `"Hi"` is a Scala `String` in the GC heap, so it is copied into a C
string in a `Zone`, which frees it when the block ends. That is only safe because this function copies
the text. Other functions keep the pointer, and those get memory the library keeps alive for as
long as needed. See [Strings](#strings) below.

## Who owns a widget

![Ownership](../diagrams/ownership.svg)

A Scala widget object, such as a `Button`, is a *handle*. It holds the C++ object's address, the
closures you registered on it, and a flag saying whether the C++ object still exists. It doesn't own
the C++ object:

- Dropping a handle doesn't delete the widget. FLTK still draws it, and its parent deletes it.
- Keeping a handle doesn't keep the widget alive. If its parent is deleted, the handle is dead.

The [registry](../../modules/fltk-core/src/main/scala/fltk/Callbacks.scala) maps each C++ address to
its handle. It is how a callback that only receives an address finds your closures, and it keeps
handles (and their closures) reachable exactly as long as their widgets exist. There is one handle
per widget, so `parent`, `child(0)` and the argument of a callback return the object you created.

Not every widget was created from Scala. A scroll's scrollbars and a dialog's buttons were made by
FLTK, and no destructor callback tells us about them. Their handles hold FLTK's own weak pointer,
`Fl_Widget_Tracker`, and check it on each use. [Ownership and deletion](concepts-ownership.md)
covers both kinds.

## A click going up

![A click, from the OS to your closure](../diagrams/click.svg)

When you call `btn.setCallback(f)`, the library stores `f` in the handle and gives FLTK the address
of one C function, `Callbacks.onCallback`, with a null user-data pointer
([Widget.scala](../../modules/fltk-core/src/main/scala/fltk/Widget.scala), `setCallbackFn`). That
function is the same for every widget. When FLTK calls it, it receives the widget's address, looks
the handle up in the registry and runs `f`.

This shape avoids the most common bug in bindings: handing C a pointer to a closure, which the
garbage collector may then free while C still has it. The registry is ordinary Scala data, and
C only ever sees addresses of C++ objects and of a few static functions.

Two more things happen around your closure (`Callbacks.guard`):

- **Exceptions stop at the boundary.** An exception unwinding through FLTK's C++ frames is undefined
  behaviour. The guard catches it and passes it to [`App.onError`](api:App.onError); a fatal error
  aborts the process instead.
- **The guard counts the depth.** While FLTK is inside one of our callbacks, deleting a widget must
  wait until the callback returns: the widget may be the one whose callback is running.

## A widget's life

![The life of a widget](../diagrams/lifecycle.svg)

The C++ destructor is the one place that always runs, whoever deletes the widget: your `delete()`,
a parent being deleted, `clear()`, or FLTK itself. That is where the handle learns the news. The
deletion callback removes the registry entry, marks the handle dead, drops its closures (so they can
be garbage-collected) and runs your [`onDelete`](api:Widget.onDelete) listeners. It runs inside the
destructor, so it doesn't touch the widget.

Inside a callback, `delete()` marks the handle dead at once but hands the C++ object to FLTK's
`Fl::delete_widget`, which deletes it the next time the event loop runs
([Findings 8.7](../FINDINGS.md#87-delete-inside-a-callback-is-deferred-so-shared-resources-cant-be-released-right-away-binding-pitfall)).

Objects that aren't widgets (images, text buffers, surfaces) have no parent, so nothing deletes them
for you. They are `AutoCloseable`, and their handles throw once closed.

## Strings

![Strings crossing the boundary](../diagrams/strings.svg)

Whether a string is safe to free after a call depends on what the C function does with it, and the
signature doesn't say. The library checked each function in FLTK's and cfltk's sources and picked
one of these strategies: copied by C (a `Zone` string, freed when the call returns), kept by C (memory
the library allocates and frees with the widget, or keeps for the life of the process), or kept and
freed by FLTK (a `malloc`'d copy, as for menu labels). [Strings and C memory](concepts-strings-memory.md)
lists the functions in each group.

## Threads

![Threads](../diagrams/threads.svg)

FLTK runs on one thread, here the main thread, which spends most of its time asleep in `Fl::wait`.
Everything that touches widgets runs there. Other threads hand it work through a queue:

- [`App.execute`](api:App.execute) adds a task and posts an FLTK awake callback
  (`Fl::awake(cb, data)`), which FLTK runs inside its wait, in nested loops too: on macOS inside the
  autorelease pool it keeps around each wait.
- In the fp layer, [`gui.exec`](api:effect.Gui.exec) is `IO(thunk).evalOn(App.executionContext)`:
  the same queue, seen as a cats-effect execution context.
- Events go the other way through fltk-effect's hubs. The callback takes a snapshot of the event at
  once (event data is only valid while the callback runs) and pushes it into each subscriber's queue
  without blocking. Your stream pulls from that queue on the cats-effect pool.

Two details matter for any garbage-collected runtime:

- **The GC must not wait for a thread blocked in C.** Scala Native stops every thread before
  collecting. A thread asleep in `Fl::wait`, or waiting for FLTK's lock, can't stop, so the process
  would hang. The C functions that can block are declared `@blocking`, which tells the GC not to
  wait for them ([Findings 1.1](../FINDINGS.md#11-fl_lock-must-be-blocking-for-any-gc-that-stops-the-world-binding-pitfall-high)).
- **FLTK's lock is taken once.** [`App.init`](api:App.init) calls `Fl::lock()` to turn on FLTK's thread
  support. Taking it again on the GUI thread without releasing it starves every other thread
  ([Findings 1.2](../FINDINGS.md#12-never-leave-an-extra-unbalanced-fllock-on-the-gui-thread-fltk-behaviour-high)).

[Threads and the event loop](concepts-threading.md) has the full rules.

## Where to go next

- [Ownership and deletion](concepts-ownership.md), [Strings and C memory](concepts-strings-memory.md)
  and [Threads and the event loop](concepts-threading.md) go into the topics above.
- [Findings](../FINDINGS.md) lists every bug and quirk found in FLTK, cfltk and this library, most
  with a test, the rest with a source reference.
- To draw or change these diagrams, edit `tools/gen-diagrams.py` and run
  `python3 -I tools/gen-diagrams.py`.
