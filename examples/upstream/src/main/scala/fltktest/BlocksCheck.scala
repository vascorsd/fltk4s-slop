package fltktest

import fltk.*
import harness.Find

/** Checks [[Blocks]] from outside: the start screen; help and play/pause;
  * columns scrolling in while playing; clicks on blocks laid out here
  * (cfltk can't set event data, so the click is given its coordinates):
  * adjacent blocks of a color cleared and scored by the square, a single
  * one not, a bomb clearing its color, blasts removed and the columns
  * closing up; the keys; the high score in the temp dir's preferences;
  * game over when the columns fill the window. The start is restored.
  */
object BlocksCheck extends harness.Example:
  def source = harness.Source.fltk("test/blocks.cxx")
  def run(): Unit = _root_.fltktest.Blocks.main(Array.empty)
  override def minSmokeSeconds: Double = 3

  override def selfTest(): Unit =
    import _root_.fltktest.Blocks as P
    val bw  = P.bw
    val win = bw.widget
    def texts = Find.drawnTexts(win)
    def turns(n: Int): Unit = for _ <- 1 to n do App.waitFor(0.02)

    // the start screen
    assert(win.label == "Block Attack!" && win.w == 25 * 32 && win.h == 15 * 32 + 20, "line 27")
    assert(App.scheme == Scheme.Plastic && !App.visibleFocus, "line 28")
    assert(bw.interval < 0 && bw.numColumns == 0 && bw.highScore == 0 && bw.level == 1 && bw.numColors == 3, "line 29")
    assert(bw.helpButton.label == "?" && bw.helpButton.shortcut == Shortcut('?') && bw.playButton.label == "@>", "line 30")
    assert(bw.playButton.shortcut == Shortcut(' ') && bw.playButton.w == 80 && bw.playButton.labelSize == 44, "line 31")
    val start = texts
    assert(List(" Score: 0", "High Score: 0 ", "Level: 1 ", "Block Attack!", "by Michael R Sweet").forall(start.contains), start.toString)

    // help pauses and shows the rules; again, back
    bw.helpButton.doCallback()
    assert(bw.help && bw.paused && texts.exists(_.startsWith("Click on adjacent blocks")), texts.toString)
    bw.helpButton.doCallback()
    assert(!bw.help && !bw.paused, "line 39")

    // play: a new game; columns come in from the right, the button shrinks
    bw.playButton.doCallback()
    assert(bw.interval > 0 && bw.title == "Level: 1" && bw.titleY == win.h && bw.playButton.label == "@-2||", "line 43")
    for _ <- 1 to 100 if bw.numColumns == 0 || bw.playButton.w > 20 do turns(1)
    assert(bw.numColumns >= 1 && bw.playButton.w == 20, s"${bw.numColumns} columns, button ${bw.playButton.w}")
    val first = bw.columns(0)
    assert(first.numBlocks == 15 && (0 until 15).forall(k => (1 to 3).contains(first.blocks(k).color) && !first.blocks(k).bomb), "line 47")
    val x0 = first.x
    turns(5)
    assert(bw.columns(0).x > x0 && texts.exists(_.startsWith("Level: 1")), s"${bw.columns(0).x} $x0")
    // pause
    bw.playButton.doCallback()
    assert(bw.paused && bw.playButton.label == "@>", "line 53")
    for _ <- 1 to 100 if bw.playButton.w < 80 do turns(1)
    assert(texts.contains("Paused"), texts.toString) // once the button is back to full size
    assert(bw.playButton.w == 80, "line 55")

    // a layout of our own: two columns at rest, (color, bomb) from the bottom up
    def layout(cols: (Float, List[(Int, Boolean)])*): Unit =
      bw.numColumns = cols.size
      for ((x, blocks), i) <- cols.zipWithIndex do
        val c = bw.columns(i)
        c.x = x
        c.numBlocks = blocks.size
        for ((color, bomb), k) <- blocks.zipWithIndex do
          c.blocks(k).color = color; c.blocks(k).bomb = bomb; c.blocks(k).y = 32f * k
    def colors(i: Int) = (0 until bw.columns(i).numBlocks).map(bw.columns(i).blocks(_).color).toList
    def clickOn(col: Int, row: Int): Unit =
      val c = bw.columns(col)
      bw.pushAt(win.w - c.x.toInt + 16, win.h - c.blocks(row).y.toInt - 16)
    layout(100f -> List(1 -> false, 1 -> false, 2 -> false), 132f -> List(1 -> false, 3 -> false))
    bw.score = 0
    val interval = bw.interval

    // a single block: nothing
    clickOn(0, 2)
    assert(colors(0) == List(1, 1, 2) && colors(1) == List(1, 3) && bw.score == 0, "line 76")
    // empty space: nothing
    bw.pushAt(5, 100)
    assert(colors(0) == List(1, 1, 2) && bw.score == 0, "line 79")
    // three connected blocks of color 1: blasted, (3 - 1)^2 points
    clickOn(0, 0)
    assert(colors(0) == List(100, 100, 2) && colors(1) == List(100, 3), s"${colors(0)} ${colors(1)}")
    assert(bw.score == 4 && bw.highScore == 4 && P.prefs.getInt("high_score") == Some(4), "line 83")
    assert(math.abs(bw.interval - interval * P.NormalFactor) < 1e-9, "line 84")
    // the blasts burn out as the window draws, then go; the columns close up
    for _ <- 1 to 100 if bw.columns(0).numBlocks != 1 || bw.columns(1).numBlocks != 1 do { win.redraw(); turns(1) }
    assert(colors(0) == List(2) && colors(1) == List(3), s"${colors(0)} ${colors(1)}")
    for _ <- 1 to 100 if bw.columns(0).blocks(0).y > 0 || bw.columns(1).blocks(0).y > 0 do turns(1)
    assert(bw.columns(0).blocks(0).y == 0 && bw.columns(1).blocks(0).y == 0, "line 89")

    // a bomb clears its whole color, anywhere: one point per other block
    layout(100f -> List(1 -> false, 2 -> false), 132f -> List(3 -> true), 164f -> List(2 -> false, 3 -> false))
    bw.score = 10
    clickOn(1, 0)
    assert(colors(0) == List(1, 2) && colors(1) == List(100) && colors(2) == List(2, 100), s"${colors(1)} ${colors(2)}")
    assert(bw.score == 12 && bw.highScore == 12, bw.score.toString)
    // a column that is all blasts goes, the next one moves into its place, then slides left to close up
    for _ <- 1 to 100 if bw.numColumns == 3 do { win.redraw(); turns(1) }
    assert(bw.numColumns == 2 && colors(0) == List(1, 2) && colors(1) == List(2), s"${bw.numColumns} ${colors(0)} ${colors(1)}")
    for _ <- 1 to 100 if bw.columns(1).x > 132 do turns(1)
    assert(bw.columns(0).x == 100 && bw.columns(1).x == 132, s"${bw.columns(0).x} ${bw.columns(1).x}")

    // the keys
    val level = bw.level
    assert(!bw.key("+", Shortcut.Ctrl) && bw.level == level, "line 105")
    assert(bw.key("+", Shortcut.None) && bw.level == level + 1 && bw.numColors == 4 && bw.title == s"Level: ${level + 1}", "line 106")
    assert(!bw.key("f", Shortcut.None) && bw.showFps, "line 107")
    assert(!bw.key("f", Shortcut.None) && !bw.showFps, "line 108")
    bw.score = 2
    assert(bw.key("H", Shortcut.Alt | Shortcut.Shift) && bw.highScore == 2 && P.prefs.getInt("high_score") == Some(2), "line 110")
    assert(!bw.key("H", Shortcut.Shift) && bw.highScore == 2, "line 111")
    // (written to the file when the program closes it: cfltk has no Fl_Preferences::flush)
    assert(P.prefs.filename.exists(_.startsWith(P.prefsDir.toString)), P.prefs.filename.toString)

    // game over: the columns fill the window
    layout((0 until 25).map(i => (32f * i + 32f) -> List(1 -> false))*)
    bw.count = 1
    bw.paused = false
    for _ <- 1 to 50 if bw.interval > 0 do turns(1)
    assert(bw.interval < 0 && bw.playButton.label == "@>", "line 120")
    for _ <- 1 to 100 if bw.playButton.w < 80 do turns(1)
    val over = texts
    assert(over.contains("Game Over") || over.contains("Block Attack!"), over.toString)

    // back to the start
    bw.init()
    bw.highScore = 0
    P.prefs.setInt("high_score", 0)
    win.redraw()
    turns(3)
    assert(texts.contains("High Score: 0 ") && bw.numColumns == 0 && bw.playButton.w == 80, "line 131")
