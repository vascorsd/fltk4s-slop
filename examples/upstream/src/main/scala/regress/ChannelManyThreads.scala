package regress

import fltk.*

/** Regression: channel messages sent from many threads at once must all
  * arrive, each sender's in order, at a `while App.waitEvent()` loop that
  * takes one message per iteration (a lost wake-up would leave messages
  * stuck in the queue until some unrelated event).
  */
object ChannelManyThreads extends harness.Example:
  def source = harness.Source.regression(
    "channel messages from many threads (thread_msg keeps one value; awake ring 1023)",
    harness.Ref("FLTK POSIX driver: thread_message is a single static slot", harness.Project.Fltk.url("src/drivers/Posix/Fl_Posix_System_Driver.cxx#L377-L393")),
    harness.Ref("FLTK Fl_lock.cxx: awake ring of 1024 slots, 1023 usable", harness.Project.Fltk.url("src/Fl_lock.cxx#L67-L99")),
    harness.Ref("zfltk channels example: a message can't be 0", harness.Project.Zfltk.url("examples/channels.zig#L8-L12")),
    harness.Ref("our Channel", "modules/fltk-core/src/main/scala/fltk/AppExtras.scala"),
  )

  private val Threads   = 16
  private val PerThread = 200 // one message per loop turn: ~10k turns/s on macOS
  private var received  = 0
  private val last      = Array.fill(Threads)(-1)
  private var outOfOrder = 0
  private var sender: App.Sender[(Int, Int)] = null
  private var receiver: App.Receiver[(Int, Int)] = null

  def run(): Unit =
    val win = Window(300, 100, "channel")
    win.end()
    win.show()
    val (s, r) = App.channel[(Int, Int)]()
    sender = s
    receiver = r
    while App.waitEvent() do r.recv().foreach(take)

  private def take(m: (Int, Int)): Unit =
    val (t, i) = m
    received += 1
    if i != last(t) + 1 then outOfOrder += 1
    last(t) = i

  override def selfTest(): Unit =
    (0 until Threads).map { t =>
      val th = Thread(() => for i <- 0 until PerThread do sender.send((t, i)))
      th.start()
      th
    }.foreach(_.join())
    try
      sender.send(null.asInstanceOf[(Int, Int)])
      throw AssertionError("send(null) accepted")
    catch case _: NullPointerException | _: IllegalArgumentException => ()

  // One message per loop turn (as in fltk-rs programs): 3200 turns take
  // well under a second, so with 2.7 s after selfTest the loop itself must
  // have taken every message. One left in the queue means the loop slept
  // with messages waiting: a lost wake-up. Draining here first would hide it.
  override def minSmokeSeconds = 3.0
  override def finalCheck(): Unit =
    val left = receiver.recvAll()
    assert(left.isEmpty, s"${left.size} message(s) still queued: the loop slept with messages waiting")
    assert(received == Threads * PerThread, s"received $received of ${Threads * PerThread}")
    assert(outOfOrder == 0, s"$outOfOrder out of order")
