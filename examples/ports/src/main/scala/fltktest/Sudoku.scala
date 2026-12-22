// Ported from FLTK `test/sudoku.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/sudoku.cxx
//   Copyright © 2005-2018 by Michael Sweet. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import java.nio.file.{Files, Path}

import scala.collection.mutable
import scala.util.Using

import fltk.*

/** Michael Sweet's Sudoku: new games at four levels, checking, solving,
  * restarting, undo and redo, helper marks, and the game, level and window
  * position kept in preferences between runs.
  *
  * Differences: no sound (the original plays its notes through CoreAudio,
  * ALSA or Win32 calls; CLAUDE.md, "Only cfltk's C API"): "Mute Sound" only
  * keeps its setting, and the notes are counted in [[notesPlayed]]. The
  * preferences are kept in a temp dir, not the user's settings (CLAUDE.md,
  * "Safety"), and are lost with it. Games come from `java.util.Random`, not
  * C's `rand()`, so a seed gives another puzzle than the original's, and
  * starting a grid over leaves the box (the original reads and may write
  * outside the grid; FINDINGS §12). The
  * icon is FLTK's `sudoku.xbm` loaded from a file (cfltk can't make an
  * `Fl_Bitmap` from bits), and the window keeps no 5-pixel resize steps or
  * square aspect (cfltk's `size_range` has no `dw`, `dh` or `aspect`).
  * Cell clicks and keys go through [[SudokuCell.push]] and [[SudokuCell.key]].
  */
