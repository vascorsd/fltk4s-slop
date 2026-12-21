// Ported from FLTK `test/blocks.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/blocks.cxx
//   Copyright © 2006-2021 by Michael Sweet. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import java.nio.file.{Files, Path}

import fltk.*

/** "Block Attack!": columns of colored blocks scroll in from the right;
  * click two or more adjacent blocks of one color to clear them (a bomb
  * clears its whole color) before they reach the left side.
  *
  * Differences: no sound (the original plays its explosions through
  * CoreAudio, ALSA or Win32 calls; CLAUDE.md, "Only cfltk's C API"); the
  * high score is kept in a temp dir, not the user's settings (CLAUDE.md,
  * "Safety"), and the game is lost with it; the 8x8 screen pattern is a
  * two-color pixmap (cfltk can't make an `Fl_Bitmap` from bits); the
  * window is ended. Clicks and keys go through [[pushAt]] and [[key]].
  */
object Blocks:
  val BlockCols  = 25
  val BlockRows  = 15
  val BlockSize  = 32
  val BlockBlast = 100

  // These factors are used to fine-tune the game when these events
  // occur by multiplying the timer interval with the given factor:
  // (a) enter the next game level
  // (b) click on a "normal block", destroy this one and adjacent blocks
  // (c) click on a "bomb", destroy all blocks of the same color
  val LevelFactor  = 0.900f // was: 0.95
  val NormalFactor = 0.999f
  val BombFactor   = 0.995f

  val colors = List("red", "green", "blue", "yellow", "cyan", "magenta", "gray")
  var blastPixmap: XpmImage           = null
  var normalPixmaps: IndexedSeq[XpmImage] = IndexedSeq.empty
  var bombPixmaps: IndexedSeq[XpmImage]   = IndexedSeq.empty
  // screen_bits {0xff, 0x55, 0xff, 0xaa, ...}: black where a bit is set, the first pixel in bit 0
  val screenXpm = Seq("8 8 2 1", "  c None", "# c #000000") ++
    Seq.fill(2)(Seq("########", "# # # # ", "########", " # # # #")).flatten
  var screenTile: TiledImage = null

  /** `Block`: a struct, copied by value. */
  final class Block(var color: Int = 0, var bomb: Boolean = false, var y: Float = 0):
    def copyFrom(o: Block): Unit = { color = o.color; bomb = o.bomb; y = o.y }

  /** `Column`: a struct, copied by value. */
  final class Column:
    var numBlocks = 0
    val blocks    = Array.fill(BlockRows)(Block())
    var x: Float  = 0
    def copyFrom(o: Column): Unit =
      numBlocks = o.numBlocks
      x = o.x
      for k <- 0 until BlockRows do blocks(k).copyFrom(o.blocks(k))

  /** The sound: none here (see above); the original first lets FLTK handle pending events. */
  def playExplosion(duration: Float): Unit = App.check()

  final class BlockWindow(w0: Int, h0: Int, l: String) extends WidgetWrapper[DoubleWindow]:
    val widget: DoubleWindow = DoubleWindow(w0, h0, l)
    def w = widget.w
    def h = widget.h

    var frames, framesPerSecond = 0
    var frameTime: Long         = 0
    var showFps                 = false

    var numColumns       = 0
    val columns          = Array.fill(BlockCols)(Column())
    var count            = 0
    var help             = false
    var highScore        = 0
    var interval: Float  = 0
    var level            = 0
    var numColors        = 0
    var openedColumns    = 0
    var paused           = false
    var score            = 0
    var title            = ""
    var titleY           = 0
    var random           = scala.util.Random(0)

    init()

    val helpButton = Button(0, 0, 20, 20, "?")
    helpButton.setCallback(_ => helpCb())
    helpButton.shortcut = Shortcut('?')

    val playButton = Button(80, (h - 80) / 2, 80, 80, "@>")
    playButton.setCallback(b => playCb(b))
    playButton.labelSize = 44
    playButton.shortcut = Shortcut(' ')

    highScore = prefs.getInt("high_score", 0)

    val timer = App.addTimeout(0.01666666)(timeoutCb)

    widget.end()
    widget.draw(_ => draw(), superDraw = false)
    widget.handle { (_, event) =>
      // Fl_Double_Window::handle first: a click on a button is the button's
      val overButton = event == Event.Push && List(helpButton, playButton).exists { b =>
        b.visible && App.eventX >= b.x && App.eventX < b.x + b.w && App.eventY >= b.y && App.eventY < b.y + b.h
      }
      if overButton then false
      else if interval < 0.0 || paused then false
      else if event == Event.KeyDown then key(App.eventText, App.eventState)
      else if event == Event.Push then { pushAt(App.eventX, App.eventY); true }
      else false
    }

    // Bomb all blocks of a given color and return the number of affected blocks
    def bomb(color: Int): Int =
      if color >= BlockBlast then return 0
      var count = 1
      for j <- 0 until numColumns; c = columns(j); k <- 0 until c.numBlocks do
        val b = c.blocks(k)
        if b.color == color then
          b.color = -color
          count += 1
      count

    // Tag all blocks connected to the clicked block and return the number
    // of affected blocks
    def click(col: Int, row0: Int): Int =
      val c     = columns(col)
      var row   = row0
      val color = c.blocks(row).color
      if color < 0 || color >= BlockBlast then return 0

      // Find the bottom block...
      while row > 0 && c.blocks(row - 1).color == color do row -= 1

      var count = 0
      while row < c.numBlocks && c.blocks(row).color == color do
        c.blocks(row).color = -color

        if col > 0 && row < columns(col - 1).numBlocks && columns(col - 1).blocks(row).color == color then
          count += click(col - 1, row)

        if col < numColumns - 1 && row < columns(col + 1).numBlocks && columns(col + 1).blocks(row).color == color then
          count += click(col + 1, row)

        count += 1
        row += 1
      count

    // Draw the block window...
    def draw(): Unit =
      // Draw the blocks...
      Draw.setDrawColor(Color.Black)
      Draw.rectf(0, 0, w, h)

      // Draw the blocks...
      for j <- 0 until numColumns; c = columns(j); k <- 0 until c.numBlocks do
        val b  = c.blocks(k)
        val xx = w - c.x.toInt
        val yy = h - BlockSize - b.y.toInt
        def at(img: Image): Unit = img.draw(xx, yy, img.w, img.h)
        if b.color >= BlockBlast then
          b.color += 1
          at(blastPixmap)
        else if b.color < 0 then
          if b.bomb then at(bombPixmaps(-b.color - 1)) else at(normalPixmaps(-b.color - 1))
        else if b.bomb then at(bombPixmaps(b.color - 1))
        else at(normalPixmaps(b.color - 1))

      if interval < 0.0 || paused then
        Draw.setDrawColor(Color.Black)
        screenTile.drawExt(0, 0, w, h, 0, 0)

      // Redraw the widgets...
      playButton.redraw()
      helpButton.redraw()
      widget.drawChildren()

      // Draw any paused/game over/new game message...
      if (paused || interval < 0.0) && playButton.w == 80 then
        if help then
          val s = "Click on adjacent blocks of the same color. Clear all blocks " +
            "before they reach the left side."

          Draw.setFont(Font.HelveticaBold, 24)
          Draw.setDrawColor(Color.Black)
          Draw.drawTextBox(s, 171, 3, w - 250, h - 6, Align.Wrap | Align.Left)

          Draw.setDrawColor(Color.Yellow)
          Draw.drawTextBox(s, 168, 0, w - 250, h, Align.Wrap | Align.Left)
        else
          val s =
            if interval < 0.0 then
              if numColumns != 0 && (now() & 7) < 4 then "Game Over"
              else "Block Attack!\nby Michael R Sweet"
            else "Paused"

          Draw.setFont(Font.HelveticaBold, 32)
          Draw.setDrawColor(Color.Black)
          Draw.drawTextBox(s, 6, 6, w - 6, h - 6, Align.Center)

          Draw.setDrawColor(Color.Yellow)
          Draw.drawTextBox(s, 0, 0, w, h, Align.Center)

      val curtime = now()
      frames += 1
      if curtime > frameTime then
        framesPerSecond = (framesPerSecond + 3 * frames / (curtime - frameTime).toInt) / 4
        frames = 0
        frameTime = curtime

      // Draw the scores and level...
      Draw.setDrawColor(Color.White)
      Draw.setFont(Font.Helvetica, 14)
      Draw.drawTextBox(s" Score: $score", 40, 0, w - 40, 20, Align.Left)

      Draw.drawTextBox(s"High Score: $highScore ", 0, 0, w, 20, Align.Right)

      if level > 1 || titleY <= 0 then Draw.drawTextBox(s"Level: $level ", 0, 0, w, 20, Align.Center)

      if showFps then Draw.drawTextBox(s"FPS: $framesPerSecond ", 0, h - 20, w, 20, Align.Left)

      if titleY > 0 && interval > 0.0 then
        val sz = 14 + titleY * 86 / h

        Draw.setFont(Font.HelveticaBold, sz)
        Draw.setDrawColor(Color.Yellow)
        Draw.drawTextBox(title, 0, titleY, w, sz, Align.Center)

    /** The keys (`FL_KEYBOARD`) while playing. */
    def key(text: String, state: Shortcut): Boolean =
      // '+': raise level
      if (state.code & (Shortcut.Ctrl.code | Shortcut.Alt.code | Shortcut.Meta.code)) == 0 && text == "+" then
        upLevel()
        return true

      // ALT + SHIFT + 'H': clear highscore
      val altShift = Shortcut.Alt.code | Shortcut.Shift.code
      if (state.code & altShift) == altShift && text == "H" then
        highScore = score
        prefs.setInt("high_score", highScore)
        return true
      // 'f': toggle showing frames-per-second
      if text == "f" then showFps = !showFps
      false

    /** A click (`FL_PUSH`) at window coordinates (x, y) while playing. */
    def pushAt(x: Int, y: Int): Unit =
      val mx    = w - x + BlockSize
      val my    = h - y
      var count = 0
      var hit: Block = null

      var j = 0
      while count == 0 && j < numColumns do
        val c = columns(j)
        var k = 0
        var done = false
        while !done && k < c.numBlocks do
          val b = c.blocks(k)
          hit = b
          if mx >= c.x && mx < c.x + BlockSize && my >= b.y && my < b.y + BlockSize then
            count = if b.bomb then bomb(b.color) else click(j, k)
            done = true
          k += 1
        j += 1

      if count < 2 then
        for j <- 0 until numColumns; c = columns(j); k <- 0 until c.numBlocks do
          val b = c.blocks(k)
          if b.color < 0 then b.color = -b.color
      else
        count -= 1

        if hit.bomb then
          playExplosion((0.19 + 0.005 * count).toFloat)

          interval *= BombFactor
          score += count
        else
          playExplosion((0.09 + 0.005 * count).toFloat)

          interval *= NormalFactor
          score += count * count

        if score > highScore then
          highScore = score
          prefs.setInt("high_score", highScore)

        for j <- 0 until numColumns; c = columns(j); k <- 0 until c.numBlocks do
          val b = c.blocks(k)
          if b.color < 0 then b.color = BlockBlast

    // Toggle the on-line help...
    def helpCb(): Unit =
      help = !help
      paused = help
      playButton.label = "@>"
      widget.redraw()

    // Initialize the block window...
    def init(): Unit =
      frames = 0
      framesPerSecond = 0
      frameTime = now()
      showFps = false
      count = 0
      help = false
      interval = -1.0f
      level = 1
      numColors = 3
      numColumns = 0
      paused = false
      score = 0
      title = ""
      titleY = 0

    // Start a new game...
    def newGame(): Unit =
      // Seed the random number generator...
      random = scala.util.Random(now())

      init()

      interval = 0.01666666666f
      openedColumns = 0

      title = "Level: 1"
      titleY = h

      widget.redraw()

    // Play/pause...
    def playCb(wi: Widget): Unit =
      if interval < 0 then newGame()
      else paused = !paused

      if paused then wi.label = "@>"
      else
        wi.label = "@-2||"
        help = false

    def upLevel(): Unit =
      interval *= LevelFactor
      openedColumns = 0
      if numColors < 7 then numColors += 1
      level += 1
      title = s"Level: $level"
      titleY = h

    // Animate the game...
    def timeoutCb(t: Timeout): Unit =
      // Update blocks that have been destroyed...
      var i = 0
      while i < numColumns do
        val c = columns(i)
        var j = 0
        while j < c.numBlocks do
          if c.blocks(j).color > BlockBlast + 5 then
            widget.redraw()

            c.numBlocks -= 1

            for k <- j until c.numBlocks do c.blocks(k).copyFrom(c.blocks(k + 1)) // memmove

            j -= 1

            if c.numBlocks == 0 then
              numColumns -= 1

              for k <- i until numColumns do columns(k).copyFrom(columns(k + 1)) // memmove

              // c --, j = c->num_blocks: this loop ends, the next column moved here is next
              i -= 1
              j = BlockRows
          j += 1
        i += 1

      // Let the rest of the blocks fall and/or move...
      var lastx = columns(0).x
      for i <- 0 until numColumns do
        val c = columns(i)
        if c.x > lastx then
          c.x -= 8
          widget.redraw()

        lastx = c.x + BlockSize

        if !paused && interval > 0.0 then
          widget.redraw()
          c.x += 0.25f

        var lasty = 0f
        for j <- 0 until c.numBlocks do
          val b = c.blocks(j)
          if b.y > lasty then
            widget.redraw()
            b.y -= 4

          lasty = b.y + BlockSize

      // Slide the title text as needed...
      if titleY > 0 then
        widget.redraw()
        titleY -= 2

      // Play the game...
      if !paused && interval > 0.0 then
        count -= 1

        if count <= 0 then
          widget.redraw()
          count = 4 * BlockSize

          if numColumns == BlockCols then
            interval = -1.0f
            playExplosion(0.8f)
            playButton.label = "@>"
          else
            openedColumns += 1

            if openedColumns > 2 * BlockCols then upLevel()

            for k <- numColumns until 0 by -1 do columns(k).copyFrom(columns(k - 1)) // memmove

            numColumns += 1
            val c = columns(0)
            c.x = 0
            c.numBlocks = BlockRows

            for j <- 0 until BlockRows do
              val b = c.blocks(j)
              b.bomb = numColors > 3 && (random.nextInt() & 127) < numColors
              b.color = 1 + random.nextInt(numColors) // 1 + (rand() % num_colors_)
              b.y = (j * (BlockSize + 8) + 24).toFloat
      else
        count -= 1

        if count <= 0 then
          count = 40
          widget.redraw()

      // Update the play/pause button as needed...
      if (paused || interval < 0.0) && playButton.w < 80 then
        val s = playButton.w + 5

        playButton.resize(s, (s - 20) * (h - s) / 120, s, s)
        playButton.labelSize = s / 2 + 4
        widget.redraw()
      else if !paused && interval > 0.0 && playButton.w > 20 then
        val s = playButton.w - 2

        playButton.resize(s, (s - 20) * (h - s) / 120, s, s)
        playButton.labelSize = s / 2 + 4
        widget.redraw()

      t.repeat(if interval > 0.0 then interval else 0.1)

  /** `time(NULL)`. */
  def now(): Long = System.currentTimeMillis() / 1000

  // Fl_Preferences(USER_L, "fltk.org", "blocks"), in a temp dir
  var prefsDir: Path        = null
  var prefs: Preferences    = null
  var bw: BlockWindow       = null

  def main(args: Array[String]): Unit =
    App.scheme = Scheme.Plastic
    App.visibleFocus = false

    prefsDir = Files.createTempDirectory("fltk-blocks")
    prefs = Preferences.fromPath(prefsDir.toString, "fltk.org", "blocks")
    blastPixmap = XpmImage.load("assets/blast.xpm")
    normalPixmaps = colors.map(c => XpmImage.load(s"assets/$c.xpm")).toIndexedSeq
    bombPixmaps = colors.map(c => XpmImage.load(s"assets/${c}_bomb.xpm")).toIndexedSeq
    screenTile = scala.util.Using.resource(Pixmap(screenXpm))(TiledImage(_))

    bw = BlockWindow(BlockCols * BlockSize, BlockRows * BlockSize + 20, "Block Attack!")

    bw.widget.show()

    App.run()
    bw.timer.cancel() // ~BlockWindow
    prefs.close()
    prefsDir.toFile.listFiles().foreach(_.delete())
    Files.delete(prefsDir)
