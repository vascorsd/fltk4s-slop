package fltktest

import scala.collection.mutable

import fltk.*
import harness.Find

/** Checks [[Sudoku]] from outside: the window, grid and menus; the first
  * game (no saved one in the temp dir's preferences), a valid grid with 55
  * cells shown; the same seed giving the same grid; keys (a value clears
  * that hint around it, Shift toggles hints, 0 clears), double clicks,
  * undo and redo; the helpers worked out here independently; checking
  * (a clash turns yellow); solving, the win turning everything green, and
  * restart (a solved game starts over from its seed); the notes the
  * original would play, and muting them; the difficulty levels with their
  * dialogs; saving and loading through the preferences; the help; window
  * geometry saved on resize. cfltk can't set event data, so keys and
  * clicks are given to the cells' own functions.
  */
object SudokuCheck extends harness.Example:
  def source = harness.Source.fltk("test/sudoku.cxx")
  def run(): Unit = _root_.fltktest.Sudoku.main(Array.empty)
  // about 15 new games, over 100 ms each (the generator starts over thousands of times)
  override def minSmokeSeconds: Double = 6

  override def selfTest(): Unit =
    import _root_.fltktest.Sudoku as P
    val win   = P.window
    val menu  = P.menubar
    val cells = P.gridCells
    def pick(path: String): Unit = Find.pickMenuItem(menu, path)
    def turns(n: Int): Unit = for _ <- 1 to n do App.waitFor(0.02)
    def all = for j <- 0 until 9; k <- 0 until 9 yield cells(j)(k)
    def digit(n: Int): Key = Key('0' + n)

    // dialogs answered by a timer, as in AskCheck
    val answers = mutable.Queue.empty[WindowExt => Unit]
    val seen = mutable.ListBuffer.empty[List[String]]
    val closer = App.repeat(0.02) { _ =>
      App.modal.filter(_.shown).foreach { w =>
        seen += w.children.toList.map(_.label)
        if answers.isEmpty then w.hide() // not expected: the checks below fail
        else answers.dequeue()(w)
      }
    }
    def press(label: String)(w: WindowExt): Unit = Find.labelled[Widget](label).doCallback()
    def answering(as: (WindowExt => Unit)*)(body: => Unit): List[List[String]] =
      seen.clear(); answers.enqueueAll(as)
      body
      assert(answers.isEmpty, s"${answers.size} dialogs didn't come up")
      assert(App.modal.isEmpty, "a dialog is left")
      assert(seen.size == as.size, s"${seen.size} dialogs for ${as.size} answers: $seen")
      seen.toList

    /** Each row, column and 3x3 box holds 1 to 9. */
    def valid(g: (Int, Int) => Int): Boolean =
      val digits = (1 to 9).toSet
      (0 until 9).forall(j => (0 until 9).map(g(j, _)).toSet == digits) &&
      (0 until 9).forall(k => (0 until 9).map(g(_, k)).toSet == digits) &&
      (0 until 9 by 3).forall(j => (0 until 9 by 3).forall(k =>
        (for m <- 0 until 3; n <- 0 until 3 yield g(j + m, k + n)).toSet == digits))
    def values = Vector.tabulate(9, 9)((j, k) => P.gridValues(j)(k))
    def shown = all.count(_.readonly)
    /** An editable cell. */
    def editable: P.SudokuCell = all.find(!_.readonly).get

    try
      // the window: a 3x3 grid of 3x3 cells, below the menu bar unless it's the Mac's
      val off = P.MenuOffset
      assert(off == (if scala.scalanative.meta.LinktimeInfo.isMac then 0 else 25), "line 70")
      assert(win.w == 480 && win.h == 480 + off && win.label == "Sudoku - Easy", s"line 71: ${win.w}x${win.h} ${win.label}")
      assert(P.grid.y == off && P.grid.w == 480 && P.grid.h == 480, "line 72")
      for j <- 0 until 3; k <- 0 until 3 do
        val g = P.gridGroups(j)(k)
        assert(g.x == k * 160 && g.y == j * 160 + off && g.box == BoxType.BorderBox, "line 75")
        assert(g.color == (if (j == 1) != (k == 1) then Color.Dark3 else Color.Dark2), s"line 76: group $j $k")
      assert(cells(4)(4).widget.x == 4 * 50 + 5 + 10 && cells(8)(8).widget.y == 8 * 50 + 5 + off + 20, "line 77")
      assert(all.forall(c => c.widget.w == 50 && c.widget.h == 50 && c.widget.parent.contains(P.grid)), "line 78")
      val game = List("&New Game", "&Check Game", "&Restart Game", "&Solve Game", "&Update Helpers", "&Mute Sound")
      assert(game.forall(n => menu.findIndex(s"&Game/$n") > 0) && menu.findIndex("&Edit/&Redo") > 0, "line 80")
      assert((menu.findIndex("&Game/&Quit") > 0) == !P.UseMacos && (menu.findIndex("&Help/&About Sudoku") > 0) == !P.UseMacos, "line 81")
      assert(menu.findItem("&Difficulty/&Easy").exists(_.value) && !menu.findItem("&Game/&Mute Sound").exists(_.value) && P.sound, "line 82")
      assert(P.prefs.filename.exists(_.startsWith(P.prefsDir.toString)), s"line 83: ${P.prefs.filename}")

      // no saved game: a new one, valid, 11 * 5 cells shown in gray
      assert(valid((j, k) => P.gridValues(j)(k)), s"line 86: $values")
      assert(shown == 55 && all.filter(_.readonly).forall(c => c.value == P.gridValues(c.row)(c.col) && c.widget.color == Color.Background), "line 87")
      assert(all.filterNot(_.readonly).forall(c => c.value == 0 && c.widget.color == Color.Light3), "line 88")
      // a seed gives one grid
      P.newGame(1234)
      val g1234 = values
      P.newGame(99)
      assert(values != g1234 && valid((j, k) => P.gridValues(j)(k)), "line 93")
      P.newGame(1234)
      assert(values == g1234 && P.seed == 1234, "line 95")

      // keys: a digit sets the value and clears that hint around it
      val c = editable
      val other = cells(c.row)((c.col + 1) % 9)        // same row
      val far = cells((c.row + 4) % 9)((c.col + 4) % 9) // another row, column and box
      other.setHint(7); far.setHint(7); c.setHint(7)
      assert(c.key(digit(7), Shortcut.None), "line 102")
      assert(c.value == 7 && !other.hintSet(7) && !c.hintSet(7) && far.hintSet(7), "line 103")
      // Shift toggles a hint; the keypad's digits count too
      assert(c.key(Key(Key.KP.code + '3'), Shortcut.Shift) && c.hintSet(3), "line 105")
      assert(c.key(digit(3), Shortcut.Shift) && !c.hintSet(3) && c.value == 7, "line 106")
      // 0 (or Delete, Backspace) clears; Shift clears the hints instead
      c.setHint(2)
      assert(c.key(Key.Delete, Shortcut.Shift) && !c.hintSet(2) && c.value == 7, "line 109")
      assert(c.key(digit(0), Shortcut.None) && c.value == 0, "line 110")
      assert(!c.key(Key('a'.toInt), Shortcut.None), "line 111") // not used
      // undo, redo: each key above was a checkpoint
      P.undo()
      assert(c.value == 7, "line 114")
      P.redo()
      assert(c.value == 0, "line 116")
      P.undo(); P.undo(); P.undo()
      assert(c.value == 7 && c.hintSet(3), s"line 118: ${c.value} ${c.getHintMap}")
      P.redo(); P.redo(); P.redo()
      assert(c.value == 0 && !c.hintSet(3), "line 120")
      // a double click gives the first value missing from the box; a single one only focuses
      c.push(0)
      assert(c.value == 0 && App.focus.contains(c.widget), "line 123")
      val box = for m <- 0 until 3; n <- 0 until 3 yield cells(c.row / 3 * 3 + m)(c.col / 3 * 3 + n).value
      c.push(1)
      val first = (1 to 9).find(!box.contains(_)).get
      assert(c.value == first, s"line 127: ${c.value} $box")
      c.push(1) // a value: the next one, 9 wrapping to 1
      assert(c.value == (if first < 9 then first + 1 else 1), "line 129")

      // the helpers: what no cell in the row, column or box has
      pick("&Game/&Update Helpers")
      for cell <- all if cell.value == 0 do
        val used = (0 until 9).map(cells(cell.row)(_).value) ++ (0 until 9).map(cells(_)(cell.col).value) ++
          (for m <- 0 until 3; n <- 0 until 3 yield cells(cell.row / 3 * 3 + m)(cell.col / 3 * 3 + n).value)
        assert((1 to 9).filter(cell.hintSet) == (1 to 9).filterNot(used.contains), s"line 136: ${cell.row} ${cell.col}")
      assert(all.filter(_.value != 0).forall(_.getHintMap == 0), "line 137")
      // drawn: the values, and the hints of empty cells
      turns(3)
      val texts = Find.drawnTexts(win).filter(_.matches("[1-9]")).sorted
      val want = all.flatMap(c => if c.value != 0 then List(c.value.toString) else (1 to 9).filter(c.hintSet).map(_.toString)).sorted
      assert(texts == want && want.size > 81, s"line 142: ${texts.size} drawn, ${want.size} expected")

      // checking: a value only its row has (not its column, nor its box,
      // where the subgrid check would see it) turns yellow; the right one doesn't
      P.newGame(1234)
      def boxOf(c: P.SudokuCell) = for m <- 0 until 3; n <- 0 until 3 yield cells(c.row / 3 * 3 + m)(c.col / 3 * 3 + n)
      def rowOf(c: P.SudokuCell) = (0 until 9).map(cells(c.row)(_))
      def colOf(c: P.SudokuCell) = (0 until 9).map(cells(_)(c.col))
      def onlyIn(line: P.SudokuCell => Seq[P.SudokuCell], others: (P.SudokuCell => Seq[P.SudokuCell])*) =
        (for
          c <- all if !c.readonly
          o <- line(c) if o.readonly && !others.exists(f => f(c).exists(_.value == o.value))
        yield (c, o.value)).head
      val (c2, clash) = onlyIn(rowOf, colOf, boxOf)
      c2.key(digit(clash), Shortcut.None)
      pick("&Game/&Check Game")
      assert(c2.widget.color == Color.Yellow, "line 158")
      c2.key(digit(P.gridValues(c2.row)(c2.col)), Shortcut.None) // its callback checks again, quietly
      assert(c2.widget.color == Color.Light3, "line 160")
      pick("&Game/&Check Game")
      assert(c2.widget.color == Color.Light3, "line 162")
      c2.key(digit(0), Shortcut.None)
      // the same for a value only its column has
      val (c6, inColumn) = onlyIn(colOf, rowOf, boxOf)
      c6.key(digit(inColumn), Shortcut.None)
      pick("&Game/&Check Game")
      assert(c6.widget.color == Color.Yellow, "line 168")
      c6.key(digit(0), Shortcut.None)

      // solving: every value, read only; the notes of each row's last cell
      P.notesPlayed.clear()
      pick("&Game/&Solve Game")
      assert(all.forall(c => c.readonly && c.value == P.gridValues(c.row)(c.col) && c.widget.color == Color.Background), "line 174")
      val lastColumn = (0 until 9).map(j => ('A' + g1234(j)(8) - 1).toChar).toList
      assert(P.notesPlayed.toList == lastColumn, s"line 176: ${P.notesPlayed}")
      // undone: the cells it filled are editable and empty again, the others still read only
      pick("&Edit/&Undo")
      assert(shown == 55 && all.filter(!_.readonly).forall(c => c.value == 0 && c.widget.color == Color.Light3), "line 179")
      assert(all.filter(_.readonly).forall(c => c.value == g1234(c.row)(c.col) && c.widget.color == Color.Background), "line 180")
      // a grid filled in right is a win, at its last value (each cell's
      // callback checks the game): all green and read only, and the notes
      P.newGame(1234)
      P.notesPlayed.clear()
      val toFill = all.filter(!_.readonly)
      toFill.init.foreach(cell => cell.key(digit(P.gridValues(cell.row)(cell.col)), Shortcut.None))
      assert(all.forall(_.widget.color != Color.Green) && P.notesPlayed.isEmpty, "line 187")
      toFill.last.key(digit(P.gridValues(toFill.last.row)(toFill.last.col)), Shortcut.None)
      assert(all.forall(c => c.widget.color == Color.Green && c.readonly), "line 189")
      assert(P.notesPlayed.toList == lastColumn, "line 190")
      // restart after a win: the same game again, from its seed
      pick("&Game/&Restart Game")
      assert(values == g1234 && shown == 55 && all.forall(_.widget.color != Color.Green), "line 193")
      // restart during a game: the cells typed in are cleared (a note each)
      val typed = all.filter(!_.readonly).take(3)
      typed.foreach(t => t.key(digit(P.gridValues(t.row)(t.col)), Shortcut.None))
      typed.head.setHint(5)
      P.notesPlayed.clear()
      pick("&Game/&Restart Game")
      assert(typed.forall(_.value == 0) && !typed.head.hintSet(5) && shown == 55 && values == g1234, "line 200")
      assert(P.notesPlayed.toList == typed.map(t => ('A' + g1234(t.row)(t.col) - 1).toChar).toList, s"line 201: ${P.notesPlayed}")
      // muted: no notes, and the setting is kept
      pick("&Game/&Mute Sound")
      assert(!P.sound && P.prefs.getInt("mute_sound").contains(1), "line 204")
      P.notesPlayed.clear()
      pick("&Game/&Solve Game")
      assert(P.notesPlayed.isEmpty, "line 207")
      pick("&Game/&Mute Sound")
      assert(P.sound && P.prefs.getInt("mute_sound").contains(0), "line 209")

      // undo and redo through the menu
      P.newGame(1234)
      val c3 = editable
      c3.key(digit(4), Shortcut.None)
      pick("&Edit/&Undo")
      assert(c3.value == 0, "line 216")
      pick("&Edit/&Redo")
      assert(c3.value == 4, "line 218")

      // difficulty: a game in progress asks first; keeping it changes only the level
      val before = values
      val asked = answering(press("Keep Current Game"))(pick("&Difficulty/&Medium"))
      assert(asked.exists(_.exists(_.startsWith("Are you sure you want to change the difficulty level"))), asked.toString)
      assert(P.difficulty == 1 && win.label == "Sudoku - Medium" && values == before && P.prefs.getInt("difficulty").contains(1), "line 224")
      // Hard: a new game with 33 cells, and a note about the harder levels, once
      val warned = answering(press("Start New Game"), press("Close"))(pick("&Difficulty/&Hard"))
      assert(warned.exists(_.exists(_.startsWith("Note: 'Hard' and 'Impossible' puzzles"))), warned.toString)
      assert(P.difficulty == 2 && win.label == "Sudoku - Hard" && shown == 33 && P.prefs.getInt("difficulty_warning").contains(1), "line 228")
      answering(press("Start New Game"))(pick("&Difficulty/&Impossible"))
      assert(P.difficulty == 3 && shown == 22 && win.label == "Sudoku - Impossible", "line 230")
      // a won game doesn't ask
      for cell <- all do cell.widget.color = Color.Green
      assert(answering()(pick("&Difficulty/&Easy")).isEmpty, "a dialog came up")
      assert(P.difficulty == 0 && shown == 55, "line 234")

      // saving and loading through the preferences
      P.newGame(1234)
      val c4 = editable
      c4.key(digit(6), Shortcut.None)
      val c5 = all.filter(!_.readonly)(5)
      c5.setHint(4); c5.setHint(8)
      P.saveGame()
      assert(P.prefs.getInt(s"state${c4.row}.${c4.col}").contains(6) && P.prefs.getInt(s"hint${c5.row}.${c5.col}").contains(c5.getHintMap), "line 243")
      P.newGame(99)
      P.loadGame()
      assert(values == g1234 && c4.value == 6 && c5.hintSet(4) && c5.hintSet(8) && shown == 55, "line 246")
      assert(all.filter(_.readonly).forall(_.widget.color == Color.Background), "line 247")
      // a saved game that was solved starts a new one
      P.solveGame()
      P.saveGame()
      P.loadGame()
      assert(shown == 55 && valid((j, k) => P.gridValues(j)(k)), "line 252")

      // the help
      P.helpCb()
      val help = P.helpDialog
      assert(help.shown && help.value.exists(_.contains("<H2>About the Game</H2>")), "line 257")
      help.hide()

      // the window's geometry is saved when it changes
      val (x, y, w, h) = (win.x, win.y, win.w, win.h)
      win.resize(x, y, w + 20, h + 20)
      assert(P.prefs.getInt("width").contains(w + 20) && P.prefs.getInt("height").contains(h + 20), "line 263")
      win.resize(x, y, w, h)
      assert(P.prefs.getInt("width").contains(w) && P.prefs.getInt("x").contains(x), "line 265")
    finally
      closer.cancel()
      if P.helpDialog != null then P.helpDialog.hide()
