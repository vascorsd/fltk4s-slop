package harness

import cats.effect.{ExitCode, IO, Resource}
import cats.syntax.all.*
import scala.concurrent.duration.*

import fltk.effect.*

/** The long-running test of the fp layer (`fp --soak`; SOAK_SECONDS, default
  * 300), the counterpart of examples/soak for fltk-core.
  *
  * Each cycle acquires a UI as one Resource: a window with a group, buttons,
  * an input, a text editor on an owned TextBuffer, an Emitter, callback
  * streams on the buttons and the input, and claimed events on the group. It
  * drives each one and checks what its stream delivered, then releases it
  * all. Every 25th window is shown first. It fails if
  * - any check in a cycle fails,
  * - anything threw in an FLTK callback (`App.errorCount` grew),
  * - widgets are left alive after a cycle,
  * - any registry in `Diagnostics.counts` doesn't return to its warm-up
  *   baseline,
  * - native memory in use (malloc, not RSS: RSS also counts what the
  *   allocator keeps cached, and swings by hundreds of MB) keeps growing
  *   after warm-up, the first third of the run (over 20% and 25 MB).
  *
  * It found that windows shown and then deleted from a GUI task leaked about
  * 0.5 MB of native memory each on macOS (docs/FINDINGS.md 1.11, fixed in
  * `App`; regression test regress/window_show_delete_in_task).
  */
/** macOS malloc statistics: bytes of native memory in use right now, which,
  * unlike RSS, doesn't count memory the allocator keeps cached after free.
  */
@scala.scalanative.unsafe.extern
private object MallocStats:
  import scala.scalanative.unsafe.*
  // malloc_statistics_t: blocks_in_use, size_in_use, max_size_in_use, size_allocated
  def malloc_zone_statistics(zone: Ptr[Byte], stats: Ptr[CStruct4[CUnsignedInt, CSize, CSize, CSize]]): Unit = extern

