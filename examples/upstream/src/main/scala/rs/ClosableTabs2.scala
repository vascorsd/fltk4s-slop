// Ported from fltk-rs `fltk/examples/closable_tabs2.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/closable_tabs2.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/closable_tabs2.rs: home-made closable tabs (a Pack of
  * label+close buttons over a contents Group) driven by a channel.
  *
  * Deviations: closing a tab before the foreground one moves the foreground
  * index down with it (upstream leaves it pointing one past its tab, so
  * closing the front tab later shows nothing), and a closed tab is deleted
  * (upstream only removes it from its groups, so it is never freed).
  */
object ClosableTabs2 extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/closable_tabs2.rs")

  enum Message:
    case Foreground(idx: Int)
    case Delete(idx: Int)
    case InsertNew(idx: Int)

  private def createTabButton(label: String): Group =
    val grp = Group(0, 0, 150, 40)
    grp.align = Align.Left | Align.Inside
    val butHandle = Button(grp.x + 5, grp.y + 5, 110, 30, "")
    butHandle.align = Align.Left | Align.Inside
    butHandle.label = label
    val butClose = Button(grp.x + 120, grp.y + 10, 20, 20, "@1+")
    butHandle.box = BoxType.FlatBox
    butHandle.visibleFocus = false
    butClose.box = BoxType.FlatBox
    grp.end()
    grp.box = BoxType.UpFrame
    grp

  final class ClosableTab(x: Int, y: Int, w: Int, h: Int, snd: App.Sender[Message]):
    private var current: Option[Int] = None
    private val parentGrp = Group(x, y, w, h)
    val tabLabels = Pack(x + 5, y, w - 10, 40)
    tabLabels.spacing = 3
    tabLabels.packType = PackType.Horizontal
    tabLabels.end()
    val contents = Group(x, y + 40, w, h - 40)
    contents.box = BoxType.NoBox
    contents.end()
    parentGrp.end()

    def add(child: Group, label: String): Unit =
      child.resize(contents.x, contents.y, contents.w, contents.h)
      contents.add(child)
      val but = createTabButton(label)
      tabLabels.add(but)
      but.child(1).get.setCallback { _ =>
        snd.send(Message.Delete(contents.find(child)))
        App.redraw()
      }
      but.child(0).get.setCallback { _ =>
        snd.send(Message.Foreground(contents.find(child)))
        App.redraw()
      }

    def remove(idx: Int): Unit =
      // delete() also takes the widget out of its group. This runs from the
      // channel loop, not from a callback, so the deletion is immediate.
      contents.child(idx).foreach(_.delete())
      tabLabels.child(idx).foreach(_.delete())
      current match
        case Some(c) if c == idx =>
          if idx > 1 then setForeground(idx - 1)
          else if contents.childCount > 0 then setForeground(0)
        case Some(c) if c > idx => current = Some(c - 1) // same tab, one place down
        case _                  => ()

    def setForeground(fgIdx: Int): Unit =
      for idx <- 0 until contents.childCount do
        val lbl = tabLabels.child(idx).get
        if idx != fgIdx then
          contents.child(idx).get.hide()
          lbl.labelColor = Color.Inactive
          lbl.color = Color.Inactive
          lbl.box = BoxType.DownFrame
        else
          contents.child(idx).get.show()
          lbl.labelColor = Color.Selection
          lbl.color = Color.Selection
          lbl.box = BoxType.NoBox
        lbl.redraw()
        current = Some(fgIdx)

    def foreground: Option[Int] = current

  private def createTab(from: Int, to: Int): Group =
    val grp = Group(0, 0, 800, 600)
    for idx <- from until to do
      Button(idx * 10 + (idx - from) * 42, idx * 10 + (idx - from) * 42, 80, 40).withLabel(s"button $idx")
    grp.end()
    grp

  private var tabs: ClosableTab = null

  def run(): Unit =
    val win = Window().withSize(800, 600)
    val (s, r) = App.channel[Message]()
    tabs = ClosableTab(0, 0, 800, 600, s)
    win.end()
    win.show()
    tabs.add(createTab(1, 3), "tab 1")
    tabs.add(createTab(4, 7), "tab 2")
    tabs.add(createTab(8, 11), "tab 3")
    tabs.add(createTab(12, 15), "tab 4")
    tabs.add(createTab(16, 22), "tab 5")
    tabs.setForeground(2)
    while App.waitEvent() do
      r.recv().foreach {
        case Message.Foreground(idx) => tabs.setForeground(idx)
        case Message.Delete(idx)     => tabs.remove(idx)
        case Message.InsertNew(_)    => ()
      }

  private def labelGroup(i: Int) = tabs.tabLabels.child(i).get.asInstanceOf[Group]

  // Click "tab 5" (foreground), then the close button of "tab 3".
  override def selfTest(): Unit =
    assert(tabs.foreground == Some(2) && tabs.contents.child(2).get.visible)
    labelGroup(4).child(0).get.doCallback()
    labelGroup(2).child(1).get.doCallback()

  override def finalCheck(): Unit =
    assert(tabs.contents.childCount == 4 && tabs.tabLabels.childCount == 4, s"${tabs.contents.childCount} tabs")
    // The labels left are tabs 1, 2, 4 and 5; tab 5 (index 3 now) is still
    // the foreground (upstream would still say 4).
    assert(tabs.foreground == Some(3), s"foreground ${tabs.foreground}")
    val labels = (0 until 4).map(i => labelGroup(i).child(0).get.label)
    assert(labels == Seq("tab 1", "tab 2", "tab 4", "tab 5"), labels.toString)
    assert(tabs.contents.child(3).get.visible, "tab 5 contents hidden")
