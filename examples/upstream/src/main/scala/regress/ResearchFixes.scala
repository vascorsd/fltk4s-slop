package regress

import fltk.*

/** Fixes for items of docs/FINDINGS.md found by the research notes:
  *
  *  - 8.8: `show()` of a window inside `group.within { ... }` made FLTK forget
  *    the current group, so widgets created after it had no parent.
  *  - 8.10: deleting a group and then its child in one callback threw (and
  *    deleting both in FLTK would free the child twice).
  *  - 6.6: copying text within one buffer reached FLTK's overlapping memcpy.
  *  - 3.15: a SharedImage as a tree icon or window shape was `delete`d by
  *    cfltk while still in FLTK's image pool.
  *  - 5.5: changing a menu from its own item callback is refused.
  */
object ResearchFixes extends harness.Example:
  def source = harness.Source.regression(
    "show() inside within, delete parent then child, self-copy, shared icons, menu own-callback guard",
    harness.Ref("Fl_cocoa.mm: makeWindow sets the current group to none", harness.Project.Fltk.url("src/Fl_cocoa.mm")),
  )

  private var win: Window        = null
  private var doomed: Group      = null
  private var child: Button      = null
  private var deleter: Button    = null
  private var deleteError        = Option.empty[Throwable]
  private var menu: MenuButton   = null
  private var menuError          = Option.empty[Throwable]

  def run(): Unit =
    val other = Group.unparented(Window(400, 100, 120, 60, "other"))
    other.end()

    win = Window(320, 220, "research fixes")
    val g = Group(0, 0, 320, 100)
    val made = g.within {
      other.show() // the first show() of a window: FLTK sets the current group to none
      Button(10, 10, 80, 30, "after show")
    }
    g.end()
    assert(made.parent.contains(g), s"a widget made after show() inside within has parent ${made.parent}")
    other.hide(); other.delete()

    doomed = Group(0, 100, 160, 60)
    child = Button(10, 110, 80, 30, "child")
    doomed.end()
    deleter = Button(170, 110, 140, 30, "delete both")
    deleter.setCallback { _ =>
      try { doomed.delete(); child.delete() }
      catch case scala.util.control.NonFatal(t) => deleteError = Some(t)
    }

    menu = MenuButton(10, 170, 140, 30, "menu")
    menu.add("grow")(m =>
      try { m.add("more")(_ => ()); () }
      catch case t: IllegalStateException => menuError = Some(t)
    )
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    // 8.10
    deleter.doCallback()
    assert(deleteError.isEmpty, s"deleting a group and then its child threw $deleteError")
    assert(doomed.isDeleted && child.isDeleted, "handles still alive")

    // 6.6
    val buf = TextBuffer()
    buf.text = "abcdefgh"
    buf.copyFrom(buf, 0, 4, 2)
    assert(buf.text == "ababcdcdefgh", s"self-copy gave '${buf.text}'")
    buf.close()

    // 3.15: replace the icon twice; the shared image must still be usable after
    val shared = SharedImage.load(harness.Assets("img.png"))
    val tree   = Tree(0, 0, 10, 10)
    win.remove(tree)
    tree.setUserIcon(Some(shared))
    tree.setUserIcon(Some(shared))
    tree.setUserIcon(None)
    val shaped = Group.unparented(Window(0, 0, 50, 50))
    shaped.end()
    shaped.shape = Some(shared); shaped.shape = Some(shared) // the second one frees the first copy
    shaped.delete()
    assert(shared.w > 0 && shared.toRgbData.nonEmpty, "the shared image")
    tree.delete()
    shared.close()

    // 5.5
    menu.at(menu.findIndex("grow")).get.doCallback(menu)
    assert(menuError.isDefined, "a menu was changed from its own item callback")
    assert(menu.findIndex("more") < 0, "the item was added anyway")
    App.execute(() => menu.add("more")(_ => ())) // the right way: after the callback
    App.addTimeout(0.05)(_ => assert(menu.findIndex("more") >= 0, "added after the callback"))
