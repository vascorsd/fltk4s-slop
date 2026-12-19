package learn.recipes

import fltk.*
import harness.Find
import _root_.recipes.Calc

/** A four-function calculator: a [[Grid]] of buttons over a display, each
  * button with a keyboard shortcut, and the arithmetic in a separate, plain
  * model (`Calc`) checked here on its own.
  */
object Calculator extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/Calculator.scala",
    "I want a basic calculator",
    harness.Ref("TkDocs: the classic first GUI exercises", "https://tkdocs.com/tutorial/"),
  )
  def run(): Unit = _root_.recipes.Calculator.main(Array.empty)

  override def selfTest(): Unit =
    def model(keys: String) = keys.foldLeft(Calc())(_.press(_)).display
    val cases = List("12+3=" -> "15", "7÷2=" -> "3.5", "0.1+0.2=" -> "0.3", "5÷0=" -> "Error",
                     "2+3×4=" -> "20", "9±" -> "-9", "50%" -> "0.5", "1..5" -> "1.5", "c" -> "0", "8-10=" -> "-2",
                     // ± right after an operator starts a negative number; % gives a finished number
                     "5+±3=" -> "2", "9±±" -> "9", "50%3" -> "3", "5+50%=" -> "5.5", "2×3=±" -> "-6", "±4" -> "-4",
                     // an operator after Error starts over; pressing two operators keeps the last
                     "5÷0=+2=" -> "2", "5+×2=" -> "10")
    for (in, want) <- cases do assert(model(in) == want, s"$in gave ${model(in)}, want $want")

    val display = Find.all[Frame].head
    def key(k: Char) = Find.labelled[Button](k match { case 'c' => "C"; case '-' => "−"; case o => o.toString })
    "12+3=".foreach(k => key(k).doCallback())
    assert(display.label == "15", s"display '${display.label}'")
    key('c').doCallback()
    assert(display.label == "0", s"display '${display.label}' after C")
    assert(Find.all[Button].size == 19, s"${Find.all[Button].size} keys")
    assert(display.w > key('c').w * 3, s"display ${display.w} wide")
    assert(key('×').shortcut == Shortcut('*'), "× is typed as *")
