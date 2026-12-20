<!--
Research notes, written by an AI agent on 2026-12-18. Nobody has reviewed them yet.
Sources: the official documentation of Qt for Python (Shiboken), SIP/PyQt, GObject/PyGObject,
wxPython, SWT, JavaFX, JNI, Qt Jambi (mailing list), gtk-rs, Go (cmd/cgo, runtime, runtime/cgo),
.NET (SafeHandle, delegates, UnmanagedCallersOnly, SuppressGCTransition), Kotlin/Native, Swift,
Rust; GNOME bug trackers and forums; the Scala Native sources at v0.5.13 (commit de14ea74, a shallow
clone that was read, never built or run); this repo's code and the pinned cfltk 1.5.24 / FLTK 1.4.5
sources (native/fetch.sh). Web pages were read through a fetch tool, so short quotes are as that tool
reported them. Anything not checked against a source says so.
FLTK-specific bindings are covered in other-bindings.md and not repeated here.
-->

# How garbage-collected languages bind C++ GUI toolkits, and what this repo does

Date: 2026-12-18.

> Line numbers into `modules/` are as of commit 743982f. Several gaps found here have been fixed
> since; each is marked **Status (2026-12-19)** where it is described.

The same problems come back in every binding of a C++ toolkit from a garbage-collected (GC)
language. Who frees a C++ object? How does a handle learn its object is gone? How does C call back
into managed code? Who owns a string? Which thread may touch the UI? What happens to an exception
thrown inside a callback? Are finalizers allowed to help? This note names the patterns that Qt, GTK,
wxWidgets, SWT, JavaFX, Go, .NET, Kotlin and Swift bindings use, shows where each one broke, and maps
them onto this repo.

**Path conventions**
- `core/X.scala:N` means `modules/fltk-core/src/main/scala/fltk/X.scala`, line N.
  `effect/X.scala:N` means `modules/fltk-effect/src/main/scala/fltk/effect/X.scala`.
  `sys/X.scala:N` means `modules/fltk-sys/src/main/scala/fltk/sys/X.scala`.
