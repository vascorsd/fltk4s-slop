package regress

import fltk.*

/** Widget lifetime, after go-fltk's widget_deletion_test.go and the research
  * notes (A2, B2, B3, B5):
  *  - deleting a parent deletes its children; their handles report it and
  *    every registry entry goes away (no leaked closures)
  *  - using a deleted handle throws instead of touching freed memory
  *  - a widget deleting itself in its own callback (deferred delete)
  *  - handles are canonical: child(i), parent and callback arguments are `==`
  *  - widgets FLTK created (a Scroll's scrollbars) are wrapped as foreign:
  *    usable, but hooks are refused (cfltk would cast them to the wrong type)
  *  - timeouts: cancelled and finished ones are freed
  */
object WidgetLifecycle extends harness.Example:
  def source = harness.Source.regression(
    "widget lifetime: deletion, canonical handles, foreign widgets",
    harness.Ref("go-fltk widget_deletion_test.go", harness.Project.GoFltk.url("widget_deletion_test.go")),
    harness.Ref("go-fltk testGlobalMapsEmpty: every registry empty after teardown", harness.Project.GoFltk.url("widget_deletion_test.go#L24-L39")),
    harness.Ref("go-fltk onDelete unregisters every closure", harness.Project.GoFltk.url("widget.go#L102-L125")),
    harness.Ref("cfltk deletion callback: a single slot", harness.Project.Cfltk.url("include/cfltk/cfl_macros.h#L415-L420")),
    harness.Ref("cfltk deleter fires before the group's children are destroyed", harness.Project.Cfltk.url("include/cfltk/cfl_widget.hpp#L105-L109")),
    harness.Ref("cfltk X_delete: immediate, unchecked cast", harness.Project.Cfltk.url("include/cfltk/cfl_macros.h#L250-L252")),
    harness.Ref("cfltk from_derived_dyn_ptr, to spot foreign widgets", harness.Project.Cfltk.url("include/cfltk/cfl_widget.hpp#L50-L52")),
    harness.Ref("fltkhs #142: handle equality compares boxes", "https://github.com/deech/fltkhs/issues/142"),
    harness.Ref("our widget registry", "modules/fltk-core/src/main/scala/fltk/Widget.scala"),
  )

  private var win: Window = null
  private var baseline    = 0

  def run(): Unit =
    win = Window(320, 200, "widget lifecycle")
    win.end()
    win.show()
    App.run()

  private def expect(cond: Boolean, what: => String): Unit = if !cond then throw AssertionError(what)

  override def selfTest(): Unit =
    baseline = Widget.liveCount

    // 1. a subtree with callbacks everywhere, deleted through its root
    val g = Group(0, 0, 300, 150)
    val inner = Group(10, 10, 200, 100)
    val buttons = (0 until 20).map(i => Button(10 + i, 10, 20, 20, s"b$i"))
    inner.end()
    val loose = Button(250, 10, 40, 40, "x")
    g.end()
    win.add(g)
    buttons.foreach(_.setCallback(_ => ()))
    buttons.foreach(_.handle((_, _) => false))
    expect(Widget.liveCount == baseline + 23, s"live ${Widget.liveCount}, expected ${baseline + 23}")

    // canonical handles
    expect(g.child(0).contains(inner), "child(0) is not the same handle")
    expect(buttons(3).parent.contains(inner), "parent is not the same handle")
    var seen: Option[Button] = None
    loose.setCallback(b => seen = Some(b))
    loose.doCallback()
    expect(seen.exists(_ eq loose), "callback argument is not the original handle")

    g.delete()
    expect(g.isDeleted && inner.isDeleted && buttons.forall(_.isDeleted) && loose.isDeleted,
      "children of a deleted group still look alive")
    expect(Widget.liveCount == baseline, s"registry leaked: live ${Widget.liveCount}, baseline $baseline")
    expect(win.childCount == 0, "group still in window")

    // 2. use after delete throws
    val threw = try { buttons(0).label = "boom"; false } catch case _: WidgetDeletedException => true
    expect(threw, "setting a label on a deleted widget didn't throw")

    // 3. a button deleting itself from its own callback (deferred)
    win.begin()
    val self = Button(10, 160, 80, 30, "bye")
    win.end()
    self.setCallback(b => b.delete())
    self.doCallback()
    expect(self.isDeleted, "self-deleting button not marked deleted")
    expect(win.childCount == 0, "self-deleting button still in the window")

    // 4. foreign widgets: a Scroll's scrollbars
    win.begin()
    val sc = Scroll(0, 0, 100, 100)
    sc.end()
    win.end()
    val bars = sc.children.toList
    expect(bars.nonEmpty && bars.forall(b => !b.isDerived), s"scrollbars: $bars")
    val refused = try { bars.head.handle((_, _) => false); false } catch case _: UnsupportedOperationException => true
    expect(refused, "hooks on a foreign widget were not refused")
    sc.delete()
    expect(bars.forall(_.isDeleted), "foreign scrollbars of a deleted Scroll still look alive")

    // 5. timeouts
    val before = App.pendingTimeouts
    val ts = (1 to 50).map(i => App.addTimeout(100.0 + i)(_ => ()))
    expect(App.pendingTimeouts == before + 50, "timeouts not tracked")
    ts.foreach(_.cancel())
    expect(App.pendingTimeouts == before, s"cancelled timeouts leaked: ${App.pendingTimeouts - before}")
    App.addTimeout(0.01)(_ => fired += 1)
    App.repeat(0.01)(t => { repeats += 1; if repeats == 5 then t.cancel() })

  private var fired   = 0
  private var repeats = 0

  override def finalCheck(): Unit =
    expect(fired == 1, s"one-shot timeout fired $fired times")
    expect(repeats == 5, s"repeating timeout ran $repeats times")
    expect(App.pendingTimeouts == 0, s"timeouts still armed: ${App.pendingTimeouts}")
