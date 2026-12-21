package fltktest

import java.nio.file.Files

import fltk.*
import harness.Find

/** Checks [[Device]] from outside: the drawing widgets and buttons, with
  * colors read back from the screen (the clipped rectangles; the buttons'
  * images, the bitmap in the label color); the operation and target
  * buttons, those left out inactive; GO with the image surface and the
  * screen capture, each opening a window with the image, deleted when
  * closed; the SVG file, written to a temp dir without the file dialog. The
  * printer is never used: it would open the print dialog.
  */
object DeviceCheck extends harness.Example:
  def source = harness.Source.fltk("test/device.cxx")
  def run(): Unit = _root_.fltktest.Device.main(Array.empty)

  override def selfTest(): Unit =
    import _root_.fltktest.Device as P
    val w2 = P.w2
    def radio(l: String) = Find.labelled[RadioRoundButton](l)
    def pick(l: String): Unit =
      val r = radio(l)
      r.parent.foreach(_.children.foreach { case o: RadioRoundButton => o.value = o eq r; case _ => () })
      r.doCallback()
    val isMac = scala.scalanative.meta.LinktimeInfo.isMac

    // the setup
    assert(w2.label == "Graphics test" && w2.w == 500 && w2.h == 568 && w2.shown, "line 31")
    val frames = Find.all[Frame].filter(_.label.nonEmpty)
    for l <- List("Clipping and rect(f):", "Integer primitives", "Sub-pixel drawing of", "Line styles", "Complex (double) drawings:") do
      assert(frames.exists(f => f.label.startsWith(l) && f.align == Align.Top && f.labelSize == 10 && f.visible), l)
    assert(frames.exists(f => f.label.startsWith("Background is not printed") && !f.visible), "line 35")
    assert(!P.group.active && !Find.labelled[ReturnButton]("Return").active && Find.all[Clock].size == 1, "line 36")
    assert(P.operation == "Fl_Image_Surface" && (P.target eq w2) && radio("Fl_Image_Surface").value && radio("Decorated window").value, "line 37")
    for op <- P.operations do
      val r = radio(op)
      assert(r.active == !P.leftOut.contains(op) && r.labelSize == 12, op)
      if !r.active then assert(r.tooltip.startsWith("left out: "), op)

    // what is drawn: colors read back from the window
    def pixels(w: Widget): Option[Seq[(Int, Int, Int)]] =
      w2.redraw(); App.flush()
      val px = Draw.captureWindowPart(w2, w.x, w.y, w.w, w.h).map { img =>
        try img.toRgbData.grouped(3).map(p => (p(0) & 0xff, p(1) & 0xff, p(2) & 0xff)).toSeq finally img.close()
      }
      assert(px.isDefined || !isMac, "the screen can't be read back")
      px
    def at(x: Int, y: Int): Option[(Int, Int, Int)] =
      Draw.captureWindowPart(w2, x, y, 1, 1).map(img => try { val d = img.toRgbData; (d(0) & 0xff, d(1) & 0xff, d(2) & 0xff) } finally img.close())
    for _ <- 1 to 40 if isMac && at(0, 0).isEmpty do App.waitFor(0.05)
    w2.redraw(); App.flush()
    // clipping and rect(f): red, then dark green clipped to leave 1 pixel of it, then yellow
    val clip = frames.find(_.label.startsWith("Clipping")).get
    for (dx, c) <- List(5 -> Color.Red, 6 -> Color.DarkGreen, 10 -> Color.Yellow, 50 -> Color.Yellow); p <- at(clip.x + dx, clip.y + 15) do
      assert(p == c.toRgb, s"clipping, x+$dx: $p, expected ${c.toRgb}")
    // the buttons: a white X, under the image drawn with the label
    def count(w: Widget)(f: ((Int, Int, Int)) => Boolean): Int = pixels(w).fold(-1)(_.count(f))
    val white = count(P.bBitmap)(_ == (255, 255, 255))
    val green = count(P.bBitmap)(_ == Color.Green.toRgb)
    assert(white != 0 && green != 0, s"bitmap button: $white white, $green green pixels")
    val reddish = count(P.bRgb) { case (r, g, b) => r > 200 && g < 60 && b < 60 }
    assert(reddish != 0, "the RGB image isn't drawn")
    assert(P.bBitmap.labelColor == Color.Green && P.bRgb.image.exists(i => i.w == 80 && i.h == 80), "line 66")

    // the operations and targets
    pick("fl_capture_window()")
    assert(P.operation == "fl_capture_window()", "line 70")
    pick("Sub-window")
    assert(P.target eq P.w3, "line 72")
    pick("Group")
    assert(P.target eq P.group, "line 74")

    // GO: a new window with the image, deleted when closed
    def go(title: String, target: Widget): Unit =
      val before = App.windows.toSet
      Find.labelled[Button]("GO").doCallback()
      val opened = App.windows.filterNot(before)
      assert(opened.size == 1 && opened.head.label == title && opened.head.color == Color.Yellow, opened.map(_.label).toString)
      val win   = opened.head
      val frame = win.children.collectFirst { case f: Frame => f }.get
      assert(frame.box == BoxType.NoBox && frame.x == 5 && frame.y == 5 && win.w == frame.w + 10 && win.h == frame.h + 10, "line 84")
      assert(frame.image.isDefined && frame.w == target.w && frame.h == target.h, s"$title: ${frame.w}x${frame.h}, target ${target.w}x${target.h}")
      win.doCallback()
      for _ <- 1 to 5 do App.waitFor(0.02)
      assert(!App.windows.exists(_ eq win) && win.isDeleted, s"$title isn't deleted")
    pick("Fl_Image_Surface")
    go("Fl_Image_Surface", P.group)
    pick("Sub-window")
    go("Fl_Image_Surface", P.w3)
    pick("Decorated window")
    val before = App.windows.toSet
    Find.labelled[Button]("GO").doCallback()
    val decorated = App.windows.filterNot(before)
    assert(decorated.size == 1 && decorated.head.w == w2.decoratedW + 10 && w2.decoratedW >= w2.w, s"${decorated.map(_.w)} ${w2.decoratedW}")
    decorated.head.doCallback()
    pick("fl_capture_window()")
    if isMac then
      pick("Group")
      go("fl_capture_window()", P.group)
      pick("Sub-window")
      go("fl_capture_window()", P.w3)

    // the SVG file: the target drawn, a window with its frame
    val dir = Files.createTempDirectory("fltk-device")
    try
      def svg(target: Widget): String =
        val f = dir.resolve("out.svg")
        P.writeSvg(target, f.toString)
        String(Files.readAllBytes(f), "UTF-8")
      val group = svg(P.group)
      assert(group.contains("<svg") && group.contains(s"""width="${P.group.w}px"""") && group.contains(">rad<") && group.contains(">check<"),
        group.take(300))
      val window = svg(w2)
      assert(window.contains(s"""width="${w2.decoratedW}px"""") && window.contains(">Hello, World<") && window.contains(">Return<"),
        window.take(300))
    finally
      dir.toFile.listFiles().foreach(_.delete())
      Files.delete(dir)

    // back to the start
    pick("Fl_Image_Surface")
    pick("Decorated window")
    for _ <- 1 to 5 do App.waitFor(0.02)
    assert(App.windows.filter(_.parent.isEmpty) == List(w2) && P.operation == "Fl_Image_Surface" && (P.target eq w2), App.windows.map(_.label).toString)
