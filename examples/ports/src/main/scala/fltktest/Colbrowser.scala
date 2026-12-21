// Ported from FLTK `test/colbrowser.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/colbrowser.cxx
//   Copyright 1998-2019 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** The X color browser: the colors of an `rgb.txt` database in a browser,
  * with sliders that find the nearest one.
  *
  * Differences: the database is FLTK's `test/rgb.txt`, copied to `assets/`
  * (the original takes its name from the command line, default `rgb.txt`).
  * The file is read whole, then split into lines as `fgets` would return them.
  * cfltk has no `textfont` for this browser (FINDINGS §9), so the lines are in
  * the default font, not Courier, and their columns don't line up.
  */
object Colbrowser:
  // some constants
  val MaxRgb = 3000

  val FreeCol4   = Color(16 + 3) // FL_FREE_COLOR+3
  val IndianRed  = Color(164)

  var cl: DoubleWindow      = null
  var rescol: Frame         = null
  var dbobj: Button         = null
  var colbr: HoldBrowser    = null
  var rs, gs, bs: ValueSlider = null

  // The original's main declares its own `dbname`, so this global stays empty
  // until the "change database" button loads a file.
  var dbname         = ""
  var labelIsDbname  = false

  final class RGBdb(var r: Int, var g: Int, var b: Int)

  val rgbdb: Array[RGBdb] = Array.fill(MaxRgb)(RGBdb(0, 0, 0))

  def main(args: Array[String]): Unit =
    val dbname = "assets/rgb.txt"

    createFormCl()

    if loadBrowser(dbname) then dbobj.label = dbname
    else dbobj.label = "None"
    dbobj.redraw()

    cl.sizeRange(cl.w, cl.h, 2 * cl.w, 2 * cl.h)

    cl.label = "RGB Browser"
    cl.freePosition()
    cl.show()

    App.run()

  def setEntry(i: Int): Unit =
    val db = rgbdb(i)
    App.setColor(FreeCol4, db.r, db.g, db.b)
    rs.value = db.r
    gs.value = db.g
    bs.value = db.b
    rescol.redraw()

  def brCb(ob: HoldBrowser): Unit =
    val r = ob.value
    if r <= 0 then return
    setEntry(r - 1)

  /** `fgets` over the file's text: a line with its newline, and whether the
    * read reached the end of the file (`feof`).
    */
  final class LineReader(text: String):
    private var pos = 0
    var eof         = false
    def fgets(): Option[String] =
      if pos >= text.length then { eof = true; None }
      else
        val nl  = text.indexOf('\n', pos)
        val end = if nl < 0 then text.length else nl + 1
        val s   = text.substring(pos, end)
        pos = end
        if nl < 0 then eof = true
        Some(s)

  // sscanf(buf, " %d %d %d %n", ...)
  private val Entry = raw"\s*([+-]?\d+)\s*([+-]?\d+)\s*([+-]?\d+)\s*".r

  /** Reads one entry: (r, g, b, name), or None at the end or on a bad line. */
  def readEntry(fp: LineReader): Option[(Int, Int, Int, String)] =
    var buf = fp.fgets() match
      case None    => return None
      case Some(s) => s

    if buf.startsWith("!") then
      fp.fgets() match
        case Some(s) => buf = s
        case None    => () // ignore

    val (r, g, b, n) = Entry.findPrefixMatchOf(buf) match
      case Some(m) => (m.group(1).toInt, m.group(2).toInt, m.group(3).toInt, m.end)
      case None    => return None

    // squeeze out all spaces
    val name = buf.substring(n).filter(c => c != ' ' && c != '\n')

    if fp.eof then None else Some((r, g, b, name))

  def loadBrowser(fname: String): Boolean =
    val text =
      try String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(fname)), "UTF-8")
      catch
        case _: java.io.IOException | _: java.nio.file.InvalidPathException =>
          Dialog.alert(s"Load:\nCan't open '$fname'")
          return false
    val fp = LineReader(text)
    var db = 0
    var lr, lg, lb = -1

    // read the items. As in the original, the browser isn't cleared first:
    // loading a second database adds its lines after the first one's.
    var more = true
    while more && db < MaxRgb do
      readEntry(fp) match
        case None => more = false
        case Some((r, g, b, name)) =>
          rgbdb(db).r = r
          rgbdb(db).g = g
          rgbdb(db).b = b

          // unique the entries on the fly
          if lr != r || lg != g || lb != b then
            db += 1
            lr = r
            lg = g
            lb = b
            colbr.add(f"($r%3d $g%3d $b%3d) $name")

    if db < MaxRgb then rgbdb(db).r = 1000 // sentinel
    else rgbdb(db - 1).r = 1000

    colbr.topLine = 1
    colbr.select(1)
    setEntry(0)

    true

  def searchEntry(r: Int, g: Int, b: Int): Int =
    var mindiff = -1L & 0xffffffffL // (unsigned int)~0
    var j       = 0
    var i       = 0
    while rgbdb(i).r < 256 do
      val db    = rgbdb(i)
      val diffr = r - db.r
      val diffg = g - db.g
      val diffb = b - db.b

      val diff = (3.0 * (diffr * diffr) + 5.9 * (diffg * diffg) + 1.1 * (diffb * diffb)).toLong

      if mindiff > diff then
        mindiff = diff
        j = i
      i += 1
    j

  def searchRgb(): Unit =
    val top = colbr.topLine

    val r = rs.value.toInt
    val g = gs.value.toInt
    val b = bs.value.toInt

    App.setColor(FreeCol4, r, g, b)
    rescol.redraw()
    val i = searchEntry(r, g, b)
    // change topline only if necessary
    if i < top || i > top + 15 then colbr.topLine = i - 8
    colbr.select(i + 1)

  // change database
  def dbCb(ob: Button): Unit =
    val p = Dialog.input("Enter New Database Name", dbname) match
      case Some(s) => s
      case None    => return
    if p == dbname then return

    if loadBrowser(p) then
      dbname = p
      // FLTK doesn't copy labels: after a failed load the original's label is
      // the dbname buffer itself, so it shows the name loaded later
      if labelIsDbname then ob.label = dbname
    else
      ob.label = dbname
      labelIsDbname = true

  def doneCb(): Unit = App.quit() // exit(0)

  def slider(x: Int, sel: Color): ValueSlider =
    val s = ValueSlider(x, 130, 30, 200, "")
    s.typeCode = SliderType.VerticalFill.code
    s.color = IndianRed
    s.selectionColor = sel
    s.setBounds(0, 255)
    s.setPrecision(0)
    s.setCallback(_ => searchRgb())
    s.when = CallbackTrigger.Release
    s

  def createFormCl(): Unit =
    if cl != null then return

    cl = DoubleWindow(400, 385, "")
    cl.box = BoxType.UpBox
    cl.color = IndianRed
    cl.selectionColor = Color(49) // FL_GRAY

    val title = Frame(40, 10, 300, 30, "Color Browser")
    title.box = BoxType.NoBox
    title.labelColor = Color.Red
    title.labelSize = 32
    title.labelFont = Font.HelveticaBold
    title.labelType = LabelType.Shadow

    dbobj = Button(40, 50, 300, 25, "")
    dbobj.box = BoxType.BorderBox
    dbobj.color = IndianRed
    dbobj.selectionColor = IndianRed
    dbobj.setCallback(_ => dbCb(dbobj))

    colbr = HoldBrowser(10, 90, 280, 240, "")
    // colbr->textfont(FL_COURIER): cfltk has no textfont for this browser (FINDINGS §9)
    colbr.setCallback(_ => brCb(colbr))
    colbr.box = BoxType.DownBox

    rescol = Frame(300, 90, 90, 35, "")
    rescol.color = FreeCol4
    rescol.selectionColor = FreeCol4
    rescol.box = BoxType.BorderBox

    rs = slider(300, Color.Red)
    gs = slider(330, Color.Green)
    bs = slider(360, Color.Blue)

    val done = Button(160, 345, 80, 30, "Done")
    done.setCallback(_ => doneCb())

    cl.end()
    cl.resizable(cl)
