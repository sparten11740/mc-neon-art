// The designer's resources (docs/backlog/05-designer.md): the words of its screen, and the palette's color names, each
// named after Palette's swatch in DesignerScreen's keys.

const COLORS = {
  warm_white: "Warm white", cool_white: "Cool white", red: "Red", orange: "Orange", amber: "Amber", yellow: "Yellow",
  lime: "Lime", green: "Green", mint: "Mint", ice_blue: "Ice blue", blue: "Blue", violet: "Violet", purple: "Purple",
  pink: "Pink", hot_pink: "Hot pink", uv: "UV",
};

// The ready shapes' names, each named after its Shape in DesignerScreen's keys.
const SHAPES = {
  rectangle: "Rectangle", rounded_rectangle: "Rounded rectangle", double_rectangle: "Double rectangle",
  circle: "Circle", oval: "Oval", hexagon: "Hexagon", diamond: "Diamond", octagon: "Octagon", banner: "Banner",
  speech_bubble: "Speech bubble", heart: "Heart", star: "Star", arrow: "Arrow", curved_arrow: "Curved arrow",
  u_turn_arrow: "U-turn arrow", chevron: "Chevron", lightning_bolt: "Lightning bolt", crescent_moon: "Crescent moon",
  sun: "Sun", music_note: "Music note", cocktail_glass: "Cocktail glass", coffee_cup: "Coffee cup",
  beer_mug: "Beer mug", pizza_slice: "Pizza slice", eye: "Eye", smiley: "Smiley", sparkle: "Sparkle", cross: "Cross",
  check: "Check mark", wave: "Wave", zigzag: "Zigzag", spiral: "Spiral", cloud: "Cloud", flame: "Flame", gem: "Gem",
  crown: "Crown", skull: "Skull", straight_line: "Straight line", arc: "Arc", corner_bracket: "Corner bracket",
  underline_swash: "Underline swash",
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
    [`${key}.effect.steady`]: "Effect: Steady",
    [`${key}.effect.flicker`]: "Effect: Flicker",
    [`${key}.effect.blink`]: "Effect: Blink",
    [`${key}.effect.pulse`]: "Effect: Pulse",
    [`${key}.effect.chase`]: "Effect: Chase",
    [`${key}.effect.write_on`]: "Effect: Write-on",
    [`${key}.switching.always_on`]: "Always on",
    [`${key}.switching.on_while_powered`]: "On while powered",
    [`${key}.switching.off_while_powered`]: "Off while powered",
    [`${key}.hex`]: "Hex color",
    [`${key}.done`]: "Done",
    [`${key}.cancel`]: "Cancel",
    [`${key}.hint.draw`]: "Click to lay points, Shift for every pixel; right click or Enter finishes, Esc drops",
    [`${key}.hint.edit`]: "Click a tube to select it, drag its points, double-click one to bend it; Delete removes",
    [`${key}.hint.shape`]: "Drag a box to place the shape, Shift keeps proportions; arrows point the way you drag",
    [`${key}.hint.text`]: "Type a line on the right, then click where its top left goes; Shift for every pixel",
    [`${key}.hint.discard`]: "Press Escape again to throw away your changes",
    [`${key}.shapes`]: "Shapes",
    [`${key}.text`]: "Text",
    [`${key}.text.hint`]: "Type a line",
    [`${key}.letters`]: "%s px",
    [`${key}.letters.smaller`]: "-",
    [`${key}.letters.larger`]: "+",
    [`${key}.hint.text.empty`]: "Nothing to set: type a line on the right, or make its letters larger",
    [`${key}.hint.text.off_grid`]: "The line reaches past the grid: click further in, or make its letters smaller",
    [`${key}.hint.text.past_limits`]: "No room for the line: a sign holds at most %s tubes and %s points",
    ...Object.fromEntries(Object.entries(COLORS).map(([name, words]) => [`${key}.color.${name}`, words])),
    ...Object.fromEntries(Object.entries(SHAPES).map(([name, words]) => [`${key}.shape.${name}`, words])),
  });
}
