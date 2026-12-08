// The designer's resources (docs/backlog/05-designer.md): the words of its screen, and the palette's color names, each
// named after Palette's swatch in DesignerScreen's keys.

const COLORS = {
  warm_white: "Warm white", cool_white: "Cool white", red: "Red", orange: "Orange", amber: "Amber", yellow: "Yellow",
  lime: "Lime", green: "Green", mint: "Mint", ice_blue: "Ice blue", blue: "Blue", violet: "Violet", purple: "Purple",
  pink: "Pink", hot_pink: "Hot pink", uv: "UV",
};

/** The designer's lang entries. */
export function designerResources(out) {
  const key = `${out.modId}.designer`;
  out.lang({
    [`${key}.title`]: "Neon Sign Designer",
    [`${key}.size`]: "%s × %s",
    [`${key}.undo`]: "Undo",
    [`${key}.redo`]: "Redo",
    [`${key}.clear`]: "Clear",
    [`${key}.draw`]: "Draw",
    [`${key}.edit`]: "Edit",
    [`${key}.thin`]: "Thin",
    [`${key}.regular`]: "Regular",
    [`${key}.bold`]: "Bold",
    [`${key}.board.on`]: "Board: on",
    [`${key}.board.off`]: "Board: off",
    [`${key}.hex`]: "Hex color",
    [`${key}.done`]: "Done",
    [`${key}.cancel`]: "Cancel",
    [`${key}.hint.draw`]: "Click to lay points, Shift for every pixel; right click or Enter finishes, Esc drops",
    [`${key}.hint.edit`]: "Click a tube to select it, drag its points, double-click one to bend it; Delete removes",
    [`${key}.hint.shape`]: "Drag a box to place the shape, Shift keeps its proportions; drag leftward to mirror it",
    ...Object.fromEntries(Object.entries(COLORS).map(([name, words]) => [`${key}.color.${name}`, words])),
  });
}
