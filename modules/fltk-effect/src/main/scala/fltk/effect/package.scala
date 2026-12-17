package fltk.effect

// One import for users: `import fltk.effect.*` brings the IO widgets plus the
// core value types they use.
export fltk.{EventInfo, Scheme}

// The opaque enums are aliased, not exported: through `export fltk.Align`,
// `Align.Inside | Align.Left` typed as Int (an export of an opaque type and
// its companion loses the companion's `|`), so it couldn't be passed back.
type Align           = fltk.Align
val Align: fltk.Align.type = fltk.Align
type BoxType         = fltk.BoxType
val BoxType: fltk.BoxType.type = fltk.BoxType
type CallbackTrigger = fltk.CallbackTrigger
val CallbackTrigger: fltk.CallbackTrigger.type = fltk.CallbackTrigger
type Color           = fltk.Color
val Color: fltk.Color.type = fltk.Color
type Event           = fltk.Event
val Event: fltk.Event.type = fltk.Event
type Font            = fltk.Font
val Font: fltk.Font.type = fltk.Font

// Names for the common widget types (all of them are `Widget[core type]`).
type Window = Widget[fltk.Window]
type Frame  = Widget[fltk.Frame]
type Button = Widget[fltk.Button]
type Input  = Widget[fltk.Input]
