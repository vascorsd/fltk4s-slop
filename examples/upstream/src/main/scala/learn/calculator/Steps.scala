package learn.calculator

import fltk.*
import harness.Find
import _root_.calculator.{step1, step2, step3, step4, step5, step6}

/** Helpers shared by the calculator steps' checks. */
private object Keys:
  def display: Frame = Find.all[Frame].head
  def key(k: Char): Button = Find.labelled[Button](k.toString)
  /** Clicks the keys, as the user would, and returns what the display shows. */
  def click(keys: String): String =
    keys.foreach(k => key(k).doCallback())
    display.label
  /** Model cases every step from 3 on must pass: input -> display. */
  val modelCases = List(
    "12+3=" -> "15", "7÷2=" -> "3.5", "0.1+0.2=" -> "0.3", "1÷3=" -> "0.3333333333333333",
    "5÷0=" -> "Error", "2+3×4=" -> "20", "8−10=" -> "-2", "9±" -> "-9", "9±±" -> "9", "±" -> "0",
    "1..5" -> "1.5", "C" -> "0", "3=" -> "3", "2+=" -> "2",
    "5+×2=" -> "10",  // a second operator replaces the first
    "5÷0=+2=" -> "2", // after Error, an operator starts over
  )

/** Calculator, step 1: a display and one key. */
object Step1 extends harness.Example:
  def source = harness.Source.tutorial("calculator/step1", "Calculator, step 1: a display and one key")
  def run(): Unit = step1.Calculator.main(Array.empty)

  override def selfTest(): Unit =
    assert(Keys.display.label == "0", s"display '${Keys.display.label}'")
    assert(Keys.click("77") == "77", s"display '${Keys.display.label}'")

/** Calculator, step 2: every key, placed by a Grid. */
object Step2 extends harness.Example:
  def source = harness.Source.tutorial("calculator/step2", "Calculator, step 2: every key, placed by a Grid")
  def run(): Unit = step2.Calculator.main(Array.empty)

  override def selfTest(): Unit =
    assert(Find.all[Button].map(_.label).sorted == step2.Calculator.rows.flatMap(_.distinct).map(_.toString).sorted,
      s"keys ${Find.all[Button].map(_.label)}")
    assert(Keys.click("120") == "120", s"display '${Keys.display.label}'")
    assert(Keys.click("C") == "0", s"display '${Keys.display.label}' after C")
    assert(Keys.click("+") == "0", "an operator did something before step 3")
    // "0" and "C" are two columns wide; the display spans all four
    val (zero, one) = (Keys.key('0'), Keys.key('1'))
    assert(zero.w > one.w * 2 && Keys.key('C').w == zero.w, s"0 is ${zero.w} wide, 1 is ${one.w}")
    assert(Keys.display.w > one.w * 4, s"display ${Keys.display.w} wide")

/** Calculator, step 3: the arithmetic in a plain model. */
object Step3 extends harness.Example:
  def source = harness.Source.tutorial("calculator/step3", "Calculator, step 3: the arithmetic in a plain model")
  def run(): Unit = step3.Calculator.main(Array.empty)

  override def selfTest(): Unit =
    for (in, want) <- Keys.modelCases do
      val got = in.foldLeft(step3.Calc())(_.press(_)).display
      assert(got == want, s"$in gave $got, want $want")
    assert(Keys.click("12+3=") == "15", s"display '${Keys.display.label}'")
    assert(Keys.click("÷0=") == "Error", s"display '${Keys.display.label}'")
    assert(Keys.click("C") == "0", s"display '${Keys.display.label}'")

/** Calculator, step 4: the keyboard (checked through its mapping: a check
  * can't type, cfltk has no way to set the event's key).
  */
object Step4 extends harness.Example:
  def source = harness.Source.tutorial("calculator/step4", "Calculator, step 4: the keyboard")
  def run(): Unit = step4.Calculator.main(Array.empty)

  override def selfTest(): Unit =
    val backspace = List("12⌫" -> "1", "1⌫" -> "0", "7±⌫" -> "0", "5+3⌫=" -> "5", "5+⌫" -> "5", "0.⌫" -> "0")
    for (in, want) <- Keys.modelCases ++ backspace do
      val got = in.foldLeft(step4.Calc())(_.press(_)).display
      assert(got == want, s"$in gave $got, want $want")
    import step4.Calculator.keyFor
    val mapped = List(
      keyFor(Key.Enter, "\r"), keyFor(Key.KPEnter, "\r"), keyFor(Key.Escape, "\u001b"), keyFor(Key.BackSpace, "\b"),
      keyFor(Key('7'), "7"), keyFor(Key('8'), "*"), keyFor(Key('/'), "/"), keyFor(Key('-'), "-"),
      keyFor(Key('='), "+"), keyFor(Key('.'), "."), keyFor(Key('a'), "a"), keyFor(Key(0xffe1), ""),
    )
    assert(mapped == List(Some('='), Some('='), Some('C'), Some('⌫'), Some('7'), Some('×'), Some('÷'), Some('−'),
      Some('+'), Some('.'), None, None), s"keyFor gave $mapped")
    assert(Keys.click("12+3=") == "15", s"display '${Keys.display.label}'")

/** Calculator, step 5: the keys grow with the window. */
object Step5 extends harness.Example:
  def source = harness.Source.tutorial("calculator/step5", "Calculator, step 5: resizing")
  def run(): Unit = step5.Calculator.main(Array.empty)

  override def selfTest(): Unit =
    val window = Find.all[Window].head
    val (w0, h0) = (Keys.key('7').w, Keys.key('7').h)
    window.resize(window.x, window.y, 360, 480)
    val (w1, h1) = (Keys.key('7').w, Keys.key('7').h)
    assert(w1 > w0 && h1 > h0, s"key 7 was ${w0}x$h0, is ${w1}x$h1 in a 360x480 window")
    assert(Keys.display.w > 300, s"display ${Keys.display.w} wide")
    window.resize(window.x, window.y, 240, 320)
    assert(Keys.click("12+3=") == "15", s"display '${Keys.display.label}'")

/** Calculator, step 6: a dark theme. */
object Step6 extends harness.Example:
  def source = harness.Source.tutorial("calculator/step6", "Calculator, step 6: a dark theme")
  def run(): Unit = step6.Calculator.main(Array.empty)

  override def selfTest(): Unit =
    import step6.Calculator.colorOf
    for k <- "7.+=C±" do
      val b = Keys.key(k)
      assert(b.box == BoxType.RFlatBox && b.color == colorOf(k), s"key $k: box ${b.box}, colour ${b.color}")
    assert(colorOf('7') != colorOf('+') && colorOf('+') != colorOf('C'), "kinds share a colour")
    assert(Keys.display.box == BoxType.FlatBox, s"display box ${Keys.display.box}")
    assert(Keys.click("12+3=") == "15", s"display '${Keys.display.label}'")
