// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** Radio buttons (pick one size) and check boxes (any number of toppings),
  * with a line that sums up the order whenever one of them changes.
  */
object PizzaOrder:
  def main(args: Array[String]): Unit =
    val window = Window(360, 230, "Pizza")

    // Radio buttons turn each other off within their parent group, so each
    // set of radio buttons gets a group of its own.
    val sizeGroup = Group(20, 35, 150, 115, "Size")
    sizeGroup.box = BoxType.EngravedFrame
    val sizes = List("Small", "Medium", "Large").zipWithIndex.map { (s, i) =>
      RadioRoundButton(30, 40 + 35 * i, 130, 30, s)
    }
    sizeGroup.end()

    val toppingGroup = Group(190, 35, 150, 115, "Toppings")
    toppingGroup.box = BoxType.EngravedFrame
    val toppings = List("Cheese", "Mushrooms", "Olives").zipWithIndex.map { (t, i) =>
      CheckButton(200, 40 + 35 * i, 130, 30, t)
    }
    toppingGroup.end()

    val summary = Frame(20, 165, 320, 40)
    window.end()

    def update(): Unit =
      val size   = sizes.find(_.value).fold("")(_.label)
      val chosen = toppings.filter(_.value).map(_.label.toLowerCase) match
        case Nil       => "no toppings"
        case List(one) => one
        case more      => s"${more.init.mkString(", ")} and ${more.last}"
      summary.label = s"$size pizza with $chosen"

    for b <- sizes ++ toppings do b.setCallback(_ => update())
    sizes(1).value = true // Medium to start with
    update()

    window.show()
    App.run()
