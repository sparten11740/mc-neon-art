// A framed star, as the mod once came with, and a player hanging it on a stone wall.

import { must } from "../blockpilot.mjs";
import { signOf } from "./items.mjs";

/** A five-pointed star's corners round a middle. */
function star(x, y, outer, inner) {
  return Array.from({ length: 10 }, (_, corner) => {
    const angle = Math.PI / 2 + corner * Math.PI / 5;
    const radius = corner % 2 === 0 ? outer : inner;
    return [Math.round(x + radius * Math.cos(angle)), Math.round(y + radius * Math.sin(angle))];
  });
}

// A framed star, as the mod once came with: three blocks across and two up, on a board, every block of it lit.
export const FRAMED_STAR = {
  width: 3, height: 2, backing: "board", tubes: [
    { points: [[2, 2], [46, 2], [46, 30], [2, 30]], closed: true, color: 0xFFD8A8 },
    { points: star(24, 16, 12, 5), closed: true, color: 0xFFE14D },
  ],
};

/**
 * A stone wall across a row north of the player, nine blocks wide and four high, and a player in a game mode with a
 * framed star in hand, standing three blocks south of it, facing it: in the overworld, or in the dimension named.
 */
export function faceWallWithFramedStar(node, x, y, row, mode, dimension = "minecraft:overworld") {
  const there = `server execute in ${dimension} run`;
  must(node, `${there} fill ${x - 4} ${y} ${row} ${x + 4} ${y + 3} ${row} minecraft:stone; server gamemode ${mode} @p; `
    + `server give @p ${signOf(node, FRAMED_STAR)} 1; wait 5t; select 0; `
    + `${there} tp @p ${x + 0.5} ${y} ${row + 3.5} 180 0; `
    + "wait 5t");
}

/**
 * The framed star in hand used on the middle of the wall faceWallWithFramedStar built. The sign faces south and runs
 * east (to the player's right) and up from its anchor, one block west of the block clicked; its cells, anchor first.
 */
export function useFramedStar(node, x, y, row) {
  must(node, `use ${x},${y + 1},${row}; wait 5t`);
  return framedStarCells(x, y, row);
}

/** The cells of a framed star used on the wall block at x y+1 row, as useFramedStar hangs it, anchor first. */
export function framedStarCells(x, y, row) {
  return [0, 1].flatMap((up) => [0, 1, 2].map((across) => ({ at: `${x - 1 + across},${y + 1 + up},${row + 1}`,
    col: String(across), row: String(up) })));
}

/**
 * A framed star hung on a wall by a player in a game mode, standing three blocks south of it, in the overworld or in
 * the dimension named; its cells.
 */
export function hangFramedStar(node, x, y, row, mode, dimension) {
  faceWallWithFramedStar(node, x, y, row, mode, dimension);
  return useFramedStar(node, x, y, row);
}