object FpSoak:
  /** Native bytes in use in every malloc zone (KB). */
  private def mallocKb(): Long =
    import scala.scalanative.unsafe.*
    import scala.scalanative.unsigned.*
    val st = stackalloc[CStruct4[CUnsignedInt, CSize, CSize, CSize]]()
    MallocStats.malloc_zone_statistics(null, st)
    (st._2.toLong / 1024)

  private final case class Parts(
      win: Window, group: Widget[fltk.Group], buttons: List[Button], input: Input,
      editor: Widget[fltk.TextEditor], buffer: fltk.TextBuffer, emitter: Emitter[Int],
      clicks: List[fs2.Stream[IO, Int]], changes: fs2.Stream[IO, String],
      pushes: fs2.Stream[IO, fltk.EventInfo])

  private def parts(gui: Gui, n: Long): Resource[IO, Parts] =
    for
      win     <- gui.window(420, 300, s"fp soak $n")
      group   <- win.child(fltk.Group(0, 0, 420, 300))
      buttons <- (0 until 6).toList.traverse(i => group.button(10 + (i % 3) * 100, 10 + (i / 3) * 30, 90, 25, s"b$i"))
      input   <- group.input(10, 75, 200, 25)
      buffer  <- gui.owned(fltk.TextBuffer()) // before the editor: it is deleted first
      editor  <- group.child { val e = fltk.TextEditor(10, 110, 400, 150); e.setBuffer(buffer); e }
      emitter <- Emitter[Int]
      clicks  <- buttons.zipWithIndex.traverse((b, i) => b.subscribeCallbacks(_ => i))
      changes <- input.subscribeCallbacks(_.value)
      pushes  <- group.subscribeClaimedEvents(_.event == Event.Push)
      _       <- Resource.eval(if n % 25 == 0 then win.show else IO.unit)
    yield Parts(win, group, buttons, input, editor, buffer, emitter, clicks, changes, pushes)

  private def check(cond: Boolean, msg: => String): IO[Unit] = IO.raiseUnless(cond)(AssertionError(msg))

  // FP_SOAK_VARIANT, to find where memory goes (how FINDINGS 1.11 was found):
  //   all  (default) the full cycle below
  //   bare the same UI as Resources, no streams and no checks
  //   core the same widgets made and deleted by core code in one gui.exec,
  //        with flags: core-noshow, core-notext, core-nowidgets, core-xy
  //        (Window(x, y, w, h)), core-hidefirst, core-later (delete in a
  //        second gui.exec), combinable: core-noshow-notext
  private val variant = scala.sys.env.getOrElse("FP_SOAK_VARIANT", "all")

  private def bareCycle(gui: Gui, n: Long): IO[Unit] =
    (for
      win     <- gui.window(420, 300, s"fp soak $n")
      group   <- win.child(fltk.Group(0, 0, 420, 300))
      buttons <- (0 until 6).toList.traverse(i => group.button(10 + (i % 3) * 100, 10 + (i / 3) * 30, 90, 25, s"b$i"))
      input   <- group.input(10, 75, 200, 25)
      buffer  <- gui.owned(fltk.TextBuffer())
      editor  <- group.child { val e = fltk.TextEditor(10, 110, 400, 150); e.setBuffer(buffer); e }
      _       <- Resource.eval(if n % 25 == 0 then win.show else IO.unit)
    yield buffer).use(b => gui.exec(b.text = s"text $n\n" * 20))

  private def coreCycle(gui: Gui, n: Long): IO[Unit] =
    val flags = variant.split('-').toSet
    gui.exec {
      val win = if flags("xy") then fltk.Window(0, 0, 420, 300, s"fp soak $n") else fltk.Window(420, 300, s"fp soak $n")
      if !flags("nowidgets") then
        val g = fltk.Group(0, 0, 420, 300)
        (0 until 6).foreach(i => fltk.Button(10 + (i % 3) * 100, 10 + (i / 3) * 30, 90, 25, s"b$i"))
        fltk.Input(10, 75, 200, 25)
        g.end()
      val text = Option.when(!flags("notext")) {
        val buf = fltk.TextBuffer()
        val ed  = fltk.TextEditor(10, 110, 400, 150)
        ed.setBuffer(buf)
        buf.text = s"text $n\n" * 20
        (buf, ed)
      }
      win.end()
      if !flags("noshow") && n % 25 == 0 then win.show()
      text.foreach((_, ed) => ed.setBuffer(None))
      if flags("hidefirst") then win.hide()
      if !flags("later") then
        win.delete()
        text.foreach((buf, _) => buf.close())
      (win, text)
    }.flatMap { (win, text) =>
      // "later": delete in a separate GUI task, after the event loop has run
      if flags("later") then
        IO.sleep(5.millis) >> gui.exec { win.delete(); text.foreach((buf, _) => buf.close()) }
      else IO.unit
    }

  private def cycle(gui: Gui, n: Long): IO[Unit] =
    parts(gui, n).use { p =>
      val t = 5.seconds
      for
        _  <- p.buttons.traverse_(b => b.click >> b.click)
        cs <- p.clicks.traverse(_.take(2).compile.toList.timeout(t))
        _  <- check(cs == p.clicks.indices.map(i => List(i, i)).toList, s"clicks $cs")
        _  <- p.input.exec { i => i.value = s"v$n"; i.doCallback() }
        v  <- p.changes.head.compile.lastOrError.timeout(t)
        _  <- check(v == s"v$n", s"input change '$v'")
        _  <- p.group.exec(_.handleEvent(Event.Push))
        e  <- p.pushes.head.compile.lastOrError.timeout(t)
        _  <- check(e.event == Event.Push, s"claimed ${e.event}")
        _  <- gui.exec((0 until 50).foreach(p.emitter.emit))
        es <- p.emitter.stream.take(50).compile.toList.timeout(t)
        _  <- check(es == (0 until 50).toList, s"emitted ${es.take(5)}...")
        tx <- gui.exec { p.buffer.text = s"text $n\n" * 20; p.editor.core.buffer.map(_.length) }
        _  <- check(tx.contains(s"text $n\n".length * 20), s"buffer length $tx")
      yield ()
    }

  private def rssKb(): Long =
    val pid = scala.scalanative.posix.unistd.getpid()
    val p   = ProcessBuilder("ps", "-o", "rss=", "-p", pid.toString).redirectErrorStream(true).start()
    val out = String(p.getInputStream.readAllBytes()).trim
    p.waitFor()
    out.toLongOption.getOrElse(-1L)

  def run(gui: Gui): IO[ExitCode] =
    val seconds = scala.sys.env.get("SOAK_SECONDS").flatMap(_.toIntOption).getOrElse(300)
    // The baseline is taken after a third of the run, so start-up allocation
    // has settled, while a steady leak still shows over the remaining two thirds.
    val warmup  = seconds / 3.0
    for
      start    <- IO.monotonic
      live0    <- gui.exec(fltk.Widget.liveCount)
      errors0  <- IO(fltk.App.errorCount)
      failures <- cats.effect.Ref[IO].of(List.empty[String])
      fail      = (m: String) => IO.consoleForIO.errorln(s"FAIL: $m") >> failures.update(m :: _)
      state    <- cats.effect.Ref[IO].of((0L, Map.empty[String, Int], 0L, 0.0)) // cycles, baseline, warm rss, last report
      elapsed   = IO.monotonic.map(now => (now - start).toMillis / 1000.0)
      _ <- {
        def loop: IO[Unit] =
          elapsed.flatMap { e =>
            if e >= seconds then IO.unit
            else
              for
                (n, base, warmMalloc, last) <- state.get
                c     = variant match
                          case "bare" => bareCycle(gui, n)
                          case v if v.startsWith("core") => coreCycle(gui, n)
                          case _      => cycle(gui, n)
                _    <- c.handleErrorWith(t => fail(s"cycle $n: $t"))
                live <- gui.exec(fltk.Widget.liveCount)
                _    <- IO.whenA(live != live0)(fail(s"cycle $n left ${live - live0} widget(s) alive"))
                (b2, w2) <-
                  if base.isEmpty && e >= warmup then
                    gui.exec(fltk.Diagnostics.counts).flatMap { c =>
                      val r = mallocKb()
                      IO.println(s"warm-up done after ${warmup}s: baseline $c, malloc in use ${r / 1024} MB").as((c, r))
                    }
                  else IO.pure((base, warmMalloc))
                last2 <-
                  if e - last >= 15 then IO.println(f"[$e%6.1fs] cycles=${n + 1}%7d rss=${rssKb() / 1024}%4d MB malloc=${mallocKb() / 1024}%4d MB live=$live").as(e)
                  else IO.pure(last)
                _ <- state.set((n + 1, b2, w2, last2))
                f <- failures.get
                r <- if f.size > 20 then IO.unit else loop
              yield r
          }
        loop
      }
      (n, base, warmMalloc, _) <- state.get
      grown <- gui.exec(fltk.Diagnostics.grown(base))
      _     <- IO.whenA(base.nonEmpty && grown.nonEmpty)(fail(s"registries grew after warm-up: $grown"))
      errors <- IO(fltk.App.errorCount - errors0)
      _     <- IO.whenA(errors > 0)(fail(s"$errors exception(s) in FLTK callbacks (printed above)"))
      rss    = rssKb()
      mal    = mallocKb()
      growth = mal - warmMalloc
      _     <- IO.whenA(warmMalloc > 0 && growth > 25 * 1024 && growth > warmMalloc / 5)(
                 fail(s"native memory in use grew from ${warmMalloc / 1024} MB to ${mal / 1024} MB after warm-up"))
      e     <- elapsed
      fs    <- failures.get
      _     <- IO.println(f"$n cycles in $e%.0fs, rss ${rss / 1024} MB, malloc in use ${mal / 1024} MB (warm ${warmMalloc / 1024} MB)")
      _     <- IO.println(if fs.isEmpty then "fp soak: PASS" else s"fp soak: FAIL (${fs.size})")
    yield if fs.isEmpty then ExitCode.Success else ExitCode.Error
