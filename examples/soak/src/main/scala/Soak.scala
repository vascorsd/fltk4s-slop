import java.util.concurrent.atomic.AtomicLong

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.*

/** Long-running leak and stability test for fltk-core (default 5 minutes).
  *
  *   SOAK_SECONDS=300 sbt soak/run      (or run the linked binary)
  *
  * Every few milliseconds, on the GUI thread, it builds a window full of
  * widgets that use every kind of registration the binding keeps:
  * - callbacks
  * - browser line data
  * - tree items
  * - menu item callbacks
  * - text buffers with modify callbacks
  * - images
  * - widget ids
  * - timers
  *
  * It then deletes the window again. Every 25th window is shown first, so
  * real drawing happens too. Meanwhile worker threads post GUI work
  * (`App.execute`) and channel messages nonstop, and allocate garbage so the
  * GC keeps running.
  *
  * It fails (exit 1) when:
  * - any registry in `Diagnostics.counts` doesn't return to its warm-up
  *   baseline,
  * - resident memory or native memory in use (malloc) keeps growing after
  *   warm-up (over 20% and 25 MB),
  * - posted work goes missing,
  * - anything throws.
  */
/** macOS malloc statistics: native memory in use. Unlike RSS it doesn't count
  * what the allocator keeps cached after free, nor the GC heap (mapped
  * directly), so it shows leaks on the C side (FLTK, Cocoa) clearly.
  */
@extern
private object SoakMalloc:
  // malloc_statistics_t: blocks_in_use, size_in_use, max_size_in_use, size_allocated
  def malloc_zone_statistics(zone: Ptr[Byte], stats: Ptr[CStruct4[CUnsignedInt, CSize, CSize, CSize]]): Unit = extern

