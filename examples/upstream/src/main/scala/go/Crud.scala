package go

import scala.collection.mutable.ArrayBuffer
import scala.scalanative.unsafe.Ptr

import fltk.*
import fltk.sys.{group as sysGroup, Fl_Flex}

/** go-fltk 7GUIs/crud/main.go: 7GUIs task 5, a CRUD list of names with a
  * surname-prefix filter. Each browser line carries the user id as data.
  *
  * The Flex API (`fixed`, `gap`) isn't in fltk-core yet: those two calls go
  * through `fltk.sys` directly.
  */
object Crud extends harness.Example:
  def source = "go-fltk/7GUIs/crud/main.go"

  val WidgetHeight  = 25
  val WidgetPadding = 5
  val WidgetWidth   = 80

  private def fx(f: Flex): Ptr[Fl_Flex] = f.raw.asInstanceOf[Ptr[Fl_Flex]]
  private def fixed(f: Flex, w: Widget, size: Int): Unit = sysGroup.Fl_Flex_set_size(fx(f), w.widgetPtr, size)
  private def setGap(f: Flex, gap: Int): Unit = sysGroup.Fl_Flex_set_pad(fx(f), gap)
  private def row(): Flex = Flex(0, 0, 0, 0).withType(FlexType.Row.code)
  private def label(s: String): Frame = Frame(0, 0, 0, 0, s).withAlign(Align.Inside | Align.Left)

  final case class User(id: Int, var name: String, var surname: String)

  final class DataBase:
    val userList = ArrayBuffer.empty[User]
    private var lastId = 0
    def createUser(name: String, surname: String): Int =
      lastId += 1
      userList += User(lastId, name, surname)
      lastId
    def findUser(id: Int): Option[User] = userList.find(_.id == id)
    def updateUser(id: Int, name: String, surname: String): Boolean = findUser(id) match
      case None => println(s"fail to update: user with ID($id) is not found"); false
      case Some(u) => u.name = name; u.surname = surname; true
    def deleteUser(id: Int): Boolean =
      // Like the original's `for index = range ... break`: falls back to the last one.
      val index = userList.indexWhere(_.id == id) match
        case -1 => userList.size - 1
        case i  => i
      if index < 0 then { println(s"fail to delete: user with ID($id) is not found"); false }
      else { userList.remove(index); true }
    def queryUsers(prefix: String): Seq[User] =
      if prefix.isEmpty then userList.toSeq else userList.filter(_.surname.startsWith(prefix)).toSeq

  final class CrudPanel(win: Window):
    var prefixInput: Input       = null
    var listBrowser: HoldBrowser = null
    var nameInput: Input         = null
    var surnameInput: Input      = null
    var createBtn: Button        = null
    var updateBtn: Button        = null
    var deleteBtn: Button        = null

    win.begin()
    private val col = Flex(WidgetPadding, WidgetPadding, win.w - WidgetPadding * 2, win.h - WidgetPadding * 2)
    setGap(col, WidgetPadding)

    locally {
      val r = row()
      fixed(col, r, WidgetHeight)
      label("Filter prefix:")
      prefixInput = Input(0, 0, 0, 0)
      Frame(0, 0, 0, 0) // invisible
      Frame(0, 0, 0, 0) // invisible
      r.end()
    }

    locally {
      val r = row()
      setGap(r, WidgetPadding)
      listBrowser = HoldBrowser(0, 0, 0, 0)
      locally {
        val c = Flex(0, 0, 0, 0)
        locally {
          val r = row()
          fixed(c, r, WidgetHeight)
          label("Name:")
          nameInput = Input(0, 0, 0, 0)
          r.end()
        }
        locally {
          val r = row()
          fixed(c, r, WidgetHeight)
          label("Surname:")
          surnameInput = Input(0, 0, 0, 0)
          r.end()
        }
        c.end()
      }
      r.end()
    }

    locally {
      val r = row()
      fixed(col, r, WidgetHeight)
      setGap(r, WidgetPadding)
      createBtn = Button(0, 0, 0, 0, "Create")
      updateBtn = Button(0, 0, 0, 0, "Update")
      deleteBtn = Button(0, 0, 0, 0, "Delete")
      Frame(0, 0, 0, 0) // invisible
      r.end()
    }

    col.end()
    win.resizable(col)

    def bind(db: DataBase): Unit =
      prefixInput.when = CallbackTrigger.Changed
      prefixInput.setCallback(_ => reflushList(db))

      createBtn.setCallback { _ =>
        if nameInput.value != "" && surnameInput.value != "" then
          db.createUser(nameInput.value, surnameInput.value)
          reflushList(db)
      }
      updateBtn.setCallback { _ =>
        listBrowser.dataAs[Int](listBrowser.value).foreach { id =>
          if db.updateUser(id, nameInput.value, surnameInput.value) then reflushList(db)
        }
      }
      deleteBtn.setCallback { _ =>
        listBrowser.dataAs[Int](listBrowser.value).foreach { id =>
          if db.deleteUser(id) then reflushList(db)
        }
      }
      listBrowser.when = CallbackTrigger.Changed
      listBrowser.setCallback(_ => update(db))
      reflushList(db)

    def reflushList(db: DataBase): Unit =
      val users = db.queryUsers(prefixInput.value)
      listBrowser.clear()
      users.foreach(u => listBrowser.addWithData(s"${u.name}, ${u.surname}", u.id))
      update(db)

    def update(db: DataBase): Unit =
      if listBrowser.value == 0 then
        deleteBtn.deactivate()
        updateBtn.deactivate()
      else
        deleteBtn.activate()
        updateBtn.activate()
        listBrowser.dataAs[Int](listBrowser.value).flatMap(db.findUser).foreach { u =>
          nameInput.value = u.name
          surnameInput.value = u.surname
        }

  private var db: DataBase  = null
  private var p: CrudPanel  = null

  def run(): Unit =
    db = DataBase()
    db.createUser("Emil", "Hans")
    db.createUser("Mustermann", "Max")
    db.createUser("Tisch", "Roman")

    App.setScheme(Scheme.Gtk)
    val win = Window(WidgetWidth * 4 + WidgetPadding * 3, WidgetHeight * 6 + WidgetPadding * 4, "")
    win.label = "CURD"

    p = CrudPanel(win)
    p.bind(db)

    win.end()
    win.show()
    App.run()

  private def lines = (1 to p.listBrowser.size).flatMap(p.listBrowser.text)

  override def selfTest(): Unit =
    val b = p.listBrowser
    assert(lines == Seq("Emil, Hans", "Mustermann, Max", "Tisch, Roman"), lines.toString)
    assert(!p.updateBtn.active && !p.deleteBtn.active, "nothing selected yet")
    // select Mustermann: the inputs get its name
    b.select(2); b.doCallback()
    assert(p.nameInput.value == "Mustermann" && p.surnameInput.value == "Max" && p.deleteBtn.active)
    // update it
    p.nameInput.value = "Musterfrau"
    p.updateBtn.doCallback()
    assert(lines(1) == "Musterfrau, Max" && db.findUser(2).exists(_.name == "Musterfrau"), lines.toString)
    // create one, filter by surname prefix
    p.nameInput.value = "Doe"; p.surnameInput.value = "John"
    p.createBtn.doCallback()
    assert(b.size == 4 && b.dataAs[Int](4).contains(4))
    p.prefixInput.value = "R"; p.prefixInput.doCallback()
    assert(lines == Seq("Tisch, Roman") && b.dataAs[Int](1).contains(3), lines.toString)
    // delete it
    b.select(1); b.doCallback(); p.deleteBtn.doCallback()
    assert(b.size == 0 && db.findUser(3).isEmpty && !p.deleteBtn.active)
    p.prefixInput.value = ""; p.prefixInput.doCallback()
    assert(lines == Seq("Emil, Hans", "Musterfrau, Max", "Doe, John") && b.dataCount == 3, lines.toString)
