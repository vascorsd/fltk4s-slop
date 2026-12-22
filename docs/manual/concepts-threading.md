# Threads and the event loop

FLTK is single-threaded, macOS lets only the main thread touch the UI, and Scala Native's garbage
collector has to stop every thread to collect. This chapter explains how the library fits these
together and what that means for your code.

## The GUI thread

The first thread that uses FLTK becomes the **GUI thread**. That happens when you create the first
widget or call [`App.init`](api:App.init) or [`App.run`](api:App.run). On macOS it must be the
process's main thread, which it is when you start from a plain `@main`.

Every call on a widget, image, text buffer or `App` checks that it runs on the GUI thread and throws
`NotOnGuiThreadException` otherwise. Most `Draw` functions don't check: they are only valid while FLTK
draws, which is on the GUI thread anyway. [`App.isGuiThread`](api:App.isGuiThread) tells you where you are. The check is cheap, and
it turns a crash, or a race that shows up once a week, into an exception at the line that caused it.

`App.init` does five things once: it initialises FLTK, registers the image formats, takes FLTK's lock
(which turns on FLTK's thread support), and opens the display
([App.scala](../../modules/fltk-core/src/main/scala/fltk/App.scala)). Queued tasks run from an FLTK
awake callback, inside `Fl::wait`: in nested event loops too (dialogs, popup menus), and on macOS
inside the autorelease pool FLTK keeps around each wait.

## The event loop

| Call | What it does |
|---|---|
| [`App.run()`](api:App.run) | Runs the loop until the last window is closed, `App.quit()` is called, or macOS Quit (Cmd-Q). |
| [`App.runUntilQuit()`](api:App.runUntilQuit) | Runs until `App.quit()` or macOS Quit (Cmd-Q), even with no window shown. |
| [`App.waitEvent()`](api:App.waitEvent) | One step, for hand-written loops (fltk-rs's `app::wait()`). False once no window is shown, after `quit()` or after macOS Quit. |
| [`App.check()`](api:App.check) | Handles pending events without waiting. |
| [`App.waitFor(seconds)`](api:App.waitFor) | Waits up to `seconds` for an event. |
| [`App.quit()`](api:App.quit) | Thread-safe. Makes `run` / `runUntilQuit` return. |

Callbacks, `handle` and `draw` hooks, timers and queued tasks all run on the GUI thread, inside the
loop. While one runs, the UI is frozen, so keep them short and move slow work to another thread.

A hand-written loop is how fltk-rs programs read messages. From
[Messages.scala](../../examples/ports/src/main/scala/rs/Messages.scala):

```scala
val (s, r) = App.channel[Message]()
sender = s
val worker = Thread(() => while true do { App.sleep(1.0); s.send(Message.Increment(2)) })
worker.setDaemon(true)
worker.start()

while App.waitEvent() do
  r.recv() match
    case Some(Message.Increment(step)) => v += step; frame.label = v.toString
    case _                             => ()
```

## Talking to the GUI from other threads

Three thread-safe tools, all built on one queue per purpose and a single pending `Fl::awake()` wake-up:

- [`App.execute(task)`](api:App.execute) runs a `Runnable` on the GUI thread soon.
  [`App.awakeCallback`](api:AppExtras.awakeCallback) is the same thing under fltk-rs's name.
  [`App.executionContext`](api:App.executionContext) wraps it as an `ExecutionContext`, which is what
  the effect layer uses.
- [`Channel`](api:Channel) (`App.channel[T]()`) is fltk-rs's `app::channel`: `send` from any thread,
  `recv` / `recvAll` on the GUI thread. Each channel has its own unbounded queue, so messages are never
  lost or mixed between channels. `w.emit(sender, msg)` makes a widget's callback send `msg`.
- [`App.awake()`](api:App.awake) only wakes the loop.

A worker handing each update to the GUI thread, from
[ThreadAwake.scala](../../examples/ports/src/main/scala/zfltk/ThreadAwake.scala):

```scala
while true do
  Thread.sleep(10)
  val n = count
  App.awakeCallback {
    box.label = s"Hello!\n$n"
    // ...
  }
  count += 1
```

FLTK's own `Fl::awake(cb, data)` ring holds 1023 entries (an array of 1024, one slot always empty)
and drops the rest, and FLTK's
`Fl::thread_msg` holds one value. The library uses neither for data: it keeps its own queues and only
asks FLTK to wake up, at most once while a wake-up is pending
([Findings 1.3](../FINDINGS.md#13-the-awake-ring-holds-1023-entries-extra-awakes-are-dropped-fltk-behaviour),
[`regress/awake_burst`](../EXAMPLES.md#regress-awake-burst): 10k posts from 8 threads, none lost).

Throughput is about 10k messages a second, which is plenty for UI updates. Don't stream bulk data
through a channel ([Findings 1.9](../FINDINGS.md#19-channel--awake-throughput-measurement)).

Tasks queued with `App.execute` run for at most about 20 ms at a time. If more are waiting, the loop
handles events, draws and runs timers before it goes on, so threads that queue work faster than the
GUI thread does it slow the queue down, not the window
([`regress/task_flood`](../EXAMPLES.md#regress-task-flood)). When a loop ends, the tasks queued by then
still run; newer ones run for 20 ms more, and the rest wait for the next loop. A task that runs a
nested loop (a modal dialog) doesn't hold up the tasks queued behind it: they run inside that loop,
so one of them can close the dialog
([`regress/task_behind_nested_loop`](../EXAMPLES.md#regress-task-behind-nested-loop)).

## Timers and idle callbacks

All of these run on the GUI thread:

- [`App.addTimeout(seconds)(f)`](api:App.addTimeout) runs `f` once. It returns a
  [`Timeout`](api:Timeout) you can `cancel()`, `restart(seconds)`, or `repeat(seconds)` from inside `f`
  (drift-free).
- [`App.repeat(seconds)(f)`](api:App.repeat) runs `f` until you cancel it.
- [`App.addIdle`](api:AppExtras.addIdle) runs whenever the loop has nothing else to do. While one is
  installed the loop never sleeps, so remove it when it has nothing to do.
- [`App.addCheck`](api:AppExtras.addCheck) runs before the loop waits.

Each timer carries its own id as its FLTK data, so cancelling one never cancels another
([Findings 1.4](../FINDINGS.md#14-flremove_timeoutcb-null-removes-every-timeout-using-cb-fltk-behaviour)).

## Nested event loops

Modal dialogs ([`Dialog`](api:Dialog)), file and color choosers, popup menus and drag and drop run an
event loop *inside* the call that started them. Work queued with `App.execute` keeps running inside
those nested loops: the library drains its queue from an FLTK awake callback, which every wait runs,
nested ones included. `examples/stress` phase 3 tests this.

Two consequences:

- A callback that opens a dialog can see other callbacks, timers and queued tasks run before the dialog
  returns. Event data such as `App.eventX` reflects the latest event, not the one your callback
  started with. Copy it first, with [`App.eventInfo()`](api:App.eventInfo); the effect layer does
  this for you.
- A widget deleted earlier in the same callback is really deleted by the nested loop
  ([Ownership and deletion](concepts-ownership.md#deleting-widgets)).

## FLTK's lock and the garbage collector

This part matters only if you call `fltk.sys` from threads other than the GUI thread.

FLTK has a global recursive lock. `App.init` takes it once on the GUI thread, and `Fl::wait` releases
it while the loop sleeps. cfltk takes it again inside almost every function (1376 `LOCK(...)` sites).

**Rule 1: lock once.** Never leave an extra `fl.Fl_lock()` on the GUI thread after `App.init`. The
lock is recursive, and a nested `Fl_lock()` that is balanced by `Fl_unlock()` is harmless (FLTK's
manual calls it "benign"; cfltk does exactly that inside every call). But `Fl::wait` releases the lock
only once, so an unbalanced second hold is never released while the GUI sleeps, and workers waiting
for it hang forever
([Findings 1.2](../FINDINGS.md#12-never-leave-an-extra-unbalanced-fllock-on-the-gui-thread-fltk-behaviour-high)).

**Rule 2: `Fl_lock` must not stall the GC.** Scala Native stops every thread before collecting. A
worker blocked in C waiting for the lock can't reach a safepoint. If the GUI thread, which holds the
lock, then needs a collection, the process deadlocks. So `fltk-sys` declares the functions that can
block `@blocking`: `Fl_lock`, `Fl_mutex_lock`, `Fl_run`, `Fl_wait`, `Fl_wait_for`, `Fl_dnd`, the modal
dialogs and choosers (`Fl_message`, `Fl_choice`, `Fl_input`, `Fl_file_chooser`, `Fl_color_chooser`,
`Fl_Native_File_Chooser_show`...), menu popups, `Fl_show_colormap`, the windows' `wait_for_expose`
and `Fl_Printer_begin_job`. Scala Native then treats a
thread inside them as being in native code, and the GC doesn't wait for it
([Findings 1.1](../FINDINGS.md#11-fl_lock-must-be-blocking-for-any-gc-that-stops-the-world-binding-pitfall-high)).

On a worker, take the lock explicitly around raw FLTK calls, as cfltk's own C example does. From
[CThreads.scala](../../examples/ports/src/main/scala/cfltk/CThreads.scala):

```scala
for i <- 0 until 1000 do
  Thread.sleep(10)
  fl.Fl_lock()
  Zone(frame.Fl_Box_set_label(bx, toCString(s"Hello $i")))
  CThreads.written = i + 1
  fl.Fl_awake()
  fl.Fl_unlock()
```

cfltk's internal `LOCK` calls are not `@blocking`. With the lock already held by the worker, they
don't wait, because the lock is recursive. That's why taking it explicitly first matters.

With `fltk-core` you never need any of this: other threads use `App.execute` or a `Channel`, and those
don't need FLTK's lock.

## Quitting

[`App.quit()`](api:App.quit) can be called from any thread. It sets a flag and wakes the loop, and
`run()` returns on the GUI thread. Hiding windows from a worker would be a race, and on macOS it is
illegal ([`regress/quit_from_thread`](../EXAMPLES.md#regress-quit-from-thread)).

macOS Quit (Cmd-Q) closes the windows and sets FLTK's `program_should_quit` flag, and the loops stop
on it ([`regress/program_should_quit`](../EXAMPLES.md#regress-program-should-quit)). The flag stays set,
as in FLTK, so a later `run()` returns at once unless you clear it with `App.programShouldQuit(false)`.

On macOS, a timer that hides the last window used to leave `run()` asleep forever, because a window
going away is not an event. `hide()` and `delete()` now wake the loop when no window is left
([Findings 1.10](../FINDINGS.md#110-on-macos-hiding-the-last-window-from-a-timer-leaves-flwait-asleep-fltk-behaviour-macos)).

## Errors

An exception thrown from a callback, hook, timer or queued task can't propagate into C. It goes to
[`App.onError`](api:App.onError), which prints the stack trace by default, and
[`App.errorCount`](api:App.errorCount) counts it. A fatal error (not `NonFatal`) aborts the process.

## In the fp layer

`fltk-effect` runs FLTK's loop on the main thread and your program on cats-effect's threads.
`gui.exec(thunk)` is `IO(thunk).evalOn(App.executionContext)`: it runs the thunk on the GUI thread
and returns the result to your fiber. See [Rules of the fp layer](concepts-fp-rules.md).