object Soak:
  private val seconds  = scala.sys.env.get("SOAK_SECONDS").flatMap(_.toIntOption).getOrElse(300)
  private val warmup   = math.min(30, math.max(5, seconds / 10))
  private val start    = System.nanoTime()
  private def elapsed  = (System.nanoTime() - start) / 1e9

  private var cycles   = 0L
  private var shown: Option[(Window, TextEditor, TextBuffer)] = None
  private val posted   = AtomicLong(0)
  private val executed = AtomicLong(0)
  @volatile private var stop = false
  private val channel  = Channel[Int]()
  private var received = 0L
  private val sent     = AtomicLong(0)
  private var baseline: Map[String, Int] = Map.empty
  private var warmRss  = 0L
  private var warmMalloc = 0L
  private val samples  = scala.collection.mutable.ArrayBuffer.empty[(Double, Long, Long, Int, Long)]
  private var failures = List.empty[String]

  private def fail(msg: String): Unit = { failures ::= msg; Console.err.println(s"FAIL: $msg") }

  /** Resident set size in KB, from ps (macOS has no /proc). */
  private def rssKb(): Long =
    val pid = scala.scalanative.posix.unistd.getpid()
    val p   = ProcessBuilder("ps", "-o", "rss=", "-p", pid.toString).redirectErrorStream(true).start()
    val out = String(p.getInputStream.readAllBytes()).trim
    p.waitFor()
    out.toLongOption.getOrElse(-1L)

  /** Native memory in use in every malloc zone, in KB. */
  private def mallocKb(): Long =
    val st = stackalloc[CStruct4[CUnsignedInt, CSize, CSize, CSize]]()
    SoakMalloc.malloc_zone_statistics(null, st)
    st._2.toLong / 1024

  /** Inside a callback `delete()` is deferred until the event loop runs,
    * so the editor would still hold the buffer: detach it first.
    */
  private def dispose(parts: (Window, TextEditor, TextBuffer)): Unit =
    val (w, ed, b) = parts
    ed.setBuffer(None)
    w.delete()
    b.close()

  /** One window with a bit of everything, deleted before returning, unless
    * it's shown (then it's deleted on the next cycle).
    */
  private def cycle(): Unit =
    cycles += 1
    shown.foreach(dispose)
    shown = None

    val win = Window(100, 100, 420, 320, s"soak $cycles")
    val buttons = (0 until 8).map { i =>
      val b = Button(10 + (i % 4) * 100, 10 + (i / 4) * 30, 90, 25, s"b$i")
      b.setCallback(_ => ())
      b
    }
    buttons.head.withId(s"soak-$cycles")
    val input = Input(10, 75, 200, 25)
    input.value = "x" * 50
    input.setCallback(_ => ())

    val br = HoldBrowser(10, 105, 130, 100)
    for i <- 1 to 20 do { br.add(s"line $i"); br.setData(i, Array.fill(16)(i)) }
    br.remove(3); br.remove(5)

    val tree = Tree(150, 105, 130, 100)
    for i <- 0 until 30 do tree.add(s"a${i % 5}/b$i")
    tree.setCallback(_ => ())
    tree.remove(tree.findItem("a0/b0").get)

    val mb = MenuBar(290, 105, 120, 25)
    for i <- 0 until 10 do mb.add(s"File/item $i")(_ => ())
    mb.add("File/item 3")(_ => ()) // re-add an existing path: replaces the callback
    mb.remove(1)

    val buf = TextBuffer()
    buf.text = "soak " * 200
    val reg = buf.addModifyCallback((_, _, _, _, _) => ())
    val ed = TextEditor(10, 210, 400, 100)
    ed.setBuffer(buf)
    buf.append("more text")
    if cycles % 2 == 0 then reg.remove()

    val img = RgbImage(Array.fill[Byte](24 * 24 * 3)(cycles.toByte), 24, 24, ColorDepth.Rgb8)
    buttons(1).image = Some(img) // copied by FLTK
    img.close()

    val t1 = App.addTimeout(60.0)(_ => ())
    t1.cancel()
    App.addTimeout(0.001)(_ => ()) // fires on its own

    win.end()
    if cycles % 25 == 0 then
      win.show()
      shown = Some((win, ed, buf))
    else dispose((win, ed, buf))

    for m <- channel.receiver.recvAll() do received += 1

  private def checkpoint(): Unit =
    val rss = rssKb()
    val mal = mallocKb()
    samples += ((elapsed, rss, cycles, Widget.liveCount, mal))
    Console.out.println(f"[${elapsed}%6.1fs] cycles=$cycles%7d rss=${rss / 1024}%4d MB malloc=${mal / 1024}%4d MB live=${Widget.liveCount}%3d " +
      s"execute ${executed.get}/${posted.get} channel $received/${sent.get}")
    Console.out.flush()

  def main(args: Array[String]): Unit =
    App.init()
    val main = Window(10, 10, 260, 60, "soak (running)")
    val status = Frame(0, 0, 260, 60, "")
    main.end()
    main.show()

    // Workers: GUI work through App.execute and messages through a Channel,
    // plus garbage for the GC.
    val sender = channel.sender
    val workers = (1 to 4).map { n =>
      val t = Thread(() =>
        var junk: AnyRef = null
        while !stop do
          posted.incrementAndGet()
          App.execute(() => { executed.incrementAndGet(); () })
          sender.send(n); sent.incrementAndGet()
          junk = List.fill(50)(new Array[Byte](128))
          Thread.sleep(1)
      )
      t.setDaemon(true); t.start(); t
    }

    var lastCheck = 0.0
    val driver = App.repeat(0.004) { t =>
      try
        cycle()
        val e = elapsed
        if baseline.isEmpty && e >= warmup then
          baseline = Diagnostics.counts
          warmRss = rssKb()
          warmMalloc = mallocKb()
          Console.out.println(s"warm-up done after ${warmup}s: baseline $baseline, rss ${warmRss / 1024} MB, malloc ${warmMalloc / 1024} MB")
        if e - lastCheck >= 15 then { lastCheck = e; checkpoint(); status.label = f"$e%.0fs / ${seconds}s, $cycles cycles" }
        if e >= seconds then
          t.cancel()
          stop = true
          shown.foreach(dispose)
          shown = None
          // Let the last posted work and one-shot timers drain, then check.
          App.addTimeout(1.0) { _ =>
            for m <- channel.receiver.recvAll() do received += 1
            checkpoint()
            val grown = Diagnostics.grown(baseline)
            if grown.nonEmpty then fail(s"registries grew: $grown")
            val endRss = samples.last._2
            val growth = endRss - warmRss
            if growth > 25 * 1024 && growth > warmRss / 5 then
              fail(s"resident memory grew ${growth / 1024} MB after warm-up (${warmRss / 1024} -> ${endRss / 1024} MB)")
            val endMalloc = samples.last._5
            val mallocGrowth = endMalloc - warmMalloc
            if mallocGrowth > 25 * 1024 && mallocGrowth > warmMalloc / 5 then
              fail(s"native memory in use grew ${mallocGrowth / 1024} MB after warm-up (${warmMalloc / 1024} -> ${endMalloc / 1024} MB)")
            if executed.get != posted.get then fail(s"App.execute: ${executed.get} of ${posted.get} ran")
            if received != sent.get then fail(s"channel: $received of ${sent.get} received")
            // The last window hidden from a one-shot timer: run() must still
            // return (it hung on macOS before App.wakeIfNoWindows).
            main.hide()
          }
      catch case e: (Exception | AssertionError) =>
        fail(s"cycle $cycles threw $e"); e.printStackTrace(); t.cancel(); stop = true; main.hide()
    }
    App.onError = e => { fail(s"callback threw $e"); e.printStackTrace() }
    App.run()
    workers.foreach(_.join(1000))
    Console.out.println(s"$cycles cycles in ${elapsed.toInt}s")
    if failures.isEmpty then Console.out.println("soak: PASS")
    else
      Console.out.println(s"soak: FAIL (${failures.size})"); failures.reverse.foreach(f => Console.out.println(s"  $f"))
      scala.sys.exit(1)
