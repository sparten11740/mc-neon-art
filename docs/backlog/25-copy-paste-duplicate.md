# F25 Copy, paste and duplicate

Milestone: M3 · Status: done · Depends on: F05

## Why

Jan asked whether the usual keys work, Ctrl+A or Cmd+A, Ctrl+C and so on (2026-12-11): select all, undo and redo do;
copy, cut, paste and duplicate don't. Repeating a tube, moving tubes to another sign, or sending a design to a friend
means drawing it again.

## What the player gets

Settled by a panel (an interaction designer, a builder, a keyboard and narrator specialist, the engineer); the menu
ruled by Identity on 2026-12-11.

- **Copy, Ctrl+C** (Cmd on a Mac): the selected tubes go to the system's clipboard as one line, `neonart:1:` and the
  library's JSON of a design of the sign's size holding only them, deflated and in base64. It survives a restart,
  pastes into another sign's designer and travels in a message. Chat's 256 characters hold about one tube, so it
  isn't sharing by chat. Nothing selected: the clipboard is left alone.
- **Cut, Ctrl+X**: copy, then the tubes taken away, one undo step. Tubes stay where the clipboard can't be written.
- **Paste, Ctrl+V**: the tubes float over the board, lit, from where they were copied, measured from the lower left
  and held inside the grid. They move as far as the pointer moves over the board, staying put while it is off it, as
  on its way to Done, and with the arrows, a snap or a pixel with Shift.
  A click or Enter drops them; Escape, a right click or undo drops nothing, and Escape doesn't arm the designer's
  discard. Where they can't land, they show unlit and dashed, with the reason on the hint line in the Text tool's
  words, and a click does nothing. Only tubes already there count as clashes, not the clip's own.
- **Duplicate, Ctrl+D**: the selection floats from where it stands, as a paste does. The clipboard is untouched.
- **Mouse**: a right click on the board in Edit opens a menu: Cut, Copy, Paste, Duplicate and Delete, each naming its
  key, greyed where it would do nothing. A right click on a tube selects it first. The hint line says right click
  opens it. The Menu key and Shift+F10 open it at the selection, read alike by the narrator; the arrows and Enter pick
  from it, and any other key shuts it before it acts. While a paste floats, a right click only drops it. On a Mac a
  Ctrl+click is a right click and opens the menu; Cmd+click adds to the selection, and the hints say Cmd.
- A copy carries whole tubes: points, sharp or smooth, open or closed, color (an older one too), thickness, effect,
  delay and speed. It never carries size, backing or switching.
- Refused before it floats, with the hint saying why: a clip larger than the grid, past 64 tubes or 1,024 points, or
  text that holds no clip ("The clipboard holds no tubes").
- After a drop: Edit in hand, the pasted tubes selected, one undo step. Floating is no step.
- Drawing, a key finishes the tube as Enter would, then acts. Typing on the board, Ctrl+V types as much of the
  clipboard's first line as the typed line has room for, the hint saying what didn't fit; a clip types nothing. Done
  while a paste floats drops it where it fits, else says it isn't placed and saves without it on a second press, as
  unplaced text.
- Keys go by the letter on the player's layout. Hints name the modifier as the keyboard does: Ctrl, Strg in German,
  Cmd on a Mac (the edit hint said Ctrl+Klick before). Counts have singular and plural words. The narrator says each
  outcome once, not each move.

## Acceptance criteria

- [x] The clip: written and read back alike, found anywhere in the clipboard's text, anything else or over 64 KB
  (inflated too) reading as no clip, a clip past the limits or off its grid refused.
- [x] Copy, cut, paste, duplicate and the float in the editor, each drop or cut one undo step, the float none.
- [x] Keys, the right-click menu, hints and narration in the designer, English and German. Played on both nodes
  (copy-paste, 13 Dec 2026): each outcome narrated once, the menu's words and keys, and in German the copy's hint and
  narration and the menu, with the keys as a Mac names them (Cmd, ⌫): the plays run on a Mac. The edit tool's hints
  name the Delete key as the menu does, ⌫ on a Mac and Del or Entf elsewhere (14 Dec 2026), checked in German. Left
  for later: the narrator is handed the menu's ⌫, which a voice may read as nothing, where a word would do; and the
  English hint's key is checked only through the German one.
- [x] Played on 1.21.1-fabric and 26.3-neoforge: tubes copied, pasted into another sign of another size, moved and
  dropped; duplicated; cut; refused where they clash; screenshots of the float lit and refused.

## Tests

- Unit: `DesignClipsTest`, `EditorTest`, `GesturesTest`, `MenuTest`, `LangFilesTest`.
- Play: `copy-paste`.
