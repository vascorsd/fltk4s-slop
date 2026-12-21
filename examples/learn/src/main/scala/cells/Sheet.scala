// The 7GUIs Cells, for the scala-native-fltk tutorial (docs/manual/tutorial-7guis.md).
// Written from the task's description (https://eugenkiss.github.io/7guis/tasks/). CC0-1.0: copy freely.

package cells

import java.math.MathContext

import scala.collection.mutable

/** What a cell shows. */
enum Value:
  case Empty
  case Number(n: Double)
  case Text(s: String)
  case Error(why: String)

  def show: String = this match
    case Empty     => ""
    case Number(n) =>
      if n.isNaN || n.isInfinite then "#NUM"
      else if n.isWhole && n.abs < 1e15 then n.toLong.toString
      else BigDecimal(n).round(MathContext(10)).bigDecimal.stripTrailingZeros.toString // 10 digits
    case Text(s)   => s
    case Error(w)  => w

/** The spreadsheet as plain data: what was typed in each cell, its parsed
  * formula and its value. `set` recomputes the changed cell and the cells that
  * depend on it, directly or not, and nothing else.
  */
final case class Sheet(
    texts: Map[Cell, String] = Map.empty,
    formulas: Map[Cell, Formula] = Map.empty,
    values: Map[Cell, Value] = Map.empty,
):
  def text(c: Cell): String   = texts.getOrElse(c, "")
  def value(c: Cell): Value   = values.getOrElse(c, Value.Empty)

  /** The cells whose formulas read `c`, and the cells that read those, and so on. */
  def dependents(c: Cell): Set[Cell] =
    val readers = formulas.toList.flatMap((cell, f) => f.refs.map(_ -> cell)).groupMap(_._1)(_._2)
    val found = mutable.Set.empty[Cell]
    def visit(x: Cell): Unit = for r <- readers.getOrElse(x, Nil) if found.add(r) do visit(r)
    visit(c)
    found.toSet

  /** Cell `c` now holds `text`. */
  def set(c: Cell, text: String): Sheet =
    val formula = Formula.parse(text)
    val next = Sheet(
      if text.isBlank then texts - c else texts.updated(c, text),
      if formula == Formula.Empty then formulas - c else formulas.updated(c, formula),
      values,
    )
    next.recompute(next.dependents(c) + c)

  private def recompute(stale: Set[Cell]): Sheet =
    val fresh = mutable.Map.empty[Cell, Value]
    // `path`: the cells being computed, to catch a cell that reads itself.
    def valueOf(c: Cell, path: Set[Cell]): Value =
      if !stale(c) then value(c)
      else if path(c) then Value.Error("#CYCLE")
      else fresh.getOrElseUpdate(c, eval(formulas.getOrElse(c, Formula.Empty), path + c))

    def eval(f: Formula, path: Set[Cell]): Value =
      def num(f: Formula): Either[Value, Double] = eval(f, path) match
        case Value.Number(n) => Right(n)
        case Value.Empty     => Right(0)
        case e: Value.Error  => Left(e)
        case Value.Text(_)   => Left(Value.Error("#VALUE"))
      f match
        case Formula.Empty      => Value.Empty
        case Formula.Number(n)  => Value.Number(n)
        case Formula.Text(s)    => Value.Text(s)
        case Formula.Invalid(_) => Value.Error("#ERROR")
        case Formula.Ref(c)     => valueOf(c, path)
        case Formula.Range(_, _) => Value.Error("#VALUE") // a range outside a function
        case Formula.Neg(e)     => num(e).fold(identity, n => Value.Number(-n))
        case Formula.Op(op, l, r) =>
          (for a <- num(l); b <- num(r) yield (a, b)).fold(identity, (a, b) => op match
            case '+' => Value.Number(a + b)
            case '-' => Value.Number(a - b)
            case '*' => Value.Number(a * b)
            case _   => if b == 0 then Value.Error("#DIV/0") else Value.Number(a / b))
        case Formula.Call(fn, args) =>
          // A range gives the numbers in it (empty cells and texts are left
          // out); any other argument gives its value.
          val values = args.flatMap {
            case r: Formula.Range => r.refs.toList.map(valueOf(_, path)).filter {
                case _: Value.Number | _: Value.Error => true
                case _                                => false
              }
            case a                => List(eval(a, path))
          }
          values.collectFirst { case e: Value.Error => e }.getOrElse {
            val ns = values.collect { case Value.Number(n) => n }
            fn match
              case "SUM"  => Value.Number(ns.sum)
              case "PROD" => Value.Number(ns.product)
              case _ if ns.isEmpty => Value.Error("#VALUE")
              case "AVG"  => Value.Number(ns.sum / ns.size)
              case "MIN"  => Value.Number(ns.min)
              case _      => Value.Number(ns.max)
          }

    val updated = stale.toList.map(c => c -> valueOf(c, Set.empty))
    copy(values = updated.foldLeft(values) {
      case (vs, (c, Value.Empty)) => vs - c
      case (vs, (c, v))           => vs.updated(c, v)
    })
