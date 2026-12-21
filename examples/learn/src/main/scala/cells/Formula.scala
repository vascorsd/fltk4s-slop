// The 7GUIs Cells, for the scala-native-fltk tutorial (docs/manual/tutorial-7guis.md).
// Written from the task's description (https://eugenkiss.github.io/7guis/tasks/). CC0-1.0: copy freely.

package cells

/** A cell's address: column 0-25 (A-Z), row 0-99. */
final case class Cell(col: Int, row: Int):
  def name: String = s"${('A' + col).toChar}$row"

object Cell:
  val Cols = 26
  val Rows = 100

/** What a cell holds, parsed. Anything that doesn't start with "=" is a
  * number or a text; after "=" comes an expression:
  * `=A1 + 2*(B3 - 1)`, `=SUM(A0:A9)`, `=MAX(A1, B2:C4, 10)`.
  */
enum Formula:
  case Empty
  case Number(n: Double)
  case Text(s: String)
  case Ref(cell: Cell)
  case Range(from: Cell, to: Cell) // only as a function's argument
  case Neg(e: Formula)
  case Op(op: Char, left: Formula, right: Formula) // + - * /
  case Call(fn: String, args: List[Formula])
  case Invalid(why: String)

  /** The cells this formula reads. */
  def refs: Set[Cell] = this match
    case Ref(c)          => Set(c)
    case Range(a, b)     =>
      (for col <- a.col min b.col to (a.col max b.col); row <- a.row min b.row to (a.row max b.row)
       yield Cell(col, row)).toSet
    case Neg(e)          => e.refs
    case Op(_, l, r)     => l.refs ++ r.refs
    case Call(_, args)   => args.flatMap(_.refs).toSet
    case _               => Set.empty

object Formula:
  val Functions = Set("SUM", "PROD", "AVG", "MIN", "MAX")

  def parse(text: String): Formula =
    val t = text.trim
    if t.isEmpty then Empty
    else if t.startsWith("=") then
      try
        val p = Parser(t.drop(1).toUpperCase)
        val e = p.expr()
        p.end()
        e
      catch case e: IllegalArgumentException => Invalid(e.getMessage)
    else t.toDoubleOption.fold(Text(text))(Number(_))

  /** A recursive-descent parser: one method per rule, lowest precedence first.
    * expr = term (("+" | "-") term)*; term = factor (("*" | "/") factor)*;
    * factor = "-" factor | number | cell | cell ":" cell | NAME "(" args ")" | "(" expr ")"
    */
  private final class Parser(s: String):
    private var i = 0
    private def peek: Char = { while i < s.length && s(i) == ' ' do i += 1; if i < s.length then s(i) else '\u0000' }
    private def fail(what: String) = throw IllegalArgumentException(s"$what at ${i + 2}")
    private def expect(c: Char): Unit = if peek == c then i += 1 else fail(s"'$c' expected")
    def end(): Unit = if peek != '\u0000' then fail(s"unexpected '$peek'")

    def expr(): Formula =
      var e = term()
      while peek == '+' || peek == '-' do { val op = s(i); i += 1; e = Op(op, e, term()) }
      e

    private def term(): Formula =
      var e = factor(range = false)
      while peek == '*' || peek == '/' do { val op = s(i); i += 1; e = Op(op, e, factor(range = false)) }
      e

    private def factor(range: Boolean): Formula = peek match
      case '-' => i += 1; Neg(factor(range = false))
      case '(' => i += 1; val e = expr(); expect(')'); e
      case c if c.isDigit || c == '.' =>
        val start = i
        while i < s.length && (s(i).isDigit || s(i) == '.') do i += 1
        s.substring(start, i).toDoubleOption match
          case Some(n) => Number(n)
          case None    => fail("bad number")
      case c if c.isLetter =>
        val name = word()
        if peek == '(' then call(name)
        else
          val from = cell(name)
          if range && peek == ':' then { i += 1; Range(from, cell(word())) } else Ref(from)
      case _ => fail("a value expected")

    private def word(): String =
      peek // skips spaces
      val start = i
      while i < s.length && s(i).isLetterOrDigit do i += 1
      s.substring(start, i)

    private def cell(word: String): Cell =
      val row = word.drop(1).toIntOption
      if word.length >= 2 && word(0) >= 'A' && word(0) <= 'Z' && row.exists(r => r >= 0 && r < Cell.Rows) then
        Cell(word(0) - 'A', row.get)
      else fail(s"no cell $word")

    private def call(fn: String): Formula =
      if !Functions(fn) then fail(s"no function $fn")
      expect('(')
      val args = List.newBuilder[Formula]
      args += argument()
      while peek == ',' do { i += 1; args += argument() }
      expect(')')
      Call(fn, args.result())

    // An argument is a range or an expression; a range starts like a cell.
    private def argument(): Formula =
      val start = i
      factor(range = true) match
        case r: Range if peek == ',' || peek == ')' => r
        case _ => i = start; expr()
