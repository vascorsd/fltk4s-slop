package fltktest

import scala.collection.mutable

import fltk.*

/** Checks [[Checkers]] from outside: the board window and the two menus;
  * the search against the original code (its algorithm, test/checkers.cxx
  * lines 50-653, compiled with a driver that plays the computer against
  * itself, as autoplay does, gave the texts whose hashes are below: games
  * from several seeds, search sizes, without forced jumps, with the debug
  * output, after a user's move); the shortcut matching that stands in for
  * `Fl::test_shortcut`; the board's drawing (tiles, pieces, legal moves,
  * a dragged piece); dragging and dropping a piece, and the computer's
  * answer; every menu entry: Move for me, Undo, Switch sides, Legal moves,
  * Predict, Forced jumps, Debug, Intelligence (its slider), Copyright,
  * Autoplay stopped from the busy menu (Stop, and Autoplay again); the
  * "resigns" and "has no move" messages. It never picks Quit, and never
  * closes the board (both exit). cfltk can't set event data, so the mouse
  * goes through the board's own functions.
  */
object CheckersCheck extends harness.Example:
  def source = harness.Source.fltk("test/checkers.cxx")
  def run(): Unit = _root_.fltktest.Checkers.main(Array.empty)
  // a few searches and animated moves
  override def minSmokeSeconds: Double = 20

  /** FNV-1a, as the reference texts were hashed. */
  def fnv(b: Array[Byte]): Long =
    var h = 0x811c9dc5L
    for x <- b do h = ((h ^ (x & 0xff)) * 16777619L) & 0xffffffffL
    h

  override def selfTest(): Unit =
    import _root_.fltktest.Checkers as P
    def turns(n: Int): Unit = for _ <- 1 to n do App.waitFor(0.02)
    def geom(w: Widget) = (w.x, w.y, w.w, w.h)
    val win = P.board

    // dialogs answered by a timer, as in AskCheck
    val seen = mutable.ListBuffer.empty[List[String]]
    val closer = App.repeat(0.02) { _ =>
      App.modal.filter(_.shown).foreach { w =>
        seen += w.children.toList.map(_.label)
        w.hide() // fl_message ends when its window is hidden
      }
    }
    def says(text: String)(body: => Unit): Unit =
      seen.clear()
      body
      assert(App.modal.isEmpty, "a dialog is left")
      assert(seen.size == 1 && seen.head.contains(text), s"expected one message '$text': $seen")

    def board = P.b.mkString
    def sons(n: P.Node) = Iterator.iterate(n.son)(_.brother).takeWhile(_ != null).toList
    def um(i: Int) = s"${P.usermoves(i, 1)}${P.usermoves(i, 2)}"
    val start = "888882222222282222000080000111181111111188888"
    /** A fresh game, with the seed that makes the computer's moves known. */
    def fresh(seed: Int): Unit = { P.seed = seed; P.newgameCb(); turns(2) }

    /** The reference driver: the computer against itself, from `seed`,
      * printing every move (as the C driver's `printf`), the debug output
      * when on, and the board at the end.
      */
    def play(seed: Int, maxmoves: Int, limit: Int = 2500, forced: Boolean = true, debug: Boolean = false,
        user: Option[(Int, Int)] = None): String =
      val out = java.io.ByteArrayOutputStream()
      Console.withOut(java.io.PrintStream(out, true, "UTF-8")) {
        P.seed = seed; P.maxevaluate = limit; P.maxnodes = limit; P.forcejumps = forced; P.debug = debug
        P.newgame()
        for (f, t) <- user do
          P.expandnode(P.root)
          val n = sons(P.root).find(n => n.from == f && n.to == t).get
          print(s"user ${um(f)}-${um(t)}\n")
          P.domove(n)
        var k = 0
        var resigned = false
        while k < maxmoves && P.playing && !resigned do
          val move = P.calcmove(P.root)
          if move != null && move.value <= -30000 then
            print(s"${if move.who != 0 then "White" else "Black"} resigns\n")
            P.playing = false; resigned = true
          else
            if move != null then
              print(s"$k ${um(move.from)}-${um(move.to)} v=${move.value} j=${move.jump} k=${move.king} n=${P.nodes} e=${P.evaluated} s=${P.seed}\n")
              P.domove(move)
            P.expandnode(P.root)
            if P.root.son == null then
              print(s"${if P.root.who != 0 then "Black" else "White"} has no move\n")
              P.playing = false
            k += 1
        print(board + "\n")
      }
      P.maxevaluate = 2500; P.maxnodes = 2500; P.forcejumps = true; P.debug = false
      out.toString("UTF-8")

    try
      turns(5)
      // ---- the board and the menus
      assert(win.label == "FLTK Checkers" && (win.w, win.h) == (420, 420), s"line 100: ${geom(win)}")
      assert(win.color == Color.Background && win.children.isEmpty, "line 101")
      assert(P.png.forall(p => p != null && (p.dataW, p.dataH) == (112, 112) && (p.w, p.h) == (56, 56)), "line 102: pieces")
      assert(board == start && P.playing && P.user == 0 && P.root.who == 1 && (P.root eq P.undoroot), "line 103")
      def rows(es: Vector[P.Entry]) = es.map(e => (e.label, e.key))
      assert(rows(P.menu) == Vector("Autoplay" -> 'a', "Legal moves" -> 'l', "Move for me" -> 'm', "New game" -> 'n',
        "Predict" -> 'p', "Switch sides" -> 's', "Undo" -> 'u', "Forced jumps rule" -> 'f', "Debug" -> 'd',
        "Intelligence..." -> 'i', "Copyright" -> 'c', "Quit" -> 'q'), "line 107")
      assert(rows(P.busymenu) == Vector("Stop" -> '.', "Autoplay" -> 'a', "Continue" -> '\u0000', "Debug" -> 'd',
        "Intelligence..." -> 'i', "Copyright" -> 'c', "Quit" -> 'q'), "line 109")
      // the arrays shown: labels, toggles and their check marks (cfltk can't
      // read shortcuts or flags back)
      def shown(arr: MenuItem) = (0 until arr.size).map(i => arr.at(i).get).map(m => (m.label.get, m.isCheckbox, m.value))
      assert(shown(P.menuItems) == P.menu.map(e => (e.label, e.label == "Forced jumps rule" || e.label == "Debug", e.label == "Forced jumps rule")), s"line 113: ${shown(P.menuItems)}")
      assert(shown(P.busymenuItems) == P.busymenu.map(e => (e.label, e.label == "Debug", false)), s"line 114: ${shown(P.busymenuItems)}")
      assert(P.menu.map(_.flags) == Vector.fill(6)(MenuFlag.Normal) ++ Vector(MenuFlag.MenuDivider, MenuFlag.Toggle | MenuFlag.Value,
        MenuFlag.Toggle, MenuFlag.MenuDivider, MenuFlag.Normal, MenuFlag.Normal), "line 116")
      assert(P.busymenu.map(_.flags) == Vector(0, 0, 0, 2, 0, 0, 0).map(MenuFlag(_)), "line 117")
      assert(P.copyrightWindow == null && P.intelWindow == null, "line 118")

      // ---- the search, against the original (hash, lines, last line)
      def same(text: String, hash: Long, lines: Int, last: String, what: String): Unit =
        val ls = text.linesIterator.toList
        assert(ls.size == lines && ls.last == last && fnv(text.getBytes("UTF-8")) == hash,
          s"$what: ${ls.size} lines, ends ${ls.takeRight(2)}, hash ${fnv(text.getBytes("UTF-8"))}")
      val game = play(12345, 200)
      same(game, 245369424L, 79, "888880006000080000050080050001080000000088888", "line 126: 12345 200")
      assert(game.linesIterator.toList.init.last == "White resigns", "line 127")
      same(play(1, 200, 400), 411232985L, 201, "888882000100580000015080100006286000000088888", "line 128: 1 200 400")
      same(play(99, 60, 2500, forced = false), 3555044013L, 61, "888880000205080102020080602200182010010088888", "line 129: 99 60 2500 0")
      same(play(1766400000, 60, 1000), 2014975422L, 61, "888882202000081112060080100000080000060088888", "line 130: time-sized seed")
      same(play(-7, 200, 100), 1593096885L, 105, "888880000050580110000580000000080000000088888", "line 131: -7 200 100")
      same(play(3, 4, 2500, debug = true), 674628776L, 81, "888882222220282022020080000111081111111188888", "line 132: the debug output")
      same(play(4242, 1, user = Some(28 -> 24)), 679486733L, 3, "888882222222282202002080100101181111111188888", "line 133: a user's move")
      assert(P.nodes >= 0 && P.abortflag == false, "line 134")

      // the largest search the Intelligence slider allows (500 * 500 nodes)
      same(play(3, 1, 250000), 2881804708L, 2, "888882222222282222000080010111081111111188888", "line 137: 250000 nodes")

      // ---- a move's king flag, as the original computes it: C reads
      // `!(oldpiece&KING) && n->who ? (j>=36) : (j<=8)` as `(... && ...) ? :`,
      // so a white king's move gets it in row 1, a black king's too (the
      // original's code, compiled, gave these lists)
      P.seed = 1
      def kingFlags(k: Int, other: Int) =
        P.newgame()
        for i <- 5 until 40 if P.b(i) != P.BLUE do P.b(i) = P.EMPTY
        P.b(k) = P.WHITEKING
        if other != 0 then P.b(other) = P.BLACK
        P.root.who = 0 // white to move
        P.expandnode(P.root)
        sons(P.root).map(n => (n.from, n.to, n.king, n.jump))
      assert(kingFlags(28, 32) == List((28, 36, 0, 4194304)), "line 152: jumping to row 8: no flag")
      assert(kingFlags(15, 10) == List((15, 5, 1, 1)), "line 153: jumping to row 1: flagged")
      assert(kingFlags(10, 0) == List((10, 14, 0, 0), (10, 15, 0, 0), (10, 6, 1, 0), (10, 5, 1, 0)), s"line 154: ${kingFlags(10, 0)}")
      assert(kingFlags(33, 0) == List((33, 29, 0, 0), (33, 37, 0, 0), (33, 38, 0, 0), (33, 28, 0, 0)), "line 155")
      // so undoing a black king's move into row 1 leaves a plain piece (as in the original)
      P.newgame()
      for i <- 5 until 40 if P.b(i) != P.BLUE do P.b(i) = P.EMPTY
      P.b(10) = P.BLACKKING; P.b(35) = P.WHITE
      P.expandnode(P.root)
      P.domove(sons(P.root).find(_.to == 5).get)
      assert(P.b(5) == P.BLACKKING && P.root.king == 1, "line 162")
      P.undomove()
      assert(P.b(10) == P.BLACK && P.b(5) == P.EMPTY, s"line 164: the king is a plain piece again: ${P.b(10)}")
      P.newgame()

      // ---- Fl::test_shortcut, written out (src/fl_shortcut.cxx)
      val (shift, caps, ctrl, alt) = (0x10000, 0x20000, 0x40000, 0x80000)
      def ts(sc: Int, state: Int, key: Int, text: String) = P.testShortcut(sc, state, key, text)
      assert(ts('a', 0, 'a', "a") && ts('.', 0, '.', ".") && ts('d', 0, 'd', "d"), "line 170: plain keys")
      assert(!ts(0, 0, 0, "") && !ts('a', 0, 'b', "b"), "line 171: no shortcut, another key")
      assert(!ts('a', shift, 'a', "A"), "line 172: Shift+a isn't 'a'")
      assert(ts('A', shift, 'a', "A") && !ts('A', 0, 'a', "a"), "line 173: 'A' needs Shift")
      assert(!ts('a', ctrl, 'a', "\u0001") && !ts('a', alt, 'a', "a"), "line 174: Ctrl and Alt must match")
      assert(ts(ctrl | 'a', ctrl, 'a', "\u0001") && !ts(ctrl | 'a', 0, 'a', "a"), "line 175: Ctrl+a")
      assert(ts('a', caps, 'a', "A") && !ts('A', caps, 'a', "A"), "line 176: Caps Lock")
      assert(!ts('a', caps | shift, 'a', "a"), "line 177: Caps Lock: not by the text")
      assert(ts('!', shift, '1', "!") && !ts('1', shift, '1', "!"), "line 178: by the text, ignoring Shift")
      assert(ts(ctrl | '_', ctrl, '-', "\u001f") && !ts(ctrl | '_', 0, '-', "\u001f"), "line 179: Ctrl+_")

      // ---- drawing
      fresh(4242)
      def capture(): (Int, Int) => (Int, Int, Int) =
        win.redraw(); turns(3)
        val img = Draw.captureWindow(win).getOrElse(throw AssertionError("no capture"))
        val px = img.toRgbData
        val bpp = px.length / (img.w * img.h)
        val (iw, ih) = (img.w, img.h)
        img.close()
        (x, y) =>
          val k = ((y * ih / 420) * iw + x * iw / 420) * bpp
          (px(k) & 0xff, px(k + 1) & 0xff, px(k + 2) & 0xff)
      def near(c: (Int, Int, Int), want: (Int, Int, Int)) =
        math.abs(c._1 - want._1) <= 40 && math.abs(c._2 - want._2) <= 40 && math.abs(c._3 - want._3) <= 40
      def lum(c: (Int, Int, Int)) = (c._1 + c._2 + c._3) / 3
      def whites(px: (Int, Int) => (Int, Int, Int)) =
        (for x <- 0 until 420; y <- 0 until 420 if lum(px(x, y)) > 250 yield 1).size
      val px0 = capture()
      assert(near(px0(1, 200), Color.Dark3.toRgb) && near(px0(200, 2), Color.Dark3.toRgb), s"line 199: outlines ${px0(1, 200)}")
      assert(near(px0(4 + 20, 4 + 20), Color(10).toRgb) && near(px0(4 + 52 + 20, 4 + 52 + 20), Color(10).toRgb), s"line 200: dark tiles ${px0(24, 24)}")
      def middle(i: Int) = (P.squarex(i) + 28, P.squarey(i) + 28)
      def pieceAt(px: (Int, Int) => (Int, Int, Int), i: Int) = { val (x, y) = middle(i); lum(px(x, y)) }
      assert((27 to 39).filter(_ % 9 != 4).forall(i => pieceAt(px0, i) < 100), "line 203: black pieces")
      assert((5 to 17).filter(_ != 13).forall(i => pieceAt(px0, i) > 170), "line 204: white pieces")
      assert(near(px0.tupled(middle(24)), Color.Background.toRgb), s"line 205: an empty square ${px0.tupled(middle(24))}")
      val w0 = whites(px0)
      P.legalCb()
      assert(P.showlegal == 1 && sons(P.root).size == 7, "line 208: 7 legal moves")
      val w1 = whites(capture())
      assert(w1 > w0 + 7 * 20, s"line 210: the arrows ($w0 -> $w1 white pixels)")
      P.legalCb()
      assert(P.showlegal == 0 && whites(capture()) == w0, "line 212: and gone")
      P.predictCb()
      val w2 = whites(capture())
      assert(P.showlegal == 2 && w2 > w0 + 20 && w2 - w0 < (w1 - w0) / 3, s"line 215: one predicted move ($w0 $w1 $w2)")
      P.predictCb()
      assert(P.showlegal == 0, "line 217")
      P.legalCb()
      P.newgameCb()
      assert(P.showlegal == 0 && board == start, "line 220: New game hides the moves")

      // ---- dragging a piece: picked up, let go away from any move, then on one
      fresh(4242)
      P.expandnode(P.root) // as FL_PUSH does
      val (x28, y28) = (P.squarex(28), P.squarey(28))
      P.dragPiece(28, x28, y28)
      assert(P.eraseThis == 28 && P.dragging == P.BLACK && (P.dragx, P.dragy) == (x28, y28), "line 227")
      P.dragPiece(P.eraseThis, x28 + 100, y28 - 31) // x odd, y even
      assert((P.dragx, P.dragy) == (x28 + 100, y28 - 30), s"line 229: the halftone rule ${(P.dragx, P.dragy)}")
      val pxd = capture()
      assert(pieceAt(pxd, 28) > 150, "line 231: not on its square")
      assert(lum(pxd(x28 + 100 + 28, P.dragy + 28)) < 100, "line 232: but where it's dragged")
      P.release(x28, y28) // 73 pixels from either move: none
      assert(P.eraseThis == 0 && P.dragging == 0 && board == start && (P.root eq P.undoroot), "line 234: back")
      P.dragPiece(28, x28, y28)
      P.release(P.squarex(24) + 5, P.squarey(24) - 5)
      assert(board == "888882222222282202002080100101181111111188888" && P.seed == 3884, s"line 237: C6-D5, F3-E4: $board ${P.seed}")
      assert(um(P.root.from) == "F3" && um(P.root.father.from) == "C6" && (P.root.father.father eq P.undoroot), "line 238")
      assert(P.eraseThis == 0 && P.dragging == 0, "line 239")
      P.undoCb()
      assert(board == start && (P.root eq P.undoroot) && P.nextjump == 0 && P.user == 0, "line 241: Undo takes both back")
      // the piece went back from D5 to C6: the animation's last step is next to C6
      assert(math.abs(P.dragx - P.squarex(28)) <= 3 && math.abs(P.dragy - P.squarey(28)) <= 3, s"line 243: ${(P.dragx, P.dragy)}")

      // ---- Move for me, Switch sides, Undo
      fresh(12345)
      P.run(P.menu, P.menuItems, 2)
      assert(board == "888882222222282022002080010111081111111188888" && P.seed == 6473, s"line 248: G6-F5, D3-E4: $board")
      P.run(P.menu, P.menuItems, 6)
      assert(board == start && (P.root eq P.undoroot), "line 250")
      fresh(12345)
      P.run(P.menu, P.menuItems, 5)
      assert(P.user == 1 && board == "888882222222282222000080010111081111111188888" && um(P.root.from) == "G6", s"line 253: $board")
      P.run(P.menu, P.menuItems, 6)
      assert(P.user == 0 && board == start && (P.root eq P.undoroot), "line 255: one move undone, the side back")
      fresh(12345)
      P.run(P.menu, P.menuItems, 5)
      P.run(P.menu, P.menuItems, 5)
      assert(P.user == 0 && board == "888882222222282022002080010111081111111188888", s"line 259: and back: white's move $board")
      P.run(P.menu, P.menuItems, 6)
      assert(P.user == 0 && board == start && (P.root eq P.undoroot), "line 261")

      // ---- Forced jumps rule: the picked item shows it
      val forced = P.menuItems.at(7).get
      P.legalCb()
      P.run(P.menu, P.menuItems, 7)
      assert(!P.forcejumps && forced.isCheckbox && !forced.value && P.root.son != null, "line 267: off, legal moves again")
      P.run(P.menu, P.menuItems, 7)
      assert(P.forcejumps && forced.isCheckbox && forced.value, "line 269: on")
      P.legalCb()
      P.run(P.menu, P.menuItems, 7)
      assert(!P.forcejumps && P.root.son == null && P.showlegal == 0, "line 272: not shown: the tree is dropped")
      P.run(P.menu, P.menuItems, 7)

      // ---- Debug: each menu's item shows its own state (as in the original)
      val (d1, d2) = (P.menuItems.at(8).get, P.busymenuItems.at(3).get)
      P.run(P.menu, P.menuItems, 8)
      assert(P.debug && d1.value && !d2.value, "line 278")
      P.run(P.busymenu, P.busymenuItems, 3)
      assert(!P.debug && d1.value && !d2.value, "line 280: off, but the other one still checked")
      P.run(P.menu, P.menuItems, 8)
      P.run(P.menu, P.menuItems, 8)
      assert(!P.debug && !d1.value && !d2.value && d1.isCheckbox && d2.isCheckbox, "line 283")

      // ---- Intelligence...
      P.run(P.menu, P.menuItems, 9)
      turns(3)
      val iw = P.intelWindow
      assert(iw != null && iw.shown && iw.label == "Checkers Intelligence" && (iw.w, iw.h) == (200, 25), "line 289")
      assert(iw.children.size == 2 && geom(P.intelSlider) == (60, 0, 140, 25) && geom(P.intelOutput) == (0, 0, 60, 25), "line 290")
      val s = P.intelSlider
      assert(s.typeCode == SliderType.HorizontalNice.code && (s.minimum, s.maximum, s.value) == (1.0, 500.0, 50.0), "line 292")
      assert(P.intelOutput.value == 2500, "line 293")
      s.value = 30; s.doCallback()
      assert(P.intelOutput.value == 900 && P.maxevaluate == 900 && P.maxnodes == 900, "line 295: v*v")
      s.value = 12.5; s.doCallback()
      assert(P.intelOutput.value == 156 && P.maxevaluate == 156, "line 297: int(v*v)")
      s.value = 50; s.doCallback()
      assert(P.maxevaluate == 2500 && P.maxnodes == 2500, "line 299")
      iw.hide()
      P.run(P.busymenu, P.busymenuItems, 4)
      assert((P.intelWindow eq iw) && iw.shown && P.intelOutput.value == 2500, "line 302: the same window")
      iw.hide()

      // ---- Copyright
      P.run(P.menu, P.menuItems, 10)
      turns(3)
      val cw = P.copyrightWindow
      assert(cw != null && cw.shown && cw.label == "Copyright" && (cw.w, cw.h) == (400, 270) && cw.color == Color.White, "line 309")
      val text = cw.child(0).get
      assert(cw.children.size == 1 && geom(text) == (20, 0, 380, 270) && text.label == P.copyright && text.labelSize == 10, "line 311")
      assert(text.align == (Align.Left | Align.Inside | Align.Wrap), "line 312")
      assert(P.copyright.startsWith("Checkers game\nCopyright (C) 1997-2010 Bill Spitzak") && P.copyright.endsWith("USA."), "line 313")
      cw.hide()
      P.run(P.busymenu, P.busymenuItems, 5)
      assert((P.copyrightWindow eq cw) && cw.shown, "line 316")
      cw.hide()

      // ---- Autoplay, stopped from the busy menu: Stop, then Autoplay again
      def played = Iterator.iterate(P.root)(_.father).takeWhile(_ ne P.undoroot).size
      fresh(777)
      var stops = 0
      // (and a guard: if it isn't stopped, it doesn't play a whole game)
      val stopper = App.repeat(0.002) { _ =>
        if P.busy && P.autoplay then { stops += 1; P.run(P.busymenu, P.busymenuItems, 0) }
        if played > 6 then P.autoplay = false
      }
      P.run(P.menu, P.menuItems, 0)
      stopper.cancel()
      assert(!P.autoplay && !P.busy && !P.abortflag && stops >= 1, s"line 330: $stops")
      assert(played == 2 && P.playing, s"line 331: one move each, $played")
      var again = 0
      val toggler = App.repeat(0.002) { t =>
        if P.busy then { again += 1; t.cancel(); P.run(P.busymenu, P.busymenuItems, 1) }
        if played > 8 then P.autoplay = false
      }
      P.run(P.menu, P.menuItems, 0)
      toggler.cancel()
      assert(!P.autoplay && !P.busy && again == 1 && played == 4, s"line 339: $again $played")
      P.run(P.busymenu, P.busymenuItems, 2) // Continue: nothing
      P.stopCb(); assert(P.abortflag, "line 341"); P.abortflag = false

      // ---- the end of a game: black at C8, white at C6 and E6, black to move
      // (seed 1: the original then plays C8-B7 of two equally lost moves)
      def lost(): Unit =
        P.seed = 1
        P.newgame()
        for i <- 5 until 40 if P.b(i) != P.BLUE do P.b(i) = P.EMPTY
        P.b(37) = P.BLACK; P.b(28) = P.WHITE; P.b(29) = P.WHITE
        win.redraw(); turns(2)
      lost()
      val before = board
      // a single move (no search): white's moves are found after it
      P.seed = 1
      P.newgame()
      for i <- 5 until 40 if P.b(i) != P.BLUE do P.b(i) = P.EMPTY
      P.b(36) = P.BLACK; P.b(5) = P.WHITE
      seen.clear()
      P.computerMove(false)
      assert(seen.isEmpty && P.playing && P.b(32) == P.BLACK && P.root.son != null, s"line 360: no message: $seen")
      lost()
      says("Black resigns")(P.computerMove(false))
      assert(!P.playing && !P.autoplay && board == before && (P.root eq P.undoroot), "line 363: no move made")
      P.run(P.menu, P.menuItems, 2) // Move for me: not playing
      assert(board == before, "line 365")
      lost()
      says("Black has no move")(P.run(P.menu, P.menuItems, 2)) // the move it would resign, then white's jump
      assert(!P.playing && played == 2 && P.b.count(_ == P.BLACK) == 0 && P.b(29) == P.WHITE && P.b(36) == P.WHITEKING,
        s"line 369: C6 jumped to A8, kinged: $board")
      P.legalCb() // not playing: nothing
      assert(P.showlegal == 0, "line 371")
      val pxk = capture()
      def body(i: Int) = lum(pxk(P.squarex(i) + 12, P.squarey(i) + 28)) // left of the middle
      val crown = pxk.tupled(middle(36))
      assert(body(36) > 150 && pieceAt(pxk, 29) > 150 && pieceAt(pxk, 37) > 150, s"line 375: a white king, a white piece, an empty square: ${body(36)}")
      assert(crown._1 > crown._3 + 60 && crown._2 > crown._3 + 60, s"line 376: the king's crown: $crown")
      // Undo: white's jump (the board saved before it) and black's move
      P.run(P.menu, P.menuItems, 6)
      assert(board == before && (P.root eq P.undoroot) && P.playing && P.nextjump == 0, s"line 379: $board")
      // a move that kings a piece, undone
      P.newgame()
      for i <- 5 until 40 if P.b(i) != P.BLUE do P.b(i) = P.EMPTY
      P.b(10) = P.BLACK; P.b(35) = P.WHITE
      val kingless = board
      P.expandnode(P.root)
      assert(sons(P.root).map(n => (n.to, n.king)).sorted == List((5, 1), (6, 1)), "line 386: both moves king it")
      P.domove(P.root.son)
      assert(P.b(P.root.to) == P.BLACKKING && P.b(10) == P.EMPTY, "line 388")
      P.run(P.menu, P.menuItems, 6)
      assert(board == kingless && (P.root eq P.undoroot), s"line 390: a plain piece again: $board")
    finally
      closer.cancel()
      // the start, for the screenshot
      P.forcejumps = true; P.debug = false; P.maxevaluate = 2500; P.maxnodes = 2500
      for w <- List(P.intelWindow, P.copyrightWindow) if w != null do w.hide()
      fresh(1)
    assert(board == start && P.showlegal == 0 && P.playing, "line 397")
