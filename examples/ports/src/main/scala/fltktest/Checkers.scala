// Ported from FLTK `test/checkers.cxx`, with `test/checkers_pieces.fl` (a FLUID file that builds
// in the pieces' PNG files, which are loaded from assets/ here)
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/checkers.cxx
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/checkers_pieces.fl
//   Copyright 1998-2025 (checkers_pieces.fl: 1998-2022) by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
//   (The game's own "Copyright" text, which the program shows and which is kept below as in the
//   original, names its 1978 Pascal origin and the GNU GPL, version 2 or later; FLTK distributes
//   the file under the header above.)
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.collection.mutable

import fltk.*

/** FLTK test/checkers: checkers against the computer, with Steve Poulsen's
  * 1979 search algorithm. Drag a black piece to move; the right mouse button
  * (or a key) opens the menu: autoplay, legal moves, a move for you, new
  * game, predict, switch sides, undo, the forced jumps rule, debug output,
  * the search's size ("Intelligence..."), the copyright, quit. While the
  * computer thinks, a click opens a smaller menu to stop it.
  *
  * The original's terminal (VT100) interface isn't compiled in its FLTK
  * build (`#define FLTK`, `//#define VT100`), so it isn't ported.
  *
  * Deviations: cfltk has no `Fl::test_shortcut` or
  * `Fl_Menu_Item::test_shortcut` (FINDINGS §9): [[testShortcut]] is FLTK's
  * matching, written out. Nor `Fl_Window::set_non_modal` (§9), so the
  * Copyright and Intelligence windows are ordinary windows. The board's
  * handler takes what the original's does; for other events FLTK's window
  * handler runs (the original returns 0 without it). The pieces are the
  * original's PNG files (`checkers_pieces.fl` builds them into the program),
  * loaded from `assets/`. The window is shown without the command line (the
  * original passes argv to `show`).
  */