- `cfltk/...` means `native/fltk-sys-1.5.24/cfltk/...` after `native/fetch.sh` (cfltk 1.5.24,
  [`f14494e8`](https://github.com/MoAlyousef/cfltk/tree/f14494e87eb772bdb9eb6cc1881e949218f41f6e)).
  `fltk/src/...` means the FLTK 1.4.5 copy inside it, `cfltk/fltk/src/...`
  ([`a4b9c297`](https://github.com/fltk/fltk/tree/a4b9c2975a2d67435300e3f96a02c751dc458a04)).
- `[SN]/path#Lx` means
  `https://github.com/scala-native/scala-native/blob/de14ea747ce5aa199d137bee41e1f7b9de8b0108/path#Lx`
  (the v0.5.13 tag).

---

## 1. Vocabulary of patterns

Each pattern has a short name used in the rest of this note.

**Parent owns.** A container frees its children when it is freed. The binding must not free a child
a second time, and must cope with children vanishing without being asked. Used by Qt's `QObject` tree
(PyQt's [gotchas](https://www.riverbankcomputing.com/static/Docs/PyQt6/gotchas.html): a parent "keeps
pointers to its children and will automatically call their destructors"), SWT ("Rule 2: Disposing the
parent disposes the children",
[SWT design part 2](https://www.eclipse.org/articles/swt-design-2/swt-design-2.html)), wxWidgets, and
FLTK (`Fl_Group::~Fl_Group` calls `clear()`, `fltk/src/Fl_Group.cxx:446-450`).

**Ownership transfer.** The binding records, per object, whether the GC side or the C++ side must
free it, and flips the flag when a call hands the object over. SIP declares it per argument with the
`Transfer`, `TransferBack` and `TransferThis` annotations
([SIP annotations](https://python-sip.readthedocs.io/en/stable/annotations.html)). Shiboken has the
same in its typesystem, plus a "parent heuristic" that treats a constructor argument named `parent` as
the owner ([Shiboken: object ownership](https://doc.qt.io/qtforpython-6.10/shiboken6/typesystem_ownership.html)).
Qt Jambi starts every object with "Java ownership" and switches to C++ ownership when it gets a parent
([qt-jambi-interest, 2008](https://lists.qt-project.org/pipermail/qt-jambi-interest/2008-November/000778.html)).

**Toggle reference.** A strong reference from the C object to its wrapper that the runtime turns weak
when the wrapper is the only thing keeping the object alive, and strong again when C code takes
another reference. It exists "for binding object to a proxy object managed by another memory manager",
and only one per object works ([`g_object_add_toggle_ref`](https://docs.gtk.org/gobject/method.Object.add_toggle_ref.html)).
Used by PyGObject until 3.55.0, whose changelog lists "Replace toggle references (!449)"
([PyGObject changelog](https://pygobject.gnome.org/changelog.html)), and by GJS.

**Id registry (handle table).** C is given an integer, never a GC pointer. A table on the managed side
maps the integer to the object. An unknown id does nothing. Go's `runtime/cgo.Handle` is exactly this:
an integer whose "zero value is an invalid sentinel", valid "until the program calls Delete on it"
([cgo.Handle](https://pkg.go.dev/runtime/cgo#Handle)). Scala Native's own embedding guide recommends it:
"expose opaque handles backed by a Scala-owned registry and a release function"
(`[SN]/docs/user/embedding.md#L77-L80`).

**Stable reference.** The runtime gives you a pointer-sized token that keeps an object alive and can
be turned back into it, until you release the token. Kotlin/Native's `StableRef.create(x).asCPointer()`
/ `asStableRef()` / `dispose()` ([Kotlin/Native C interop](https://kotlinlang.org/docs/native-c-interop.html)),
JNI global references ("remain valid until they are explicitly freed",
[JNI design](https://docs.oracle.com/en/java/javase/21/docs/specs/jni/design.html)), .NET `GCHandle`,
Swift's `Unmanaged.passRetained(...).toOpaque()` ([Unmanaged](https://developer.apple.com/documentation/swift/unmanaged);
the page could not be read by the fetch tool, so this is from the API names only). Scala Native 0.5.13
has the raw form: `scalanative_GC_add_roots(low, high)` on native memory that holds Scala pointers
(`[SN]/docs/user/embedding.md#L70-L75`). Unlike an id registry, a stale token is a dangling pointer.

**Weak handle + deletion hook (guarded pointer).** The wrapper does not keep the C++ object alive. The
C++ side tells the wrapper when the object dies, or the wrapper asks before each use. Qt's `QPointer` "is
automatically cleared when the referenced object is destroyed" ([QPointer](https://doc.qt.io/qt-6/qpointer.html)),
and `QObject::destroyed` "is emitted immediately before the object obj is destroyed"
([QObject](https://doc.qt.io/qt-6/qobject.html)). FLTK has the same pair: `Fl_Widget_Tracker`
(`fltk/src/Fl.cxx:2158-2170`, cleared by `Fl::clear_widget_pointer` from `~Fl_Widget`,
`fltk/src/Fl_Widget.cxx:166`) and cfltk's single deletion-callback slot in `Widget_Derived<T>`
(`cfltk/include/cfltk/cfl_widget.hpp:105-109`). Python bindings turn a dead wrapper into an exception:
Shiboken says an invalidated wrapper "can't be passed as argument or have an attribute or method accessed";
wxPython Phoenix raises `RuntimeError` and lets `if window:` test liveness
([migration guide](https://docs.wxpython.org/MigrationGuide.html)).

**Canonical wrapper (identity map).** One wrapper per C++ object, so getting an object back from C
returns the same wrapper (with its subclass and its state). wxPython called this OOR, "Original Object
Return"; its demo describes the bug it fixes: `FindWindowById` returned a fresh base-class wrapper, so
calling a subclass method on it failed ([OOR demo](https://git.saurik.com/wxWidgets.git/blob/6ee2116be1a8abc2cf8734bf407767c04a617990:/wxPython/demo/OOR.py)).

**Deferred delete.** Deleting an object while its own code is on the stack is a use-after-free, so the
toolkit queues the deletion until the event loop runs again. Qt: `deleteLater()`, "the object will be
deleted when control returns to the event loop", because "deleting a QObject while it is handling an
event delivered to it can cause a crash" ([QObject](https://doc.qt.io/qt-6/qobject.html)). wxWidgets:
`wxWindow::Destroy()` puts frames and dialogs on a pending-delete list processed at idle time
([wxWindow](https://docs.wxwidgets.org/3.2/classwx_window.html); the page refused the fetch tool, so
this is from memory of that page and not re-checked). FLTK: `Fl::delete_widget`
(`fltk/src/Fl.cxx:1823-1851`), flushed by `Fl::do_widget_deletion` at the start of every wait
(`fltk/src/Fl_System_Driver.cxx:357`).

**Trampoline + user data.** C callbacks are plain function pointers plus a `void*`. The binding
installs one static function per C signature and passes something in the `void*` that leads back to
the managed closure. What goes in the `void*` is the real design choice: a GC pointer (needs pinning
or a stable reference), a stable reference, or an id (needs a registry). Runtimes that can't make a
closure into a C function make the static part mandatory: Kotlin's `staticCFunction` "must not
capture any values", .NET's `[UnmanagedCallersOnly]` methods "must be marked static"
([UnmanagedCallersOnly](https://learn.microsoft.com/en-us/dotnet/api/system.runtime.interopservices.unmanagedcallersonlyattribute)),
and Scala Native rejects a capturing lambda with "Closing over local state of ... in function
transformed to CFuncPtr results in undefined behaviour"
(`[SN]/nscplugin/src/main/scala-3/scala/scalanative/nscplugin/NirGenExpr.scala#L2922`).

**Thunk lifetime.** Runtimes that *can* turn a closure into a C function pointer allocate a thunk, and
the thunk dies with the closure. .NET: "once a delegate has been marshalled out as an unmanaged function
pointer, the garbage collector cannot track its lifetime", which gives random access violations
([callbackOnCollectedDelegate](https://learn.microsoft.com/en-us/dotnet/framework/debug-trace-profile/callbackoncollecteddelegate-mda)).
FLTKSharp fell into exactly this (other-bindings A1).

**Pinning.** The GC promises not to move (or free) an object while C holds a pointer into it. Go:
"All Go pointers passed to C must point to pinned Go memory", pinned for the duration of the call, or
longer with `runtime.Pinner` ([cmd/cgo](https://pkg.go.dev/cmd/cgo)). Kotlin: `usePinned`. JNI: the
"notion of pinning" behind the array-access functions ([JNI design](https://docs.oracle.com/en/java/javase/21/docs/specs/jni/design.html)).
Scala Native's Immix and Commix don't move objects (section 4), so pinning reduces to "keep it reachable".

**Dispose (explicit close).** The program, not the GC, frees native resources: "If you created it, you
dispose it" (SWT, link above). .NET's `IDisposable`, Java's `AutoCloseable`, Qt Jambi's `QScope`
([QScope](https://www.omix-visualization.com/qtjambidocs/latest/qtjambi/io/qt/core/QScope.html)).

**Finalizer hand-off.** If a finalizer or cleaner is used at all, it only *enqueues* the native pointer;
the owning thread frees it later. FLTK.jl does this (other-bindings B4). .NET's `SafeHandle` is the
industrial version: a critical finalizer plus a reference count that P/Invoke bumps during calls, so a
handle is never freed or recycled mid-call ([SafeHandle](https://learn.microsoft.com/en-us/dotnet/api/system.runtime.interopservices.safehandle)).

**Arena / zone.** Temporary native memory tied to a lexical scope and freed at its end. Scala Native's
`Zone` (`[SN]/docs/user/interop.md#L348-L388`), Kotlin's `memScoped`. Right for arguments C only reads
during the call; wrong for anything C keeps.

**Thread confinement + marshal to the UI thread.** One thread owns the UI. Other threads post work to
it. SWT: "SWT will trigger an SWTException for any calls made from a non-UI thread", and
`Display.asyncExec`/`syncExec` post work
([SWT threading](https://help.eclipse.org/latest/topic/org.eclipse.platform.doc.isv/guide/swt_threading.htm)).
JavaFX: `Platform.runLater`. GTK: "only one thread, the main thread, is allowed to call GTK code", use
`GLib.idle_add` ([PyGObject threading](https://pygobject.gnome.org/guide/threading.html)). Qt: thread
affinity. Go: `runtime.LockOSThread` from `init` so `main` stays on the startup thread
([runtime](https://pkg.go.dev/runtime#LockOSThread)).

**GC transition at the boundary.** While a thread runs native code, the GC must not wait for it. Go's
`cgocall` "calls entersyscall so as not to block other goroutines or the garbage collector"
([cgocall.go](https://github.com/golang/go/blob/go1.23.0/src/runtime/cgocall.go)). .NET switches from
cooperative to preemptive mode on every P/Invoke, unless you opt out with `[SuppressGCTransition]`, which
is only allowed for calls that never block, never call back, and never take locks
([SuppressGCTransition](https://learn.microsoft.com/en-us/dotnet/api/system.runtime.interopservices.suppressgctransitionattribute)).
Scala Native does the opposite by default: only `@blocking` externs transition (section 4).

**Exception firewall.** Nothing unwinds out of a callback into C or C++. Rust 1.81: "the non-unwind ABIs
(e.g., "C") will now abort on uncaught unwinds" ([Rust 1.81](https://blog.rust-lang.org/2024/09/05/Rust-1.81.0/)).
PyQt 5.5: "an unhandled Python exception will result in a call to Qt's `qFatal()`", which aborts
([PyQt5 incompatibilities](https://www.riverbankcomputing.com/static/Docs/PyQt5/incompatibilities.html)).
JNI keeps a "pending exception" that the native code must check and clear
([JNI design](https://docs.oracle.com/en/java/javase/21/docs/specs/jni/design.html)).

---

## 2. Where this repo stands, in one table

| Pattern | Used here? | Where |
|---|---|---|
| Parent owns | Yes, FLTK's rule kept as is | `core/Widget.scala:26-28`, manual [concepts-ownership](../manual/concepts-ownership.md) |
| Ownership transfer (tracked flag) | Only for non-widgets: `Image.owned`, `TextBuffer.owned` | `core/Image.scala:21`, `core/TextBuffer.scala:29` |
| Toggle reference | No; not needed (the GC never owns a C++ object) | |
| Id registry | Yes, for every callback that carries data | `core/App.scala:327-343` (timers), `core/MenuItem.scala:210-232` (menus), `core/Callbacks.scala:24-47` (widgets, keyed by C++ address) |
| Stable reference / GC roots | No | |
| Weak handle + deletion hook | Yes, both kinds | `core/Widget.scala:40-53`, `core/Callbacks.scala:83-86` |
| Canonical wrapper | Yes | `core/Widget.scala:295-297`, `core/Widget.scala:351` |
| Deferred delete | Yes, inside callbacks | `core/Widget.scala:266-277` |
| Trampoline + user data | Yes; data is NULL (widgets) or an integer id | `core/Callbacks.scala:60-86`, `core/App.scala:334-343` |
| Pinning | Implicit: Scala arrays passed only for the duration of a call | `core/Draw.scala:169`, `core/ImageTypes.scala:35` |
| Dispose | Yes: `delete()`, `close()`, `AutoCloseable`, `Resource` in the effect layer | `core/Image.scala:34-43`, `effect/Owned.scala:13-14` |
| Finalizer hand-off | No finalizers or cleaners at all | |
| Arena / zone | Yes, for strings C copies | `core/Widget.scala:123` |
| Thread confinement | Yes, checked on every call | `core/App.scala:62-69`, `core/Widget.scala:55-57` |
| GC transition | `@blocking` on 34 externs when written; 118 now (79 `*_handle_event`, 39 others), chosen by `blocking` / `isBlocking` in `tools/bindgen/Bindgen.scala` | `sys/fl.scala:15,75-76`, `sys/lock.scala:8`, `sys/dialog.scala:15-36` |
| Exception firewall | Yes; the one gap (section 3.6) is closed: the drain check uses `Callbacks.noUnwind` | `core/Callbacks.scala:91-102`; gap was in `core/App.scala:151-153` |

---

## 3. Problem by problem

### 3.1 Ownership: who frees the C++ object?

**Options.**
1. *GC owns everything.* The wrapper's finalizer deletes the C++ object.
2. *C++ owns, the binding follows* (parent owns, plus dispose for roots).
3. *Mixed, with ownership transfer flags* (SIP, Shiboken, Qt Jambi).
4. *Shared, with toggle references* (GObject bindings).

**What fails.**
- *GC owns* fights the parent rule. Qt Jambi relied on "GC collecting the window and thus taking the
  button with it", but kept a JNI global reference to every child widget. An anonymous listener class
  then pointed back at the window, so "one has created a circular reference that the GC cannot detect
  and none of them will be collected". Their fix was to tell users that "all top level widgets should
  be explicitly disposed" ([qt-jambi-interest, 2008](https://lists.qt-project.org/pipermail/qt-jambi-interest/2008-November/000778.html)).
  So GC ownership degraded into dispose anyway.
- *GC owns* also makes shutdown order random. PyQt: "The order in which it is done is, in effect,
  random", "only likely to be a problem when the application is terminating"; PyQt6 now destroys
  Python-owned `QObject`s before the application object for that reason
  ([PyQt6 gotchas](https://www.riverbankcomputing.com/static/Docs/PyQt6/gotchas.html)).
- *Transfer flags* must be right on every function: SIP says it is "very important that these are
  specified correctly to avoid crashes"; a wrong flag means a double free or a leak
  ([SIP other topics](https://python-sip.readthedocs.io/en/stable/other_topics.html)). Shiboken needs
  heuristics and per-method overrides to get them right (link above).
- *Toggle references* are subtle enough that PyGObject removed them in 3.55.0 (changelog above). Older
  bugs show the failure modes: a wrapper whose callbacks outlived the link that kept it alive
  ([GNOME bug 546802](https://bugzilla.gnome.org/546802)), and a toggle-notify callback touching a
  dead wrapper ([GNOME bug 709223](https://bugzilla.gnome.org/show_bug.cgi?id=709223)).

**What this repo chose.** Option 2. The GC never frees a C++ object, and dropping a Scala reference
does nothing (manual, [concepts-ownership](../manual/concepts-ownership.md)). Widgets follow FLTK's
parent rule. Root widgets and every non-widget resource are disposed explicitly: `Widget.delete()`
(`core/Widget.scala:266-277`), `Image.close()` (`core/Image.scala:34-43`), `TextBuffer.close()`
(`core/TextBuffer.scala:66-74`), `PixelBuffer.close()` (`core/ImageTypes.scala:485-491`). The effect
layer turns each into a `Resource` released on the GUI thread (`effect/Owned.scala:13-14`,
`effect/Gui.scala:61-68`). The journal records the decision and rejects finalizers
([JOURNAL](../JOURNAL.md), "Key decisions").

**Confirmed by others.** Qt Jambi and SWT both ended at "dispose top-level objects yourself". The
Qt Jambi leak needs a strong root from native code to a wrapper *plus* reliance on the GC to free the
native object. Here the registry is such a root (`Registry.own`, `core/Callbacks.scala:25`), and a
callback closure that captures its window is the same cycle. It does not leak, because nothing waits
for the GC: the C++ delete drops the registry entry (`core/Callbacks.scala:40-41`).

**Where the repo has an ownership transfer without a flag.** `GroupExt.remove` takes a widget out of
its group; it then has no owner, and "nobody frees it but you" (manual). SIP would record this with
`TransferBack`. Here it is documented but not tracked (idea 6 in section 6).

### 3.2 Deletion notice: how does a handle learn its object is gone?

**Options.**
1. *Derived class with a hooked destructor.* The binding subclasses every C++ class it creates and
   overrides the destructor to notify the wrapper. SIP and Shiboken generate such "shadow" classes; cfltk's
   `Widget_Derived<T>` is the same thing (`cfltk/include/cfltk/cfl_widget.hpp:16-110`).
2. *Toolkit signal.* `QObject::destroyed`, GTK's `destroy`.
3. *Weak pointer polled before use.* `QPointer`, `Fl_Widget_Tracker`.
4. *Nothing.* The wrapper dangles.

**What fails.**
- Option 1 only covers objects the binding created. A PyQt user found `sip.isdeleted()` reported false
  for a plain C++ class deleted by C++, but true once the class derived from `QObject`
  ([PyQt list, 2010](https://riverbankcomputing.com/pipermail/pyqt/2010-March/026197.html); the answer
  was not in the archive page). Objects the toolkit creates itself need option 2 or 3.
- Without any notice, wrappers dangle. wxPython users still meet
  "RuntimeError: wrapped C/C++ object of type TreeCtrl has been deleted" when an event handler fires
  during teardown ([discuss.wxpython.org #36808](https://discuss.wxpython.org/t/binding-events-from-a-tree-control/36808),
  [#35367](https://discuss.wxpython.org/t/runtimeerror-wrapped-c-c-object-of-type-statictext-has-been-deleted/35367)).
  An exception is the good outcome; a segfault is the usual one.
- A notice that runs managed code at the wrong time is its own bug. GJS refuses to run JavaScript
  during GC sweeping, so a widget's `destroy` handler triggered from a finalizer is dropped with
  "Attempting to call back into JSAPI during the sweeping phase of GC"
  ([GNOME discourse](https://discourse.gnome.org/t/gjs-looking-for-more-information-about-the-error-attempting-to-call-back-into-jsapi-during-the-sweeping-phase-of-gc/4797)).

**What this repo chose.** Options 1 and 3 together, split by who created the widget
(`core/Widget.scala:17-24`):
- Widgets created from Scala get the cfltk deletion callback at construction
  (`core/Widget.scala:40-42` → `cfltk/include/cfltk/cfl_macros.h:415-420`). It runs inside the C++
  destructor, before `~Fl_Group` deletes the children (`cfltk/include/cfltk/cfl_widget.hpp:105-109`,
  `fltk/src/Fl_Group.cxx:446-450`), so a parent and then each child are notified in turn. The binding's
  own part of the callback only touches Scala state (`core/Callbacks.scala:82-86`). But it also runs
  the `onDelete` listeners (`markDeleted` in `core/Widget.scala`; fltk-effect registers some, for
  example in `effect/Claim.scala`), and those run inside the C++ destructor: a listener must not touch
  the dying widget or its children.
- Widgets FLTK created get an `Fl_Widget_Tracker` (`core/Widget.scala:43-45`), polled by `isDeleted`
  (`core/Widget.scala:51-53`).
- Every call goes through `p`, which throws `WidgetDeletedException` (`core/Widget.scala:55-68`). This
  is Shiboken's "invalidated wrapper" and wxPython's `RuntimeError`.

The notice never runs during a GC, because nothing in this repo is freed by the GC. GJS's problem
can't happen here.

**One gap, from .NET's `SafeHandle`.** .NET warns about handle *recycling*: a freed handle value gets
reused for another object ([SafeHandle](https://learn.microsoft.com/en-us/dotnet/api/system.runtime.interopservices.safehandle)).
Here, `equals` and `hashCode` compare the C++ address (`core/Widget.scala:71-74`). After a widget is
deleted, `malloc` may hand the same address to a new widget. The registry is safe (the entry goes before
the memory is freed, `core/Callbacks.scala:40-41`; foreign entries are filtered by liveness,
`core/Callbacks.scala:37`), but a dead handle kept by user code is `==` to the new widget, and a
`Set` or `Map` keyed by widgets would mix them up. Not tested. Idea 5 in section 6.

> **Status (2026-12-19):** fixed in 72b6c77: widget handles are canonical, so `equals` is identity;
> tree items, menu items and buffers are equal only while both are valid (`regress/handle_address_reuse`,
> which failed before the fix). See FINDINGS section 11.

### 3.3 Callbacks from C into the managed world

**Options for the `void*`.**
1. A GC pointer to the closure (needs pinning, and the GC must know C holds it).
2. A stable reference (StableRef, JNI global ref, GCHandle, `Unmanaged`, `scalanative_GC_add_roots`).
3. An integer id into a managed registry (cgo.Handle).
4. Nothing: look the object up by the C++ pointer the callback already receives.

**What fails.**
- Thunks that die with the closure: .NET's `callbackOnCollectedDelegate` (link above), FLTKSharp.
- Stable references leak if nobody releases them (Kotlin: "must be manually disposed ... to prevent
  memory leaks"; the cgo.Handle docs: the program "must call Delete"), and dangle if released too early.
  The FLTK-specific versions of both are in other-bindings A2 to A4.
- Capturing thread- or fiber-local context in the callback (other-bindings A9).

**What this repo chose.** Options 3 and 4.
- Widget callbacks pass `NULL` as user data (`core/Widget.scala:219`) and look the widget up by the
  `Fl_Widget*` cfltk passes in (`core/Callbacks.scala:58-62`). Hooks do the same
  (`core/Callbacks.scala:64-80`).
- Timers, idle and check callbacks, menu items, text-buffer callbacks and file choosers pass an integer
  id cast to a pointer (`core/App.scala:334`, `core/MenuItem.scala:220-225`,
  `core/TextBuffer.scala:302-304`). Ids are never reused (`core/App.scala:321,330-331`). Menu ids carry
  a tag so the binding can tell its own data from someone else's (`core/MenuItem.scala:215,227`).
- The trampolines are non-capturing `CFuncPtr` values in objects, one per C signature
  (`core/Callbacks.scala:60-86`), which is what Scala Native requires.

**Confirmed by others.** Scala Native's own embedding guide recommends the registry (option 3) over
raw roots (`[SN]/docs/user/embedding.md#L77-L80`). Go's cgo.Handle is the same design, and its "zero
value is an invalid sentinel" is the same rule as "an unknown id does nothing". The repo never needs
`scalanative_GC_add_roots`.

### 3.4 Strings and buffers crossing the boundary

**Options.** Copy into temporary native memory for the call (arena/zone; .NET's default marshalling);
copy into `malloc` memory that somebody frees later (Go's `C.CString`, "allocated in the C heap using
malloc", caller frees, [cmd/cgo](https://pkg.go.dev/cmd/cgo)); pass a pointer into managed memory
pinned for the call (Go arguments, Kotlin `usePinned`, JNI array access).

**What fails.** A temporary given to a C function that *keeps* the pointer. That is the FLTK constructor
label bug every binding hits (FINDINGS 2.1, other-bindings C2). The general rule from Go applies: "C code
may not keep a copy of a Go pointer after the call returns, unless the memory it points to is pinned"
([cmd/cgo](https://pkg.go.dev/cmd/cgo)), and the same holds for arena memory.

**What this repo chose.** All three, chosen per function (manual,
[concepts-strings-memory](../manual/concepts-strings-memory.md)):
- `Zone` strings for calls that copy (`core/Widget.scala:123`; cfltk's setter calls `copy_label`,
  `cfltk/include/cfltk/cfl_macros.h:145-147`).
- `malloc` copies the binding owns for calls that keep the pointer (`core/NativeStrings.scala:17-24`),
  and `NULL` plus `copy_label` for constructors (`core/Widget.scala:313-317`).
- Strings C returns are copied at once (`core/NativeStrings.scala:31-39`), and freed when cfltk
  allocated them (FINDINGS 2.3).
- Scala arrays are passed directly only to calls that use them during the call
  (`core/ImageTypes.scala:31-35`, `core/Draw.scala:169`). Memory FLTK keeps (`Fl_RGB_Image_from_data`)
  comes from a `calloc`'d `PixelBuffer` that closes its images before freeing
  (`core/ImageTypes.scala:454-491`; FINDINGS 3.14).

Passing `arr.at(0)` relies on two facts about Scala Native: the GC does not move objects, and the array
is reachable from the caller's stack for the whole call (section 4). The second holds even when the
array's variable is no longer used after `at(0)`: the conservative stack scan resolves interior
pointers to the object that contains them (`Object_GetUnmarkedObject` → `Object_getInnerPointer` in
`nativelib/src/main/resources/scala-native/gc/immix_commix/Object.c`), so the `Ptr` on the stack keeps
the array alive. Go needs explicit rules for the same thing because its GC may one day move objects.

### 3.5 Threads and the GUI thread

**Options.** Confine all UI calls to one thread and check it (SWT, JavaFX); confine without checking
(GTK, most bindings); lock around every call from any thread (FLTK's `Fl::lock`, cfltk's per-call
`LOCK`).

**What fails.**
- Checks that cover only some calls. JavaFX throws "Not on FX application thread" from some setters and
  not from others, which users reported as inconsistent
  ([openjfx-dev, 2018](https://mail.openjdk.org/pipermail/openjfx-dev/2018-November/022881.html)).
- Flooding the UI thread. JavaFX's `runLater`: "applications should avoid flooding JavaFX with too many
  pending Runnables", "batch up multiple operations into fewer runLater calls"
  ([Platform](https://openjfx.io/javadoc/21/javafx.graphics/javafx/application/Platform.html)).
- A runtime that moves the main routine to another OS thread (go-fltk #126, other-bindings I5; Go's
  answer is `LockOSThread` in `init`, link above).
- GC versus threads blocked in C: covered in section 4.

**What this repo chose.** Confinement with a check on every core call (`core/App.scala:62-69`, called by
`core/Widget.scala:56` and every `App` method except the thread-safe ones: `execute`, `quit`, `awake`). Other threads use one queue and at most one pending
`Fl::awake` (`core/App.scala:130-134,155-173`), which is JavaFX's batching advice built in. Like SWT's
`asyncExec`, `App.execute` is asynchronous; the effect layer's `gui.exec` adds the `syncExec`-style
"wait for the result" as an `IO` (`effect/Gui.scala:33-37`). The event loop stays on the main thread
in the effect layer too (`effect/Gui.scala:132`).

**Confirmed by others.** SWT checks every call and throws, as here. FLTK's own lock is not used for
cross-thread UI updates in core, matching GTK's and Qt's "post to the main loop" advice.

### 3.6 Exceptions crossing C frames

**Options.** Let them unwind (undefined, or works by luck); catch at every entry and report (FLTK.jl,
this repo); catch and abort (Rust since 1.81, PyQt since 5.5); store as pending and rethrow later (JNI).

**What fails.** Unwinding through C++ compiled without exceptions skips every cleanup. cfltk is built
with `-fno-exceptions` on macOS and Linux (`cfltk/CMakeLists.txt:53`), and its `LOCK` macro is a plain
lock/unlock pair, not a scoped guard (`cfltk/include/cfltk/cfl_lock.h:11-16`). An exception unwinding
out of a callback inside a `LOCK` would leave FLTK's recursive lock held once more, which is the hang
of FINDINGS 1.2. FLTK's own state (pushed and focused widget, `Fl::e_number`, saved and restored around
dispatch in `fltk/src/Fl.cxx:1257-1279`) would also be left half updated (other-bindings A6). PyQt moved
from "print and continue" to "abort" because the printed message goes to `stderr`, which nobody reads
(PyQt5 incompatibilities, link above).

**What this repo chose.** Every trampoline body runs inside `Callbacks.guard`
(`core/Callbacks.scala:91-102`): non-fatal exceptions go to `App.onError` and are counted
(`core/App.scala:181-187`), fatal ones abort. Queued tasks catch non-fatal exceptions too
(`core/App.scala:171-172`), and since 72b6c77 the drain check runs inside `Callbacks.noUnwind`, so
fatal ones don't unwind into C either. Scala Native 0.5.13 also documents that exceptions escaping a guarded
callback restore its entry scope, but warns that C and foreign code "cannot unwind Scala exceptions"
(`[SN]/docs/user/embedding.md#L58-L68`), so catching first is required, not optional.

**Gap.** `App.drainCheck` (`core/App.scala:151-153`), the check callback FLTK calls at the start of
every wait, is not wrapped in `Callbacks.guard`. `drain` catches only `NonFatal`
(`core/App.scala:171-172`). A fatal throwable from a task run in a nested loop (a `StackOverflowError`,
an `InterruptedException`, a `ControlThrowable` from a misplaced `boundary.break`) therefore unwinds
through FLTK's `run_checks` instead of aborting like every other callback. Found by reading; not
tested. Idea 2 in section 6.

> **Status (2026-12-19):** fixed in 72b6c77: `drainCheck` runs inside `Callbacks.noUnwind` (the guard
> without counting as a callback). Still untested: no test can trigger a fatal error safely. See
> FINDINGS section 11.
>
> **Status (2026-12-20):** `drainCheck` is gone. Tasks run from an FLTK awake callback
> (`drainAwake`, also inside `Callbacks.noUnwind`), inside `Fl::wait`, nested loops included; the
> loop no longer runs tasks between waits, and the Objective-C pool around each task was removed
> (FINDINGS 1.11). The walk-through below describes the earlier design.

### 3.7 Finalizers and cleaners

**Options.** Free native memory from finalizers (old Java, Python `__del__`); hand off from finalizers
to the owning thread (FLTK.jl, `SafeHandle`-like); no finalizers, only dispose (SWT, this repo).

**What fails.**
- Timing and threads. SWT's authors list it: finalizers run at undefined times, may never run, and
  would need UI-thread synchronization; "We believe it is reasonable to expect programs to explicitly
  free operating system resources" (SWT design part 2).
- Finalizers that call back into the toolkit during GC: the GJS errors in 3.2.
- Handles freed while a native call still uses them: .NET's reason for `SafeHandle`'s reference count
  ("finalizable objects can be reclaimed by garbage collection while executing a method within a platform
  invoke call", [SafeHandle](https://learn.microsoft.com/en-us/dotnet/api/system.runtime.interopservices.safehandle)).

**What this repo chose.** No finalizers, no cleaners, no weak references
(`grep` for `Cleaner|finalize|WeakReference` in `modules/` finds nothing). The journal rejects
finalizers that delete widgets because "they run on the wrong thread and race FLTK" (JOURNAL, "Key
decisions"). Scala Native would not run a `finalize` anyway (section 4). A cleaner is still useful as
a *leak detector*, not a destructor (idea 4 in section 6).

---

## 4. Scala Native 0.5.13 specifics that matter

**Default GC: Immix, non-moving.** `GC.default` is Immix (`[SN]/tools/src/main/scala/scala/scalanative/build/GC.scala#L60`).
The docs call it "a mostly-precise mark-region tracing garbage collector"; Commix is "parallel mark and
concurrent sweep ... based on Immix" (`[SN]/docs/user/sbt.md#L229-L240`). A search of
`nativelib/src/main/resources/scala-native/gc/` for evacuation, compaction or forwarding finds nothing,
so objects never move. This repo's build does not choose a GC, so it uses Immix with multithreading on
(`build.sbt`, `withMultithreading(true)`). Consequence: a `Ptr` into a Scala array stays valid as long as
the array is reachable; no pinning API is needed.

**What the GC scans.** The GC scans Scala thread stacks and the Scala heap. It does not scan the C++ heap
or `malloc` memory: "This memory is not scanned by the garbage collector" (`[SN]/docs/user/interop.md#L409-L419`).
Open zones are the exception: "Memory of an open zone is scanned conservatively by the garbage collector"
(`[SN]/docs/user/interop.md#L386-L388`). "Native storage retaining Scala object pointers is not
automatically a GC root"; `scalanative_GC_add_roots` makes it one (`[SN]/docs/user/embedding.md#L70-L75`,
declared in `[SN]/nativelib/src/main/resources/scala-native/gc/shared/ScalaNativeGC.h#L98`).
So it is safe for C to hold: integers, C++ pointers, `malloc` pointers, and static `CFuncPtr`s. It is
not safe for C to hold any pointer to a Scala object or into a Scala array after the call returns. This
repo holds none (3.3).

**Stop-the-world and threads in C: `@blocking`.** With multithreading the GC stops every thread at a
safepoint. "By default only calls to methods annotated with `@scala.scalanative.unsafe.blocking` would
notify the GC"; others "might lead to deadlocks or longer GC pauses"; `NativeConfig.strictExternCallSemantics`
makes every extern call notify the GC (`[SN]/docs/user/lang.md#L41-L43`). The annotation is declared in
`[SN]/nativelib/src/main/scala/scala/scalanative/unsafe/package.scala#L105-L108`. The compiler wraps a
blocking call in "switch to unmanaged; call; yieldpoint; switch to managed"
(`[SN]/tools/src/main/scala/scala/scalanative/codegen/Lower.scala#L1153-L1160`). The GC still scans the
stack of a thread in a blocking call, including callee-saved registers (0.5.13 changelog, #5203,
`[SN]/docs/changelog/0.5.x/0.5.13.md#L212`). A stuck thread makes the GC abort the process after
`syncTimeout`, 60 seconds by default, `SCALANATIVE_GC_SYNC_TIMEOUT_MS` to change
(`[SN]/docs/user/runtime.md#L150-L163`).

This is the reverse of Go, .NET and JNI, which transition on every native call and make *skipping* the
transition the expert option (section 1, "GC transition"). .NET's rule for skipping it is a useful
checklist for any extern that is *not* `@blocking` here: it must run briefly, never block, never call
back into the runtime, never take locks
([SuppressGCTransition](https://learn.microsoft.com/en-us/dotnet/api/system.runtime.interopservices.suppressgctransitionattribute)).
Almost every cfltk function takes FLTK's lock (FINDINGS 1.1) and many call back into Scala, so by .NET's
standard they all fail the checklist. In practice the lock is uncontended on the GUI thread, so the real
risk is narrower: **a non-`@blocking` extern that runs a nested event loop.** `Fl_Menu_Item::pulldown`
loops on `Fl::wait()` (`fltk/src/Fl_Menu.cxx:1053`) and is reachable from a menu widget's `handle`, so a
Scala call to `handleEvent(Event.Push)` on a menu bar or choice (`core/Widget.scala:233`) would enter it
with the thread still marked managed. While that loop sleeps, a GC requested by another thread (every
cats-effect worker allocates) waits until the next FLTK event re-enters Scala, and aborts after 60 s.
The repo's `@blocking` list covers the direct entry points (`sys/menu.scala:213,490-491`, the dialogs,
`Fl_wait`, `Fl_run`) but not this indirect path. This is a hypothesis from reading the code; it has not
been run. Idea 1 in section 6.

> **Status (2026-12-19):** confirmed and fixed. bindgen marks every `*_handle_event`, `Fl_handle`,
> `Fl_handle_` and the three text-file loaders (`Fl_Text_Buffer_load_file`, `_insertfile`,
> `_appendfile`: a non-UTF-8 file shows a modal alert) `@blocking` (`isBlocking` in
> `tools/bindgen/Bindgen.scala`). `regress/gc_during_nested_loop`: 2 collections in 0.45 s of alert
> before, about 1,000 after. See FINDINGS 1.1 and section 11.

**Callbacks re-enter managed state.** In 0.5.13, every `@exported` method and every `CFuncPtr` wrapper
gets an entry guard (`[SN]/tools/src/main/scala/scala/scalanative/codegen/Lower.scala#L178-L186`,
`[SN]/tools/src/main/scala/scala/scalanative/codegen/ExternalThreadEntry.scala#L62-L77`). On entry it
re-admits the thread to the GC and remembers the previous state; on return it restores it
(`[SN]/nativelib/src/main/resources/scala-native/externalThreads.c#L391-L427`). So a callback FLTK makes
while the GUI thread sleeps in the `@blocking` `Fl_wait_for` correctly becomes managed for its duration,
and may pause there for a GC. The same guard lets threads created outside Scala Native call in
(0.5.13 changelog, #5115, `[SN]/docs/changelog/0.5.x/0.5.13.md#L28-L32`). FLTK only calls back on the GUI
thread, so this repo doesn't need that.

**`CFuncPtr` restrictions.** `CFuncPtrN.fromScalaFunction` accepts a lambda or method reference
(`[SN]/docs/user/interop.md#L300-L340`) but refuses a lambda that captures local state, at compile time
(`[SN]/nscplugin/src/main/scala-3/scala/scalanative/nscplugin/NirGenExpr.scala#L2914-L2923`). Module
fields are not local state, so a trampoline may read global registries, which is the design here
(`core/Callbacks.scala:60-86`).

**Zone.** `Zone { ... }` frees on exit; "Dereferencing zone-allocated memory after the end of the zone is
undefined behavior" (`[SN]/docs/user/interop.md#L381-L384`). `stackalloc` memory lives until the method
returns and is zeroed (`[SN]/docs/user/interop.md#L390-L405`).

**Finalizers and `Cleaner`.** "Finalize method from `java.lang.Object` is never called in Scala Native"
(`[SN]/docs/user/lang.md#L46-L48`). `java.lang.ref.Cleaner` exists since 0.5.10 (changelog
`[SN]/docs/changelog/0.5.x/0.5.10.md#L135-L137`). Its actions run on a daemon thread named
`GC-WeakReferenceCleaner` (`[SN]/javalib/src/main/scala/java/lang/ref/Cleaner.scala#L20-L28`), never on the
GUI thread, and only when the GC supports weak references (`Cleaner.scala#L42-L46`). Soft and phantom
references work in Immix and Commix since 0.5.13 (`[SN]/docs/changelog/0.5.x/0.5.13.md#L36`). So a
cleaner here could only hand work to `App.execute`, the FLTK.jl pattern.

**Exceptions.** Scala Native exceptions use the platform unwinder. The embedding guide says to "catch
failures inside Scala entry points" for C callers and that "arbitrary C++ exceptions must not propagate
through Scala frames" (`[SN]/docs/user/embedding.md#L58-L68`). FLTK and cfltk don't throw (`-fno-exceptions`,
3.6), so only the first rule matters here.

---

## 5. Two stories, step by step

Each step names the world it happens in: **Scala** (Scala code, GC heap), **C ABI** (the cfltk C
functions and `CFuncPtr` trampolines), **C++** (FLTK objects), **OS** (Cocoa / the window server).
"Memory" says what is read or written. The four memory regions are: the **GC heap** (Scala objects),
**malloc memory** (zones, `NativeStrings`, `PixelBuffer`), the **C++ heap** (FLTK objects made with
`new`), and **FLTK globals** (event state, timer list, delete list, watch list).

### 5.1 The story of a click

Setup: a `Button` created from Scala, with `setCallback(b => b.label = "clicked")`, in a shown window,
and the program in `App.run()`.

1. **Scala.** `App.loop` drains queued tasks, then calls `fl.Fl_wait_for(1e20)` (`core/App.scala:110-115`).
   Memory: GC heap (the task queue).
2. **Scala → C ABI.** `Fl_wait_for` is `@blocking` (`sys/fl.scala:76`), so the generated code marks the
   thread *unmanaged* before the call (`[SN]/.../Lower.scala#L1153-L1160`). From now on a GC on another
   thread does not wait for this thread, but still scans its stack.
3. **C ABI → C++.** cfltk's `Fl_wait_for` calls `Fl::wait(dur)` (`cfltk/src/cfl.cpp:384-386`), which calls
   the macOS driver's `wait` (`fltk/src/Fl_cocoa.mm:854-874`). It pushes an autorelease pool
   (`Fl_cocoa.mm:859`). Memory: ObjC autorelease pool.
4. **C++.** The generic part of `wait` deletes widgets queued with `Fl::delete_widget`, runs due timers,
   runs check callbacks and idle callbacks (`fltk/src/Fl_System_Driver.cxx:354-361`). One check callback is
   ours, `App.drainCheck` (`core/App.scala:48,151-153`), which here does nothing because no nested loop
   runs. Memory: FLTK globals (delete list, timer list).
5. **C++ → OS.** `do_queued_events` releases FLTK's lock and sleeps in `nextEventMatchingMask`
   (`fltk/src/Fl_cocoa.mm:836-849`). The thread is idle in Cocoa.
6. **OS.** The user presses the mouse. The window server queues an `NSEvent`; `nextEventMatchingMask`
   returns it, and `sendEvent` dispatches it (`Fl_cocoa.mm:846`) to the window's view, whose `mouseDown`
   calls `cocoaMouseHandler` (`Fl_cocoa.mm:2583-2585`). Memory: Cocoa objects (autoreleased).
7. **C++.** `cocoaMouseHandler` takes FLTK's lock, converts coordinates, and calls
   `Fl::handle(FL_PUSH, window)` (`Fl_cocoa.mm:1056-1066,1143`). FLTK finds the widget under the mouse and
   calls `send_event`, which saves and sets `Fl::e_number`, `Fl::e_x`, `Fl::e_y` and calls the widget's
   `handle` (`fltk/src/Fl.cxx:1257-1279`). Memory: FLTK globals (event state).
8. **C++.** The widget is a `Widget_Derived<Fl_Button>`. Its `handle` runs `Fl_Button::handle` first
   (`cfltk/include/cfltk/cfl_widget.hpp:70-79`): on push it sets the value and asks for a redraw
   (`fltk/src/Fl_Button.cxx:111-128`). No `handle` hook is installed, so `inner_handler` is null.
   Memory: the button's C++ fields.
9. **OS → C++.** The release arrives the same way (steps 6 to 8 with `FL_RELEASE`). `Fl_Button::handle`
   reaches `do_callback(FL_REASON_RELEASED)` (`Fl_Button.cxx:130-150`).
10. **C++.** `Fl_Widget::do_callback` records the reason, puts an `Fl_Widget_Tracker` on the stack (it
    registers itself in FLTK's watch list), and calls `callback_(widget, user_data)`
    (`fltk/src/Fl_Widget.cxx:379-383`). `callback_` is `Callbacks.onCallback` and `user_data` is NULL,
    both set when the callback was first installed (`core/Widget.scala:217-220` →
    `cfltk/include/cfltk/cfl_macros.h:392-394`). Memory: C stack, FLTK globals (watch list).
11. **C ABI → Scala.** `onCallback` is a static function made from a non-capturing lambda
    (`core/Callbacks.scala:60-62`). Its entry guard re-admits the thread to the GC
    (`[SN]/.../externalThreads.c#L391-L412`). If a GC is running, the thread waits here.
12. **Scala.** `Callbacks.guard` increments `depth` and opens the exception firewall
    (`core/Callbacks.scala:91-93`). `Registry.get` looks the C++ address up in a `LongMap`
    (`core/Callbacks.scala:32-37`) and finds the `Button` handle. `fireCallback` reads its `callback`
    field and calls the closure (`core/Widget.scala:254,326`). Memory: GC heap (registry, handle,
    closure).
13. **Scala → C ABI → C++.** The closure sets the label. `label_=` checks the thread and liveness, copies
    the string into a `Zone`, and calls `Fl_Button_set_label` (`core/Widget.scala:55-57,123`). That
    extern is not `@blocking`, so the thread stays managed. cfltk takes FLTK's lock (already held by this
    thread, so it only bumps the count) and calls `copy_label` (`cfltk/include/cfltk/cfl_macros.h:145-147`),
    which `malloc`s FLTK's own copy. The zone is freed when the call returns. Memory: malloc (zone, FLTK's
    label copy), C++ heap (the button's label field).
14. **Scala → C ABI.** The closure returns; `guard` decrements `depth` (`core/Callbacks.scala:102`). The
    entry guard restores the *unmanaged* state the thread had in step 2
    (`[SN]/.../externalThreads.c#L414-L427`).
15. **C++.** `do_callback` checks the tracker: if the callback deleted the button, it stops; otherwise it
    clears the "changed" flag (`fltk/src/Fl_Widget.cxx:384-386`). The tracker leaves the watch list.
    `cocoaMouseHandler` unlocks (`Fl_cocoa.mm:1156`).
16. **C++ → OS.** Back in `do_queued_events`, the loop takes FLTK's lock again and returns
    (`Fl_cocoa.mm:849-851`). On the next `wait`, `Fl::flush` redraws the button with its new label
    (`Fl_cocoa.mm:866`); with a `draw` hook, that would re-enter Scala through `onDraw`, as in steps 11
    to 14. The autorelease pool is released (`Fl_cocoa.mm:873`).
17. **C ABI → Scala.** `Fl_wait_for` returns; the thread switches back to managed. `App.loop` drains any
    queued tasks, each inside its own autorelease pool (`core/App.scala:111,155-173`, FINDINGS 1.11),
    and waits again.

**In the effect layer**, step 12 differs. The callback installed by `installCallback` publishes to a
`Hub` (`effect/Widget.scala:88-95`). Each subscriber's snapshot runs right there, on the GUI thread,
and its result is pushed into that subscriber's queue without blocking (`effect/Hub.scala:30-41`).
The fiber reading `callbacks(...)` (`effect/Widget.scala:73-74`) wakes later on a cats-effect thread.
Memory: GC heap (queues), touched by two threads through a lock-free queue.

### 5.2 The story of a widget's life

1. **Scala.** `Button(10, 10, 80, 30, "Hi")` calls `WidgetCompanion.apply` → `Widget.create`
   (`core/Widget.scala:346,313-317`). `checkThread` makes this the GUI thread on first use, and `App.init`
   initialises FLTK, takes FLTK's lock once and installs `drainCheck` (`core/App.scala:42-50,62-69`).
2. **Scala → C ABI → C++.** `ops.new(x, y, w, h, null)` calls `Fl_Button_new`, which does
   `new Fl_Button_Derived(...)` under the lock (`cfltk/include/cfltk/cfl_macros.h:119-124`). The C++
   constructor adds the widget to `Fl_Group::current()`, so the open window now owns it. The title is NULL
   on purpose (FINDINGS 2.1). Memory: C++ heap (the widget, with cfltk's extra hook fields,
   `cfl_widget.hpp:22-37`), the parent's child array.
3. **Scala.** The `Button` handle is constructed. Because it was created from Scala, the constructor
   adds it to `Registry.own` under its C++ address and installs `onDeleted` as cfltk's deletion callback
   (`core/Widget.scala:40-42`). Memory: GC heap (handle, registry entry), C++ heap (the `deleter` field,
   `cfl_macros.h:415-420`).
4. **Scala → C++.** The label is set with `copy_label` (`core/Widget.scala:316`; step 13 of the click).
5. **Scala.** `setCallback` stores the closure in the handle and, the first time, points the C++
   `callback_` at `onCallback` with NULL user data (`core/Widget.scala:217-220`). Memory: GC heap
   (closure), C++ heap (`callback_`, `user_data_`).
6. **Scala.** Each later call goes through `p`: GUI-thread check, then `isDeleted`, then the C call
   (`core/Widget.scala:55-68`). The handle stays strongly reachable from the registry while the C++
   widget exists, even if user code drops it, so `parent.child(0)` returns the same object later
   (`core/Widget.scala:295-297`).
7. **Scala → C++ (immediate delete).** Outside any callback, `window.delete()` removes the window from its
   parent and calls `ops.delete`, cfltk's `delete (Fl_Window_Derived *)self`
   (`core/Widget.scala:266-273`, `cfltk/include/cfltk/cfl_macros.h:250-252`).
8. **C++ → C ABI → Scala.** `~Widget_Derived<Fl_Window>` runs first and calls the deleter
   (`cfl_widget.hpp:105-109`). `onDeleted` enters Scala and calls `Registry.ownDeleted`, which removes the
   entry and calls `markDeleted`: the handle is marked gone, its closures are dropped, and `onDelete`
   listeners run (`core/Callbacks.scala:40-41,83-86`, `core/Widget.scala:280-287`). The binding doesn't
   touch the C++ object. The `onDelete` listeners are user (or fltk-effect) code running inside the C++
   destructor: they must not touch the dying widget or its children. Memory: GC heap only.
9. **C++.** Then `~Fl_Group` calls `clear()`, which deletes each child (`fltk/src/Fl_Group.cxx:446-450`).
   For the button this repeats step 8: its deleter runs, its registry entry goes, its closure is dropped.
   Then `~Fl_Widget` runs for each object: it nulls every watched pointer to it (which is how trackers
   learn), frees the copied label and removes the widget from its parent (`fltk/src/Fl_Widget.cxx:165-185`,
   `fltk/src/Fl.cxx:1996-2005`). Memory: C++ heap freed, malloc (label copies) freed, FLTK globals (watch
   list) updated.
10. **Scala (deferred delete).** If step 7 happens inside a callback (`Callbacks.depth > 0`), the handle is
    marked dead at once and `Fl_delete_widget` queues the C++ object instead (`core/Widget.scala:270-272`;
    `fltk/src/Fl.cxx:1823-1851` hides it and appends it to the delete list). Steps 8 and 9 happen at the
    start of the next wait (`fltk/src/Fl_System_Driver.cxx:357`, `fltk/src/Fl.cxx:1865-1872`).
    `markDeleted` runs a second time from the deleter and does nothing (`core/Widget.scala:281`).
11. **Scala.** The handle object is now an ordinary dead Scala object. Any use throws
    `WidgetDeletedException`. When user code drops its last reference, the GC frees it. The GC never frees
    C++ memory, at any step.
12. **Foreign variant.** A widget FLTK created itself, reached through `child(i)` or `parent`, is wrapped
    once by `Foreign.wrap`, which finds its real class with a chain of `dynamic_cast`s
    (`core/Foreign.scala:14-17`). Its handle gets an `Fl_Widget_Tracker` instead of a deleter
    (`core/Widget.scala:43-45`; C++ heap, and an entry in FLTK's watch list). Its death is noticed when the
    handle is next used (`core/Widget.scala:51-53`) or by the sweep every 256 lookups
    (`core/Callbacks.scala:35-36,45-47`); the tracker is then freed (`core/Widget.scala:284`).

---

## 6. Ideas from other ecosystems, ranked

Ranked by risk removed per unit of work. None was implemented when this was written. Items 1 to 3 need
tests that run a GUI, so they wait for a quiet desktop.

> **Status (2026-12-19):** items 1, 2 and 5 are done (commit 72b6c77 and the `@blocking` change; see
> each item). Items 3, 4, 6 and 7 are open.

1. **Close the "nested loop inside a non-`@blocking` extern" GC gap.** *Problem:* a nested loop entered
   from Scala through a non-blocking extern (for example `handleEvent(Event.Push)` on a menu widget,
   `core/Widget.scala:233` → `Fl_Menu_Item::pulldown`, `fltk/src/Fl_Menu.cxx:1053`) keeps the GUI thread
   marked managed while it sleeps, so other threads' GCs wait for the next event and the process aborts
   after 60 s (section 4). *From:* Go, .NET and JNI transition on every native call by default; .NET's
   `SuppressGCTransition` checklist. *Options:* mark the `handle_event` and `do_callback` externs of the
   menu family `@blocking`; or measure `NativeConfig.strictExternCallSemantics` (every extern
   transitions; the cost is likely small next to cfltk's per-call pthread lock, but unmeasured).
   *Test:* a worker allocating in a loop while the GUI thread sits in a menu pulled down from
   `handleEvent`, with `SCALANATIVE_GC_SYNC_TIMEOUT_MS` set low.
   **Status (2026-12-19):** done: every `*_handle_event` and `Fl_handle` is `@blocking`, and so are
   the text-file loaders; `regress/gc_during_nested_loop` (section 4).
2. **One exception firewall for every trampoline.** *Problem:* `drainCheck` is the only C entry point
   not wrapped in `Callbacks.guard` (`core/App.scala:151-153`); a fatal throwable from a task in a nested
   loop unwinds through `-fno-exceptions` C++ and leaves FLTK's lock count wrong (3.6). *From:* Rust 1.81
   (abort on unwind out of `extern "C"`), PyQt 5.5 (`qFatal`). *Fix:* wrap it, and add a test that greps
   every `CFuncPtr.fromScalaFunction` in `modules/` for a `guard` call.
   **Status (2026-12-19):** wrapped (`Callbacks.noUnwind`, 72b6c77); the grep test was not added.
3. **GC-stress mode for callbacks.** *Problem:* the claim "C never holds a Scala pointer" is checked by
   design, not by a test that would catch a regression. *From:* .NET's `gcUnmanagedToManaged` debugging
   assistant, which "force[s] a garbage collection before every callback"
   ([callbackOnCollectedDelegate](https://learn.microsoft.com/en-us/dotnet/framework/debug-trace-profile/callbackoncollecteddelegate-mda)),
   and Go's `cgocheck`. *How:* a debug flag that calls `System.gc()` at the start of `Callbacks.guard`,
   used by `examples/stress` and the soak; plus a low `SCALANATIVE_GC_SYNC_TIMEOUT_MS` in those runs so a
   missing `@blocking` fails fast with Scala Native's stuck-thread report (`[SN]/docs/user/runtime.md#L150-L172`).
4. **Leak detector for closeables, built on `Cleaner`.** *Problem:* an owned `Image`, `PixelBuffer`,
   `Offscreen` or surface that is dropped without `close()` leaks native memory silently. *From:* FLTK.jl's
   finalizers that only enqueue (other-bindings B4), .NET's `SafeHandle`, and Netty-style leak detection.
   *How:* register each owned closeable with a `Cleaner` whose action captures only the raw pointer and
   the `ops` object, and calls `App.execute` to report (debug) or free (optional) on the GUI thread. The
   action runs on Scala Native's cleaner thread (`[SN]/javalib/.../Cleaner.scala#L20-L28`), so it must not
   call FLTK itself. `TextBuffer.live` holds owned buffers strongly (`core/TextBuffer.scala:236`), so
   buffers would need a weak registry first.
5. **Handle equality that survives address reuse.** *Problem:* a dead handle is `==` to a new widget that
   `malloc` placed at the same address (`core/Widget.scala:71-74`; 3.2). *From:* .NET's handle-recycling
   warning in `SafeHandle`. *Fix:* make a deleted handle equal only to itself (`eq`), or add an incarnation
   number. Cheap; needs a regression test that deletes and recreates widgets until an address repeats.
   **Status (2026-12-19):** done in 72b6c77 (`regress/handle_address_reuse`; 3.2).
6. **Track detached widgets, like SIP's ownership flags.** *Problem:* `GroupExt.remove` leaves a widget
   with no owner, and nothing reports it if it is never deleted. *From:* SIP's `TransferBack` and
   `sip.ispyowned`-style queries. *How:* a `Diagnostics.counts` entry for widgets created from Scala that
   have no parent and are not windows; the soak would then catch the leak.
7. **A "fatal" error policy for tests.** *Problem:* `App.onError` prints and continues
   (`core/App.scala:181`); a test run can pass with errors nobody reads (the runner checks
   `App.errorCount`, but user programs don't). *From:* PyQt 5.5's change to abort by default because
   `stderr` goes unread. *How:* an option that stops the loop and rethrows the first error from `run()`
   (other-bindings A6 proposed the same).

**Patterns examined and not recommended.**
- *Toggle references.* They solve "the GC may free a C object while C still uses it". Here the GC
  never frees C++ objects, and PyGObject has just removed them (3.1).
- *GC-owned widgets with finalizers.* Qt Jambi's leak and SWT's reasoning (3.1, 3.7), and Scala Native
  runs no `finalize`.
- *Stable references / `scalanative_GC_add_roots` for callback data.* A stale root is a dangling pointer;
  a stale id is harmless. Scala Native's own guide prefers the registry (3.3).
- *Locking around calls from any thread instead of confinement.* JavaFX's inconsistent checks show what
  partial enforcement costs; SWT and this repo check every call (3.5).
