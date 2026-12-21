package learn.sevenguis

import fltk.*
import harness.Find
import _root_.cells.{Cell, Formula, Sheet, Value, Cells => Program}

/** The 7GUIs Cells. The parser and the sheet are checked on their own; the
  * window through `edit` (what a double click calls) and the input field's
  * Enter, then by reading the texts the table draws.
  */
object Cells extends harness.Example:
  def source = harness.Source.tutorial("cells", "7GUIs task 7: Cells",
    harness.Ref("7GUIs: Cells", "https://eugenkiss.github.io/7guis/tasks/"))

  private var app: Program = null
  def run(): Unit =
    app = Program()
    app.window.show()
    App.run()

  private def c(name: String) = Cell(name(0) - 'A', name.drop(1).toInt)

  override def selfTest(): Unit =
    import Formula.*
    // The parser.
    val parsed = List(
      "" -> Empty, "  " -> Empty, "12" -> Number(12), "-1.5" -> Number(-1.5), "hi there" -> Text("hi there"),
      "=A1+2*(B3-1)" -> Op('+', Ref(c("A1")), Op('*', Number(2), Op('-', Ref(c("B3")), Number(1)))),
      "=1-2-3" -> Op('-', Op('-', Number(1), Number(2)), Number(3)),
      "=-a0" -> Neg(Ref(c("A0"))),
      "=sum(a0:b1, 3)" -> Call("SUM", List(Range(c("A0"), c("B1")), Number(3))),
    )
    for (in, want) <- parsed do
      val got = Formula.parse(in)
      assert(got == want, s"parse($in) = $got, want $want")
    for bad <- List("=A1+", "=FOO(A1)", "=A100", "=A1:B2", "=1.2.3", "=(1", "=1 2", "=", "=MAX(A0:A2+1)", "=1e3") do
      assert(Formula.parse(bad).isInstanceOf[Invalid], s"parse($bad) = ${Formula.parse(bad)}")
    assert(Formula.parse("=SUM(A0:B1)").refs == Set(c("A0"), c("A1"), c("B0"), c("B1")), "range refs")

    // The sheet.
    def sheet(cells: (String, String)*) = cells.foldLeft(Sheet())((s, kv) => s.set(c(kv._1), kv._2))
    def shows(s: Sheet, name: String) = s.value(c(name)).show
    var s = sheet("A0" -> "1", "A1" -> "2", "A2" -> "=A0+A1", "B0" -> "=A2*2", "B1" -> "=SUM(A0:A2)")
    assert(shows(s, "A2") == "3" && shows(s, "B0") == "6" && shows(s, "B1") == "6", s"values ${s.values}")
    assert(s.dependents(c("A0")) == Set(c("A2"), c("B0"), c("B1")), s"dependents ${s.dependents(c("A0"))}")
    s = s.set(c("A0"), "10") // propagates through A2 to B0
    assert(shows(s, "A2") == "12" && shows(s, "B0") == "24" && shows(s, "B1") == "24", s"after A0=10: ${s.values}")
    s = s.set(c("A1"), "")
    assert(shows(s, "A2") == "10" && s.value(c("A1")) == Value.Empty, s"after clearing A1: ${s.values}")
    // A cycle shows an error, and goes away when it's broken.
    s = s.set(c("C0"), "=C1+1").set(c("C1"), "=C0")
    assert(shows(s, "C0") == "#CYCLE" && shows(s, "C1") == "#CYCLE", s"cycle: ${s.values}")
    s = s.set(c("C1"), "5")
    assert(shows(s, "C0") == "6", s"cycle broken: ${s.values}")
    assert(shows(s.set(c("D0"), "=D0"), "D0") == "#CYCLE", "a cell reading itself")
    val misc = sheet("A0" -> "hi", "A1" -> "=A0+1", "A2" -> "=1/0", "A3" -> "=A2+1", "A4" -> "=1/3",
      "A5" -> "=0.1+0.2", "A6" -> "=AVG(B0:B5)", "A7" -> "=SUM(A0:A0)", "A8" -> "=x", "A9" -> "=A1:A2",
      "B9" -> "=AVG(1,2)", "C9" -> "=PROD(2,3,4)", "D9" -> "=MIN(4,C9)", "F9" -> "=Z99")
    val want = List("A1" -> "#VALUE", "A2" -> "#DIV/0", "A3" -> "#DIV/0", "A4" -> "0.3333333333", "A5" -> "0.3",
      "A6" -> "#VALUE", "A7" -> "0", "A8" -> "#ERROR", "A9" -> "#ERROR", "B9" -> "1.5", "C9" -> "24", "D9" -> "4",
      "F9" -> "")
    for (name, v) <- want do assert(shows(misc, name) == v, s"$name shows '${shows(misc, name)}', want '$v'")

    // The window: edit, Enter, the table shows the values.
    val input = app.input
    app.edit(c("A0"))
    assert(input.visible && input.value == "", "the input field didn't open")
    Find.enter(input, "5")
    app.edit(c("B0")); Find.enter(input, "=A0*2")
    assert(!input.visible && app.sheet.value(c("B0")) == Value.Number(10), s"B0 ${app.sheet.value(c("B0"))}")
    app.edit(c("A0"))
    assert(input.value == "5", s"the input field shows '${input.value}', not what was typed")
    Find.enter(input, "7")
    assert(app.sheet.value(c("B0")) == Value.Number(14), "B0 didn't follow A0")
    app.edit(c("A0")); input.value = "99"; app.cancel()
    assert(app.sheet.text(c("A0")) == "7" && !input.visible, "cancel stored the edit")
    app.edit(c("A1")); input.value = "=A0+B0"; app.commit() // a click on another cell
    val texts = Find.drawnTexts(app.table)
    assert(Seq("A", "F", "0", "7", "14", "21").forall(texts.contains), s"the table draws $texts")