object Checkers:
  val copyright: String =
    "Checkers game\n" +
    "Copyright (C) 1997-2010 Bill Spitzak    spitzak@@d2.com\n" +
    "Original Pascal code:\n" +
    "Copyright 1978, Oregon Minicomputer Software, Inc.\n" +
    "2340 SW Canyon Road, Portland, Oregon 97201\n" +
    "Written by Steve Poulsen 18-Jan-79\n" +
    "\n" +
    "This program is free software; you can redistribute it and/or modify " +
    "it under the terms of the GNU General Public License as published by " +
    "the Free Software Foundation; either version 2 of the License, or " +
    "(at your option) any later version.\n" +
    "\n" +
    "This program is distributed in the hope that it will be useful, " +
    "but WITHOUT ANY WARRANTY; without even the implied warranty of " +
    "MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the " +
    "GNU General Public License for more details.\n" +
    "\n" +
    "You should have received a copy of the GNU Library General Public " +
    "License along with this library; if not, write to the Free Software " +
    "Foundation, Inc., 59 Temple Place, Suite 330, Boston, MA 02111-1307 " +
    "USA."

  ////////////////////////////////////////////////////////////////
  // The algorithim:

  var maxevaluate = 2500 // max number of moves to examine on a turn
  var maxnodes = 2500    // maximum number of nodes in search tree
  var maxply = 20        // maximum depth to look ahead
  var forcejumps = true  // is forced jumps rule in effect?

  // scoring parameters: (all divided by 5 from original code)
  // some signs seem to be backwards, marked them with (-) in comment
  final val spiece = 800    // value of a piece
  final val sking = 1200    // value of a king
  final val sadvan = 160    // value of mypieces/theirpieces-1
  // final val smobil = ?   // moves *enemy* can make w/o being jumped
  final val sallpin = 80    // mobil == 0
  final val sdeny = 10      // moves enemy can make that will be jumped
  final val spin = 32       // enemy pieces that have no move except jumped
  final val sthreat = -10   // enemy pieces we can jump if not moved (-)
  final val sgrad = 1       // score of piece positions
  final val sback = 10      // back row occupied so enemy can't make king
  final val smoc2 = 200     // more mobility, more center
  final val smoc3 = -8      // less mobility, less center
  final val smoc4 = -80     // more mobility, less center
  final val smode2 = -14    // less mobility, less denied
  final val smode3 = -40    // more mobility, more denied (-)
  final val sdemmo = -20    // more denied, more moves (-)
  final val scent = 10      // pieces in center
  final val skcent = 100    // kings in center

  final val depthpenalty = 4 // guess
  final val noise = 2        // values less or eq to this apart are eq

  /** A position in the search tree. The C struct's fields, with its types:
    * `value` and `gradient` are `short`, the counts `unsigned char` (they
    * never pass 48), the flags one bit (0 or 1).
    */
  final class Node:
    var father: Node = null
    var son: Node = null     // best son
    var brother: Node = null // next brother
    var value: Short = 0     // value of this board position to player making move
    var from, to = 0         // the move to reach this board
    var jump = 0             // bit map of locations jumped
    var mobil, deny, pin, threat = 0
    var gradient: Short = 0
    var who = 0              // 0 = black's move, 1 = white's move
    var king = 0             // 1 = move causes piece to be kinged
    var back, moc2, moc3, moc4, mode2, mode3, demmo = 0
    /** `memset(n, 0, sizeof(node))`. */
    def clear(): Unit =
      father = null; son = null; brother = null; value = 0; from = 0; to = 0; jump = 0
      mobil = 0; deny = 0; pin = 0; threat = 0; gradient = 0; who = 0; king = 0
      back = 0; moc2 = 0; moc3 = 0; moc4 = 0; mode2 = 0; mode3 = 0; demmo = 0

  var nodes = 0 // count of nodes

  /*      Board positions:        Border positions:

                WHITE               00  01  02  03  04
            05  06  07  08        04  XX  XX  XX  XX
          09  10  11  12            XX  XX  XX  XX  13
            14  15  16  17        13  XX  XX  XX  XX
          18  19  20  21            XX  XX  XX  XX  22
            23  24  25  26        22  XX  XX  XX  XX
          27  28  29  30            XX  XX  XX  XX  31
            32  33  34  36        31  XX  XX  XX  XX
          36  37  38  39            XX  XX  XX  XX  40
                BLACK             40  41  42  43  44
  */

  // Piece values so that BLACK and WHITE are bit flags:
  final val EMPTY = 0
  final val BLACK = 1
  final val WHITE = 2
  final val KING = 4
  final val BLACKKING = 5
  final val WHITEKING = 6
  final val BLUE = 8

  val flip: Array[Int] = Array(EMPTY, WHITE, BLACK, 0, 0, WHITEKING, BLACKKING, 0, BLUE)

  val offset: Array[Array[Int]] = Array( // legal move directions
    Array(0, 0, 0, 0),
    Array(-5, -4, 0, 0),
    Array(4, 5, 0, 0),
    Array(0, 0, 0, 0),
    Array(0, 0, 0, 0),
    Array(4, 5, -4, -5),
    Array(4, 5, -4, -5),
    Array(0, 0, 0, 0),
    Array(0, 0, 0, 0))

  val b = new Array[Int](45) // current board position being considered

  var evaluated = 0 // number of moves evaluated this turn

  val centralsquares = new Array[Int](45)
  val isProtected = new Array[Int](45)

  val flipboard = new Array[Int](45) // swapped if enemy is black
  var tb: Array[Int] = b             // pointer to real or swapped board
  final val FRIEND = BLACK
  final val FRIENDKING = BLACKKING
  final val ENEMY = WHITE
  final val ENEMYKING = WHITEKING

  private inline def nz(x: Int): Boolean = x != 0
  private inline def bit(c: Boolean): Int = if c then 1 else 0

  /** `check`: see if enemy at target can be jumped from direction by our piece. */
  def check(target: Int, direction: Int): Boolean =
    val dst = target - direction
    if nz(tb(dst)) then return false
    val src = target + direction
    if tb(src) == FRIENDKING then ()
    else if direction < 0 || tb(src) != FRIEND then return false
    val aa = tb(target); val bb = tb(src)
    tb(target) = EMPTY; tb(src) = EMPTY
    val safe =
      (nz(tb(src - 4) & FRIEND) && nz(tb(src - 8) & ENEMY))
      || (nz(tb(src - 5) & FRIEND) && nz(tb(src - 10) & ENEMY))
      || (nz(tb(dst - 4) & ENEMY) && !nz(tb(dst + 4)))
      || (nz(tb(dst - 5) & ENEMY) && !nz(tb(dst + 5)))
      || (nz(tb(src + 4) & FRIEND) && tb(src + 8) == ENEMYKING)
      || (nz(tb(src + 5) & FRIEND) && tb(src + 10) == ENEMYKING)
      || (tb(dst + 4) == ENEMYKING && !nz(tb(dst - 4)))
      || (tb(dst + 5) == ENEMYKING && !nz(tb(dst - 5)))
    tb(target) = aa; tb(src) = bb
    safe

  var deniedmoves, undeniedmoves = 0
  def analyzemove(direction: Int, src: Int): Unit =
    val target = src + direction
    if !nz(tb(target)) then
      if !nz(tb(target + direction)) then isProtected(target) = 1
      val a = tb(src); tb(src) = EMPTY
      if check(target, 4) || check(target, 5) ||
          check(target, -4) || check(target, -5) ||
          (nz(tb(src + 4) & ENEMY) && check(src + 4, 4)) ||
          (nz(tb(src + 5) & ENEMY) && check(src + 5, 5)) ||
          (nz(tb(src - 4) & ENEMY) && check(src - 4, -4)) ||
          (nz(tb(src - 5) & ENEMY) && check(src - 5, -5)) then
        deniedmoves += 1
      else undeniedmoves += 1
      tb(src) = a

  def evaluateboard(n: Node, print: Boolean): Unit =
    if n.who == 0 then tb = b // move was black's
    else
      for i <- 0 until 45 do flipboard(44 - i) = flip(b(i))
      tb = flipboard

    java.util.Arrays.fill(isProtected, 0)
    var friendpieces = 0
    var enemypieces = 0
    var friendkings = 0
    var enemykings = 0
    var friendkcent = 0
    var friendcent = 0
    var enemykcent = 0
    var enemycent = 0
    n.mobil = 0; n.deny = 0; n.pin = 0; n.threat = 0

    for i <- 5 until 40 do tb(i) match
      case ENEMYKING | ENEMY =>
        if tb(i) == ENEMYKING then
          enemykings += 1
          enemykcent += centralsquares(i)
          deniedmoves = 0
          undeniedmoves = 0
          if i > 8 then
            analyzemove(-4, i)
            analyzemove(-5, i)
        else
          deniedmoves = 0
          undeniedmoves = 0
        // J1:
        enemypieces += 1
        enemycent += centralsquares(i)
        if i < 36 then
          analyzemove(4, i)
          analyzemove(5, i)
        if nz(deniedmoves) && !nz(undeniedmoves) then n.pin += 1
        n.deny += deniedmoves
        n.mobil += undeniedmoves
      case FRIENDKING | FRIEND =>
        if tb(i) == FRIENDKING then
          friendkings += 1
          friendkcent += centralsquares(i)
          if nz(tb(i + 4) & ENEMY) && !nz(tb(i + 8)) && !(tb(i + 4) == ENEMYKING && !nz(tb(i - 4))) then
            n.threat += 1
          if nz(tb(i + 5) & ENEMY) && !nz(tb(i + 10)) && !(tb(i + 5) == ENEMYKING && !nz(tb(i - 5))) then
            n.threat += 1
        // (falls through)
        friendpieces += 1
        friendcent += centralsquares(i)
        if nz(tb(i - 4) & ENEMY) && !nz(tb(i - 8)) && nz(tb(i + 4)) then n.threat += 1
        if nz(tb(i - 5) & ENEMY) && !nz(tb(i - 10)) && nz(tb(i + 5)) then n.threat += 1
      case _ =>

    val gradient = new Array[Int](40)
    for i <- 4 until 9 do gradient(i) = if nz(tb(i)) then 0 else 32
    var total = 0
    for i <- 9 until 40 do
      val x = (gradient(i - 4) + gradient(i - 5)) / 2
      if tb(i) == FRIEND then total += x
      gradient(i) = if nz(tb(i) & FRIEND) || (!nz(tb(i)) && !nz(isProtected(i))) then x else 0
    n.gradient = total.toShort

    n.back = bit(tb(39) == FRIEND && tb(37) == FRIEND && !nz(enemykings))

    val f = n.father

    n.moc2 = bit(f.mobil > n.mobil && friendcent > enemycent)
    n.moc3 = bit(f.mobil <= n.mobil && friendcent < enemycent)
    n.moc4 = bit(f.mobil > n.mobil && friendcent < enemycent)
    n.mode2 = bit(f.mobil <= n.mobil && n.deny < f.deny)
    n.mode3 = bit(f.mobil > n.mobil && n.deny > f.deny)
    n.demmo = bit(n.deny > f.deny && f.deny + f.mobil > n.deny + n.mobil)

    total =
      spiece * (friendpieces - enemypieces) +
      (sking - spiece) * (friendkings - enemykings) +
      //  mobil?
      sdeny * (n.deny - f.deny) +
      spin * (n.pin - f.pin) +
      sthreat * (n.threat - f.threat) +
      sgrad * (n.gradient - f.gradient) +
      sback * (n.back - f.back) +
      smoc2 * (n.moc2 - f.moc2) +
      smoc3 * (n.moc3 - f.moc3) +
      smoc4 * (n.moc4 - f.moc4) +
      smode2 * (n.mode2 - f.mode2) +
      smode3 * (n.mode3 - f.mode3) +
      sdemmo * (n.demmo - f.demmo) +
      scent * (friendcent - enemycent) +
      (skcent - scent) * (friendkcent - enemykcent)
    if !nz(n.mobil) then total += sallpin

    if !nz(enemypieces) then total = 30000
    else if friendpieces > enemypieces then
      total += (sadvan * friendpieces) / enemypieces - sadvan
    else total -= (sadvan * enemypieces) / friendpieces - sadvan

    if print then
      printf("\tParent\tNew\tScore\n")
      printf("pieces\t%d\t%d\t%d\n", enemypieces, friendpieces, spiece * (friendpieces - enemypieces))
      printf("kings\t%d\t%d\t%d\n", enemykings, friendkings, (sking - spiece) * (friendkings - enemykings))
      printf("mobil\t%d\t%d\n", f.mobil, n.mobil)
      printf("deny\t%d\t%d\t%d\n", f.deny, n.deny, sdeny * (n.deny - f.deny))
      printf("pin\t%d\t%d\t%d\n", f.pin, n.pin, spin * (n.pin - f.pin))
      printf("threat\t%d\t%d\t%d\n", f.threat, n.threat, sthreat * (n.threat - f.threat))
      printf("grad\t%d\t%d\t%d\n", f.gradient, n.gradient, sgrad * (n.gradient - f.gradient))
      printf("back\t%d\t%d\t%d\n", f.back, n.back, sback * (n.back - f.back))
      printf("moc2\t%d\t%d\t%d\n", f.moc2, n.moc2, smoc2 * (n.moc2 - f.moc2))
      printf("moc3\t%d\t%d\t%d\n", f.moc3, n.moc3, smoc3 * (n.moc3 - f.moc3))
      printf("moc4\t%d\t%d\t%d\n", f.moc4, n.moc4, smoc4 * (n.moc4 - f.moc4))
      printf("mode2\t%d\t%d\t%d\n", f.mode2, n.mode2, smode2 * (n.mode2 - f.mode2))
      printf("mode3\t%d\t%d\t%d\n", f.mode3, n.mode3, smode3 * (n.mode3 - f.mode3))
      printf("demmo\t%d\t%d\t%d\n", f.demmo, n.demmo, sdemmo * (n.demmo - f.demmo))
      printf("cent\t%d\t%d\t%dn", enemycent, friendcent, scent * (friendcent - enemycent)) // sic: "%dn"
      printf("kcent\t%d\t%d\t%d\n", enemykcent, friendkcent, skcent * (friendkcent - enemykcent))
      printf("total:\t\t\t%d\n", total)
    else
      n.value = total.toShort
      evaluated += 1
  // end of evaluateboard

  private def printf(fmt: String, args: Any*): Unit = print(fmt.format(args*))

  // --------------------- Tree management -----------------

  var freelist: Node = null

  def newnode(): Node =
    val n =
      if freelist != null then
        val n = freelist
        freelist = n.brother
        n
      else Node()
    n.clear()
    nodes += 1
    n

  def extract(n: Node): Unit =
    var i = n.father
    if i != null then
      var j = i.son
      if j eq n then i.son = n.brother
      else
        var done = false
        while !done && j != null do
          i = j; j = j.brother
          if j eq n then { i.brother = n.brother; done = true }
    n.brother = null

  def killnode(x: Node): Unit =
    if x == null then return
    var y = x
    var done = false
    while !done do
      nodes -= 1
      killnode(y.son); y.son = null
      if y.brother == null then done = true else y = y.brother
    y.brother = freelist
    freelist = x

  var seed = 0 // current random number

  def insert(n: Node): Unit =
    val v = n.value.toInt
    // pp: the link to change, as the father's son or a brother's brother
    var prev: Node = null
    var cur = n.father.son
    var done = false
    while !done && cur != null do
      val val1 = cur.value.toInt
      if math.abs(v - val1) <= noise then
        seed = (seed * 13077 + 5051) % 32768 // %0100000
        if (seed & 56) >= 48 then done = true // (seed & 070) >= 060
      else if v > val1 then done = true
      if !done then { prev = cur; cur = cur.brother }
    n.brother = cur
    if prev == null then n.father.son = n else prev.brother = n

  // --------------------------------------------------------------

  private var jumphappened = false

  def movepiece(f: Node, i: Int, jnode: Node): Unit =
    var k = 0
    var stop = false
    while !stop && k < 4 do
      val direction = offset(b(i))(k)
      if direction == 0 then stop = true
      else
        var j = i + direction
        if b(j) == EMPTY then
          if jnode == null && (!forcejumps || f.son == null || f.son.jump == 0) then
            val n = newnode()
            n.father = f
            n.who = 1 - f.who
            n.from = i
            n.to = j
            val oldpiece = b(i); b(i) = EMPTY
            // C's precedence: (!(oldpiece&KING) && n->who) ? (j>=36) : (j<=8)
            if (if !nz(oldpiece & KING) && nz(n.who) then j >= 36 else j <= 8) then
              n.king = 1
              b(j) = oldpiece | KING
            else b(j) = oldpiece
            evaluateboard(n, false)
            insert(n)
            b(i) = oldpiece; b(j) = EMPTY
        else if ((b(j) ^ b(i)) & (WHITE | BLACK)) == (WHITE | BLACK) && !nz(b(j + direction)) then
          if forcejumps && f.son != null && f.son.jump == 0 then
            killnode(f.son)
            f.son = null
          val jumploc = j
          j += direction
          val n = newnode()
          n.father = f
          n.who = 1 - f.who
          n.from = i
          n.to = j
          n.jump = 1 << (jumploc - 10)
          val oldpiece = b(i); b(i) = EMPTY
          if (if !nz(oldpiece & KING) && nz(n.who) then j >= 36 else j <= 8) then
            n.king = 1
            b(j) = oldpiece | KING
          else b(j) = oldpiece
          if jnode != null then
            n.from = jnode.from
            n.jump |= jnode.jump
            n.king |= jnode.king
          val jumpedpiece = b(jumploc)
          b(jumploc) = EMPTY
          jumphappened = false
          movepiece(f, j, n)
          if forcejumps && jumphappened then killnode(n)
          else { evaluateboard(n, false); insert(n) }
          b(i) = oldpiece; b(j) = EMPTY
          b(jumploc) = jumpedpiece
          jumphappened = true
        k += 1

  def expandnode(f: Node): Unit =
    if f.son != null || f.value > 28000 then return // already done
    val turn = if nz(f.who) then BLACK else WHITE
    for i <- 5 until 40 do if nz(b(i) & turn) then movepiece(f, i, null)
    if f.son != null then
      f.value = (-f.son.value).toShort
      if f.brother != null then f.value = (f.value - depthpenalty).toShort
    else f.value = 30000

  def makemove(n: Node): Unit =
    b(n.to) = b(n.from)
    if nz(n.king) then b(n.to) |= KING
    b(n.from) = EMPTY
    if nz(n.jump) then
      for i <- 0 until 32 do
        if nz(n.jump & (1 << i)) then b(10 + i) = EMPTY

  def fullexpand(f: Node, level0: Int): Boolean =
    var level = level0
    if didabort() || nodes > maxnodes - (maxply * 10) || evaluated > maxevaluate then return false
    expandnode(f)
    if f.son == null then return true
    val oldboard = b.clone()
    var n = f.son
    if n.jump == 0 && n.brother != null then
      if level < 1 then return true
      level -= 1
    val sons = mutable.ArrayBuffer.empty[Node]
    while n != null do { sons += n; n = n.brother }
    var ret = true
    var i = 0
    while ret && i < sons.size do
      n = sons(i); i += 1
      makemove(n)
      ret = fullexpand(n, level)
      System.arraycopy(oldboard, 0, b, 0, 45)
      extract(n)
      insert(n)
    f.value = (-f.son.value).toShort
    ret

  private var depth = 0

  def descend(f: Node): Boolean =
    if didabort() || nodes > maxnodes || depth >= maxply then return false
    if f.son != null then
      val n = f.son
      makemove(n)
      depth += 1
      val ret = descend(n)
      depth -= 1
      extract(n)
      insert(n)
      f.value = (-f.son.value).toShort
      ret
    else { expandnode(f); true }

  var debug = false

  /** Return best move after root. */
  def calcmove(root: Node): Node =
    expandnode(root)
    if root.son == null then return null // no move due to loss
    if debug then printf("calcmove() initial nodes = %d\n", nodes)
    evaluated = 0
    if root.son.brother != null then
      var x = 1
      while math.abs(root.value.toInt) < 28000 && fullexpand(root, x) do x += 1
      val saveboard = b.clone()
      var go = true
      while go && math.abs(root.value.toInt) < 28000 do
        val r = descend(root)
        System.arraycopy(saveboard, 0, b, 0, 45)
        if !r then go = false
    if debug then printf(" evaluated %d, nodes = %d\n", evaluated, nodes)
    root.son

  // the actual game state ----------------

  var root: Node = null
  var undoroot: Node = null

  val jumpboards = Array.fill(24)(new Array[Int](45)) // saved boards for undoing jumps
  var nextjump = 0

  var user = 0 // 0 = black, 1 = white
  var playing = false
  var autoplay = false

  def newgame(): Unit =
    for n <- 0 until 5 do b(n) = BLUE
    for n <- 5 until 18 do b(n) = WHITE
    for n <- 18 until 27 do b(n) = EMPTY
    for n <- 27 until 40 do b(n) = BLACK
    for n <- 40 until 45 do b(n) = BLUE
    b(13) = BLUE; b(22) = BLUE; b(31) = BLUE

    for c <- List(15, 16, 19, 20, 24, 25, 28, 29) do centralsquares(c) = 1

    // set up initial search tree:
    nextjump = 0
    killnode(undoroot)
    root = newnode()
    undoroot = root

    // make it white's move, so first move is black:
    root.who = 1
    user = 0
    playing = true

  def domove(move: Node): Unit =
    if nz(move.jump) then { System.arraycopy(b, 0, jumpboards(nextjump), 0, 45); nextjump += 1 }
    makemove(move)
    extract(move)
    killnode(root.son)
    root.son = move
    root = move
    if debug then evaluateboard(move, true)

  def undomove(): Node =
    val n = root
    if n eq undoroot then return null // no more undo possible
    if nz(n.jump) then { nextjump -= 1; System.arraycopy(jumpboards(nextjump), 0, b, 0, 45) }
    else
      b(n.from) = b(n.to)
      if nz(n.king) then b(n.from) &= (WHITE | BLACK)
      b(n.to) = EMPTY
    root = n.father
    killnode(n)
    root.son = null
    root.value = 0 // prevent it from thinking game is over
    playing = true
    if root eq undoroot then user = 0
    n

  val _usermoves = "B1D1F1H1A2C2E2G2??B3D3F3H3A4C4E4G4??B5D5F5H5A6C6E6G6??B7D7F7H7A8C8E8G8??"

  /** The original's bounds-checked form of its `usermoves(x,y)` macro: '?'
    * out of bounds (the C array's terminating NUL is in bounds there).
    */
  def usermoves(x: Int, y: Int): Char =
    val idx = 2 * (x - 5) + y - 1
    if idx < 0 || idx > _usermoves.length then '?' // out of bounds
    else if idx == _usermoves.length then '\u0000'
    else _usermoves(idx)

  var abortflag = false

  ////////////////////////////////////////////////////////////////
  // fltk interface:

  //----------------------------------------------------------------
  // Checkers pieces with built in transparency/drop shadows

  val png = new Array[PngImage](4)

  def makePieces(): Unit =
    if png(0) != null then return
    val files = List("black_checker", "white_checker", "black_checker_king", "white_checker_king")
    for (f, i) <- files.zipWithIndex do png(i) = PngImage.load(s"assets/$f.png")
    for p <- png do p.scale(p.dataW / 2, p.dataH / 2, proportional = true, canExpand = false)

  final val ISIZE = 62 // old: 56

  def drawPiece(which0: Int, x: Int, y: Int): Unit =
    if Draw.notClipped(x, y, ISIZE, ISIZE) == 0 then return
    val which = which0 match
      case BLACK     => 0
      case WHITE     => 1
      case BLACKKING => 2
      case WHITEKING => 3
      case _         => return
    val p = png(which)
    p.draw(x, y, p.w, p.h) // Fl_Image::draw(X, Y)

  //----------------------------------------------------------------

  final val BOXSIZE = 52
  final val BORDER = 4
  final val BOARDSIZE = 8 * BOXSIZE + BORDER
  final val BMOFFSET = 3

  var eraseThis = 0 // real location of dragging piece, don't draw it
  var dragging = 0  // piece being dragged
  var dragx = 0     // where it is
  var dragy = 0
  var showlegal = 0 // show legal moves

  def squarex(i: Int): Int = (usermoves(i, 1) - 'A') * BOXSIZE + BMOFFSET
  def squarey(i: Int): Int = (usermoves(i, 2) - '1') * BOXSIZE + BMOFFSET

  var board: DoubleWindow = null

  def boardDraw(): Unit =
    makePieces()
    val w = board
    // -- draw the board itself
    Draw.drawBox(w.box, 0, 0, w.w, w.h, w.color)
    // -- draw all dark tiles
    Draw.setDrawColor(Color(10) /*107*/)
    for x <- 0 until 8; y <- 0 until 8 do
      if ((x ^ y) & 1) == 0 then Draw.rectf(BORDER + x * BOXSIZE, BORDER + y * BOXSIZE, BOXSIZE - BORDER, BOXSIZE - BORDER)
    // -- draw outlines around the fileds
    Draw.setDrawColor(Color.Dark3)
    for x <- 0 until 9 do
      Draw.rectf(x * BOXSIZE, 0, BORDER, w.h)
      Draw.rectf(0, x * BOXSIZE, w.w, BORDER)
    for j <- 5 until 40 do if j != eraseThis then drawPiece(b(j), squarex(j), squarey(j))
    if showlegal != 0 then
      Draw.setDrawColor(Color.White)
      def legal = Iterator.iterate(root.son)(n => if showlegal == 2 then n.son else n.brother).takeWhile(_ != null)
      for n <- legal do
        val x1 = squarex(n.from) + BOXSIZE / 2 - 5
        val y1 = squarey(n.from) + BOXSIZE / 2 - 5
        val x2 = squarex(n.to) + BOXSIZE / 2 - 5
        val y2 = squarey(n.to) + BOXSIZE / 2 - 5
        Draw.line(x1, y1, x2, y2)
        Draw.pushMatrix()
        Draw.multMatrix(x2 - x1, y2 - y1, y1 - y2, x2 - x1, x2, y2)
        Draw.beginPolygon()
        Draw.vertex(0, 0)
        Draw.vertex(-.3, .1)
        Draw.vertex(-.3, -.1)
        Draw.endPolygon()
        Draw.popMatrix()
      var num = 1
      Draw.setDrawColor(Color.Black)
      Draw.setFont(Font.HelveticaBold, 10) // FL_BOLD
      for n <- legal do
        val x1 = squarex(n.from) + BOXSIZE / 2 - 5
        val y1 = squarey(n.from) + BOXSIZE / 2 - 5
        val x2 = squarex(n.to) + BOXSIZE / 2 - 5
        val y2 = squarey(n.to) + BOXSIZE / 2 - 5
        Draw.drawText(num.toString, x1 + ((x2 - x1) * .85).toInt - 3, y1 + ((y2 - y1) * .85).toInt + 5)
        num += 1
    if dragging != 0 then drawPiece(dragging, dragx, dragy)

  /** Drag the piece on square j to (dx, dy), or undo drag if j is zero. */
  def dragPiece(j: Int, dx: Int, dy0: Int): Unit =
    val dy = (dy0 & -2) | (dx & 1) // make halftone shadows line up
    if j != eraseThis then dropPiece(eraseThis) // should not happen
    if eraseThis == 0 then // pick up old piece
      dragx = squarex(j); dragy = squarey(j)
      eraseThis = j
      dragging = b(j)
    if dx != dragx || dy != dragy then
      board.setDamageArea(Damage.All, dragx, dragy, ISIZE, ISIZE)
      board.setDamageArea(Damage.All, dx, dy, ISIZE, ISIZE)
    dragx = dx
    dragy = dy

  /** Drop currently dragged piece on square j. */
  def dropPiece(j: Int): Unit =
    if eraseThis == 0 then return // should not happen!
    eraseThis = 0
    dragging = 0
    val x = squarex(j)
    val y = squarey(j)
    if x != dragx || y != dragy then
      board.setDamageArea(Damage(4), dragx, dragy, ISIZE, ISIZE)
      board.setDamageArea(Damage(4), x, y, ISIZE, ISIZE)

  /** Show move (call this *before* the move, *after* undo). */
  def animate(move: Node, backwards: Boolean): Unit =
    if showlegal != 0 then { showlegal = 0; board.redraw() }
    if move == null then return
    var f = move.from
    var t = move.to
    if backwards then { val x = f; f = t; t = x }
    val x1 = squarex(f)
    val y1 = squarey(f)
    val x2 = squarex(t)
    val y2 = squarey(t)
    val STEPS = 35
    for j <- 0 until STEPS do
      val x = x1 + (x2 - x1) * j / STEPS
      val y = y1 + (y2 - y1) * j / STEPS
      dragPiece(move.from, x, y)
      App.flush()
      App.waitFor(0.01)
    dropPiece(t)
    if nz(move.jump) then board.redraw()

  var busy = false // causes pop-up abort menu

  def computerMove(help: Boolean): Unit =
    if !playing then return
    board.setCursor(Cursor.Wait)
    App.flush()
    busy = true; abortflag = false
    val move = calcmove(root)
    busy = false
    if move != null then
      if !help && move.value <= -30000 then
        Dialog.message(s"${if nz(move.who) then "White" else "Black"} resigns")
        playing = false; autoplay = false
        board.setCursor(Cursor.Default)
        return
      animate(move, false)
      domove(move)
    expandnode(root)
    if root.son == null then
      Dialog.message(s"${if nz(root.who) then "Black" else "White"} has no move")
      playing = false; autoplay = false
    if !autoplay then board.setCursor(Cursor.Default)

  /** A menu entry: the original's `Fl_Menu_Item` rows. The callback gets
    * the item that was picked (the original's callbacks get it as their
    * data argument).
    */
  final case class Entry(label: String, key: Char, cb: MenuItem => Unit, flags: MenuFlag = MenuFlag.Normal)
  var menu: Vector[Entry] = Vector.empty
  var busymenu: Vector[Entry] = Vector.empty
  /** The arrays shown by `popup`, made from the entries. */
  var menuItems: MenuItem = null
  var busymenuItems: MenuItem = null

  private def items(es: Vector[Entry]): MenuItem =
    val m = MenuItem(es.map(_.label)*)
    for (e, i) <- es.zipWithIndex; it <- m.at(i) do
      it.setShortcut(Shortcut(e.key.toInt))
      it.setFlag(e.flags)
    m

  /** `Fl::test_shortcut` (src/fl_shortcut.cxx#L54-L85), which cfltk doesn't
    * have: does the event (its state, key and text) match `shortcut`?
    */
  def testShortcut(shortcut: Int, state: Int, key: Int, text: String): Boolean =
    if shortcut == 0 then return false
    var sc = shortcut
    val v = sc & 0xffff // FL_KEY_MASK
    if Character.toLowerCase(v) != v then sc |= 0x10000 // FL_SHIFT
    // see if any required shift flags are off:
    if (sc & state) != (sc & 0x7fff0000) then return false
    // record shift flags that are wrong:
    val mismatch = (sc ^ state) & 0x7fff0000
    // these three must always be correct:
    if (mismatch & (0x400000 | 0x80000 | 0x40000)) != 0 then return false // FL_META|FL_ALT|FL_CTRL
    val k = sc & 0xffff
    // if shift is also correct, check for exactly equal keysyms:
    if (mismatch & 0x10000) == 0 && k == key then return true
    // try matching utf8, ignore shift:
    val firstChar = if text.isEmpty then 0 else text.codePointAt(0)
    if (state & 0x20000) == 0 && k == firstChar then return true // FL_CAPS_LOCK
    // kludge so that Ctrl+'_' works (as opposed to Ctrl+'^_'):
    if (state & 0x40000) != 0 && k >= 0x3f && k <= 0x5f && firstChar == (k ^ 0x40) then return true
    false

  /** `menu->test_shortcut()`: the index of the first (active) entry the
    * current event matches.
    */
  def menuShortcut(es: Vector[Entry], arr: MenuItem): Option[Int] =
    es.indices.find(i =>
      arr.at(i).exists(_.active) &&
        testShortcut(es(i).key.toInt, App.eventState.code, App.eventKey.code, App.eventText.take(App.eventLength)))

  /** `m->do_callback(this, (void*)m)`. */
  def run(es: Vector[Entry], arr: MenuItem, i: Int): Unit = arr.at(i).foreach(es(i).cb)

  /** `menu->popup(Fl::event_x(), Fl::event_y(), 0, 0, 0)`, then the picked entry's callback. */
  private def popupAt(es: Vector[Entry], arr: MenuItem): Unit =
    arr.popup(App.eventX, App.eventY).foreach { picked =>
      es.indices.find(i => arr.at(i).exists(_.raw == picked.raw)).foreach(run(es, arr, _))
    }

  private var deltax, deltay = 0

  def boardHandle(e: Event): Boolean =
    if busy then
      return e match
        case Event.Push =>
          popupAt(busymenu, busymenuItems)
          true
        case Event.Shortcut =>
          menuShortcut(busymenu, busymenuItems) match
            case Some(i) => run(busymenu, busymenuItems, i); true
            case None    => false
        case _ => false
    e match
      case Event.Push =>
        if App.eventButton > 1 then
          popupAt(menu, menuItems)
          return true
        if playing then
          expandnode(root)
          var t = root.son
          while t != null do
            val x = squarex(t.from)
            val y = squarey(t.from)
            if App.eventInside(x, y, BOXSIZE, BOXSIZE) then
              deltax = App.eventX - x
              deltay = App.eventY - y
              dragPiece(t.from, x, y)
              return true
            t = t.brother
        false
      case Event.Shortcut =>
        menuShortcut(menu, menuItems) match
          case Some(i) => run(menu, menuItems, i); true
          case None    => false
      case Event.Drag =>
        dragPiece(eraseThis, App.eventX - deltax, App.eventY - deltay)
        true
      case Event.Released =>
        release(App.eventX - deltax, App.eventY - deltay)
        true
      case _ => false

  /** FL_RELEASE with the piece's corner at (px, py): find the closest legal move he dropped it on. */
  def release(px: Int, py: Int): Unit =
    var dist = 50 * 50; var n: Node = null
    var t = root.son
    while t != null do
      if t.from == eraseThis then
        var d1 = px - squarex(t.to)
        var d = d1 * d1
        d1 = py - squarey(t.to)
        d += d1 * d1
        if d < dist then { dist = d; n = t }
      t = t.brother
    if n == null then { dropPiece(eraseThis); return } // none found
    dropPiece(n.to)
    domove(n)
    if showlegal != 0 then { showlegal = 0; board.redraw() }
    if nz(n.jump) then board.redraw()
    computerMove(false)

  def quitCb(): Unit = scala.sys.exit(0)

  def autoplayCb(): Unit =
    if autoplay then { autoplay = false; return }
    if !playing then return
    autoplay = true
    while autoplay do { computerMove(false); computerMove(false) }

  var copyrightWindow: Window = null
  def copyrightCb(): Unit =
    if copyrightWindow == null then
      copyrightWindow = Window(400, 270, "Copyright")
      copyrightWindow.color = Color.White
      val b = Frame(20, 0, 380, 270, copyright)
      b.labelSize = 10
      b.align = Align.Left | Align.Inside | Align.Wrap
      copyrightWindow.end()
    copyrightWindow.hotspot(copyrightWindow)
    // copyright_window->set_non_modal(): not in cfltk (see the deviations)
    copyrightWindow.show()

  /** Each menu's Debug item shows its own state, as in the original: the
    * one not picked keeps its old check mark.
    */
  def debugCb(v: MenuItem): Unit =
    debug = !debug
    v.setFlag(if debug then MenuFlag.Toggle | MenuFlag.Value else MenuFlag.Toggle)

  def forcedCb(v: MenuItem): Unit =
    forcejumps = !forcejumps
    v.setFlag(if forcejumps then MenuFlag.Toggle | MenuFlag.Value else MenuFlag.Toggle)
    killnode(root.son); root.son = null
    if showlegal != 0 then { expandnode(root); board.redraw() }

  def moveCb(): Unit =
    if playing then computerMove(true)
    if playing then computerMove(false)

  def newgameCb(): Unit =
    showlegal = 0
    newgame()
    board.redraw()

  def legalCb(): Unit =
    if showlegal == 1 then { showlegal = 0; board.redraw(); return }
    if !playing then return
    expandnode(root)
    showlegal = 1; board.redraw()

  def predictCb(): Unit =
    if showlegal == 2 then { showlegal = 0; board.redraw(); return }
    if playing then expandnode(root)
    showlegal = 2; board.redraw()

  def switchCb(): Unit =
    user = 1 - user
    computerMove(false)

  def undoCb(): Unit =
    animate(undomove(), true)
    animate(undomove(), true)

  //--------------------------

  var intelWindow: Window = null
  var intelSlider: Slider = null
  var intelOutput: ValueOutput = null

  def intelSliderCb(w: Slider): Unit =
    val v = w.value
    val n = (v * v).toInt
    intelOutput.value = n
    maxevaluate = n; maxnodes = n

  def intelCb(): Unit =
    if intelWindow == null then
      intelWindow = Window(200, 25, "Checkers Intelligence")
      val s = Slider(60, 0, 140, 25).withType(SliderType.HorizontalNice.code)
      s.minimum = 1; s.maximum = 500; s.value = 50
      s.setCallback(intelSliderCb)
      intelSlider = s
      intelOutput = ValueOutput(0, 0, 60, 25)
      intelOutput.value = maxevaluate
      intelWindow.resizable(s)
      // the original never ends it; nothing is made after it
      intelWindow.end()
    intelWindow.hotspot(intelWindow)
    // intel_window->set_non_modal(): not in cfltk (see the deviations)
    intelWindow.show()

  //---------------------------

  def stopCb(): Unit = abortflag = true

  def continueCb(): Unit = ()

  def makeMenus(): Unit =
    menu = Vector(
      Entry("Autoplay", 'a', _ => autoplayCb()),
      Entry("Legal moves", 'l', _ => legalCb()),
      Entry("Move for me", 'm', _ => moveCb()),
      Entry("New game", 'n', _ => newgameCb()),
      Entry("Predict", 'p', _ => predictCb()),
      Entry("Switch sides", 's', _ => switchCb()),
      Entry("Undo", 'u', _ => undoCb(), MenuFlag.MenuDivider),
      Entry("Forced jumps rule", 'f', forcedCb, MenuFlag.Toggle | MenuFlag.Value),
      Entry("Debug", 'd', debugCb, MenuFlag.Toggle),
      Entry("Intelligence...", 'i', _ => intelCb(), MenuFlag.MenuDivider),
      Entry("Copyright", 'c', _ => copyrightCb()),
      Entry("Quit", 'q', _ => quitCb()))
    busymenu = Vector(
      Entry("Stop", '.', _ => stopCb()),
      Entry("Autoplay", 'a', _ => autoplayCb()),
      Entry("Continue", '\u0000', _ => continueCb()),
      Entry("Debug", 'd', debugCb, MenuFlag.Toggle),
      Entry("Intelligence...", 'i', _ => intelCb()),
      Entry("Copyright", 'c', _ => copyrightCb()),
      Entry("Quit", 'q', _ => quitCb()))
    menuItems = items(menu)
    busymenuItems = items(busymenu)

  def didabort(): Boolean =
    App.check()
    if abortflag then
      autoplay = false
      abortflag = false
      true
    else false

  def makeBoard(): DoubleWindow =
    App.setVisual(Mode.Double | Mode.Index)
    board = DoubleWindow(BOARDSIZE, BOARDSIZE, "FLTK Checkers")
    board.color = Color(15)
    board.draw(_ => boardDraw(), superDraw = false)
    // the hook runs first and FLTK's window handler only for what it declines
    board.superHandleFirst(false)
    board.handle((_, e) => boardHandle(e))
    board.end()
    makeMenus()
    board.color = Color.Background
    board.setCallback(_ => quitCb())
    board

  def main(args: Array[String]): Unit =
    seed = (System.currentTimeMillis() / 1000).toInt // time(0)
    newgame()
    makeBoard()
    board.show()
    App.run()
