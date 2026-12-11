// The colors and designs more than one family of plays hangs.

// A pink heart and a blue arrow, two blocks square each on a board, to light a wall in two colors. The arrow runs
// along the upper row alone, so its lower cells, the anchor among them, have no tube through them.
export const PINK = 0xFF2D95;
export const BLUE = 0x2D6BFF;
export const PINK_HEART = {
  width: 2, height: 2, backing: "board", tubes: [
    { points: [[16, 5], [5, 17, false], [10, 27, false], [16, 23], [22, 27, false], [27, 17, false]], closed: true,
      color: PINK },
  ],
};
export const BLUE_ARROW = {
  width: 2, height: 2, backing: "board", tubes: [
    { points: [[4, 24], [26, 24]], closed: false, color: BLUE },
    { points: [[20, 18], [27, 24], [20, 30]], closed: false, color: BLUE },
  ],
};

// Two pink signs two blocks across, to tell lights sharing a cell's light from one light standing in for it: four
// tubes in each cell, run so none merge (8 lights, each its share by length), and one tube in each (each whole).
export const PINK_EIGHT = {
  width: 2, height: 1, backing: "board", tubes: [
    [[2, 2], [13, 2]], [[3, 8], [12, 8]], [[4, 14], [11, 14]], [[1, 3], [1, 13]],
    [[19, 2], [30, 2]], [[20, 8], [29, 8]], [[21, 14], [28, 14]], [[31, 3], [31, 13]],
  ].map((points) => ({ points, closed: false, color: PINK })),
};
export const PINK_TWO = {
  width: 2, height: 1, backing: "board", tubes: [[[2, 8], [13, 8]], [[19, 8], [30, 8]]]
    .map((points) => ({ points, closed: false, color: PINK })),
};

// A pink arrow two blocks across with no board, pointing to its right, and the same on a board, so a free sign's back
// shows how it reads: on a board it points to the viewer's right from either side, two faces back to back; with none
// it is its tubes alone, pointing the other way from behind, as glass does.
export const PINK_ARROW = {
  width: 2, height: 1, backing: "none", tubes: [
    { points: [[4, 8], [26, 8]], closed: false, color: PINK },
    { points: [[19, 3], [27, 8], [19, 13]], closed: false, color: PINK },
  ],
};
export const PINK_ARROW_BOARD = { ...PINK_ARROW, backing: "board" };
