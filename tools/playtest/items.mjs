// The plays' signs as items, named, given and counted in each version's terms: from 1.20.5 an item's data is
// components and the game counts the items in slots; 1.20.1 has a tag, and counts by what `clear` would take.

import { send } from "../blockpilot.mjs";
import { nodeProperties, treeProperties } from "../nodes.mjs";

export const MOD_ID = treeProperties().mod_id;
export const SIGN = `${MOD_ID}:neon_sign`;

/** A point of a tube as the design's codec packs it: x, then y and whether the point is sharp above it. */
const packed = ([x, y, sharp = true]) => x | (y << 8) | ((sharp ? 1 : 0) << 16);

/** Whether a node's version is 1.20.1, whose items have a tag. */
const tagged = (node) => nodeProperties(node).minecraft_version === "1.20.1";

/**
 * A sign carrying a design, as a node's commands name the item: the design written out as its component or tag, each
 * tube's points a list of ints, as the `[I;` of an int array would end a Blockpilot command at its `;`.
 */
export function signOf(node, design) {
  return signCarrying(node, written(design));
}

/** A sign carrying a design written out already, as Neon Art's Blockpilot commands report one. */
export function signCarrying(node, design) {
  return tagged(node) ? `${SIGN}{"${MOD_ID}:design":${design}}` : `${SIGN}[${MOD_ID}:design=${design}]`;
}

/**
 * The tag of signs carrying a design, for 1.20.1 to match: its size and its tubes' colors, as the game matches no list
 * of ints against the int array the mod saves a tube's points as, nor a field left out at its default.
 */
function tagOf({ width, height, tubes }) {
  return `{"${MOD_ID}:design":{width:${width},height:${height},tubes:[${tubes.map(({ color }) => `{color:${color}}`)
    .join(",")}]}}`;
}

function written({ width, height, backing, switching, hours, tubes }) {
  const tube = ({ points, closed, color, effect, thickness, delay, speed }) => `{points:[${points.map(packed)
    .join(",")}],closed:${closed},color:${color}${effect ? `,effect:"${effect}"` : ""}`
    + `${thickness ? `,thickness:"${thickness}"` : ""}${delay ? `,delay:${delay}` : ""}`
    + `${speed ? `,speed:"${speed}"` : ""}}`;
  return `{width:${width},height:${height},backing:"${backing}",${switching ? `switching:"${switching}",` : ""}`
    + `${hours ? `lit_hours:{from:${hours[0]},to:${hours[1]}},` : ""}tubes:[${tubes.map(tube).join(",")}]}`;
}

/** How many signs carrying a design the player holds in these slots; on 1.20.1, in any slot. */
export function signsIn(node, slots, design) {
  return itemsIn(node, slots, tagged(node) ? `${SIGN}${tagOf(design)}` : signOf(node, design));
}

/** How many items matching an item predicate the player holds in these slots; on 1.20.1, in any slot. */
export function itemsIn(node, slots, item) {
  return counted(node, tagged(node) ? `clear @p ${item} 0` : `execute if items entity @p ${slots} ${item}`);
}

/** How many blank signs the player holds, carrying no design. */
export function blankSigns(node) {
  return tagged(node)
    ? counted(node, `clear @p ${SIGN} 0`) - counted(node, `clear @p ${SIGN}{"${MOD_ID}:design":{}} 0`)
    : itemsIn(node, "container.*", `${SIGN}[!${MOD_ID}:design]`);
}

/** How many signs lie as items within four blocks of a place, carrying a design or whatever they carry. */
export function signsLyingBy(node, [x, y, z], design) {
  const near = `type=minecraft:item,x=${x},y=${y},z=${z},distance=..4`;
  if (!tagged(node)) {
    return counted(node, `execute if items entity @e[${near}] contents ${design ? signOf(node, design) : SIGN}`);
  }
  const tag = design ? `,tag:${tagOf(design)}` : "";
  return counted(node, `execute if entity @e[${near},nbt={Item:{id:"${SIGN}"${tag}}}]`);
}

// What a command that counts says, or none where it fails, as it does on none.
function counted(node, command) {
  const [reply] = send(node, `?server ${command}`);
  return reply.ok ? reply.result : 0;
}
