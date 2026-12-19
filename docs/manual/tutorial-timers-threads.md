# Timers and threads

FLTK runs on **one thread**, the GUI thread. In `fltk-core` that is the thread that made the first fltk
call. On macOS it must be the process's main thread. Every core call checks the thread and throws
`NotOnGuiThreadException` from any other. This chapter covers how to do work later (timers), and how
to do work elsewhere (threads) and bring the result back.

## Timers

[`App.addTimeout(seconds)(f)`](api:App.addTimeout) runs `f` once on the GUI thread after `seconds`.
[`App.repeat(seconds)(f)`](api:App.repeat) runs it again and again. Both return a
[`Timeout`](api:Timeout) handle. go-fltk's `timeout` example starts a timer that re-arms itself
([go/Timeout.scala](../../examples/upstream/src/main/scala/go/Timeout.scala)):

```scala
private def timeoutCb(t: fltk.Timeout): Unit =
  println("test")
  ticks += 1
  t.repeat(period)

def run(): Unit =
  val win = Window(400, 300, "")
  val btn = Button(2, 2, 60, 30, "Test")
  btn.setCallback(_ => App.addTimeout(period)(timeoutCb))
  win.end()
  win.show()
  App.run()
```

- [`t.repeat(seconds)`](api:Timeout.repeat), called from inside the callback, re-arms the timer
  relative to when it was *due*, not when it ran. That is FLTK's `repeat_timeout`, and periodic timers
  don't drift.
- [`t.cancel()`](api:Timeout.cancel) stops it. [`t.restart(seconds)`](api:Timeout.restart) runs it
  again `seconds` from now. [`t.active`](api:Timeout.active) tells whether it is still armed.
