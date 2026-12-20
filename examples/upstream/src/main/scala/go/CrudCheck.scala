package go

import fltk.*
import harness.Find

/** Checks [[Crud]] from outside: selecting a name fills the inputs, Update,
  * Create, the surname filter and Delete change the list, and Update and
  * Delete are inactive with nothing selected.
  */
object CrudCheck extends harness.Example:
  def source = harness.Source.goFltk("examples/7GUIs/crud/main.go")
  def run(): Unit = _root_.go.Crud.main(Array.empty)

  override def selfTest(): Unit =
    val b = Find.all[HoldBrowser].head
    val List(prefixInput, nameInput, surnameInput) = Find.all[Input].filter(_.getClass == classOf[Input]): @unchecked
    val createBtn = Find.labelled[Button]("Create")
    val updateBtn = Find.labelled[Button]("Update")
    val deleteBtn = Find.labelled[Button]("Delete")
    def lines     = (1 to b.size).flatMap(b.text)
    def select(line: Int): Unit = { b.select(line); b.doCallback() }

    assert(lines == Seq("Emil, Hans", "Mustermann, Max", "Tisch, Roman"), lines.toString)
    assert(!updateBtn.active && !deleteBtn.active, "nothing selected yet")
    // select Mustermann: the inputs get its name
    select(2)
    assert(nameInput.value == "Mustermann" && surnameInput.value == "Max" && deleteBtn.active)
    // update it
    nameInput.value = "Musterfrau"
    updateBtn.doCallback()
    assert(lines(1) == "Musterfrau, Max", lines.toString)
    // the data changed too: selecting the line again fills the inputs from it
    nameInput.value = ""
    select(2)
    assert(nameInput.value == "Musterfrau", s"name '${nameInput.value}' after Update")
    // create one, filter by surname prefix
    nameInput.value = "Doe"; surnameInput.value = "John"
    createBtn.doCallback()
    assert(b.size == 4 && b.dataAs[Int](4).contains(4))
    prefixInput.value = "R"; prefixInput.doCallback()
    assert(lines == Seq("Tisch, Roman") && b.dataAs[Int](1).contains(3), lines.toString)
    // delete it
    select(1); deleteBtn.doCallback()
    assert(b.size == 0 && !deleteBtn.active)
    prefixInput.value = ""; prefixInput.doCallback()
    assert(lines == Seq("Emil, Hans", "Musterfrau, Max", "Doe, John") && b.dataCount == 3, lines.toString)