object Sudoku:
  // Default sizes...
  val GroupSize  = 160
  val CellSize   = 50
  val CellOffset = 5
  /** USE_MACOS: the menu bar is the system's, not in the window. */
  val UseMacos   = scala.scalanative.meta.LinktimeInfo.isMac
  val MenuOffset = if UseMacos then 0 else 25

  type State = Int
  type GameState = Array[State] // 81 of them

  /** The notes the original would play (it plays 'A' + value - 1). */
  val notesPlayed = mutable.ListBuffer.empty[Char]

  // Sudoku cell class...
  final class SudokuCell(val row: Int, val col: Int, x: Int, y: Int, w: Int, h: Int):
    val widget = CustomWidget(x, y, w, h)
    private var readonly0 = false
    private var value0    = 0
    private var hintMap   = 0

    def readonly: Boolean = readonly0
    def readonly_=(r: Boolean): Unit = { readonly0 = r; widget.redraw() }
    def setHint(n: Int): Unit = { hintMap |= (1 << n); widget.redraw() }
    def clearHint(n: Int): Unit = { hintMap &= ~(1 << n); widget.redraw() }
    def clearHints(): Unit = { hintMap = 0; widget.redraw() }
    def setHintMap(v: Int): Unit = hintMap = v
    def getHintMap: Int = hintMap
    def hintSet(n: Int): Boolean = (hintMap & (1 << n)) != 0
    def value: Int = value0
    def value_=(v: Int): Unit = { value0 = v; widget.redraw() }
    def state: State = (hintMap >> 1) | (value0 << 12) | ((if readonly0 then 1 else 0) << 9)
    def state_=(s: State): Unit =
      hintMap   = (s & 0x000001ff) << 1
      readonly0 = ((s & 0x00000200) >> 9) != 0
      value0    = (s & 0x0000f000) >> 12
      if readonly0 then widget.color = Color.Background /* FL_GRAY */ else widget.color = Color.Light3
      widget.redraw()

    value = 0
    widget.draw(_ => draw(), superDraw = false)
    widget.handle((_, e) => handle(e))

    private val align = Array(
      Align.TopLeft, Align.Top, Align.TopRight,
      Align.Left, Align.Center, Align.Right,
      Align.BottomLeft, Align.Bottom, Align.BottomRight)

    // Draw cell
    def draw(): Unit =
      val (x, y, w, h) = (widget.x, widget.y, widget.w, widget.h)
      // Draw the cell box...
      if readonly then Draw.drawBox(BoxType.UpBox, x, y, w, h, widget.color)
      else Draw.drawBox(BoxType.DownBox, x, y, w, h, widget.color)

      // Draw the cell background...
      if App.focus.contains(widget) then
        val c = Color.average(Color.Selection, widget.color, 0.5)
        Draw.setDrawColor(c)
        Draw.rectf(x + 4, y + 4, w - 8, h - 8)
        Draw.setDrawColor(widget.labelColor.contrast(c))
      else Draw.setDrawColor(widget.labelColor)

      // Draw the cell value...
      if value0 != 0 then
        Draw.setFont(Font.HelveticaBold, h - 10)
        Draw.drawTextBox(value0.toString, x, y, w, h, Align.Center)
      else
        Draw.setFont(Font.HelveticaBold, h / 5)
        for i <- 1 to 9 if hintSet(i) do
          Draw.drawTextBox(i.toString, x + 5, y + 5, w - 10, h - 10, align(i - 1))

    // Handle events in cell
    def handle(event: Event): Boolean =
      if event == Event.Focus then
        App.focus = widget
        widget.redraw()
        true
      else if event == Event.Unfocus then
        widget.redraw()
        true
      else if event == Event.Push then
        if !readonly && App.eventInsideWidget(widget) then { push(App.eventClicks); true }
        else false
      else if event == Event.KeyDown then
        if App.eventState.has(Shortcut.Ctrl) then false
        else key(App.eventKey, App.eventState)
      else false

    /** FL_PUSH on an editable cell, `clicks` being `Fl::event_clicks()`. */
    def push(clicks: Int): Unit =
      if clicks != 0 then
        // 2+ clicks increments/sets value
        if value != 0 then
          if value < 9 then value = value + 1
          else value = 1
        else value = nextValue(this)
      // TODO: add this to the undo process
      App.focus = widget
      widget.redraw()

    /** FL_KEYDOWN (without Ctrl): true if the key was used. */
    def key(k: Key, state: Shortcut): Boolean =
      var n = k.code - '0'
      if n < 0 || n > 9 then n = k.code - Key.KP.code - '0'
      if n > 0 && n <= 9 then
        if readonly then
          Dialog.beep(BeepType.Error)
          return true
        if (state & (Shortcut.Shift | Shortcut.CapsLock)).code != 0 then
          if hintSet(n) then clearHint(n)
          else setHint(n)
          undoCheckpoint()
          widget.redraw()
        else
          value = n
          clearHintsFor(row, col, n)
          undoCheckpoint()
          widget.doCallback()
        true
      else if n == 0 || k == Key.BackSpace || k == Key.Delete then
        if readonly then
          Dialog.beep(BeepType.Error)
          return true
        if (state & (Shortcut.Shift | Shortcut.CapsLock)).code != 0 then
          clearHints()
          undoCheckpoint()
        else
          value = 0
          widget.doCallback()
          undoCheckpoint()
        true
      else false

  // Sudoku window...
  var window: DoubleWindow = null
  var menubar: SysMenuBar  = null
  var grid: Group          = null
  var seed: Long           = 0
  val gridValues           = Array.ofDim[Int](9, 9)
  val gridCells            = Array.ofDim[SudokuCell](9, 9)
  val gridGroups           = Array.ofDim[Group](3, 3)
  var difficulty           = 0
  var sound                = false // SudokuSound*: on or muted
  val undoStack            = Array.fill[GameState](64)(new Array[State](81))
  var undoHead, undoTail, redoHead = 0
  private var random       = java.util.Random()

  var helpDialog: HelpDialog = null
  // Fl_Preferences(USER_L, "fltk.org", "sudoku"), in a temp dir
  var prefsDir: Path     = null
  var prefs: Preferences = null

  val Difficulties = List("&Easy", "&Medium", "&Hard", "&Impossible")

  def build(): Unit =
    window = DoubleWindow(GroupSize * 3, GroupSize * 3 + MenuOffset, "Sudoku")

    // Setup sound output...
    sound = prefs.getInt("mute_sound", 0) == 0

    // Menubar...
    difficulty = prefs.getInt("difficulty", 0)
    if difficulty < 0 || difficulty > 3 then difficulty = 0

    menubar = SysMenuBar(0, 0, 3 * GroupSize, 25)
    val m = menubar
    m.add("&Game/&New Game", Shortcut.Command | 'n', MenuFlag.MenuDivider)(_ => newCb())
    m.add("&Game/&Check Game", Shortcut.Command | 'c')(_ => checkGame())
    m.add("&Game/&Restart Game", Shortcut.Command | 'r')(_ => restartCb())
    m.add("&Game/&Solve Game", Shortcut.Command | 's', MenuFlag.MenuDivider)(_ => solveGame())
    m.add("&Game/&Update Helpers")(_ => updateHelpers())
    m.add("&Game/&Mute Sound", Shortcut.Command | 'm', MenuFlag.Toggle | MenuFlag.MenuDivider)(_ => muteCb())
    if !UseMacos then m.add("&Game/&Quit", Shortcut.Command | 'q')(_ => closeCb())
    m.add("&Edit/&Undo", Shortcut.Command | 'z')(_ => undo())
    m.add("&Edit/&Redo", Shortcut.Command | 'Z')(_ => redo())
    for (name, d) <- Difficulties.zipWithIndex do
      m.add(s"&Difficulty/$name", Shortcut.None, MenuFlag.Radio)(_ => diffCb(d))
    if !UseMacos then m.add("&Help/&About Sudoku", Shortcut(Key.F1.code))(_ => helpCb())
    if !sound then m.findItem("&Game/&Mute Sound").foreach(_.set())
    m.findItem(s"&Difficulty/${Difficulties(difficulty)}").foreach(_.set())
    if UseMacos then m.setAboutCallback(_ => helpCb())

    // Create the grids...
    grid = Group(0, MenuOffset, 3 * GroupSize, 3 * GroupSize)

    for j <- 0 until 3; k <- 0 until 3 do
      val g = Group(k * GroupSize, j * GroupSize + MenuOffset, GroupSize, GroupSize)
      g.box = BoxType.BorderBox
      if (j == 1) ^ (k == 1) then g.color = Color.Dark3
      else g.color = Color.Dark2
      g.end()
      gridGroups(j)(k) = g

    for j <- 0 until 9; k <- 0 until 9 do
      val cell = SudokuCell(j, k,
        k * CellSize + CellOffset + (k / 3) * (GroupSize - 3 * CellSize),
        j * CellSize + CellOffset + MenuOffset + (j / 3) * (GroupSize - 3 * CellSize),
        CellSize, CellSize)
      cell.widget.setCallback(_ => resetCb(cell))
      gridCells(j)(k) = cell
    grid.end()

    // Set icon for window
    Using.resource(XbmImage.load("assets/sudoku.xbm")) { bm => // pixmaps/sudoku.xbm, compiled in by the original
      val surf = ImageSurface(bm.w, bm.h, highRes = true)
      try
        surf.drawing {
          Draw.setDrawColor(Color.White)
          Draw.rectf(0, 0, bm.w, bm.h)
          Draw.setDrawColor(Color.Black)
          bm.draw(0, 0, bm.w, bm.h)
        }
        Using.resource(surf.image())(window.setIcon)
      finally surf.close()
    }

    // Catch window close events...
    window.setCallback(_ => closeCb())

    // Make the window resizable...
    window.resizable(grid)
    window.sizeRange(3 * GroupSize, 3 * GroupSize + MenuOffset)
    // Save the new window geometry when it's moved or resized (Sudoku::resize)...
    window.resizeCallback { (_, x, y, w, h) =>
      prefs.setInt("x", x)
      prefs.setInt("y", y)
      prefs.setInt("width", w)
      prefs.setInt("height", h)
    }

    // Restore the previous window dimensions...
    prefs.getInt("x").foreach { x =>
      val y = prefs.getInt("y", -1)
      val w = prefs.getInt("width", 3 * GroupSize)
      val h = prefs.getInt("height", 3 * GroupSize + MenuOffset)
      window.resize(x, y, w, h)
    }
    window.end()

    setTitle()
    clearUndo()

  // Check if the user has correctly solved the game...
  def checkGame(highlight: Boolean = true): Unit =
    var empty   = false
    var correct = true

    // Check the game for right/wrong answers...
    for j <- 0 until 9; k <- 0 until 9 do
      val cell = gridCells(j)(k)
      val v    = cell.value
      if !cell.readonly then
        if v == 0 then empty = true
        else
          val clash = (0 until 9).exists(m => (j != m && gridCells(m)(k).value == v) || (k != m && gridCells(j)(m).value == v))
          if clash then
            if highlight then
              cell.widget.color = Color.Yellow
              cell.widget.redraw()
            correct = false
          else if highlight then
            cell.widget.color = Color.Light3
            cell.widget.redraw()

    // Check subgrids for duplicate numbers...
    for j <- 0 until 9 by 3; k <- 0 until 9 by 3; jj <- 0 until 3; kk <- 0 until 3 do
      val cell = gridCells(j + jj)(k + kk)
      val v    = cell.value
      if !cell.readonly && v != 0 then
        // (as in the original, only cells in another row and another column of the subgrid)
        val clash = (0 until 3).exists(jjj => (0 until 3).exists(kkk =>
          jj != jjj && kk != kkk && gridCells(j + jjj)(k + kkk).value == v))
        if clash then
          if highlight then
            cell.widget.color = Color.Yellow
            cell.widget.redraw()
          correct = false

    if !empty && correct then
      // Success!
      for j <- 0 until 9 do
        for k <- 0 until 9 do
          val cell = gridCells(j)(k)
          cell.widget.color = Color.Green
          cell.readonly = true
        play('A' + gridCells(j)(8).value - 1)

  private def play(note: Int): Unit = if sound then notesPlayed += note.toChar

  // Close the window, saving the game first...
  def closeCb(): Unit =
    saveGame()
    window.hide()
    if helpDialog != null then helpDialog.hide()

  // Set the level of difficulty...
  def diffCb(diff: Int): Unit =
    if diff != difficulty then
      difficulty = diff
      newCb()
      setTitle()

      if diff > 1 then
        // Display a message about the higher difficulty levels for the
        // Sudoku zealots of the world...
        if prefs.getInt("difficulty_warning", 0) == 0 then
          prefs.setInt("difficulty_warning", 1)
          Dialog.alert("Note: 'Hard' and 'Impossible' puzzles may have more than one possible solution.\n" +
            "This is not an error or bug.")

      prefs.setInt("difficulty", difficulty)

  // Update the little marker numbers in all cells
  def updateHelpers(): Unit =
    // First we delete any entries that the user may have made
    for j <- 0 until 9; k <- 0 until 9 do gridCells(j)(k).clearHints()

    // Now go through all cells and find out, what we can not be
    for j <- 0 until 81 do
      val taken = new Array[Boolean](10)
      // Find our destination cell
      val row = j / 9
      val col = j % 9
      val dst = gridCells(row)(col)
      if dst.value == 0 then
        // Find all values already taken in this row
        for k <- 0 until 9 do taken(gridCells(row)(k).value) = true
        // Find all values already taken in this column
        for k <- 0 until 9 do taken(gridCells(k)(col).value) = true
        // Now find all values already taken in this square
        val ro = (row / 3) * 3
        val co = (col / 3) * 3
        for k <- 0 until 3; m <- 0 until 3 do taken(gridCells(ro + k)(co + m).value) = true
        // transfer our findings to the markers (0, an empty cell, takes nothing)
        for m <- 1 to 9 if !taken(m) do dst.setHint(m)
    undoCheckpoint()

  def clearHintsFor(row: Int, col: Int, v: Int): Unit =
    // clear row
    for i <- 0 until 9 do gridCells(row)(i).clearHint(v)
    // clear column
    for i <- 0 until 9 do gridCells(i)(col).clearHint(v)
    // clear block
    val r = (row / 3) * 3
    val c = (col / 3) * 3
    for i <- 0 until 3; j <- 0 until 3 do gridCells(r + i)(c + j).clearHint(v)

  val HelpText: String =
    "<HTML>\n" +
    "<HEAD>\n" +
    "<TITLE>Sudoku Help</TITLE>\n" +
    "</HEAD>\n" +
    "<BODY BGCOLOR='#ffffff'>\n" +
    "<H2>About the Game</H2>\n" +
    "<P>Sudoku (pronounced soo-dough-coo with the emphasis on the\n" +
    "first syllable) is a simple number-based puzzle/game played on a\n" +
    "9x9 grid that is divided into 3x3 subgrids. The goal is to enter\n" +
    "a number from 1 to 9 in each cell so that each number appears\n" +
    "only once in each column and row. In addition, each 3x3 subgrid\n" +
    "may only contain one of each number.</P>\n" +
    "<P>This version of the puzzle is copyright 2005-2010 by Michael R\n" +
    "Sweet.</P>\n" +
    "<P><B>Note:</B> The 'Hard' and 'Impossible' difficulty\n" +
    "levels generate Sudoku puzzles with multiple possible solutions.\n" +
    "While some purists insist that these cannot be called 'Sudoku'\n" +
    "puzzles, the author (me) has personally solved many such puzzles\n" +
    "in published/printed Sudoku books and finds them far more\n" +
    "interesting than the simple single solution variety. If you don't\n" +
    "like it, don't play with the difficulty set to 'High' or\n" +
    "'Impossible'.</P>\n" +
    "<H2>How to Play the Game</H2>\n" +
    "<P>At the start of a new game, Sudoku fills in a random selection\n" +
    "of cells for you - the number of cells depends on the difficulty\n" +
    "level you use. Click in any of the empty cells or use the arrow\n" +
    "keys to highlight individual cells and press a number from 1 to 9\n" +
    "to fill in the cell. To clear a cell, press 0, Delete, or\n" +
    "Backspace. When you have successfully completed all subgrids, the\n" +
    "entire puzzle is highlighted in green until you start a new\n" +
    "game.</P>\n" +
    "<P>As you work to complete the puzzle, you can display possible\n" +
    "solutions inside each cell by holding the Shift key and pressing\n" +
    "each number in turn. Repeat the process to remove individual\n" +
    "numbers, or press a number without the Shift key to replace them\n" +
    "with the actual number to use.</P>\n" +
    "</BODY>\n"

  // Show the on-line help...
  def helpCb(): Unit =
    if helpDialog == null then
      helpDialog = HelpDialog()
      helpDialog.value = HelpText
    helpDialog.show()

  // Load the game from saved preferences...
  def loadGame(): Unit =
    // Load the current values and state of each grid...
    for j <- 0 until 9; k <- 0 until 9 do gridValues(j)(k) = 0

    var solved = true

    scala.util.boundary {
      for j <- 0 until 9; k <- 0 until 9 do
        val cell = gridCells(j)(k)
        prefs.getInt(s"value$j.$k") match
          case None =>
            gridValues(0)(0) = 0
            scala.util.boundary.break()
          case Some(v) =>
            gridValues(j)(k) = v

        cell.value = prefs.getInt(s"state$j.$k", 0)

        val ro = prefs.getInt(s"readonly$j.$k", 0)
        cell.readonly = ro != 0
        if ro != 0 then cell.widget.color = Color.Background // FL_GRAY
        else
          cell.widget.color = Color.Light3
          solved = false

        cell.setHintMap(prefs.getInt(s"hint$j.$k", 0))
    }

    // If we didn't load any values or the last game was solved, then
    // create a new game automatically...
    if solved || gridValues(0)(0) == 0 then newGame(System.currentTimeMillis / 1000)
    else checkGame(false)
    clearUndo()

  // Mute/unmute sound...
  def muteCb(): Unit =
    if sound then
      sound = false
      prefs.setInt("mute_sound", 1)
    else
      sound = true
      prefs.setInt("mute_sound", 0)

  // Create a new game...
  def newCb(): Unit =
    if gridCells(0)(0).widget.color != Color.Green then
      if Dialog.choice("Are you sure you want to change the difficulty level and " +
          "discard the current game?", "Keep Current Game", "Start New Game") == 0 then return
    newGame(System.currentTimeMillis / 1000)

  private def rand(n: Int): Int = random.nextInt(n)

  // Create a new game...
  def newGame(newSeed: Long): Unit =
    // Generate a new (valid) Sudoku grid...
    seed = newSeed
    random = java.util.Random(newSeed)

    def clearValues(): Unit = for j <- 0 until 9; k <- 0 until 9 do gridValues(j)(k) = 0
    clearValues()

    var j = 0
    while j < 9 do
      var k = 0
      while k < 9 do
        var t = 1
        while t <= 9 do
          var count = 0
          var placed = false
          while !placed && count < 20 do
            val m = j + rand(3)
            val n = k + rand(3)
            var mm = 0
            while mm < m && gridValues(mm)(n) != t do mm += 1
            var nn = 0
            while nn < n && gridValues(m)(nn) != t do nn += 1
            if gridValues(m)(n) == 0 && mm == m && nn == n then
              gridValues(m)(n) = t
              placed = true
            else count += 1

          if !placed then
            // Unable to find a valid puzzle so far, so start over...
            k = 9
            j = -3
            clearValues()
            // The original goes on with the next t at j = -3, k = 9, outside
            // the grid (FINDINGS §12); starting over means leaving this box.
            t = 9
          t += 1
        k += 3
      j += 3

    // Start by making all cells editable
    for j <- 0 until 9; k <- 0 until 9 do
      val cell = gridCells(j)(k)
      cell.value = 0
      cell.readonly = false
      cell.widget.color = Color.Light3
      cell.clearHints()

    // Show N cells...
    var count = 11 * (5 - difficulty)

    val numbers = Array.tabulate(9)(_ + 1)

    while count > 0 do
      for _ <- 0 until 20 do
        val k = rand(9)
        val m = rand(9)
        val t = numbers(k)
        numbers(k) = numbers(m)
        numbers(m) = t

      var j = 0
      while count > 0 && j < 9 do
        val t = numbers(j)
        var k = 0
        var found = false
        while !found && count > 0 && k < 9 do
          val cell = gridCells(j)(k)
          if gridValues(j)(k) == t && !cell.readonly then
            cell.value = gridValues(j)(k)
            cell.readonly = true
            cell.widget.color = Color.Background // FL_GRAY
            count -= 1
            found = true
          k += 1
        j += 1
    clearUndo()

  // Return the next available value for a cell...
  def nextValue(c: SudokuCell): Int =
    val at = for j <- 0 until 9; k <- 0 until 9 if gridCells(j)(k) eq c yield (j, k)
    if at.isEmpty then return 1
    val (j0, k0) = at.head
    val j = j0 - j0 % 3
    val k = k0 - k0 % 3

    val numbers = new Array[Boolean](9)
    for m <- 0 until 3; n <- 0 until 3 do
      val v = gridCells(j + m)(k + n).value
      if v != 0 then numbers(v - 1) = true

    (0 until 9).find(!numbers(_)).map(_ + 1).getOrElse(1)

  // Reset widget color to gray...
  def resetCb(cell: SudokuCell): Unit =
    cell.widget.color = Color.Light3
    cell.widget.redraw()
    checkGame(false)

  // Restart game from beginning...
  def restartCb(): Unit =
    var solved = true

    for j <- 0 until 9; k <- 0 until 9 do
      val cell = gridCells(j)(k)
      cell.clearHints()
      if !cell.readonly then
        solved = false
        val v = cell.value
        cell.value = 0
        cell.widget.color = Color.Light3
        if v != 0 then play('A' + v - 1)

    if solved then newGame(seed)
    else clearUndo()

  // Save the current game state...
  def saveGame(): Unit =
    // Save the current values and state of each grid...
    for j <- 0 until 9; k <- 0 until 9 do
      val cell = gridCells(j)(k)
      prefs.setInt(s"value$j.$k", gridValues(j)(k))
      prefs.setInt(s"state$j.$k", cell.value)
      prefs.setInt(s"readonly$j.$k", if cell.readonly then 1 else 0)
      prefs.setInt(s"hint$j.$k", cell.getHintMap)

  def saveState(s: GameState): Unit =
    for j <- 0 until 9; k <- 0 until 9 do s(j * 9 + k) = gridCells(j)(k).state

  def loadState(s: GameState): Unit =
    for j <- 0 until 9; k <- 0 until 9 do gridCells(j)(k).state = s(j * 9 + k)

  def undo(): Unit =
    if undoHead != undoTail then
      undoHead = (undoHead - 1) & 63
      loadState(undoStack(undoHead))
      window.redraw()
    else Dialog.beep(BeepType.Error)

  def redo(): Unit =
    if undoHead != redoHead then
      undoHead = (undoHead + 1) & 63
      loadState(undoStack(undoHead))
      window.redraw()
    else Dialog.beep(BeepType.Error)

  def clearUndo(): Unit =
    undoHead = 0; undoTail = 0; redoHead = 0
    saveState(undoStack(undoHead))

  def undoCheckpoint(): Unit =
    if undoHead == redoHead then redoHead = (redoHead + 1) & 63
    undoHead = (undoHead + 1) & 63
    if undoHead == undoTail then undoTail = (undoTail + 1) & 63
    saveState(undoStack(undoHead))

  // Set title of window...
  val Titles = Array("Sudoku - Easy", "Sudoku - Medium", "Sudoku - Hard", "Sudoku - Impossible")
  def setTitle(): Unit = window.label = Titles(difficulty)

  // Solve the puzzle...
  def solveGame(): Unit =
    for j <- 0 until 9 do
      for k <- 0 until 9 do
        val cell = gridCells(j)(k)
        cell.value = gridValues(j)(k)
        cell.readonly = true
        cell.widget.color = Color.Background // FL_GRAY
      play('A' + gridCells(j)(8).value - 1)
    undoCheckpoint()

  // Main entry for game...
  def main(args: Array[String]): Unit =
    prefsDir = Files.createTempDirectory("fltk-sudoku")
    prefs = Preferences.fromPath(prefsDir.toString, "fltk.org", "sudoku")
    notesPlayed.clear()
    build()

    // Show the game...
    window.show()

    // Load the previous game...
    loadGame()

    // Run until the user quits...
    App.run()

    if helpDialog != null then helpDialog.close()
    prefs.close()
    Files.walk(prefsDir).sorted(java.util.Comparator.reverseOrder()).forEach(Files.delete(_))