- Each timer has its own integer id on the C side. In FLTK, `Fl::remove_timeout(cb, NULL)` removes
  **every** timeout that uses the same callback, and a binding with one shared trampoline would cancel
  all timers at once. Here `cancel()` removes exactly one
  ([Findings §1.4](../FINDINGS.md#14-flremove_timeoutcb-null-removes-every-timeout-using-cb-fltk-behaviour)).
- [`App.pendingTimeouts`](api:App.pendingTimeouts) counts armed timers, which helps find leaks.

An animation is a repeating timer that updates state and calls `redraw()`. fltk-rs's `pong` uses a
16 ms timer in place of Rust's idle callback with `app::sleep(0.016)`
([rs/Pong.scala](../../examples/upstream/src/main/scala/rs/Pong.scala)):

```scala
App.repeat(0.016) { _ =>
```

There are also [`App.addIdle`](api:App.addIdle), which runs whenever the loop is idle, and
[`App.addCheck`](api:App.addCheck), which runs before each wait. Both return an `IdleHandle` with
`remove()`.

## Doing work on another thread

Long work in a callback freezes the UI. Run it on another thread, and send the result back to the GUI
thread. **Never touch widgets from the worker.** There are three ways back.

### 1. `App.execute`: run this on the GUI thread

[`App.execute(task)`](api:App.execute) is thread-safe. It queues `task` and wakes the event loop, which
runs it on the GUI thread soon. fltk-rs's `terminal` example moves its start-up work to the GUI thread
this way ([rs/Terminal.scala](../../examples/upstream/src/main/scala/rs/Terminal.scala)):

```scala
Thread(() => App.execute(() => startupTests(term)), "startup-tests").start()
```

Queued tasks keep running while a modal dialog or a menu popup runs its nested event loop. The queue
belongs to this library, and FLTK only receives a wake-up. FLTK's own awake ring holds 1023 entries
and silently drops the rest under load
([Findings §1.3](../FINDINGS.md#13-the-awake-ring-holds-1023-entries-extra-awakes-are-dropped-fltk-behaviour)),
so the ring isn't used for tasks.
[`App.executionContext`](api:App.executionContext) is the same queue as a Scala `ExecutionContext`.

### 2. Channels: send messages to the GUI

[`App.channel[T]()`](api:App.channel) returns a `(Sender, Receiver)` pair. `send` is thread-safe and
wakes the loop. The GUI side calls `recv()`, which doesn't block, typically in an
[`App.waitEvent()`](api:App.waitEvent) loop. fltk-rs's `threads_windows`
([rs/ThreadsWindows.scala](../../examples/upstream/src/main/scala/rs/ThreadsWindows.scala)):

```scala
val (s, r) = App.channel[Message]()
def work(result: Message, text: String): Unit =
  s.send(Message.Deactivate)
  Thread { () =>
    Thread.sleep(delayMs)
    s.send(result)
    s.send(Message.Msg(text))
    s.send(Message.Activate)
  }.start()
butInc.setCallback(_ => work(Message.Increment, "Incremented"))
butDec.setCallback(_ => work(Message.Decrement, "Decremented"))

while App.waitEvent() do
  r.recv().foreach { msg =>
    val label = frame.label.toInt
    msg match
      case Message.Increment  => frame.label = (label + 1).toString
      case Message.Decrement  => frame.label = (label - 1).toString
      case Message.Activate   => butInc.activate(); butDec.activate()
      case Message.Deactivate => butInc.deactivate(); butDec.deactivate()
      case Message.Msg(t)     => setHelpText(msgview, t); lastMessage = t; msgWind.show()
  }
```

Unlike fltk-rs, where all channels share one global queue, each [`Channel`](api:Channel) here has its own
unbounded queue. No message is lost or mixed up, however many senders there are.

### 3. `App.awake`: just wake up

[`App.awake()`](api:App.awake) only wakes the event loop (FLTK's `Fl::awake()`). It is useful when a
worker changed some shared state that a timer or the loop polls. `App.awakeCallback(f)` is the same as
`App.execute`.

### Quitting from another thread

[`App.quit()`](api:App.quit) is thread-safe. It makes `App.run()` return.

## FLTK's lock, and why you mostly don't need it

FLTK's own threading model is a global lock: `Fl::lock()` / `Fl::unlock()` around any FLTK call made
off the GUI thread, then `Fl::awake()`. cfltk's `cthreads` example does exactly that, at the raw
`fltk.sys` level ([cfltk/CThreads.scala](../../examples/upstream/src/main/scala/cfltk/CThreads.scala)):

```scala
val writer = Thread(() =>
  for i <- 0 until 1000 do
    Thread.sleep(10)
    fl.Fl_lock()
    Zone(frame.Fl_Box_set_label(bx, toCString(s"Hello $i")))
    CThreads.written = i + 1
    fl.Fl_awake()
    fl.Fl_unlock()
)
```

`fltk-core` doesn't let you do this: core calls are confined to the GUI thread. If you use `fltk.sys`
directly, two rules apply:

1. **`Fl_lock` is `@blocking`.** Scala Native's garbage collector stops every thread, and a thread
   waiting inside C can't stop. If a worker waits for FLTK's lock while the GUI thread needs a GC, both
   wait forever. The binding marks `Fl_lock` (and the event loops and dialogs) `@blocking` so the GC
   can proceed
   ([Findings §1.1](../FINDINGS.md#11-fl_lock-must-be-blocking-for-any-gc-that-stops-the-world-binding-pitfall-high)).
   Nearly every cfltk function takes the lock internally. Take it explicitly around FLTK calls on other
   threads, so the internal locks never have to wait.
2. **Never leave an extra `Fl_lock()` on the GUI thread.** [`App.init`](api:App.init) takes it once. The
   lock is recursive, and a nested lock balanced by `Fl_unlock()` is harmless, but `Fl::wait` releases
   it only once, so an unbalanced second hold is never released while the GUI sleeps, and every other
   thread that locks waits forever
   ([Findings §1.2](../FINDINGS.md#12-never-leave-an-extra-unbalanced-fllock-on-the-gui-thread-fltk-behaviour-high)).

[Threads and the event loop](concepts-threading.md) explains the whole model, including nested event
loops and what happens when the last window is hidden from a timer on macOS
([Findings §1.10](../FINDINGS.md#110-on-macos-hiding-the-last-window-from-a-timer-leaves-flwait-asleep-fltk-behaviour-macos)).

## In the fp layer

`fltk-effect` hides all of this. Every operation is an `IO` that [`gui.exec`](api:effect.Gui.exec)
shifts to the GUI thread, using the same `App.execute` queue. Your own code runs on the cats-effect
pool, so you can call the GUI from any fiber. Timers become fs2 streams such as
`Stream.awakeEvery[IO](1.second)`. From [Demo.scala](../../examples/demo/src/main/scala/Demo.scala):

```scala
val messages: Stream[IO, Msg] = Stream(
  ui.name.changes.map(Msg.NameEdited(_)),
  ui.greet.clicks.as(Msg.GreetClicked),
  ui.reset.clicks.as(Msg.ResetClicked),
  Stream.awakeEvery[IO](1.second).map(Msg.Tick(_)),
  ui.win.events.collect { case e if e.event == Event.Move => Msg.MouseMoved(e.x, e.y) }
).parJoinUnbounded
```

[The `stress` test](../../examples/stress) checks these paths under load: worker threads, GC, nested
loops, channels.
