#!/usr/bin/env node
// Plays Neon Art in its dev client through Blockpilot (github.com/sparten11740/mc-blockpilot), a client mod that lets
// a script drive the game with real keys and clicks and read back what happened, and says what held.
//
//   node tools/playtest.mjs [--node <node> | --nodes all] [--smoke] [--keep] [--blockpilot-jar <jar>]
//     [--mods <Modrinth project>:<version> or <jar>,...] [--list] [check...]
//   node tools/playtest.mjs --costs <costs.json> <costs.json>...
//
// --node names the node to play (default the checked-in 1.21.1-neoforge); --nodes all plays every node Blockpilot has a
// jar for, one after another. --smoke plays only the smoke checks, which say a node starts and the mod works at all;
// naming checks plays only those. With no dev client of the node running, one is started (./gradlew
// :neonart:<node>:runClient with Blockpilot's release, or with the jar --blockpilot-jar names, to try one built
// locally), with the mods --mods names beside Neon Art, from Modrinth (Sodium and Iris for a look under shaders, say)
// or as jars built locally (Luminel's for the node, say, {node} in a jar's path standing for the node's name, so one
// --mods serves --nodes all), and closed again at the end, unless --keep. A check that needs a mod plays only where
// --mods brings it, and one that reads what is drawn without a mod only where it does not. The checks play
// in a fresh flat world, made for them and deleted again once every check held; a failed run leaves it to be looked at.
// The exit code is 0 when every check held, 1 when one failed, and 2 when a game could not be started or reached.
//
// A check that measures what a scene costs the frames (sceneCost, as wall-cost does) keeps its readings, with the
// tree's commit, as build/playtest/<node>/<scene>.json, and each round as build/playtest/<node>/rounds/<scene>-<time>
// .json. --costs sets such files side by side, the first as the base, each reading's change from it in percent: the
// same scene played on two builds, say, from two worktrees, for a change's cost; or on one, twice, for how far
// readings wander alone. Given 3 rounds or more of each build, it judges each reading by its median: a change holds
// where neither build's rounds lie more than 5% apart, or where every round of one lies past every round of the other
// by more than either's spread ("rounds apart"); it is inconclusive otherwise.
import { spawn, spawnSync } from "node:child_process";
import { copyFileSync, existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { basename, dirname, join, resolve } from "node:path";
import { inflateSync } from "node:zlib";
import { createHash } from "node:crypto";
import { answers, GameGone, launcher, must, mustAll, REPLY_SECONDS, send, USE_DELAY } from "./blockpilot.mjs";
import {
  checkedIn, LOADED_ON, LOADER_NAMES, loaderOf, nodeDir, nodeProperties, nodes, ROOT, treeProperties,
} from "./nodes.mjs";

// The Blockpilot release the dev clients run, from its GitHub releases (see neonart/blockpilot.gradle.kts).
const BLOCKPILOT_VERSION = "1.8.0";
// The test world the checks play in, made afresh for each run.
const WORLD = "neonart-test";
// How long a client may take to start, and a world to be made or left, in seconds.
const START_SECONDS = 600;
const WORLD_SECONDS = 120;

const failures = [];

/** Records a check's outcome and prints it, with what was seen. */
function expect(held, what, seen = "") {
  console.log(`  ${held ? "ok  " : "FAIL"} ${what}${seen ? `: ${seen}` : ""}`);
  if (!held) {
    failures.push(what);
  }
}

/** The nodes Blockpilot has a jar for: those marked `blockpilot=true` in their gradle.properties. */
function blockpilotNodes() {
  return nodes().filter((node) => nodeProperties(node).blockpilot === "true");
}

/**
 * Whether a child process still runs. This script blocks Node's event loop, so a child that has exited is never reaped:
 * it stays a zombie, which still answers a signal, and only ps tells the two apart.
 */
function alive(pid) {
  const { stdout } = spawnSync("ps", ["-o", "stat=", "-p", String(pid)], { encoding: "utf8" });
  return stdout === null || (stdout.trim() !== "" && !stdout.trim().startsWith("Z"));
}

/**
 * Marks the game's tutorial done in a node's dev client options, keeping the rest, so its hints ("Move with W, A, S and
 * D") cover no corner of a screenshot. The game reads the options when it starts.
 */
function tutorialDone(node) {
  const file = join(nodeDir(node), "run", "options.txt");
  const lines = existsSync(file) ? readFileSync(file, "utf8").split("\n").filter((line) => line
    && !line.startsWith("tutorialStep:")) : [];
  mkdirSync(dirname(file), { recursive: true });
  writeFileSync(file, [...lines, "tutorialStep:none", ""].join("\n"));
}

/**
 * Starts a node's dev client with Blockpilot and whatever else the client's Gradle properties ask for, unless one
 * answers; whether it did.
 */
function reachGame(node, clientProperties) {
  if (answers(node)) {
    return false;
  }
  console.log(`  starting ${node}'s dev client`);
  tutorialDone(node);
  if (process.platform === "darwin") {
    // With the display asleep a window cannot open, so keep it awake while the client runs.
    spawn("caffeinate", ["-u", "-t", "3600"], { detached: true, stdio: "ignore" }).unref();
  }
  const gradle = spawn("./gradlew", [`:neonart:${node}:runClient`, ...clientProperties, "--console=plain"],
    { cwd: ROOT, detached: true, stdio: "ignore" });
  gradle.unref();
  const deadline = Date.now() + START_SECONDS * 1000;
  while (Date.now() < deadline) {
    spawnSync("sleep", ["5"]);
    if (!alive(gradle.pid)) {
      throw new GameGone(`${node}'s dev client closed as it started: `
        + `run ./gradlew :neonart:${node}:runClient to see why`);
    }
    const ready = existsSync(launcher(node))
      && spawnSync(launcher(node), ["--json", "--wait-ready", "5", "status"], { encoding: "utf8" }).status === 0;
    if (ready) {
      return true;
    }
  }
  throw new GameGone(`${node}'s dev client did not come up within ${START_SECONDS} s`);
}

// The game rules the test world is made with, by the names 1.21.11 gave them, which Blockpilot maps to the old ones on
// older versions: the day and the weather stand still, no animal spawns, none grazes, and nothing grows by random
// ticks, so the world changes only where a check changes it. The animals a flat world is made with are taken away once
// it is, so none wanders through a check's scene: killed, then what they dropped.
const WORLD_RULES = "rule:advance_time=false rule:advance_weather=false rule:spawn_mobs=false rule:mob_griefing=false"
  + " rule:random_tick_speed=0";

/**
 * A fresh flat world, the player standing in it, with the chunks in view arrived and drawn, so the first check finds
 * the ground where it clicks; a world already open is saved and left first. Where the player stands in it: where every
 * check starts.
 */
function freshWorld(node) {
  send(node, "?leave", WORLD_SECONDS);
  send(node, `?delete world ${WORLD}`);
  must(node, `create world ${WORLD} flat peaceful ${WORLD_RULES}`, WORLD_SECONDS);
  const { pos } = must(node, `wait 40t; settle timeout=${WORLD_SECONDS}s; status`, WORLD_SECONDS + REPLY_SECONDS);
  send(node, "?server kill @e[type=!minecraft:player]; wait 2t; ?server kill @e[type=!minecraft:player]");
  return pos;
}

/**
 * Puts the player back where every check starts, whatever the check before left: on the spot they joined the world on,
 * standing on the ground in creative mode, not flying, with nothing in their inventory, the camera their own, the
 * game's ticks running, the clock at noon and the HUD hidden, so what a check reads is never covered by the chat, the
 * crosshair or the hand. A check that stops halfway leaves the clock where it set it, and from 26.3 on setting the
 * clock to the time it is at already fails.
 */
function backToStart(node, [x, y, z]) {
  send(node, "?server clear @p; ?fly off; ?camera reset; ?server tick unfreeze; ?server time set noon");
  must(node, `option hud off; server gamemode creative @p; server tp @p ${x} ${y} ${z} 0 0; wait 5t`);
}

/** Leaves the test world, and deletes it when every check on the node held. */
function leaveWorld(node, held) {
  send(node, "?leave", WORLD_SECONDS);
  if (held) {
    send(node, `?delete world ${WORLD}`);
  }
}

/** Plays a check from where every check starts: one that throws has failed, but the others still play. */
function runCheck(name, node, start) {
  try {
    backToStart(node, start);
    CHECKS[name].run(node);
  } catch (error) {
    if (error instanceof GameGone) {
      throw error;
    }
    expect(false, `${name} could not finish`, error.message);
  }
}

/** Quits a node's client, which saves the world and waits for the game to exit. */
function closeGame(node) {
  try {
    send(node, "quit");
  } catch (error) {
    if (!(error instanceof GameGone)) {
      throw error;
    }
  }
}

// --- Checks ----------------------------------------------------------------------------------------------------------

// The game starts with Neon Art in it: its log says Neon Art loaded on the node's own loader.
function checkLoads(node) {
  const log = join(nodeDir(node), "run", "logs", "latest.log");
  const loader = LOADER_NAMES[loaderOf(node)];
  const lines = existsSync(log) ? readFileSync(log, "utf8").split("\n") : [];
  const line = lines.find((entry) => entry.includes(LOADED_ON));
  expect(Boolean(line) && line.includes(`${LOADED_ON} ${loader}`),
    "the game starts with Neon Art loaded on its loader",
    line ? line.slice(line.indexOf(LOADED_ON)) : "no line in the log");
}

// A world can be made and played: the player stands in it, alive.
function checkInWorld(node) {
  const status = must(node, "status");
  expect(Array.isArray(status.pos) && status.hp > 0, "a fresh world is joined, the player standing in it",
    status.pos ? status.pos.join(", ") : "");
}

// --- The sign --------------------------------------------------------------------------------------------------------

const MOD_ID = treeProperties().mod_id;
const SIGN = `${MOD_ID}:neon_sign`;
// Where a run keeps the checks' screenshots, a folder for each node, each named for its check, until the next run.
const SHOTS = join(ROOT, "build", "playtest");
const shotsKept = [];

/** Keeps the frame the game draws next as a check's screenshot, build/playtest/<node>/<name>.png. */
function screenshot(node, name) {
  keepShot(node, name, must(node, "wait 5t; screenshot 1280").file);
}

/** Keeps a screenshot Blockpilot took as build/playtest/<node>/<name>.png; where it is kept. */
function keepShot(node, name, file) {
  const kept = join(SHOTS, node, `${name}.png`);
  mkdirSync(dirname(kept), { recursive: true });
  copyFileSync(file, kept);
  shotsKept.push(kept);
  return kept;
}

/**
 * A PNG as the game's screenshots are written, 8 bits a channel, RGB or RGBA, not interlaced: its size, and its
 * pixels' colors as 0xRRGGBB by x and y from the top left, for checks that measure what a frame shows.
 */
function readPng(file) {
  const bytes = readFileSync(file);
  const chunks = [];
  let header;
  for (let at = 8; at < bytes.length; at += 12 + bytes.readUInt32BE(at)) {
    const type = bytes.toString("latin1", at + 4, at + 8);
    const data = bytes.subarray(at + 8, at + 8 + bytes.readUInt32BE(at));
    header = type === "IHDR" ? data : header;
    chunks.push(...(type === "IDAT" ? [data] : []));
  }
  const [width, height] = [header.readUInt32BE(0), header.readUInt32BE(4)];
  const channels = { 2: 3, 6: 4 }[header[9]];
  if (header[8] !== 8 || !channels || header[12] !== 0) {
    throw new Error(`${file} is not an 8 bit RGB or RGBA PNG without interlacing`);
  }
  const raw = inflateSync(Buffer.concat(chunks));
  const stride = width * channels;
  const pixels = Buffer.alloc(height * stride);
  for (let y = 0; y < height; y++) {
    unfilterRow(raw, y, stride, channels, pixels);
  }
  const rgb = (x, y) => pixels.readUIntBE(y * stride + x * channels, 3);
  return { width, height, rgb };
}

// A PNG's row undone from its filter into the pixels, by the row above it, already undone.
function unfilterRow(raw, y, stride, channels, pixels) {
  const filter = raw[y * (stride + 1)];
  for (let i = 0; i < stride; i++) {
    const left = i >= channels ? pixels[y * stride + i - channels] : 0;
    const up = y > 0 ? pixels[(y - 1) * stride + i] : 0;
    const corner = y > 0 && i >= channels ? pixels[(y - 1) * stride + i - channels] : 0;
    pixels[y * stride + i] = (raw[y * (stride + 1) + 1 + i] + predicted(filter, left, up, corner)) & 0xff;
  }
}

// What a PNG filter predicts a byte from the byte left of it, the one above and the one above that left.
function predicted(filter, left, up, corner) {
  const guess = left + up - corner;
  const nearest = [left, up, corner].reduce((best, each) => (Math.abs(guess - each) < Math.abs(guess - best) ? each
    : best));
  return [0, left, up, (left + up) >> 1, nearest][filter];
}

/** A point of a tube as the design's codec packs it: x, then y and whether the point is sharp above it. */
const packed = ([x, y, sharp = true]) => x | (y << 8) | ((sharp ? 1 : 0) << 16);

/** A five-pointed star's corners round a middle. */
function star(x, y, outer, inner) {
  return Array.from({ length: 10 }, (_, corner) => {
    const angle = Math.PI / 2 + corner * Math.PI / 5;
    const radius = corner % 2 === 0 ? outer : inner;
    return [Math.round(x + radius * Math.cos(angle)), Math.round(y + radius * Math.sin(angle))];
  });
}

// A framed star, as the mod once came with: three blocks across and two up, on a board, every block of it lit.
const FRAMED_STAR = {
  width: 3, height: 2, backing: "board", tubes: [
    { points: [[2, 2], [46, 2], [46, 30], [2, 30]], closed: true, color: 0xFFD8A8 },
    { points: star(24, 16, 12, 5), closed: true, color: 0xFFE14D },
  ],
};

// A pink heart and a blue arrow, two blocks square each on a board, to light a wall in two colors. The arrow runs
// along the upper row alone, so its lower cells, the anchor among them, have no tube through them.
const PINK = 0xFF2D95;
const BLUE = 0x2D6BFF;
// How far a white surface lit by a sign must lean to its color, 0-255 over the mean of the other channels.
const LIT_LEANS = 30;
const PINK_HEART = {
  width: 2, height: 2, backing: "board", tubes: [
    { points: [[16, 5], [5, 17, false], [10, 27, false], [16, 23], [22, 27, false], [27, 17, false]], closed: true,
      color: PINK },
  ],
};
const BLUE_ARROW = {
  width: 2, height: 2, backing: "board", tubes: [
    { points: [[4, 24], [26, 24]], closed: false, color: BLUE },
    { points: [[20, 18], [27, 24], [20, 30]], closed: false, color: BLUE },
  ],
};

// Two pink signs two blocks across, to tell lights sharing a cell's light from one light standing in for it: four
// tubes in each cell, run so none merge (8 lights, each its share by length), and one tube in each (each whole).
const PINK_EIGHT = {
  width: 2, height: 1, backing: "board", tubes: [
    [[2, 2], [13, 2]], [[3, 8], [12, 8]], [[4, 14], [11, 14]], [[1, 3], [1, 13]],
    [[19, 2], [30, 2]], [[20, 8], [29, 8]], [[21, 14], [28, 14]], [[31, 3], [31, 13]],
  ].map((points) => ({ points, closed: false, color: PINK })),
};
const PINK_TWO = {
  width: 2, height: 1, backing: "board", tubes: [[[2, 8], [13, 8]], [[19, 8], [30, 8]]]
    .map((points) => ({ points, closed: false, color: PINK })),
};

// A pink sign two blocks high with one tube along the edge between its rows, which lights both.
const PINK_EDGE = {
  width: 1, height: 2, backing: "board", tubes: [{ points: [[2, 16], [14, 16]], closed: false, color: PINK }],
};
// A pink sign of one block with one tube along its bottom edge.
const PINK_BOTTOM = {
  width: 1, height: 1, backing: "board", tubes: [{ points: [[2, 0], [14, 0]], closed: false, color: PINK }],
};

/**
 * A sign carrying a design, as a command names the item: the design written out as its component, each tube's points
 * a list of ints, as the `[I;` of an int array would end a Blockpilot command at its `;`.
 */
function signOf({ width, height, backing, switching, tubes }) {
  const tube = ({ points, closed, color, effect, thickness, delay, speed }) => `{points:[${points.map(packed)
    .join(",")}],closed:${closed},color:${color}${effect ? `,effect:"${effect}"` : ""}`
    + `${thickness ? `,thickness:"${thickness}"` : ""}${delay ? `,delay:${delay}` : ""}`
    + `${speed ? `,speed:"${speed}"` : ""}}`;
  return `${SIGN}[${MOD_ID}:design={width:${width},height:${height},backing:"${backing}",`
    + `${switching ? `switching:"${switching}",` : ""}tubes:[${tubes.map(tube).join(",")}]}]`;
}

/** How many items matching an item predicate a command's target holds in its slots, as `execute if items` counts. */
function itemsIn(node, target, slots, item) {
  const [reply] = send(node, `?server execute if items ${target} ${slots} ${item}`);
  return reply.ok ? reply.result : 0;
}

/** The game's tick now, as Blockpilot counts the messages it hears. */
function now(node) {
  return must(node, "messages limit=1").tick;
}

/**
 * The messages matching a pattern said since a tick, in any part of the screen, after a moment for any to come; the
 * pattern a word, as a space would end the command's argument.
 */
function said(node, since, match) {
  return must(node, `wait 5t; messages since=${since} match=${match}`).rows ?? [];
}

/**
 * A stone wall across a row north of the player, nine blocks wide and four high, and a player in a game mode with a
 * framed star in hand, standing three blocks south of it, facing it: in the overworld, or in the dimension named.
 */
function faceWallWithFramedStar(node, x, y, row, mode, dimension = "minecraft:overworld") {
  const there = `server execute in ${dimension} run`;
  must(node, `${there} fill ${x - 4} ${y} ${row} ${x + 4} ${y + 3} ${row} minecraft:stone; server gamemode ${mode} @p; `
    + `server give @p ${signOf(FRAMED_STAR)} 1; wait 5t; select 0; ${there} tp @p ${x + 0.5} ${y} ${row + 3.5} 180 0; `
    + "wait 5t");
}

/**
 * The framed star in hand used on the middle of the wall faceWallWithFramedStar built. The sign faces south and runs
 * east (to the player's right) and up from its anchor, one block west of the block clicked; its cells, anchor first.
 */
function useFramedStar(node, x, y, row) {
  must(node, `use ${x},${y + 1},${row}; wait 5t`);
  return framedStarCells(x, y, row);
}

/** The cells of a framed star used on the wall block at x y+1 row, as useFramedStar hangs it, anchor first. */
function framedStarCells(x, y, row) {
  return [0, 1].flatMap((up) => [0, 1, 2].map((across) => ({ at: `${x - 1 + across},${y + 1 + up},${row + 1}`,
    col: String(across), row: String(up) })));
}

/**
 * A framed star hung on a wall by a player in a game mode, standing three blocks south of it, in the overworld or in
 * the dimension named; its cells.
 */
function hangFramedStar(node, x, y, row, mode, dimension) {
  faceWallWithFramedStar(node, x, y, row, mode, dimension);
  return useFramedStar(node, x, y, row);
}

/** How many of a sign's cells are still Neon Sign blocks. */
function standing(node, cells) {
  return cells.filter(({ at }) => must(node, `block ${at}`).id === SIGN).length;
}

// A survival player hangs a framed star on a wall from its item: its six blocks stand facing them, running to their
// right and up from the lower left, which holds the design, every block lit and giving light 10, and the sign is used
// up. Until F04 draws the tubes there is nothing to see, so nothing is screenshotted.
function checkSignHangs(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const cells = hangFramedStar(node, x, y, z - 8, "survival");
  const blocks = cells.map(({ at }) => must(node, `block ${at} light`));
  const wrong = cells.filter(({ col, row }, i) => blocks[i].id !== SIGN || blocks[i].props.facing !== "south"
    || blocks[i].props.col !== col || blocks[i].props.row !== row || blocks[i].props.lit !== "true"
    || blocks[i].block_light !== 10);
  const design = must(node, `nbt ${cells[0].at} path=design`).value ?? {};
  const left = itemsIn(node, "entity @p", "container.*", SIGN);
  expect(wrong.length === 0 && design.width === 3 && design.height === 2 && design.tubes?.length === 2 && left === 0,
    "a framed star hung by a survival player stands whole, lit, its anchor holding the design, the sign used up",
    `${6 - wrong.length} of 6 blocks right${wrong.length ? ` (${wrong.map(({ at }) => at).join(" ")} not)` : ""}, `
      + `the anchor's design ${design.width}x${design.height} of ${design.tubes?.length} tubes, ${left} signs left`);
}

// A sculk sensor two blocks from a survival player, quiet, hears the sign they hang as it would a block placed: it goes
// active, as hanging a sign tells the game a block was placed at its anchor.
function checkSignHeard(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 40;
  const sensor = `${x + 2},${y},${row + 3}`;
  faceWallWithFramedStar(node, x, y, row, "survival");
  must(node, `server setblock ${sensor.replaceAll(",", " ")} minecraft:sculk_sensor; wait 60t`);
  const before = must(node, `block ${sensor}`).props.sculk_sensor_phase;
  useFramedStar(node, x, y, row);
  const after = must(node, `block ${sensor}`).props.sculk_sensor_phase;
  expect(before === "inactive" && after === "active", "a sculk sensor hears a sign hung beside it",
    `the sensor ${before} before, ${after} after`);
}

// A sign hung on chains under a lone block, which holds neither of its top corners, and one on a wall where a block
// stands in the way of one of its cells, are refused with the reason over the hotbar, and the sign stays in hand;
// nothing of it is placed. Screenshotted with the second reason showing.
function checkSignRefused(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 16;
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 3} ${row} minecraft:stone; `
    + `server setblock ${x + 1} ${y + 2} ${row + 1} minecraft:glass; server setblock ${x} ${y + 3} ${row + 2} `
    + `minecraft:stone; server give @p ${signOf(FRAMED_STAR)} 1; wait 5t; select 0; `
    + `server tp @p ${x + 0.5} ${y} ${row + 3.5} 180 0; wait 5t`);
  const underBlock = now(node);
  send(node, `use ${x},${y + 3},${row + 2} at 0.5,0,0.5`);
  const corners = said(node, underBlock, "*corners*").length;
  must(node, `server setblock ${x} ${y + 3} ${row + 2} minecraft:air`);
  const inTheWay = now(node);
  send(node, `wait ${USE_DELAY}; use ${x},${y + 1},${row}; option hud on`);
  screenshot(node, "sign-refused");
  must(node, "option hud off");
  const room = said(node, inTheWay, "*room*").length;
  const covered = [0, 1].flatMap((up) => [-1, 0, 1].flatMap((across) => [`${x + across},${y + 1 + up},${row + 1}`,
    `${x + across},${y + 1 + up},${row + 2}`]));
  const placed = standing(node, covered.map((at) => ({ at })));
  const inHand = itemsIn(node, "entity @p", "weapon.mainhand", signOf(FRAMED_STAR));
  expect(corners > 0 && room > 0 && placed === 0 && inHand === 1,
    "a sign hung where its corners have nothing over them, or with a block in its way, is refused, saying why, and "
      + "stays in hand",
    `"top corners" said ${corners} times, "no room" ${room}, ${placed} blocks placed, ${inHand} in hand`);
}

// --- Mounts (F15) ----------------------------------------------------------------------------------------------------

// A pink arrow two blocks across with no board, pointing to its right, and the same on a board, so a free sign's back
// shows how it reads: on a board it points to the viewer's right from either side, two faces back to back; with none
// it is its tubes alone, pointing the other way from behind, as glass does.
const PINK_ARROW = {
  width: 2, height: 1, backing: "none", tubes: [
    { points: [[4, 8], [26, 8]], closed: false, color: PINK },
    { points: [[19, 3], [27, 8], [19, 13]], closed: false, color: PINK },
  ],
};
const PINK_ARROW_BOARD = { ...PINK_ARROW, backing: "board" };

/**
 * The pink arrow in a hotbar slot used by a creative player standing at a place on a point of a block (each from 0 to
 * 1, as Blockpilot aims), so the look runs from their eyes to that point; the anchor's facing and the mount it saved,
 * and how many of its two cells stand at the places given.
 */
function mountedArrow(node, slot, [px, py, pz], [bx, by, bz], at, cells) {
  must(node, `select ${slot}; server tp @p ${px} ${py} ${pz}; wait 5t; use ${bx},${by},${bz} at ${at}; wait 5t`);
  const anchor = must(node, `block ${cells[0]}`);
  // A sign on a wall saves no mount, so reading one fails.
  const [saved] = anchor.id === SIGN ? send(node, `?nbt ${cells[0]} path=mount`) : [{}];
  return { facing: anchor.props?.facing, mount: saved.value ?? null,
    standing: standing(node, cells.map((cell) => ({ at: cell }))) };
}

// Mounts picked by where a sign is used and the look (F15), at midnight, every sign facing south, an arrow on a board
// on the bracket and the chains and one with no board on the post and the base:
// - used on the east face of a wall running north from beside it, at a glancing look from the south, it stands out on
//   a bracket, its left column against the wall;
// - used under a bar of stone three blocks long, it hangs on chains from both its top corners;
// - used on top of a fence it stands on a post, and on a stone block on a base.
// Each anchor saves its mount. Screenshotted from in front and from behind, where the arrows on boards point the
// viewer's way too, and those with none the other way. Then each one's support taken away takes the sign down with
// it: the wall beside the bracket, the bar over the chains, the fence under the post and the block under the base.
function checkMounts(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 120;
  send(node, "?server time set midnight");
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server weather clear; `
    + `server fill ${x - 4} ${y} ${row - 1} ${x - 4} ${y + 3} ${row + 1} minecraft:stone; `
    + `server fill ${x + 1} ${y + 3} ${row} ${x + 3} ${y + 3} ${row} minecraft:stone; `
    + `server setblock ${x + 6} ${y} ${row} minecraft:oak_fence; `
    + `server setblock ${x + 10} ${y} ${row} minecraft:stone; `
    + `server give @p ${signOf(PINK_ARROW_BOARD)} 4; server give @p ${signOf(PINK_ARROW)} 4; wait 5t`);
  const along = (cx, cy) => [`${cx},${cy},${row}`, `${cx + 1},${cy},${row}`];
  const held = {
    bracket: mountedArrow(node, 0, [x - 2.7, y, row + 4.5], [x - 4, y + 1, row], "0.99,0.5,0.5", along(x - 3, y + 1)),
    hanging: mountedArrow(node, 0, [x + 2.5, y, row + 3.5], [x + 2, y + 3, row], "0.5,0,0.5", along(x + 2, y + 2)),
    post: mountedArrow(node, 1, [x + 6.5, y, row + 3.5], [x + 6, y, row], "0.5,1,0.5", along(x + 6, y + 1)),
    base: mountedArrow(node, 1, [x + 10.5, y, row + 3.5], [x + 10, y, row], "0.5,1,0.5", along(x + 10, y + 1)),
  };
  must(node, `server tp @p ${x + 4.5} ${y} ${row + 12.5} 180 0; option hud off; `
    + `camera at ${x + 4.5},${y + 2.5},${row + 8} look ${x + 4.5},${y + 1.5},${row}; wait 40t`);
  screenshot(node, "mounts-front");
  must(node, `camera at ${x + 4.5},${y + 2.5},${row - 8} look ${x + 4.5},${y + 1.5},${row}; wait 40t`);
  screenshot(node, "mounts-back");
  must(node, "camera reset");
  must(node, `server setblock ${x - 4} ${y + 1} ${row} minecraft:air; `
    + `server fill ${x + 1} ${y + 3} ${row} ${x + 3} ${y + 3} ${row} minecraft:air; `
    + `server setblock ${x + 6} ${y} ${row} minecraft:air; server setblock ${x + 10} ${y} ${row} minecraft:air; `
    + "wait 5t");
  const cellsOf = (cells) => cells.map((at) => ({ at }));
  const left = {
    bracket: standing(node, cellsOf(along(x - 3, y + 1))), hanging: standing(node, cellsOf(along(x + 2, y + 2))),
    post: standing(node, cellsOf(along(x + 6, y + 1))), base: standing(node, cellsOf(along(x + 10, y + 1))),
  };
  takeDown(node, [[[x - 5, y, row - 2], [x + 12, y + 4, row + 2]]]);
  const right = Object.entries(held).every(([name, { facing, mount, standing: stood }]) => facing === "south"
    && mount === (name === "bracket" ? "bracket_left" : name) && stood === 2 && left[name] === 0);
  const told = Object.entries(held).map(([name, { facing, mount, standing: stood }]) =>
    `${name}: ${stood} of 2 facing ${facing} as ${mount}, ${left[name]} left without its support`).join("; ");
  expect(right, "a sign stands out on a bracket, hangs on chains and stands on a post and a base as it is used, "
    + "facing the player, and falls with its support", told);
}

// Signs as solid as they show, at midnight, the arrow with no board: used on the ground two blocks before the
// player, it stands on a base, facing them, its slab 3/16 of a block either side of its blocks' middle. Walked into
// from in front and from behind, the player sticks against that slab, their middle 0.3 off it, never passing;
// screenshotted from the side, against its front. Then, a pig standing where the second cell of another would go, that
// sign is refused, saying someone stands in the way, and stays in hand: used in survival, where a sign hung takes one
// from the stack, as one in creative never does.
function checkSolid(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 240;
  const [half, body] = [3 / 16, 0.3];
  standBefore(node, x, y, row);
  send(node, "?server time set midnight");
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server weather clear; `
    + `server fill ${x - 2} ${y - 1} ${row - 4} ${x + 7} ${y - 1} ${row + 4} minecraft:stone; `
    + `server give @p ${signOf(PINK_ARROW)} 2; wait 5t`);
  const based = mountedArrow(node, 0, [x + 0.5, y, row + 3.5], [x, y - 1, row], "0.5,1,0.5",
    [`${x},${y},${row}`, `${x + 1},${y},${row}`]);
  const walked = (from, yaw) => {
    must(node, `server tp @p ${x + 0.5} ${y} ${from} ${yaw} 0; wait 5t`);
    const [reply] = send(node, "move forward 5");
    return { stuck: reply.err === "stuck", at: must(node, "status").pos[2] };
  };
  const behind = walked(row - 2.5, 0);
  const front = walked(row + 3.5, 180);
  must(node, `option hud off; camera at ${x - 3},${y + 1.6},${row + 1.5} look ${x + 0.5},${y + 0.8},${row + 0.8}; `
    + "wait 40t");
  screenshot(node, "solid-side");
  must(node, "camera reset; option hud on");
  must(node, `server summon minecraft:pig ${x + 5.5} ${y} ${row + 0.5} {NoAI:1b}; server gamemode survival @p; `
    + `server tp @p ${x + 4.5} ${y} ${row + 3.5} 180 0; wait 5t`);
  const held = itemsIn(node, "entity @p", "weapon.mainhand", signOf(PINK_ARROW));
  const since = now(node);
  send(node, `wait ${USE_DELAY}; use ${x + 4},${y - 1},${row} at 0.5,1,0.5`);
  const refused = said(node, since, "*standing*where*").length;
  const placed = standing(node, [`${x + 4},${y},${row}`, `${x + 5},${y},${row}`].map((at) => ({ at })));
  const inHand = itemsIn(node, "entity @p", "weapon.mainhand", signOf(PINK_ARROW));
  send(node, "?server gamemode creative @p");
  send(node, `?server kill @e[type=minecraft:pig,x=${x + 5},y=${y},z=${row},dx=1,dy=1,dz=1]`);
  takeDown(node, [[[x - 2, y, row - 4], [x + 7, y + 2, row + 4]]]);
  const near = (at, want) => Math.abs(at - want) < 0.01;
  const frontAt = row + 0.5 + half + body;
  const backAt = row + 0.5 - half - body;
  expect(based.mount === "base" && based.standing === 2 && front.stuck && near(front.at, frontAt) && behind.stuck
    && near(behind.at, backAt) && refused > 0 && placed === 0 && held > 0 && inHand === held,
  "a sign on a base stops a player walking into it from either side, and is refused where a pig stands in its way",
  `${based.standing} of 2 standing as ${based.mount}; from in front ${front.stuck ? "stuck" : "not stuck"} at `
    + `z ${front.at.toFixed(4)} (slab ${frontAt.toFixed(4)}), from behind ${behind.stuck ? "stuck" : "not stuck"} at `
    + `z ${behind.at.toFixed(4)} (slab ${backAt.toFixed(4)}); "standing where" said ${refused} times, ${placed} `
    + `blocks placed, ${inHand} in hand of ${held} before`);
}

// Signs lying flat (F15), at midnight, the arrow on a board: used on the top of the ground a step before the player,
// looked at steeply down, it lies on the floor; used on the underside of a ceiling over them, looked at steeply up, it
// lies under it. Each faces back north toward them, its cells running west, the anchor lying on its plane and saving
// no mount. Screenshotted from where a reader stands south of it, looking down and up: the arrow reads pointing right
// in both, the way it does on a wall, as a mirrored sign would point left. The preview, aimed at the ground as
// steeply, shows a floor sign. Then the ground under one cell and the ceiling over one take each down.
function checkFlat(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 208;
  send(node, "?server time set midnight");
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server weather clear; `
    + `server fill ${x - 3} ${y - 1} ${row - 2} ${x + 8} ${y - 1} ${row + 3} minecraft:stone; `
    + `server fill ${x + 4} ${y + 3} ${row} ${x + 6} ${y + 3} ${row + 2} minecraft:stone; `
    + `server give @p ${signOf(PINK_ARROW_BOARD)} 4; wait 5t; select 0`);
  const lying = (cells) => {
    const anchor = must(node, `block ${cells[0]}`);
    return { facing: anchor.props?.facing, plane: anchor.props?.plane, standing: standing(node,
      cells.map((at) => ({ at }))) };
  };
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 0.9}; wait 5t; face ${x},${y - 1},${row + 1} at 0.5,1,0.5; `
    + "wait 10t");
  const preview = must(node, "neonart:preview");
  const floorCells = [`${x},${y},${row + 1}`, `${x - 1},${y},${row + 1}`];
  must(node, `use ${x},${y - 1},${row + 1} at 0.5,1,0.5; wait 5t`);
  const floor = lying(floorCells);
  const ceilingCells = [`${x + 5},${y + 2},${row + 1}`, `${x + 4},${y + 2},${row + 1}`];
  must(node, `server tp @p ${x + 5.5} ${y} ${row + 0.9}; wait 5t; use ${x + 5},${y + 3},${row + 1} at 0.5,0,0.5; `
    + "wait 5t");
  const ceiling = lying(ceilingCells);
  must(node, `server clear @p; option hud off; server tp @p ${x + 0.5} ${y} ${row - 1.5} 0 50; wait 10t`);
  screenshot(node, "flat-floor");
  must(node, `server tp @p ${x + 5.5} ${y} ${row - 1.5} 0 -45; wait 10t`);
  screenshot(node, "flat-ceiling");
  must(node, `server setblock ${x - 1} ${y - 1} ${row + 1} minecraft:air; `
    + `server setblock ${x + 4} ${y + 3} ${row + 1} minecraft:air; wait 5t`);
  const left = { floor: lying(floorCells).standing, ceiling: lying(ceilingCells).standing };
  takeDown(node, [[[x - 3, y - 1, row - 2], [x + 8, y + 3, row + 3]]]);
  const right = preview.shown && preview.mount === "wall" && preview.plane === "floor" && preview.facing === "north"
    && floor.facing === "north" && floor.plane === "floor" && floor.standing === 2
    && ceiling.facing === "north" && ceiling.plane === "ceiling" && ceiling.standing === 2
    && left.floor === 0 && left.ceiling === 0;
  expect(right, "a sign lies flat on a floor and under a ceiling as looked at steeply, facing the player, and falls "
    + "with what it lies on", `preview: ${preview.shown ? `${preview.mount} ${preview.plane} facing ${preview.facing}`
    : "none"}; floor: ${floor.plane} facing ${floor.facing}, ${floor.standing} of 2 cells, ${left.floor} left; `
    + `ceiling: ${ceiling.plane} facing ${ceiling.facing}, ${ceiling.standing} of 2 cells, ${left.ceiling} left`);
}

/** A bold blue bar crossed by a bold pink one, in an X on a board a block square: the blue drawn first. */
const CROSSED_BARS = {
  width: 1, height: 1, backing: "board",
  tubes: [
    { points: [[2, 2], [14, 14]], closed: false, color: BLUE, thickness: "bold" },
    { points: [[2, 14], [14, 2]], closed: false, color: PINK, thickness: "bold" },
  ],
};

// The crossed bars with a third, amber bar across their middle, as an asterisk's strokes cross: three tubes stacked at
// one place, the blue deepest, the pink in front of it and the amber in front of both, squeezed to fit the sign.
const CROSSED_THREE = {
  ...CROSSED_BARS,
  tubes: [...CROSSED_BARS.tubes, { points: [[2, 8], [14, 8]], closed: false, color: 0xFFB02D, thickness: "regular" }],
};

// A sign inside glass (F15): the pink arrow with no board used on the north face of a window of clear glass, from the
// north, takes the place of the block used and the one to its right, facing the player, saving its mount and the
// glass it took; screenshotted at midnight from the front, at an angle and from behind, and at noon from the front.
// Another in a window of light blue stained glass beside it keeps that glass and shows its tubes through it, tinted
// (the glass drawn after the tubes, as the game draws glass over what stands behind it). The preview, the hotbar shown
// as the game draws block outlines only with it, outlines the glass blocks whole (glass-preview); aimed at the window's
// end, the cell past it refuses, dashed (glass-preview-refused).
function checkGlass(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 208;
  const at = x + 22;
  send(node, "?server time set midnight");
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server weather clear; `
    + `server fill ${at - 3} ${y - 1} ${row - 3} ${at + 11} ${y - 1} ${row + 6} minecraft:stone; `
    + `server fill ${at - 2} ${y} ${row + 2} ${at + 4} ${y + 2} ${row + 2} minecraft:glass; `
    + `server fill ${at + 6} ${y} ${row + 2} ${at + 10} ${y + 2} ${row + 2} minecraft:light_blue_stained_glass; `
    + `server give @p ${signOf(PINK_ARROW)} 2; wait 5t; select 0`);
  must(node, `option hud on; server tp @p ${at - 1.5} ${y} ${row - 0.5} 0 0; wait 5t; `
    + `face ${at - 2},${y + 1},${row + 2} at 0.5,0.5,0; wait 10t`);
  const refusedPreview = must(node, "neonart:preview");
  screenshot(node, "glass-preview-refused");
  must(node, `server tp @p ${at + 1.5} ${y} ${row - 0.5} 0 0; wait 5t; `
    + `face ${at + 1},${y + 1},${row + 2} at 0.5,0.5,0; wait 10t`);
  const preview = must(node, "neonart:preview");
  screenshot(node, "glass-preview");
  must(node, `use ${at + 1},${y + 1},${row + 2} at 0.5,0.5,0; wait 5t`);
  const cells = [`${at + 1},${y + 1},${row + 2}`, `${at},${y + 1},${row + 2}`];
  const anchor = must(node, `block ${cells[0]}`);
  const [mount] = anchor.id === SIGN ? send(node, `?nbt ${cells[0]} path=mount`) : [{}];
  const [glass] = anchor.id === SIGN ? send(node, `?nbt ${cells[0]} path=glass`) : [{}];
  const stood = standing(node, cells.map((cell) => ({ at: cell })));
  must(node, `server tp @p ${at + 8.5} ${y} ${row - 0.5} 0 0; wait 5t; use ${at + 8},${y + 1},${row + 2} at 0.5,0.5,0; `
    + "wait 5t");
  const stained = { cells: [`${at + 8},${y + 1},${row + 2}`, `${at + 7},${y + 1},${row + 2}`] };
  [stained.glass] = send(node, `?nbt ${stained.cells[0]} path=glass`);
  stained.stood = standing(node, stained.cells.map((cell) => ({ at: cell })));
  must(node, `server clear @p; option hud off; server tp @p ${at + 1} ${y} ${row - 1.5} 0 8; wait 10t`);
  screenshot(node, "glass-front");
  must(node, `server tp @p ${at - 1.5} ${y} ${row - 0.5} -50 12; wait 10t`);
  screenshot(node, "glass-angle");
  must(node, `server tp @p ${at + 1} ${y} ${row + 5.5} 180 8; wait 10t`);
  screenshot(node, "glass-behind");
  must(node, `server tp @p ${at + 8} ${y} ${row - 1.5} 0 8; wait 10t`);
  screenshot(node, "glass-stained");
  must(node, `server time set noon; server tp @p ${at + 1} ${y} ${row - 1.5} 0 8; wait 10t`);
  screenshot(node, "glass-noon");
  send(node, "?server time set midnight");
  takeDown(node, [[[at - 3, y - 1, row - 3], [at + 11, y + 2, row + 6]]]);
  const right = preview.shown && preview.mount === "glass" && !preview.refusing && anchor.props?.facing === "north"
    && mount.value === "glass" && stood === 2 && stained.stood === 2 && refusedPreview.refusing === "1,0"
    && stained.glass?.value === "minecraft:light_blue_stained_glass,minecraft:light_blue_stained_glass";
  expect(right, "a sign used on a window of glass takes the place of the glass, facing the player, saving the glass",
    `preview: ${preview.shown ? preview.mount : "none"}, refusing "${preview.refusing ?? ""}", at the window's end `
    + `"${refusedPreview.refusing ?? ""}"; anchor `
    + `${anchor.id === SIGN ? `facing ${anchor.props?.facing}, mount ${mount.value}, glass ${glass.value}` : anchor.id}`
    + `; ${stood} of 2 cells; in stained glass ${stained.stood} of 2 cells, glass ${stained.glass?.value}`);
}

// Tubes crossing (a crossover), at midnight: a block-square sign of a bold blue bar crossed by a bold pink one, laid
// flat on the ground, the blue, drawn first, bending back under the pink where they cross and the pink rising over it,
// as a board leaves a bold tube too little room behind. Screenshotted low from the side, from a pit beside it, where
// the bend shows, and from above, where the gap round the pink does; the sign lies whole. Or another design so laid,
// its screenshots named for it.
function checkCrossover(node, design = CROSSED_BARS, name = "crossover") {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 208;
  const at = x + 14;
  send(node, "?server time set midnight");
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server weather clear; `
    + `server fill ${at - 2} ${y - 2} ${row - 2} ${at + 3} ${y - 1} ${row + 3} minecraft:stone; `
    + `server setblock ${at + 2} ${y - 1} ${row + 1} minecraft:air; `
    + `server give @p ${signOf(design)} 1; wait 5t; select 0`);
  must(node, `server tp @p ${at + 0.5} ${y} ${row + 0.9}; wait 5t; face ${at},${y - 1},${row + 1} at 0.5,1,0.5; `
    + "wait 10t");
  must(node, `use ${at},${y - 1},${row + 1} at 0.5,1,0.5; wait 5t`);
  const laid = must(node, `block ${at},${y},${row + 1}`);
  must(node, `server clear @p; option hud off; server tp @p ${at + 2.5} ${y - 1} ${row + 1.5} 90 18; wait 10t`);
  screenshot(node, `${name}-side`);
  must(node, `server tp @p ${at + 0.5} ${y} ${row - 0.3} 0 62; wait 10t`);
  screenshot(node, `${name}-above`);
  takeDown(node, [[[at - 2, y - 2, row - 2], [at + 3, y, row + 3]]]);
  const lies = laid.props?.plane ? `lies on the ${laid.props.plane}` : "is not there";
  expect(laid.props?.plane === "floor", `a sign of ${design.tubes.length} tubes crossing lies whole, each earlier one `
    + "bent back under the later", `the sign ${lies}`);
}

// The preview of where a held sign would go (F15), in place of the block's outline, at midnight, the arrow on a board
// in hand: aimed at a wall's face straight on, a wall sign that fits, facing the player; along the wall, a bracket;
// under a lone block, chains, the cell under nothing refusing; on a fence's top, a post. Every frame aimed draws it
// (neonart:preview); holding no sign, there is none. Screenshotted for each, the hotbar shown, as the game draws block
// outlines only with it.
function checkPreview(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 176;
  send(node, "?server time set midnight");
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server weather clear; `
    + `server fill ${x - 4} ${y} ${row - 1} ${x - 4} ${y + 3} ${row + 1} minecraft:stone; `
    + `server setblock ${x + 2} ${y + 3} ${row} minecraft:stone; `
    + `server setblock ${x + 6} ${y} ${row} minecraft:oak_fence; `
    + `server give @p ${signOf(PINK_ARROW_BOARD)} 1; wait 5t; select 0; option hud on`);
  const aimed = (name, [px, pz], [bx, by, bz], at) => {
    const before = must(node, "neonart:preview").drawn;
    must(node, `server tp @p ${px} ${y} ${pz}; wait 5t; face ${bx},${by},${bz} at ${at}; wait 10t`);
    const seen = must(node, "neonart:preview");
    screenshot(node, `preview-${name}`);
    return { ...seen, drew: seen.drawn - before };
  };
  const seen = {
    wall: aimed("wall", [x - 1.5, row + 0.5], [x - 4, y + 1, row], "0.99,0.5,0.5"),
    bracket: aimed("bracket", [x - 2.7, row + 4.5], [x - 4, y + 1, row], "0.99,0.5,0.5"),
    hanging: aimed("hanging", [x + 2.5, row + 3.5], [x + 2, y + 3, row], "0.5,0,0.5"),
    post: aimed("post", [x + 6.5, row + 3.5], [x + 6, y, row], "0.5,1,0.5"),
  };
  send(node, "?server clear @p");
  const empty = must(node, "wait 5t; neonart:preview");
  must(node, "option hud off");
  takeDown(node, [[[x - 5, y, row - 2], [x + 7, y + 4, row + 2]]]);
  const wanted = {
    wall: ["east", "wall", `${x - 3},${y + 1},${row}`, ""],
    bracket: ["south", "bracket_left", `${x - 3},${y + 1},${row}`, ""],
    hanging: ["south", "hanging", `${x + 2},${y + 2},${row}`, "1,0"],
    post: ["south", "post", `${x + 6},${y + 1},${row}`, ""],
  };
  const right = Object.entries(wanted).every(([name, [facing, mount, anchor, refusing]]) => seen[name].shown
    && seen[name].facing === facing && seen[name].mount === mount && seen[name].anchor === anchor
    && (seen[name].refusing ?? "") === refusing && seen[name].drew > 0);
  const told = Object.entries(seen).map(([name, s]) => `${name}: ${s.shown ? `${s.mount} facing ${s.facing} at `
    + `${s.anchor}, refusing "${s.refusing ?? ""}", drawn ${s.drew} frames` : "none"}`).join("; ");
  expect(right && empty.shown === false, "a held sign's outline shows where it would go, its mount and the cells that "
    + "would not fit, drawn every frame aimed, and none without a sign", `${told}; empty-handed: `
    + `${empty.shown ? "shown" : "none"}`);
}

// With Flan, a Fabric claim mod implementing the Common Protection API, a survival player's framed star hung from
// outside another player's claim that its two right cells reach into is refused with "You can't build here" over the
// hotbar and stays in hand, nothing of it placed, though the block clicked and the one in front of it lie outside, the
// only ones Flan itself hears of; used three blocks west, wholly outside the claim, it hangs. Screenshotted with the
// refusal showing. The claim, made for a player named Alex sixty blocks west of the other checks, must be deleted
// after.
function checkClaims(node) {
  const [start, y, z] = must(node, "status").pos.map(Math.floor);
  // Sixty blocks west of where the other checks play, so no claim left behind stands in their way.
  const x = start - 60;
  const row = z - 32;
  faceWallWithFramedStar(node, x, y, row, "survival");
  const claim = must(node, `server flan add ${x + 1} ${y - 2} ${row + 1} ${x + 10} ${y + 6} ${row + 10} `
    + "minecraft:overworld Alex");
  const before = now(node);
  send(node, `use ${x},${y + 1},${row}; option hud on`);
  screenshot(node, "claims-refused");
  must(node, "option hud off");
  const refused = said(node, before, "*build*").length;
  const reaching = standing(node, framedStarCells(x, y, row));
  const kept = itemsIn(node, "entity @p", "weapon.mainhand", signOf(FRAMED_STAR));
  must(node, `server tp @p ${x - 2.5} ${y} ${row + 3.5} 180 0; wait ${USE_DELAY}; `
    + `use ${x - 3},${y + 1},${row}; wait 5t`);
  const outside = standing(node, framedStarCells(x - 3, y, row));
  const deleted = must(node, `server tp @p ${x + 3.5} ${y} ${row + 3.5}; wait 5t; server as=player flan adminDelete`)
    .rows?.some((line) => line.line.includes("Claim deleted")) ?? false;
  must(node, "server gamemode creative @p");
  takeDown(node, [[[x - 4, y, row], [x + 4, y + 3, row + 1]]]);
  const made = (claim.rows ?? []).map((line) => line.line).join(" ");
  expect(refused > 0 && reaching === 0 && kept === 1 && outside === 6 && deleted,
    "a sign reaching into a claim from outside is refused, saying why, and kept; one wholly outside hangs",
    `the claim made: "${made}"; "can't build here" said ${refused} times, ${reaching} blocks placed, ${kept} in `
    + `hand; ${outside} of 6 blocks hung outside; the claim ${deleted ? "deleted" : "left standing"}`);
}

// A survival player breaking the top right block of a framed star takes the whole sign down, and it drops one Neon
// Sign by the wall, carrying the design. Screenshotted from beside the drop, the player gone.
function checkSignTakenDown(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 24;
  const cells = hangFramedStar(node, x, y, row, "survival");
  must(node, `mine ${cells[5].at}; server tp @p ${x + 8.5} ${y} ${row + 6.5} 180 0; wait 20t`);
  const left = standing(node, cells);
  const near = `@e[type=minecraft:item,x=${x},y=${y},z=${row + 1},distance=..4]`;
  const [carrying, signs] = [signOf(FRAMED_STAR), SIGN]
    .map((item) => itemsIn(node, `entity ${near}`, "contents", item));
  const drop = (must(node, "find minecraft:item 24").rows ?? []).find((row) => row.item === SIGN)?.at_abs;
  if (drop) {
    must(node, `camera at ${drop[0] + 1.5},${y + 1.1},${row + 3.6} look ${drop.join(",")}; wait 20t`);
    screenshot(node, "sign-taken-down");
    must(node, "camera reset");
  }
  expect(left === 0 && signs === 1 && carrying === 1,
    "a survival player breaking one block of a sign takes it all down, dropping one sign carrying the design",
    `${left} blocks left, ${signs} signs dropped, ${carrying} carrying the design`);
}

// Picking a block of a hung sign in creative, here its top right one, gives a Neon Sign carrying its design.
function checkSignPicked(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const cells = hangFramedStar(node, x, y, z - 32, "creative");
  send(node, "?server clear @p");
  must(node, `select 0; face ${cells[5].at}; wait 5t; key press key.pickItem; wait 10t`);
  const picked = itemsIn(node, "entity @p", "weapon.mainhand", signOf(FRAMED_STAR));
  expect(picked === 1, "picking a block of a sign in creative gives a sign carrying its design",
    `${picked} such signs in hand`);
}

/** A point a fraction of a block off the face of a south-facing sign's wall, at pixels across and up its grid. */
function onSign(x, y, row, px, py, out) {
  return `${(x - 1 + px / 16).toFixed(3)},${(y + 1 + py / 16).toFixed(3)},${(row + 1 + out / 16).toFixed(3)}`;
}

/**
 * The framed star hung at x y row, seen from in front of it at a time of day (or whatever time it is, given none),
 * screenshotted: the luma of its frame's
 * lower tube, through its glass; of its glow on the board above that tube; and of the bare board, clear of every glow.
 */
function seenAt(node, x, y, row, time, shot) {
  const tube = onSign(x, y, row, 24, 2, 1.5);
  const glow = onSign(x, y, row, 24, 4, 0.6);
  const board = onSign(x, y, row, 7, 16, 0.6);
  const middle = onSign(x, y, row, 24, 16, 0);
  const clock = time ? `server time set ${time}; ` : "";
  must(node, `${clock}camera at ${x + 0.5},${y + 2},${row + 2.6} look ${middle}; wait 30t`);
  screenshot(node, shot);
  return must(node, `pixels tube=@${tube} glow=@${glow} board=@${board} r=0.03`);
}

/**
 * A framed star hung on a wall is drawn: its tubes bright through their glass (its cores alone read darker, 154
 * where the glass reads 205), its glow lighter than its bare board, as bright at midnight as at noon; seen along the
 * wall; and as bright in the Nether, whose light comes from below as much as from above (an upward normal there drew
 * it 11% darker, 182 where it read 205).
 */
function checkSignDrawn(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 48;
  hangFramedStar(node, x, y, row, "creative");
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 6.5} 180 0; server weather clear; option hud off`);
  const midnight = seenAt(node, x, y, row, "midnight", "sign-drawn-midnight");
  const noon = seenAt(node, x, y, row, "noon", "sign-drawn-noon");
  must(node, `camera at ${x + 4.5},${y + 1.6},${row + 1.4} look ${onSign(x, y, row, 24, 16, 1)}; wait 30t`);
  screenshot(node, "sign-drawn-along");
  must(node, "camera reset");
  const nether = seenInNether(node, x, row, [x + 0.5, y, z + 0.5]);
  const glows = ({ tube, glow, board }) => tube.luma > 180 && board.luma < 60 && glow.luma >= board.luma + 10;
  const steady = Math.abs(midnight.tube.luma - noon.tube.luma) <= 0.15 * noon.tube.luma;
  const asInNether = nether.tube.luma >= 0.95 * midnight.tube.luma;
  const luma = (part) => `${Math.round(midnight[part].luma)} at midnight and ${Math.round(noon[part].luma)} at noon`;
  expect(glows(midnight) && glows(noon) && steady && asInNether,
    "a sign's tubes are drawn bright through their glass, glowing on its dark board, as bright at midnight as at noon "
      + "and in the Nether",
    `tube luma ${luma("tube")} and ${Math.round(nether.tube.luma)} in the Nether, glow ${luma("glow")}, `
      + `board ${luma("board")}`);
}

/**
 * The framed star hung again in the Nether, in a room high above its lava, walled in stone so none flows in, and seen
 * there as seenAt sees it, screenshotted; the player back in the overworld after, where they were. The player waits
 * above the Nether's roof while the room's chunks load, so they never stand in lava or catch fire, whose flames would
 * cover the screen.
 */
function seenInNether(node, x, row, [backX, backY, backZ]) {
  const y = 100;
  const there = "server execute in minecraft:the_nether run";
  must(node, `${there} tp @p ${x + 0.5} 140 ${row + 6.5} 180 0; wait 40t`);
  must(node, `${there} fill ${x - 6} ${y - 1} ${row - 2} ${x + 6} ${y + 6} ${row + 9} minecraft:stone hollow; `
    + `${there} tp @p ${x + 0.5} ${y} ${row + 6.5} 180 0; wait 5t`);
  hangFramedStar(node, x, y, row, "creative", "minecraft:the_nether");
  // The Nether keeps no time of day of its own to set, from 26.1 on.
  const seen = seenAt(node, x, y, row, null, "sign-drawn-nether");
  must(node, `camera reset; server execute in minecraft:overworld run tp @p ${backX} ${backY} ${backZ} 0 0; wait 20t`);
  return seen;
}

/**
 * Takes a check's build down so that none stands in a later check's sight, as every check starts from the same place:
 * each box, from one corner to the other, filled in turn with a block, air unless given (a sign's cells before the wall
 * it hangs on), then every item lying in the world taken away, as a sign's cells drop it when their wall goes. A box
 * holding only that block already fills nothing, which the game answers as a failure, so each fill may fail; that
 * each box's first corner then holds its block is checked, so a build left standing ends the check.
 */
function takeDown(node, boxes) {
  for (const [from, to, block = "minecraft:air"] of boxes) {
    send(node, `?server fill ${from.join(" ")} ${to.join(" ")} ${block}`);
  }
  send(node, "?server kill @e[type=minecraft:item]");
  for (const [from, , block = "minecraft:air"] of boxes) {
    must(node, `server execute if block ${from.join(" ")} ${block}`);
  }
}

/**
 * A design hung by a creative player with its anchor, its lower left cell, in front of the wall block at x y row, its
 * cells running east and up: clicked from three blocks south on the wall block its middle cell takes, as a sign lands
 * (SignCells.clicked), which is the anchor's own up to two blocks across and up.
 */
function hangSquare(node, design, x, y, row) {
  hangSign(node, signOf(design), [design.width, design.height], x, y, row);
}

/**
 * A sign item, as a give names it, of a design so many blocks across and up, hung as hangSquare hangs a design; what
 * follows the click runs in the same script, nothing between, 5 ticks waited unless given: the replies to it, which
 * may fail, as a wait timing out does, though the click may not.
 */
function hangSign(node, item, [width, height], x, y, row, then = "wait 5t") {
  const clickX = x + Math.floor((width - 1) / 2);
  const clickY = y + Math.floor((height - 1) / 2);
  // Clearing an empty inventory clears nothing, which the game answers as a failure.
  send(node, "?server clear @p");
  must(node, `server give @p ${item} 1; wait 5t; select 0; `
    + `server tp @p ${clickX + 0.5} ${y - 1} ${row + 3.5} 180 0; wait 5t`);
  const [used, ...after] = send(node, `use ${clickX},${clickY},${row}; ${then}`);
  const broken = [used, ...after].find((reply) => reply.err === "syntax") ?? (used.ok === false ? used : null);
  if (broken) {
    throw new Error(`use ${clickX},${clickY},${row}; ${then}: ${broken.err} ${broken.arg ?? ""}`);
  }
  return after;
}

/** Whether a reply answered ok: neither failed nor skipped after a failure. */
const answered = (reply) => reply !== undefined && reply.ok !== false && !reply.skip;

/** How much a region's color leans to one channel over the mean of the other two, 0-255. */
const leans = (region, channel) => region[channel] - (["r", "g", "b"].filter((other) => other !== channel)
  .reduce((sum, other) => sum + region[other], 0) / 2);

// With Luminel, a pink heart and a blue arrow hung five blocks apart on a white concrete wall at midnight light it in
// their own colors: the wall a block left of the heart reads pink and a block right of the arrow blue, as the sign's
// own warm game light, which the signs' light stands in for, never would; so does the floor in front of each, the
// arrow's though no tube runs through the cell it is anchored in. Each sign's halo gives way to its light, which shows
// whole: both signs drawn with their glow left out of the frame's pass, and at most a tenth of their glow's cells
// written over the light (neonart:halos, from Neon Art's Blockpilot integration). The light holds while the game's
// ticks are frozen (/tick freeze), though the signs stop ticking, and once 20 are stepped: the floor by the heart as
// pink, within a tenth of its brightness. Screenshotted from the front, frozen, and along the wall.
function checkSignLit(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 72;
  must(node, `server fill ${x - 9} ${y} ${row} ${x + 9} ${y + 4} ${row} minecraft:white_concrete; `
    + `server fill ${x - 9} ${y - 1} ${row + 1} ${x + 9} ${y - 1} ${row + 8} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  hangSquare(node, PINK_HEART, x - 4, y + 1, row);
  hangSquare(node, BLUE_ARROW, x + 3, y + 1, row);
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 10.5} 180 0; `
    + `camera at ${x + 0.5},${y + 2},${row + 9} look ${x + 0.5},${y + 2},${row + 1}; wait 60t`);
  screenshot(node, "sign-lit-front");
  const wall = (across) => `@${across},${y + 2},${row + 1.02}`;
  const floor = (across) => `@${across},${y + 0.02},${row + 2}`;
  const seen = must(node, `pixels pinkWall=${wall(x - 4.5)} blueWall=${wall(x + 5.5)} pinkFloor=${floor(x - 3)} `
    + `blueFloor=${floor(x + 4)} r=0.15`);
  // Neon Art's own command, there where its jar was built with Blockpilot's API in the local Maven repository.
  const [halos] = send(node, "?neonart:halos");
  must(node, "server tick freeze; wait 60t");
  const frozen = must(node, `pixels pinkFloor=${floor(x - 3)} r=0.15`).pinkFloor;
  screenshot(node, "sign-lit-frozen");
  must(node, "server tick step 20; wait 40t");
  const stepped = must(node, `pixels pinkFloor=${floor(x - 3)} r=0.15`).pinkFloor;
  must(node, "server tick unfreeze; wait 5t");
  must(node, `camera at ${x + 8.5},${y + 1.5},${row + 4} look ${x - 2},${y + 1},${row + 1}; wait 20t`);
  screenshot(node, "sign-lit-along");
  must(node, "camera reset; server time set noon");
  const rgb = ({ r, g, b }) => `${Math.round(r)},${Math.round(g)},${Math.round(b)}`;
  const pink = leans(seen.pinkWall, "r") >= LIT_LEANS && leans(seen.pinkFloor, "r") >= LIT_LEANS;
  const blue = leans(seen.blueWall, "b") >= LIT_LEANS && leans(seen.blueFloor, "b") >= LIT_LEANS;
  expect(pink && blue,
    "with Luminel, a pink and a blue sign light the white wall and floor beside them pink and blue",
    `wall ${rgb(seen.pinkWall)} by the heart and ${rgb(seen.blueWall)} by the arrow, floor ${rgb(seen.pinkFloor)} `
      + `and ${rgb(seen.blueFloor)}`);
  expect(halos.ok !== false && halos.drawn >= 2 && halos.whole > 0 && halos.written <= halos.whole / 10,
    "each sign's halo gives way to its light, which shows whole", halos.ok === false
      ? `not told: neonart:halos answers ${halos.err}, as Neon Art was built without blockpilot-api in the local Maven `
        + "repository (./gradlew :blockpilot-api:publishToMavenLocal in Blockpilot's repository)"
      : `${halos.drawn} signs drawn with their halos over the light, ${halos.written} of their ${halos.whole} cells `
        + `written, ${halos.crowded} crowded`);
  const holds = (later) => leans(later, "r") >= LIT_LEANS
    && Math.abs(later.luma - seen.pinkFloor.luma) <= seen.pinkFloor.luma / 10;
  expect(holds(frozen) && holds(stepped), "the signs' light holds while the game's ticks are frozen, and stepped",
    `floor by the heart ${rgb(seen.pinkFloor)}, ${rgb(frozen)} frozen 60 ticks, ${rgb(stepped)} once 20 stepped`);
}

// With Luminel, a sign of eight lights, four to each of its two cells, lights a white alcove as a sign of one light to
// each cell does, its lights sharing each cell's game light by length where the other's stands in for it whole: the
// wall beside it, the floor in front, and the floor behind a fin of wall round a corner from the signs each within
// a sixth (or 12 luma) of the other's; and, told in numbers, the wall just under the sign, which the eight's nearest
// tubes light most. Each alcove 24 blocks from the other, past the signs' reach, at midnight, screenshotted.
function checkSignShared(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 100;
  must(node, "server time set midnight; server weather clear");
  const eight = alcove(node, PINK_EIGHT, x - 12, y, row, "sign-shared-eight");
  const two = alcove(node, PINK_TWO, x + 12, y, row, "sign-shared-two");
  must(node, "camera reset; server time set noon");
  const near = (probe) => Math.abs(eight[probe].luma - two[probe].luma) <= Math.max(12, two[probe].luma / 6);
  const rgb = ({ r, g, b }) => `${Math.round(r)},${Math.round(g)},${Math.round(b)}`;
  const told = (probe) => `${probe} ${rgb(eight[probe])} against ${rgb(two[probe])}`;
  expect(["wall", "floor", "corner"].every(near) && leans(two.floor, "r") >= LIT_LEANS,
    "with Luminel, a sign of eight lights sharing its cells' light lights an alcove as one light to each cell does",
    ["wall", "floor", "corner", "under"].map(told).join(", "));
}

/**
 * A white alcove round the wall block at x y row, with a fin of wall a block deep a block east of a design two blocks
 * across hung on it, seen from the south-east: the colors of the wall beside the sign, the floor in front of it, the
 * floor behind the fin, round a corner from it, and the wall just under the sign's west cell; screenshotted.
 */
function alcove(node, design, x, y, row, name) {
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 6} ${y + 4} ${row} minecraft:white_concrete; `
    + `server fill ${x - 4} ${y - 1} ${row + 1} ${x + 6} ${y - 1} ${row + 7} minecraft:white_concrete`);
  hangSquare(node, design, x, y + 1, row);
  must(node, `server fill ${x + 3} ${y} ${row + 1} ${x + 3} ${y + 3} ${row + 1} minecraft:white_concrete; `
    + `server tp @p ${x + 1.5} ${y} ${row + 12.5} 180 0; `
    + `camera at ${x + 6},${y + 2.5},${row + 7} look ${x + 2},${y + 1},${row + 1}; wait 60t`);
  screenshot(node, name);
  return must(node, `pixels wall=@${x - 1.5},${y + 1.5},${row + 1.02} floor=@${x + 1},${y + 0.02},${row + 2.5} `
    + `corner=@${x + 4.5},${y + 0.02},${row + 1.5} under=@${x + 0.5},${y + 0.8},${row + 1.02} r=0.15`);
}

// With Luminel, a tube along the edge between a sign's two rows, both lit by it, stands in for both rows' game light:
// once the sign is hung, Luminel's status counts one light more, standing in for two blocks more. A tube along a
// sign's outer edge stands in for no block beyond it: a sign of one block hung over a sea lantern, its tube along its
// bottom edge, counts one light more for one block more, its own. Every count is read from the same place in front of
// the wall: Luminel stands lights in only so far from the camera (48 blocks at least), so one read from elsewhere
// counts other checks' signs in or out; and each 60 ticks after the camera comes there, as the first comes from
// furthest off. Screenshotted.
function checkSignEdge(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 144;
  must(node, `server fill ${x - 3} ${y} ${row} ${x + 3} ${y + 4} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  const view = `server tp @p ${x + 0.5} ${y} ${row + 6.5} 180 0; camera at ${x + 0.5},${y + 2},${row + 5} `
    + `look ${x + 0.5},${y + 2},${row + 1}`;
  must(node, `${view}; wait 60t`);
  const before = standIns(node);
  hangSquare(node, PINK_EDGE, x, y + 1, row);
  must(node, `${view}; wait 60t`);
  const after = standIns(node);
  screenshot(node, "sign-edge");
  must(node, "camera reset; server time set noon");
  expect(after.lights - before.lights === 1 && after.blocks - before.blocks === 2,
    "with Luminel, a tube along the edge between a sign's rows stands in for both rows' light",
    `Luminel's stand-ins ${before.text || "unread"} before it was hung, ${after.text || "unread"} after`);
  // The sea lantern in front of the wall, where the sign's cell below it would be.
  must(node, `server setblock ${x + 2} ${y + 1} ${row + 1} minecraft:sea_lantern; wait 20t`);
  const lantern = standIns(node);
  hangSquare(node, PINK_BOTTOM, x + 2, y + 2, row);
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 6.5} 180 0; wait 60t`);
  const bottom = standIns(node);
  expect(bottom.lights - lantern.lights === 1 && bottom.blocks - lantern.blocks === 1,
    "with Luminel, a tube along a sign's outer edge stands in for no block beyond it",
    `Luminel's stand-ins ${lantern.text || "unread"} before the sign over the sea lantern was hung, `
      + `${bottom.text || "unread"} after`);
}

/** What Luminel's status says of its stand-ins now: so many lights standing in, for so many blocks, as it says it. */
function standIns(node) {
  const since = now(node);
  must(node, "cmd luminel status");
  const text = said(node, since, "*lights*").map((row) => row.text).join(" ");
  const [said_, lights, blocks] = text.match(/(\d+) lights for (\d+) blocks/) ?? [];
  return { lights: Number(lights), blocks: Number(blocks), text: said_ ?? "" };
}

/** What Neon Art's Blockpilot command says of the open designer: where its grid and palette lie, what it holds. */
function designer(node) {
  const [report] = send(node, "?neonart:designer");
  return report.ok === false ? { open: false, err: report.err } : report;
}

/** What Neon Art's Blockpilot command says of the design the sign in the main hand carries. */
function held(node) {
  const [report] = send(node, "?neonart:held");
  return report;
}

/** Where a pixel of the open design lies on the screen, from the designer's report: pixels count up from the bottom. */
function onGrid(report, [px, py]) {
  const [left, top] = report.grid.split(",").map(Number);
  const up = Number(report.pixels.split(",")[1]);
  return [left + px * report.scale, top + (up - py) * report.scale];
}

/** Clicks the designer's buttons by their labels, each in turn. */
function clickButtons(node, ...labels) {
  for (const label of labels) {
    const rows = must(node, "screen").rows ?? [];
    const button = rows.find((row) => row.kind === "button" && row.label === label);
    if (!button) {
      const shown = rows.filter((row) => row.kind === "button").map((row) => row.label).join(", ");
      throw new Error(`no ${label} button on the screen, which shows ${shown || "none"}`);
    }
    must(node, `click ${button.key}; wait 3t`);
  }
}

/**
 * Clicks an option of the designer's open menu by its label: the last button of the label, as a menu's options come
 * after the button it opened from, which may show the same.
 */
function clickOption(node, label) {
  must(node, `click ${menuOption(node, label).key}; wait 3t`);
}

/** Puts the mouse on the open menu's option with a label and reads the designer, the hint saying what it does. */
function hoverOption(node, label) {
  const [left, top, across, up] = menuOption(node, label).bounds;
  must(node, `cursor ${left + Math.floor(across / 2)},${top + Math.floor(up / 2)}; wait 3t`);
  return designer(node);
}

// The open menu's option with a label: the last button with it, as the menu is added after its own button.
function menuOption(node, label) {
  const rows = must(node, "screen").rows ?? [];
  const option = rows.filter((row) => row.kind === "button" && row.label === label).at(-1);
  if (!option) {
    throw new Error(`no ${label} option on the screen, which shows ${rows.map((row) => row.label).join(", ")}`);
  }
  return option;
}

/** Presses Tab until the designer's hint names a control, 40 times at most: how many it took, or 0 if it never did. */
function tabTo(node, name) {
  for (let tabs = 1; tabs <= 40; tabs++) {
    must(node, "key press tab; wait 2t");
    if (designer(node).said.startsWith(name)) {
      return tabs;
    }
  }
  return 0;
}

/** Clicks the designer's grid at pixels of the design, each in turn. */
function clickPixels(node, points) {
  const report = designer(node);
  for (const point of points) {
    must(node, `click ${onGrid(report, point).join(",")}; wait 3t`);
  }
}

// The designer (docs/backlog/05-designer.md), played: a blank Neon Sign used in the air opens it; a diamond drawn by
// clicking its corners and the first again closes into a loop, its tube shown reaching the mouse before the fourth
// corner's click; a swatch picked, a zigzag drawn in it and finished
// with Enter; Undo takes the zigzag away and Redo puts it back; Done saves both tubes into the sign in hand, in their
// colors, and the sign then hangs on a wall. With the game's ticks frozen, an edit 20 ticks after the last still
// saves, as the server counts its own ticks. Screenshotted with the designer open and the sign hung.
function checkDesigner(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 56;
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 4} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0; server tp @p ${x + 0.5} ${y} ${row + 4.5} 180 -90; `
    + "wait 5t; mouse click right; wait 10t");
  const opened = designer(node);
  expect(opened.open === true && opened.tubes === 0 && opened.tool === "draw",
    "a blank Neon Sign used in the air opens the designer, drawing on a blank design",
    opened.open ? `${opened.pixels} pixels, ${opened.tubes} tubes, ${opened.tool}` : `not open ${opened.err ?? ""}`);
  if (opened.open !== true) {
    return;
  }
  clickPixels(node, [[4, 8], [8, 12], [12, 8]]);
  const reaching = hoverPixel(node, opened, [8, 4]);
  clickPixels(node, [[8, 4], [4, 8]]);
  const looped = designer(node);
  clickSwatch(node, opened, CYAN_SWATCH);
  clickPixels(node, [[16, 4], [20, 12], [24, 4], [28, 12]]);
  must(node, "key press enter; wait 3t");
  const zigzag = designer(node);
  screenshot(node, "designer-open");
  clickButtons(node, "Undo");
  const undone = designer(node);
  clickButtons(node, "Redo", "Done");
  must(node, "wait 10t");
  const saved = held(node);
  expect(looped.tubes === 1 && looped.points === 4 && zigzag.tubes === 2 && zigzag.color === "#1FE6FF"
    && undone.tubes === 1 && saved.tubes === 2 && saved.colors === "#FF5CB4,#1FE6FF",
  "a loop and a zigzag drawn, undone and redone, are saved into the sign by Done, in their colors",
  `${looped.tubes} tube of ${looped.points} points closed, ${zigzag.tubes} tubes with the zigzag in `
      + `${zigzag.color}, ${undone.tubes} once undone; the sign carries ${saved.tubes} tubes in ${saved.colors}`);
  expect(reaching.drawing === 3 && reaching.shownPoints === 4 && reaching.tubes === 0,
    "the tube being drawn shows reaching the mouse, where a click would lay its next point, before the click",
    `${reaching.drawing} points laid, ${reaching.shownPoints} shown, ${reaching.tubes} tubes in the design`);
  // Each open aims straight up again: the cursor's moves on the designer can turn the camera as the screen closes.
  must(node, "server tick freeze; wait 5t");
  openDesigner(node, x, y, row);
  clickButtons(node, "Draw");
  clickPixels(node, [[4, 2], [8, 2]]);
  must(node, "key press enter; wait 3t");
  clickButtons(node, "Done");
  must(node, "wait 20t");
  openDesigner(node, x, y, row);
  clickButtons(node, "Draw");
  clickPixels(node, [[4, 14], [8, 14]]);
  must(node, "key press enter; wait 3t");
  clickButtons(node, "Done");
  must(node, "wait 10t");
  const frozen = held(node);
  must(node, "server tick unfreeze; wait 5t");
  expect(frozen.tubes === 4, "with the game's ticks frozen, two edits 20 ticks apart are both saved",
    `the sign carries ${frozen.tubes} tubes after two more edits, 4 if both saved`);
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 3.5} 180 0; wait 5t; use ${x},${y + 1},${row}; wait 10t; `
    + `server tp @p ${x + 0.5} ${y} ${row + 5.5} 180 0; wait 40t`);
  screenshot(node, "designer-hung");
  must(node, "server time set noon");
}

// The start of the hint the designer gives for a point that would lay a tube along another (8668ae4).
const ALONG_HINT = "Too close along another tube";

// Tubes pressing into each other refused in the designer: a tube drawn across the grid; a second begun a pixel from
// it, with Shift, and reaching along it, its next point's marker dashed and the hint saying why, a click there laying
// nothing; then reaching across it, at a slant, laid, and finished, the two tubes crossing. Cancel leaves the sign as
// it was. Screenshotted refused and crossed.
function checkClash(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  send(node, "?server clear @p");
  must(node, `server time set midnight; server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x + 20, y, z - 56);
  if (opened.open !== true) {
    expect(false, "a blank sign opens the designer", `not open ${opened.err ?? ""}`);
    return;
  }
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t; key down left.shift; wait 2t");
  clickPixels(node, [[4, 9]]);
  const along = hoverPixel(node, opened, [28, 9]);
  screenshot(node, "clash-refused");
  clickPixels(node, [[28, 9]]);
  const clicked = designer(node);
  must(node, "key up left.shift; wait 2t");
  const across = hoverPixel(node, opened, [16, 0]);
  clickPixels(node, [[16, 0]]);
  must(node, "key press enter; wait 3t");
  const crossed = designer(node);
  const [width, height] = opened.screen.split(",").map(Number);
  must(node, `cursor ${Math.floor(width / 2)},${height - 4}; wait 3t`);
  screenshot(node, "clash-crossed");
  clickButtons(node, "Cancel");
  must(node, "wait 5t");
  expect(along.said.startsWith(ALONG_HINT) && along.drawing === 1 && clicked.drawing === 1,
    "a tube reaching along another a pixel from it is refused, said why, and a click there lays nothing",
    `the hint says "${along.said}"; ${along.drawing} point drawn, ${clicked.drawing} after the click`);
  expect(!across.said.startsWith(ALONG_HINT) && crossed.tubes === 2 && crossed.points === 4,
    "the same tube reaching across the other at a slant is laid, and the two tubes cross",
    `the hint says "${across.said}"; ${crossed.tubes} tubes of ${crossed.points} points once finished`);
}

/**
 * The platform's shortcut modifier as the game names it: Cmd (the game's left.win) on a Mac, Ctrl elsewhere. A chord
 * with it presses keys by the game's names, their places on a US keyboard, while the designer reads the letter the
 * host's layout types: `z` undoes only where the layout types Z at the US Z (US and UK; not German or French).
 */
const SHORTCUT = process.platform === "darwin" ? "left.win" : "left.control";

/** Opens the designer for the sign in hand by using it in the air, looking straight up; what it then reports. */
function openDesigner(node, x, y, row) {
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 4.5} 180 -90; wait 5t; mouse click right; wait 10t`);
  return designer(node);
}

/**
 * The labels of the open designer's widgets that reach past an edge of its screen or into its padding, and of each two
 * that overlap, as one+other.
 */
function offScreen(node, report) {
  const [width, height] = report.screen.split(",").map(Number);
  const pad = 6;
  const rows = (must(node, "screen").rows ?? []).filter((row) => row.bounds);
  const name = (row) => row.label ?? row.kind;
  const off = rows.filter(({ bounds: [left, top, across, up] }) => left < pad || top < pad
    || left + across > width - pad || top + up > height - pad).map(name);
  const pairs = rows.flatMap((row, i) => rows.slice(i + 1).filter((other) => overlaps(row.bounds, other.bounds))
    .map((other) => `${name(row)}+${name(other)}`));
  return [...off, ...pairs];
}

/** Whether two boxes on the screen, each as [left, top, across, up], overlap. */
function overlaps(a, b) {
  return a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3];
}

/**
 * Whether the open designer fits its screen: the grid at a pixel's scale of one or more, clear of its columns and above
 * the hint; the hint's lines within the screen's width; the title within the room between the buttons, or left out.
 */
function gridFits(report) {
  const [left, top] = report.grid.split(",").map(Number);
  const [across, up] = report.pixels.split(",").map(Number);
  const [width] = report.screen.split(",").map(Number);
  const [paletteLeft] = report.palette.split(",").map(Number);
  const [, widest] = report.hint.split(",").map(Number);
  const [roomLeft, roomTop, roomRight, roomBottom] = report.room.split(",").map(Number);
  const [titleLeft, titleRight, from, to] = report.title.split(",").map(Number);
  const titled = titleRight === 0 || titleLeft >= from && titleRight <= to;
  return report.scale >= 1 && left >= roomLeft && top >= roomTop && left + across * report.scale <= roomRight
    && top + up * report.scale <= roomBottom && paletteLeft < width && widest <= width - 12 && titled;
}

// Several tubes selected in the designer: three bars drawn on a blank sign opened in the air; in Edit, the shortcut
// and A selecting all three, a drag from the middle one carrying them all, a plain click on the top one selecting it
// alone, and a drag from the grid's empty space boxing in the two it crosses, their brackets screenshotted. Cancel
// leaves the sign blank.
function checkDesignerSelect(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 96;
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, row);
  if (opened.open !== true) {
    expect(false, "several tubes selected in the designer", "the designer did not open");
    return;
  }
  for (const bar of [4, 8, 12]) {
    clickPixels(node, [[4, bar], [28, bar]]);
    must(node, "key press enter; wait 3t");
  }
  clickButtons(node, "Edit");
  must(node, `key press ${SHORTCUT}+a; wait 3t`);
  const all = designer(node);
  must(node, `drag left ${onGrid(all, [16, 8]).join(",")} ${onGrid(all, [20, 8]).join(",")} 10t; wait 3t`);
  const carried = designer(node);
  const top = onGrid(carried, [20, 12]).join(",");
  must(node, `click ${top}; wait 3t`);
  const alone = designer(node);
  must(node, `drag left ${onGrid(alone, [2, 2]).join(",")} ${onGrid(alone, [24, 10]).join(",")} 10t; wait 3t`);
  const boxed = designer(node);
  screenshot(node, "designer-select");
  clickButtons(node, "Cancel");
  must(node, "wait 10t");
  const kept = held(node);
  expect(opened.tubes === 0 && all.chosen === "0,1,2" && carried.chosen === "0,1,2" && carried.shape === "8,8 32,8"
    && alone.chosen === "2" && boxed.chosen === "0,1" && boxed.marked !== "" && kept.size === "blank",
  "the shortcut and A select every tube, a drag from one carries them all, a click selects one alone, and a drag "
    + "from empty space boxes in the tubes it crosses",
  `all: ${all.chosen}; carried: ${carried.chosen}, the middle at ${carried.shape}; clicked: ${alone.chosen}; `
      + `boxed: ${boxed.chosen}, marked ${boxed.marked || "none"}; the sign ${kept.size} after Cancel`);
}

// A line longer than the 32 characters a typed line holds, in letters the tube font draws.
const LONG_LINE = "WELCOME TO THE NEON BAR HAVE FUN TONIGHT";

// Copy, cut, paste and duplicate in the designer (F25), the player's clipboard put back after. On a blank sign opened
// in the air, two bars drawn, the lower selected in Edit and copied with the shortcut and C: the clipboard holds a
// clip of one tube. Pasted, it floats on its original, clashing, and a click there does nothing; the mouse moved two
// snaps' worth right carries it clear, an arrow a snap up, and a click drops it, Edit in hand, it selected: one undo
// step, redone. Duplicated, the lower bar floats, the clipboard left as it was, and Escape drops it, the designer
// staying open and its discard not asking. The upper bar cut: gone, on the clipboard. A right click on the lower bar
// opens the edit menu, each option naming its key, none greyed, and its Duplicate floats the bar; Shift+F10 opens the
// menu too, and Down twice and Enter pick its Paste, the cut bar floating where it was. Done saves two tubes. On a
// blank sign of 3 × 2, the cut bar pasted floats where it was copied, landing, and Enter drops it; Done saves it. Text
// holding no clip pastes nothing, saying so, and a line of it longer than a typed line holds, pasted while typing,
// types the part that fits, saying so. Screenshotted refused, floating clear, and with the menu open.
function checkCopyPaste(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 108;
  const [kept] = send(node, "?neonart:clipboard");
  const base64 = (text) => Buffer.from(text, "utf8").toString("base64");
  const mac = process.platform === "darwin";
  const [shortcutName, deleteName] = mac ? ["Cmd", "\u232b"] : ["Ctrl", "Del"];
  const report = {};
  try {
    send(node, "?server clear @p");
    must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
    if (openDesigner(node, x, y, row).open !== true) {
      expect(false, "tubes copied and pasted in the designer", "the designer did not open");
      return;
    }
    for (const bar of [4, 12]) {
      clickPixels(node, [[4, bar], [12, bar]]);
      must(node, "key press enter; wait 3t");
    }
    clickButtons(node, "Edit");
    clickPixels(node, [[8, 4]]);
    must(node, `key press ${SHORTCUT}+c; wait 3t`);
    report.copied = { said: designer(node).said, tubes: must(node, "neonart:clipboard").tubes };
    must(node, `key press ${SHORTCUT}+v; wait 3t`);
    clickPixels(node, [[8, 4]]);
    report.onOriginal = designer(node);
    screenshot(node, "paste-refused");
    must(node, `cursor ${onGrid(report.onOriginal, [24, 4]).join(",")}; wait 3t`);
    report.moved = designer(node).floating;
    must(node, "key press up; wait 3t");
    const clear = designer(node);
    report.clear = clear.floating;
    screenshot(node, "paste-floating");
    must(node, `click ${onGrid(clear, [24, 4]).join(",")}; wait 3t`);
    report.dropped = designer(node);
    must(node, `key press ${SHORTCUT}+z; wait 3t`);
    report.undone = designer(node).tubes;
    must(node, `key press ${SHORTCUT}+y; wait 3t`);
    report.redone = designer(node).tubes;
    clickPixels(node, [[8, 4]]);
    const before = must(node, "neonart:clipboard").text;
    must(node, `key press ${SHORTCUT}+d; wait 3t`);
    report.duplicated = designer(node).floating;
    report.clipboardKept = must(node, "neonart:clipboard").text === before;
    must(node, "key press escape; wait 3t");
    report.escaped = designer(node);
    clickPixels(node, [[8, 12]]);
    must(node, `key press ${SHORTCUT}+x; wait 3t`);
    report.cut = { tubes: designer(node).tubes, clip: must(node, "neonart:clipboard").tubes };
    const menuAt = onGrid(designer(node), [8, 4]).join(",");
    must(node, `click ${menuAt} right; wait 3t`);
    report.menu = designer(node);
    screenshot(node, "paste-menu");
    clickOption(node, "Duplicate");
    report.fromMenu = designer(node).floating;
    must(node, "key press escape; wait 3t; key press left.shift+f10; wait 3t");
    report.keyMenu = designer(node).menu;
    must(node, "key press down; wait 2t; key press down; wait 2t; key press enter; wait 3t");
    report.keyPicked = designer(node);
    must(node, "key press escape; wait 3t");
    clickButtons(node, "Done");
    must(node, "wait 10t");
    report.saved = held(node);
    send(node, "?server clear @p");
    must(node, `server give @p ${signOf({ width: 3, height: 2, backing: "none", tubes: [] })} 1; wait 5t; select 0`);
    report.other = openDesigner(node, x, y, row).pixels;
    must(node, `key press ${SHORTCUT}+v; wait 3t`);
    report.otherFloating = designer(node).floating;
    must(node, "key press enter; wait 3t");
    report.otherDropped = designer(node);
    clickButtons(node, "Done");
    must(node, "wait 10t");
    report.otherSaved = held(node);
    must(node, `neonart:clipboard_set ${base64("OPEN 24")}`);
    openDesigner(node, x, y, row);
    must(node, `key press ${SHORTCUT}+v; wait 3t`);
    report.noClip = designer(node);
    clickButtons(node, "Text");
    clickPixels(node, [[4, 24]]);
    must(node, `neonart:clipboard_set ${base64(LONG_LINE)}`);
    must(node, `key press ${SHORTCUT}+v; wait 3t`);
    report.lined = designer(node);
    clickButtons(node, "Cancel");
    must(node, "wait 5t");
  } finally {
    // Put back only what was read: a clipboard not read is left as the play left it, not emptied.
    if (typeof kept?.text === "string") {
      send(node, `?neonart:clipboard_set ${kept.text || "-"}`);
    }
  }
  const words = ["Cut", "Copy", "Paste", "Duplicate"].map((name, i) => `${name}  ${shortcutName}+${"XCVD"[i]}`)
    .concat(`Delete  ${deleteName}`).join("|");
  expect(report.copied.tubes === 1 && report.copied.said === "Copied a tube"
    && report.onOriginal.floating === "0,0,clashes,1" && report.onOriginal.tubes === 2
    && report.moved === "16,0,set,1" && report.clear === "16,4,set,1" && report.dropped.floating === ""
    && report.dropped.tubes === 3 && report.dropped.chosen === "2" && report.dropped.tool === "edit"
    && report.undone === 2 && report.redone === 3,
  "a tube copied pastes floating, refused on its original, moved by the mouse and an arrow, and dropped by a click, "
    + "one undo step",
  `copied: "${report.copied.said}", the clipboard holding ${report.copied.tubes}; on its original `
    + `${report.onOriginal.floating}, ${report.onOriginal.tubes} tubes after a click there; moved ${report.moved}, `
    + `nudged ${report.clear}; dropped: ${report.dropped.tubes} tubes, ${report.dropped.chosen} selected in `
    + `${report.dropped.tool}; undone ${report.undone}, redone ${report.redone}`);
  expect(report.duplicated === "0,0,clashes,1" && report.clipboardKept && report.escaped.open === true
    && report.escaped.floating === "" && !report.escaped.said.includes("throw away")
    && report.cut.tubes === 2 && report.cut.clip === 1 && report.menu.menu === words && report.menu.chosen === "0"
    && report.fromMenu === "0,0,clashes,1" && report.keyMenu === words && report.keyPicked.menu === ""
    && report.keyPicked.floating === "0,0,set,1" && report.saved.size === "2x1" && report.saved.tubes === 2,
  "duplicate floats the selection leaving the clipboard, Escape drops it and keeps the designer open, cut takes a "
    + "tube onto the clipboard, and the right-click menu and Shift+F10 offer each with its key, the arrows and Enter "
    + "picking one",
  `duplicated ${report.duplicated}, clipboard ${report.clipboardKept ? "kept" : "changed"}; after Escape open `
    + `${report.escaped.open}, floating "${report.escaped.floating}", hint "${report.escaped.said}"; cut: `
    + `${report.cut.tubes} tubes, the clipboard holding ${report.cut.clip}; menu "${report.menu.menu}" on tube `
    + `${report.menu.chosen}, its Duplicate floating ${report.fromMenu}; Shift+F10 "${report.keyMenu}", Down twice `
    + `and Enter leaving "${report.keyPicked.menu}", floating ${report.keyPicked.floating}; saved `
    + `${report.saved.size} with ${report.saved.tubes} tubes`);
  expect(report.other === "48,32" && report.otherFloating === "0,0,set,1" && report.otherDropped.tubes === 1
    && report.otherSaved.size === "3x2" && report.otherSaved.tubes === 1 && report.noClip.floating === ""
    && report.noClip.said === "The clipboard holds no tubes" && report.noClip.tubes === 1
    && report.lined.line === LONG_LINE.slice(0, 32)
    && report.lined.said === "Only part of the clipboard's line fit: a line holds 32 characters",
  "tubes cut from one sign paste into another of another size, text holding no clip pastes nothing, and a line too "
    + "long to type types the part that fits",
  `the other sign ${report.other} pixels, the paste floating ${report.otherFloating}, ${report.otherDropped.tubes} `
    + `tubes after Enter, saved ${report.otherSaved.size} with ${report.otherSaved.tubes}; plain text: floating `
    + `"${report.noClip.floating}", hint "${report.noClip.said}"; a line pasted while typing: "${report.lined.line}", `
    + `hint "${report.lined.said}"`);
}

// The designer's other tools, played. A blank sign used on a wall opens it too; the size picker, the buttons it lies
// over hidden while it is open, makes the design 4 × 2; a tube drawn, a second, and a third begun and dropped with
// Escape. Editing: a point of the first dragged, then double-clicked smooth, the tube made bold and colored green by
// its swatch, the board turned on, the second tube selected, carried whole by its glass, recolored and deleted, Clear,
// and the shortcut (Cmd+Z on a Mac, Ctrl+Z elsewhere) bringing the first back. Done saves it as edited, nothing
// reaching the sign before, and the screen lets its texture go; Cancel, and Escape, leave the sign as it was, Escape in
// the line's field only leaving it, the line dropped, and Escape after Clear asking first, the hint saying so, and
// closing when pressed again. At GUI scales 1 to 4 the grid fits the screen beside its columns and above the hint,
// which wraps between the columns, every hint clear of the buttons and fields, and the title keeps clear of the
// buttons. Screenshotted with the size picker open, while editing, and at GUI scale 4.
function checkDesignerEdit(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 64;
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 4} ${row} minecraft:white_concrete`);
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0; server tp @p ${x + 0.5} ${y} ${row + 3.5} 180 0; `
    + `wait 5t; use ${x},${y + 1},${row}; wait 10t`);
  const onWall = designer(node);
  expect(onWall.open === true, "a blank Neon Sign used on a wall opens the designer",
    onWall.open ? `${onWall.pixels} pixels` : "not open");
  if (onWall.open !== true) {
    return;
  }
  clickButtons(node, "2 × 1");
  const [pickerLeft, pickerTop, cell] = designer(node).picker.split(",").map(Number);
  must(node, `cursor ${pickerLeft + 3.5 * cell},${pickerTop + 1.5 * cell}; wait 3t`);
  screenshot(node, "designer-picker");
  const covered = designer(node).hidden.split(",");
  must(node, `click ${pickerLeft + 3.5 * cell},${pickerTop + 1.5 * cell}; wait 3t`);
  const sized = designer(node);
  expect(covered.includes("Draw") && covered.includes("Edit") && !covered.includes("Done") && sized.hidden === "",
    "the buttons the size picker lies over hide while it is open, and show again once a size is picked",
    `hidden with the picker open: ${covered.join(", ") || "none"}; after: ${sized.hidden || "none"}`);
  clickPixels(node, [[8, 8], [24, 8], [40, 16]]);
  must(node, "key press enter; wait 3t");
  clickPixels(node, [[8, 24], [24, 24]]);
  must(node, "key press enter; wait 3t");
  clickPixels(node, [[48, 24]]);
  must(node, "key press escape; wait 3t");
  const dropped = designer(node);
  clickButtons(node, "Edit");
  const editing = designer(node);
  must(node, `drag left ${onGrid(editing, [24, 8]).join(",")} ${onGrid(editing, [28, 4]).join(",")} 10t; wait 3t`);
  const dragged = designer(node);
  const corner = onGrid(editing, [28, 4]).join(",");
  must(node, `click ${corner}; click ${corner}; wait 3t`);
  const bent = designer(node);
  clickButtons(node, "Bold");
  clickSwatch(node, bent, GREEN_SWATCH);
  const typed = designer(node);
  clickButtons(node, "Board: off");
  clickPixels(node, [[16, 24]]);
  const second = designer(node);
  must(node, `drag left ${onGrid(second, [16, 24]).join(",")} ${onGrid(second, [20, 28]).join(",")} 10t; wait 3t`);
  const carried = designer(node);
  // A swatch picked (warm white, the first) recolors the second tube, and Delete then takes it.
  clickSwatch(node, second, 0);
  must(node, "key press delete; wait 3t");
  const deleted = designer(node);
  screenshot(node, "designer-edit");
  clickButtons(node, "Clear");
  const cleared = designer(node);
  must(node, `key press ${SHORTCUT}+z; wait 3t`);
  const restored = designer(node);
  expect(sized.pixels === "64,32" && dropped.tubes === 2 && dropped.drawing === 0 && dropped.open
    && dragged.shape === "8,8 28,4 40,16" && bent.shape === "8,8 28,4~ 40,16" && typed.color === "#1AFF5C"
    && typed.thickness === "bold" && second.selected === 1
    && carried.shape === "12,28 28,28" && deleted.tubes === 1
    && cleared.tubes === 0
    && restored.tubes === 1 && restored.backing === "board",
  "the size picker, Escape, a point dragged and bent, bold, a swatch, the board, a tube carried, delete, clear "
    + "and the undo shortcut each work",
  `${sized.pixels} pixels; ${dropped.tubes} tubes, ${dropped.drawing} drawn after Escape; dragged ${dragged.shape}, `
      + `bent ${bent.shape}; ${typed.thickness} in ${typed.color}; tube ${second.selected} selected, `
      + `carried to ${carried.shape}, `
      + `${deleted.tubes} left deleted, ${cleared.tubes} cleared, ${restored.tubes} undone, ${restored.backing}`);
  // The keyboard: Tab moves the focus along the controls, the hint naming the icon button it is on, and Enter presses
  // that button, as the game's buttons take Enter, rather than finishing a tube; once more puts the board back.
  const tabs = tabTo(node, "Board");
  must(node, "key press enter; wait 3t");
  const pressed = designer(node);
  must(node, "key press enter; wait 3t");
  const back = designer(node);
  expect(tabs > 0 && pressed.backing !== "board" && back.backing === "board",
    "Tab moves the keyboard's focus along the buttons, the hint naming the one it is on, and Enter presses it",
    `${tabs > 0 ? `on Board after ${tabs} Tabs` : "never on Board"}; Enter: ${pressed.backing}, again: `
      + `${back.backing}`);
  const before = held(node);
  clickButtons(node, "Done");
  must(node, "wait 10t");
  const saved = held(node);
  const closed = designer(node);
  expect(before.sign === true && before.size === "blank" && saved.size === "4x2" && saved.tubes === 1
    && saved.colors === "#1AFF5C" && saved.backing === "board" && closed.open === false && closed.textures === 0,
  "nothing reaches the sign before Done, which saves the design as edited; the designer lets its texture go",
  `before Done the sign was ${before.size}; after, it carries ${saved.size} with ${saved.tubes} tube in `
      + `${saved.colors} on ${saved.backing}; ${closed.textures} textures left`);
  openDesigner(node, x, y, row);
  clickButtons(node, "Draw");
  clickPixels(node, [[8, 24], [24, 24]]);
  must(node, "key press enter; wait 3t");
  const drawnMore = designer(node);
  clickButtons(node, "Cancel");
  must(node, "wait 10t");
  const cancelled = held(node);
  openDesigner(node, x, y, row);
  clickButtons(node, "Text");
  clickPixels(node, [[8, 14]]);
  must(node, "type OPEN; wait 3t");
  const lined = designer(node);
  must(node, `key press ${SHORTCUT}+z; wait 3t`);
  const leftField = designer(node);
  clickButtons(node, "Clear");
  must(node, "key press escape; wait 3t");
  const asked = designer(node);
  must(node, "key press escape; wait 10t");
  const escaped = held(node);
  const shut = designer(node);
  expect(drawnMore.tubes === 2 && cancelled.tubes === 1 && escaped.tubes === 1 && shut.open === false,
    "Cancel, and Escape with no tube being drawn, close the designer and leave the sign as it was",
    `${drawnMore.tubes} tubes drawn, ${cancelled.tubes} kept on Cancel; cleared, ${escaped.tubes} kept on Escape`);
  expect(lined.line === "OPEN" && lined.typing !== "" && leftField.open === true && leftField.line === ""
    && leftField.typing === "" && leftField.tubes === 1 && asked.open === true && asked.tubes === 0
    && asked.said.startsWith("Press Escape again"),
  "the shortcut's Z throws away what is typed on the board, nothing set; after a change, Escape asks before it "
      + "throws it away",
  `typed ${lined.line || "nothing"}, then the shortcut's Z: ${leftField.open ? "open" : "closed"} with `
      + `${leftField.line || "nothing typed"}, ${leftField.tubes} tube; cleared, then Escape: `
      + `${asked.open ? "open" : "closed"}, hint `
      + `"${asked.said}"; then Escape: ${shut.open ? "open" : "closed"}`);
  const scales = [];
  for (const scale of [1, 2, 3, 4]) {
    must(node, `option guiScale ${scale}; wait 5t`);
    const shown = openDesigner(node, x, y, row);
    const off = shown.open ? offScreen(node, shown) : [];
    scales.push(`${scale}: ${shown.open ? `${shown.scale} a pixel in ${shown.screen}, hint ${shown.hint}, `
      + `title ${shown.title}${shown.crowded ? `, a hint over ${shown.crowded}` : ""}`
      + `${off.length ? `, off the screen or overlapping: ${off.join(", ")}` : ""}` : "not open"}`
      + (shown.open && gridFits(shown) && !shown.crowded && !off.length ? "" : " (does not fit)"));
    if (scale === 4) {
      screenshot(node, "designer-gui-scale-4");
    }
    must(node, "key press escape; wait 5t");
  }
  must(node, "option guiScale 0; wait 5t");
  const after = designer(node);
  expect(scales.every((line) => !line.includes("not open") && !line.includes("does not fit")) && after.textures === 0,
    "at GUI scales 1 to 4 the designer fits: grid beside its columns and above the hint, hint and title within the "
      + "screen, every hint clear of the buttons and fields, every widget clear of the screen's edges and of each "
      + "other, its texture let go each time",
    `${scales.join("; ")}; ${after.textures} textures left`);
}

/** A 2×1 sign: a pink tube across its left block, a warm white one across its right. */
const PINK_AND_WHITE = {
  width: 2, height: 1, backing: "none", tubes: [
    { points: [[2, 8], [14, 8]], closed: false, color: PINK },
    { points: [[18, 8], [30, 8]], closed: false, color: 0xFFE6C4 },
  ],
};

/** What Neon Art's Blockpilot command says of the sign hung at a block, by any of its cells. */
function placed(node, [x, y, z]) {
  return must(node, `neonart:placed ${x},${y},${z}`);
}

// Editing a hung sign (F17), at midnight on a white wall: a sneak-use with both hands empty opens the designer on its
// design, its size fixed (the size button opens no picker); its pink tube, in a color the palette no longer offers,
// selected, the hint saying so, and recolored blue, Done saves it on the wall. Opened again, cleared and cancelled, the
// sign keeps it; a sneak-use with a stick in hand uses the stick and opens nothing. Opened, cleared and Done from 20
// blocks away, nothing is saved and the player is told they are too far; in adventure mode a sneak-use opens nothing
// and tells them they can't build there. Screenshotted before, in the designer, and after.
function checkSignEdit(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 80;
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 4} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  hangSquare(node, PINK_AND_WHITE, x, y + 1, row);
  const cell = [x, y + 1, row + 1];
  const front = `server tp @p ${x + 0.5} ${y} ${row + 4.5} 180 0; wait 20t`;
  send(node, "?server clear @p");
  must(node, front);
  screenshot(node, "sign-edit-before");
  const before = placed(node, cell);
  must(node, `use ${cell.join(",")} sneak; wait 10t`);
  const opened = designer(node);
  expect(opened.open === true && opened.fixed === true && opened.pixels === "32,16" && opened.tubes === 2,
    "a sneak-use with both hands empty opens the designer on a hung sign's design, its size fixed",
    opened.open ? `${opened.pixels} pixels, ${opened.tubes} tubes, fixed ${opened.fixed}` : "not open");
  if (opened.open !== true) {
    return;
  }
  clickButtons(node, "2 × 1");
  const noPicker = designer(node);
  clickPixels(node, [[8, 8]]);
  const older = designer(node);
  clickSwatch(node, opened, BLUE_SWATCH);
  const recolored = designer(node);
  screenshot(node, "sign-edit-open");
  clickButtons(node, "Done");
  must(node, "wait 20t");
  const saved = placed(node, cell);
  const olderSaid = older.said ?? "";
  expect(before.colors === "#FF2D95,#FFE6C4" && noPicker.picker === "" && recolored.selected === 0
    && olderSaid.startsWith("This tube keeps an older color") && saved.size === "2x1"
    && saved.colors === "#2E6BFF,#FFE6C4",
  "its pink tube, in a color the palette no longer offers, selected and recolored blue, the hint saying it keeps an "
    + "older color till then, and Done saves the design on the wall",
  `hung ${before.colors}; the size button opened ${noPicker.picker || "no picker"}; tube ${recolored.selected} `
      + `selected, the hint "${olderSaid}"; the sign now ${saved.size} in ${saved.colors}`);
  must(node, front);
  screenshot(node, "sign-edit-after");
  must(node, `use ${cell.join(",")} sneak; wait 10t`);
  clickButtons(node, "Clear", "Cancel");
  must(node, "wait 10t");
  const cancelled = placed(node, cell);
  must(node, `server give @p minecraft:stick 1; wait 5t; select 0; use ${cell.join(",")} sneak; wait 10t`);
  const withStick = designer(node);
  expect(cancelled.colors === "#2E6BFF,#FFE6C4" && withStick.open === false,
    "Cancel leaves the hung sign as it was, and a sneak-use with something in hand opens nothing",
    `after Clear and Cancel the sign is in ${cancelled.colors}; with a stick the designer is `
      + `${withStick.open ? "open" : "shut"}`);
  send(node, "?server clear @p");
  must(node, `${front}; use ${cell.join(",")} sneak; wait 10t`);
  clickButtons(node, "Clear");
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 20.5} 180 0; wait 10t`);
  const farSince = now(node);
  clickButtons(node, "Done");
  const tooFar = said(node, farSince, "*far*").length;
  const keptFar = placed(node, cell);
  must(node, `server gamemode adventure @p; ${front}`);
  const deniedSince = now(node);
  must(node, `use ${cell.join(",")} sneak; wait 10t`);
  const denied = said(node, deniedSince, "*build*").length;
  const deniedOpen = designer(node).open;
  must(node, "server gamemode creative @p");
  expect(tooFar > 0 && keptFar.colors === "#2E6BFF,#FFE6C4" && denied > 0 && deniedOpen === false,
    "an edit from too far is not saved and says so, and a player who can't build there is told and shown nothing",
    `from 20 blocks: ${tooFar} message(s) of being too far, the sign in ${keptFar.colors}; in adventure mode: `
      + `${denied} message(s) of not building, the designer ${deniedOpen ? "open" : "shut"}`);
  must(node, "server time set noon");
}

// The shapes the shapes check places, in its boxes' order: every frame, then three symbols; and those that place more
// tubes than one.
const SHAPES_PLACED = ["rectangle", "rounded_rectangle", "double_rectangle", "circle", "oval", "hexagon", "diamond",
  "octagon", "banner", "speech_bubble", "heart", "star", "arrow"];
const SHAPE_TUBES = { double_rectangle: 2, arrow: 2 };

/** The middle of a shape's cell in the open designer's shapes panel, x,y, as Neon Art's Blockpilot command says. */
function shapeCell(node, name) {
  const report = must(node, `neonart:shape ${name}`);
  if (report.open !== true) {
    throw new Error(`the shapes panel is shut, looking for the ${name}`);
  }
  return report.at;
}

// The palette's fifteen colors in its order, and a 4 × 2 sign of fifteen upright bars, one in each.
const PALETTE_COLORS = [0xFFD8A8, 0xFF3A1A, 0xFF7A10, 0xFFB000, 0xFFE81A, 0xA8FF1A, 0x1AFF5C, 0x00FFC4, 0x1FE6FF,
  0x2E6BFF, 0x6A1BFF, 0xB13CFF, 0xFF2BD6, 0xFF5CB4, 0xFF2D6E];
const SPECTRUM = {
  width: 4, height: 2, backing: "none",
  tubes: PALETTE_COLORS.map((color, k) => ({ points: [[4 + 4 * k, 4], [4 + 4 * k, 28]], closed: false, color })),
};
const hexOf = (rgb) => `#${rgb.toString(16).toUpperCase().padStart(6, "0")}`;

// The palette's fifteen colors and no other: the designer a blank sign opens shows them three to a row, a new design
// pink, the swatch under the mouse named in the hint, and no hex field among its widgets. Then the fifteen hung on a
// black wall at midnight, a bar in each, twice: always on, and on while powered with nothing powering it, so dark.
// Screenshotted: the designer with the mouse on Rose, the two signs, each close up, and both again at noon.
function checkPalette(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 232;
  send(node, "?server clear @p");
  must(node, `server weather clear; server time set midnight; server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, row + 12);
  if (opened.open !== true) {
    expect(false, "a blank Neon Sign used in the air opens the designer", `not open ${opened.err ?? ""}`);
    return;
  }
  must(node, `cursor ${swatchMiddle(opened, PALETTE_COLORS.length - 1)}; wait 3t`);
  const rose = designer(node);
  screenshot(node, "palette-designer");
  const labels = (must(node, "screen").rows ?? []).map((one) => one.label ?? "");
  must(node, "key press escape; wait 5t");
  must(node, `server fill ${x - 6} ${y} ${row} ${x + 5} ${y + 3} ${row} minecraft:black_concrete`);
  hangSquare(node, SPECTRUM, x - 5, y + 1, row);
  hangSquare(node, { ...SPECTRUM, switching: "on_while_powered" }, x + 1, y + 1, row);
  const lit = placed(node, [x - 5, y + 1, row + 1]);
  const dark = placed(node, [x + 1, y + 1, row + 1]);
  const litGlow = must(node, `neonart:glow ${x - 5},${y + 1},${row + 1}`);
  const darkGlow = must(node, `neonart:glow ${x + 1},${y + 1},${row + 1}`);
  must(node, `server clear @p; server tp @p ${x + 0.5} ${y} ${row + 10.5} 180 0; `
    + `camera at ${x},${y + 2},${row + 8} look ${x},${y + 2},${row + 1}; wait 40t`);
  screenshot(node, "palette-midnight");
  must(node, `camera at ${x - 3},${y + 2},${row + 4} look ${x - 3},${y + 2},${row + 1}; wait 10t`);
  screenshot(node, "palette-lit");
  must(node, `camera at ${x + 3},${y + 2},${row + 4} look ${x + 3},${y + 2},${row + 1}; wait 10t`);
  screenshot(node, "palette-dark");
  must(node, `server time set noon; camera at ${x},${y + 2},${row + 8} look ${x},${y + 2},${row + 1}; wait 20t`);
  screenshot(node, "palette-noon");
  must(node, "camera reset");
  takeDown(node, [[[x - 6, y, row], [x + 5, y + 3, row + 1]]]);
  const colors = PALETTE_COLORS.map(hexOf).join(",");
  expect(opened.color === hexOf(PALETTE_COLORS[13]) && rose.said === "Rose"
    && !labels.some((label) => /hex/i.test(label)),
  "the designer offers the palette's fifteen colors alone, three to a row (the fifteenth named Rose where the third "
    + "of the fifth row lies), a new design pink and no hex field",
  `a new design in ${opened.color}, the last swatch named "${rose.said}", widgets ${labels.join("|")}`);
  expect(lit.tubes === 15 && lit.colors === colors && dark.colors === colors && litGlow.on === true
    && darkGlow.on === false,
  "a sign of a bar in each of the fifteen colors hangs lit, and dark while on while powered is unpowered",
  `lit: ${lit.tubes} tubes in ${lit.colors}, on ${litGlow.on}; dark: ${dark.tubes}, on ${darkGlow.on}`);
}

// The palette's swatches to a row, as DesignerLayout lays them, and those the checks pick by their place in it.
const SWATCHES_ACROSS = 3;
const RED_SWATCH = 1;
const GREEN_SWATCH = 6;
const CYAN_SWATCH = 8;
const BLUE_SWATCH = 9;

/** Clicks one of the open designer's swatches, by its place in the palette. */
function clickSwatch(node, report, index) {
  must(node, `click ${swatchMiddle(report, index)}; wait 3t`);
}

/** The middle of one of the open designer's swatches, by its place in the palette, as x,y. */
function swatchMiddle(report, index) {
  const [left, top] = report.palette.split(",").map(Number);
  const half = Math.floor((report.step - 2) / 2);
  return `${left + (index % SWATCHES_ACROSS) * report.step + half},`
    + `${top + Math.floor(index / SWATCHES_ACROSS) * report.step + half}`;
}

/**
 * Picks each of the shapes from the panel and drags its box on the open designer's 8 × 3 grid, 12 pixels a side, eight
 * to a row from the top left, each in a swatch of its own (skipping blue), the arrow dragged leftward: what went
 * otherwise than placed, and the arrow's head as placed.
 */
function placeShapes(node, sized) {
  const missed = [];
  let tubes = 0;
  let arrowHead = "";
  for (const [i, name] of SHAPES_PLACED.entries()) {
    clickSwatch(node, sized, i < BLUE_SWATCH ? i : i + 1);
    clickButtons(node, "Shapes");
    must(node, `click ${shapeCell(node, name)}; wait 3t`);
    const [left, top] = [(i % 8) * 16, 48 - Math.floor(i / 8) * 16];
    const box = name === "arrow" ? [[left + 12, top], [left, top - 12]] : [[left, top], [left + 12, top - 12]];
    must(node, `drag left ${box.map((corner) => onGrid(sized, corner).join(",")).join(" ")} 10t; wait 3t`);
    const shown = designer(node);
    tubes += SHAPE_TUBES[name] ?? 1;
    if (shown.tubes !== tubes || shown.holding !== name || shown.tool !== "shape") {
      missed.push(`${name}: ${shown.tubes} tubes holding ${shown.holding} with ${shown.tool}`);
    }
    arrowHead = name === "arrow" ? shown.shape : arrowHead;
  }
  return { missed, tubes, arrowHead };
}

// The shapes panel (F06), at midnight on a white wall: a blank Neon Sign used in the air opens the designer, made 8 × 3
// by the size picker. The Shapes button opens the panel over the grid, each shape a glowing picture in the next tube's
// look, and the mouse resting on the heart says its name in the hint; a swatch and Bold picked with it open leave it
// open, its pictures painted again in the look. Every frame, then the heart, the star and the
// arrow, picked from the panel and placed by dragging a box, each in a swatch of its own, the arrow dragged leftward
// so it points left; the arrow undone in one step and redone. A plain click places the star a block across, centered
// where clicked. In Edit, the rectangle and the heart selected and recolored blue, the heart showing its handles while
// the mouse is on the stage and brackets while it is at the palette. Done saves every tube into the sign, which then
// hangs on the wall. Screenshotted with the panel open, in the first look and in blue and bold, with the shapes placed,
// the heart selected in blue and in warm white, each with the mouse at the palette and on the stage, and hung.
function checkShapes(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 88;
  must(node, `server fill ${x - 8} ${y} ${row} ${x + 8} ${y + 5} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, row);
  if (opened.open !== true) {
    expect(false, "a blank Neon Sign used in the air opens the designer", `not open ${opened.err ?? ""}`);
    return;
  }
  clickButtons(node, "2 × 1");
  const [pickerLeft, pickerTop, cell] = designer(node).picker.split(",").map(Number);
  must(node, `click ${pickerLeft + 7.5 * cell},${pickerTop + 2.5 * cell}; wait 3t`);
  const sized = designer(node);
  clickButtons(node, "Shapes");
  const panel = designer(node);
  must(node, `cursor ${shapeCell(node, "heart")}; wait 3t`);
  const named = designer(node);
  screenshot(node, "shapes-panel");
  clickSwatch(node, sized, BLUE_SWATCH);
  clickButtons(node, "Bold");
  const restyled = designer(node);
  screenshot(node, "shapes-panel-blue");
  clickButtons(node, "Regular");
  must(node, "key press escape; wait 3t");
  const shut = designer(node);
  expect(sized.pixels === "128,48" && panel.shapes !== "" && named.said === "Heart" && shut.shapes === "",
    "the Shapes button opens the panel over an 8 × 3 design, the hint naming the shape under the mouse, and Escape "
      + "shuts it",
    `${sized.pixels} pixels; the panel at ${panel.shapes || "none"}; the hint on the heart says "${named.said}"; `
      + `after Escape the panel is ${shut.shapes ? "open" : "shut"}`);
  expect(restyled.shapes !== "" && restyled.color === "#2E6BFF" && restyled.thickness === "bold",
    "a swatch and a thickness picked with the panel open leave it open, its pictures in the look",
    `the panel ${restyled.shapes ? "open" : "shut"}, the look ${restyled.color} ${restyled.thickness}`);
  const { missed, tubes, arrowHead } = placeShapes(node, sized);
  const arrowTip = arrowHead.split(" ")[1] ?? "";
  clickButtons(node, "Undo");
  const undone = designer(node);
  clickButtons(node, "Redo");
  expect(missed.length === 0 && arrowTip.startsWith("64,") && undone.tubes === tubes - 2,
    "every frame and three symbols are picked from the panel and placed by a dragged box, each its tubes, the arrow "
      + "pointing the way it was dragged and undone in one step",
    `${missed.join("; ") || `all ${SHAPES_PLACED.length} placed, ${tubes} tubes`}; the arrow's tip at ${arrowTip} `
      + `(64 for the box's left); Undo leaves ${undone.tubes}`);
  clickButtons(node, "Shapes");
  must(node, `click ${shapeCell(node, "star")}; wait 3t`);
  clickPixels(node, [[104, 24]]);
  const clicked = designer(node);
  const across = (clicked.shape ?? "").split(" ").filter((at) => /^\d+,\d+$/.test(at))
    .map((at) => Number(at.split(",")[0]));
  const [from, to] = [Math.min(...across), Math.max(...across)];
  expect(clicked.tubes === tubes + 1 && clicked.holding === "star" && to - from <= 16 && to - from >= 12
    && Math.abs((from + to) / 2 - 104) <= 1,
  "a plain click places the star a block across, centered where clicked",
  `${clicked.tubes - tubes} tube placed holding ${clicked.holding}, across ${from} to ${to} for a click at 104`);
  clickButtons(node, "Edit");
  clickPixels(node, [[0, 42]]);
  clickSwatch(node, sized, BLUE_SWATCH);
  // The heart's tip, the bottom middle of the third box of the second row; the heart the twelfth tube.
  const hovering = hoverPixel(node, sized, [38, 20]);
  clickPixels(node, [[38, 20]]);
  const heart = designer(node);
  clickSwatch(node, sized, BLUE_SWATCH);
  const bracketed = designer(node);
  screenshot(node, "shapes-placed");
  // The mouse on the stage, on no tube: low in the empty bottom row (a pixel's y counts up from the grid's foot).
  const handled = hoverPixel(node, sized, [60, 8]);
  screenshot(node, "shapes-placed-handles");
  // The heart's tip held and pulled down, read and shot while held, then taken back by Escape and let go, as it lies
  // off the snap it would move to: in one script, as Blockpilot lets a held button go as the script that held it ends.
  const pulled = mustAll(node, `cursor ${onGrid(sized, [38, 20]).join(",")}; wait 3t; mouse down left; wait 3t; `
    + `cursor ${onGrid(sized, [38, 16]).join(",")}; wait 5t; neonart:designer; screenshot 1280; key press escape; `
    + "wait 3t; mouse up left; wait 3t");
  const pulling = pulled.find((reply) => "marked" in reply) ?? {};
  keepShot(node, "shapes-dragging", pulled.find((reply) => reply.file)?.file);
  const letGo = designer(node);
  // The heart in warm white, near its handles' spark, so only their outlines tell its smooth points; then blue again.
  clickSwatch(node, sized, 0);
  screenshot(node, "shapes-placed-warm");
  hoverPixel(node, sized, [60, 8]);
  screenshot(node, "shapes-placed-warm-handles");
  clickSwatch(node, sized, BLUE_SWATCH);
  clickButtons(node, "Done");
  must(node, "wait 10t");
  const saved = held(node);
  const colors = (saved.colors ?? "").split(",");
  expect(bracketed.marked === "brackets" && handled.marked === "handles" && handled.hoveredTube === -1,
    "the heart selected shows its handles while the mouse is on the stage, and brackets once it is at the palette",
    `at the palette ${bracketed.marked || "none"}, on the stage ${handled.marked || "none"} over tube `
      + `${handled.hoveredTube}`);
  expect(pulling.marked === "dragged" && pulling.hoveredTube === -1 && letGo.marked === "handles"
    && letGo.shape === handled.shape,
  "while a point of the heart is dragged only its handle shows, and every handle once Escape takes it back",
  `dragging ${pulling.marked || "none"} over tube ${pulling.hoveredTube}, let go ${letGo.marked || "none"}, the points `
      + `${letGo.shape === handled.shape ? "as before" : "moved"}`);
  expect((handled.said ?? "").startsWith("Drag it or its points"),
    "with a tube selected, Edit's hint says what can be done to it, not how to select one",
    `the hint says "${handled.said}"`);
  expect(hovering.hoveredTube === 11 && hovering.selected === 0,
    "in Edit the tube a click would select is marked under the mouse before the click",
    `the heart's tip under the mouse marks tube ${hovering.hoveredTube}, tube ${hovering.selected} still selected`);
  expect(saved.tubes === tubes + 1 && heart.selected === 11 && colors[0] === "#2E6BFF" && colors[11] === "#2E6BFF"
    && new Set(colors).size >= 12,
  "in Edit the rectangle and the heart are selected and recolored blue, and Done saves every shape into the sign",
  `the sign carries ${saved.tubes} tubes in ${new Set(colors).size} colors, the first ${colors[0]}, the twelfth `
      + `${colors[11]} (tube ${heart.selected} selected on the heart)`);
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 3.5} 180 0; wait 5t; use ${x},${y + 1},${row}; wait 10t; `
    + `server tp @p ${x + 0.5} ${y + 1} ${row + 8.5} 180 0; wait 40t`);
  screenshot(node, "shapes-hung");
  must(node, "server time set noon");
}

/** Picks a size from the open size picker. */
function pickSize(node, [across, up]) {
  const [left, top, cell] = designer(node).picker.split(",").map(Number);
  must(node, `click ${left + (across - 0.5) * cell},${top + (up - 0.5) * cell}; wait 3t`);
}

/** Picks a size for the open designer from its size picker, opened by the size button showing the size it has now. */
function sizeTo(node, now, [across, up]) {
  clickButtons(node, now);
  const [left, top, cell] = designer(node).picker.split(",").map(Number);
  must(node, `click ${left + (across - 0.5) * cell},${top + (up - 0.5) * cell}; wait 3t`);
  return designer(node);
}

/**
 * Opens the size picker from its button, labeled with the size now, and puts the mouse on a size: the designer read
 * there, and the place, to click.
 */
function hoverSize(node, now, [across, up]) {
  clickButtons(node, now);
  const [left, top, cell] = designer(node).picker.split(",").map(Number);
  const at = `${left + (across - 0.5) * cell},${top + (up - 0.5) * cell}`;
  must(node, `cursor ${at}; wait 3t`);
  return { shown: designer(node), at };
}

/** Types into one of the open designer's fields, by its label, clearing what it held first: up to 40 letters. */
function typeField(node, label, text) {
  const rows = must(node, "screen").rows ?? [];
  // A field before a button of the same label.
  const field = rows.find((one) => one.label === label && one.kind === "text")
    ?? rows.find((one) => one.label === label);
  if (!field) {
    throw new Error(`no ${label} field among ${rows.map((one) => `${one.kind}:${one.label}`).join(", ")}`);
  }
  must(node, `click ${field.key}; wait 2t; key press end; ${"key press backspace; ".repeat(40)}type ${text}; wait 3t`);
  return designer(node);
}

/** Moves the mouse over a pixel of the open designer's grid: what the designer says then. */
function hoverPixel(node, report, point) {
  must(node, `cursor ${onGrid(report, point).join(",")}; wait 3t`);
  return designer(node);
}

/**
 * The text tool's preview with Shift held and the mouse a quarter of a GUI unit past the middle of pixel 20 across, at
 * the first GUI scale giving the open design an odd number of GUI units a pixel: there that middle falls between two
 * units, so the mouse rounded down to a unit lies before it and the mouse as a click gets it past it. What the
 * designer says then, with the GUI scale and the units a pixel; GUI scale 0 if none is odd.
 */
function fineBetweenUnits(node) {
  for (const gui of [3, 1, 2, 4]) {
    must(node, `option guiScale ${gui}; wait 5t`);
    const report = designer(node);
    if (report.scale % 2 === 1) {
      const [left, top] = report.grid.split(",").map(Number);
      const up = Number(report.pixels.split(",")[1]);
      const at = [left + 20.5 * report.scale + 0.25, top + (up - 12) * report.scale];
      // Asked in the same script: Blockpilot lets a held key go as the script that held it ends.
      const shown = must(node, `key down left.shift; cursor ${at.join(",")}; wait 3t; neonart:designer`);
      must(node, "option guiScale 0; wait 5t");
      return { gui, scale: report.scale, shown };
    }
  }
  must(node, "option guiScale 0; wait 5t");
  return { gui: 0, scale: 0, shown: {} };
}

// The text tool (F07, F21), at midnight on a white wall, at GUI scale 2: a blank Neon Sign used in the air opens the
// designer, made 3 × 1 by the size picker, the next tube neon red. The rail's Text takes up the text tool; the mouse
// over the grid marks where a click puts a caret, a pixel in from the grid's top so no tube is cut, and a click puts it
// there. "opn" is typed on the board, then "_e" before its last letter, the "_" kept out as the Tube style hasn't it,
// so the board shows OPEN lit, but nothing is set until Escape sets it whole, undone in one step. At 20 pixels high,
// taller than the grid, what is typed shows unlit, the hint saying why. Taking up Draw leaves it waiting, unlit, the
// hint saying it wasn't placed, and Done asks before saving without it. Back with Text, Escape keeps it, a second
// throws it away. With Shift held, the caret's mark snaps where a click would, the mouse a quarter of a GUI unit past
// a pixel's middle. A second sign, made 3 × 2,
// takes JOE'S typed at 16 pixels, red as it is wider than the grid, the - button restyling it live to 10 so it fits;
// a click lower sets it and puts the caret there, and BAR and a heart typed at 8 are set by Escape. Then A, Enter and
// B type two lines, which the shortcut's Z throws away, the history left be. Done saves each, and both hang on the
// wall, lit. Screenshotted typing, refused, waiting, red, the two lines, and hung.
function checkLettering(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 112;
  must(node, `server fill ${x - 8} ${y} ${row} ${x + 8} ${y + 5} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; server item replace entity @p hotbar.1 with ${SIGN}; `
    + `server item replace entity @p hotbar.2 with ${SIGN}; wait 5t; select 0; option guiScale 2; wait 5t`);
  if (openDesigner(node, x, y, row).open !== true) {
    expect(false, "a blank Neon Sign used in the air opens the designer", "not open");
    return;
  }
  const sized = sizeTo(node, "2 × 1", [3, 1]);
  clickSwatch(node, sized, RED_SWATCH);
  clickButtons(node, "Text");
  const hovering = hoverPixel(node, sized, [4, 16]);
  clickPixels(node, [[4, 16]]);
  const caret = designer(node);
  must(node, "type opn; key press left; type _e; wait 3t");
  const typed = designer(node);
  screenshot(node, "lettering-typing");
  must(node, "key press escape; wait 3t");
  const set = designer(node);
  clickButtons(node, "Undo");
  const undone = designer(node);
  clickButtons(node, "Redo");
  clickButtons(node, "Larger letters", "Larger letters");
  clickPixels(node, [[4, 16]]);
  must(node, "type a; wait 3t");
  const refused = designer(node);
  screenshot(node, "lettering-refused");
  clickButtons(node, "Draw");
  const waiting = designer(node);
  screenshot(node, "lettering-waiting");
  clickButtons(node, "Done");
  const asked = designer(node);
  clickButtons(node, "Text");
  must(node, "key press escape; wait 3t");
  const kept = designer(node);
  must(node, "key press escape; wait 3t");
  const dropped = designer(node);
  const shrinking = hoverSize(node, "3 × 1", [1, 1]);
  must(node, `click ${shrinking.at}; wait 3t`);
  const shrunk = designer(node);
  clickButtons(node, "Undo");
  const regrown = designer(node);
  clickButtons(node, "Smaller letters", "Smaller letters");
  const fine = fineBetweenUnits(node);
  clickButtons(node, "Done");
  must(node, "wait 10t");
  const first = held(node);
  expect(sized.pixels === "48,16" && hovering.tool === "text" && hovering.lettering === "4,15,caret"
    && caret.typing === "4,15,0,0",
  "the rail's Text takes up the text tool, the mouse over the grid marks where a click puts a caret, a pixel in from "
      + "the grid's top, and a click puts it there",
  `${sized.pixels} pixels; ${hovering.tool} tool, the mark at ${hovering.lettering || "none"}; the caret at `
      + `${caret.typing || "none"}`);
  expect(typed.line === "open" && typed.typing === "4,15,0,3" && typed.lettering === "4,15,set" && typed.tubes === 0
    && set.tubes === 5 && set.typing === "" && undone.tubes === 0 && first.tubes === 5,
  "what is typed shows on the board, kept to the style, the caret where it was, set by Escape whole, undone in one "
      + "step, which Done saves",
  `"${typed.line}", the caret at ${typed.typing || "none"}, ${typed.lettering || "no fit"}, ${typed.tubes} tubes `
      + `while typed; ${set.tubes} after Escape, ${undone.tubes} after Undo; the sign carries ${first.tubes}`);
  expect(refused.letters === 20 && refused.lettering === "4,16,off_grid"
    && refused.said.startsWith("A line is too tall for the grid") && kept.typing !== "" && kept.tubes === 5
    && dropped.typing === "" && dropped.tubes === 5,
  "letters taller than the grid show refused, the hint saying why; Escape keeps them, a second throws them away",
  `${refused.letters} pixels high: ${refused.lettering || "none"}; the hint says "${refused.said}"; after Escape `
      + `typing at ${kept.typing || "none"} with ${kept.tubes} tubes; after another ${dropped.typing || "none"}, `
      + `${dropped.tubes} tubes`);
  expect(waiting.tool === "draw" && waiting.typing === "" && waiting.lettering === "4,16,off_grid"
    && waiting.said.startsWith("Text not placed: larger than the grid") && asked.open === true
    && asked.said.startsWith("The text isn't placed. Press Done again") && asked.tubes === 5,
  "taking up Draw leaves refused text waiting, the hint saying it wasn't placed, and Done asks before saving "
      + "without it",
  `${waiting.tool} tool, waiting at ${waiting.lettering || "none"}, typing ${waiting.typing || "none"}, the hint `
      + `"${waiting.said}"; after Done ${asked.open ? "open" : "closed"}, "${asked.said}", ${asked.tubes} tubes`);
  expect(shrinking.shown.said.startsWith("1 × 1 drops") && shrunk.tubes < 5 && shrunk.pixels === "16,16"
    && shrunk.said.includes("didn't fit the new size; Undo brings") && regrown.tubes === 5
    && regrown.pixels === "48,16",
  "a smaller size under the mouse in the picker says what it drops, and once picked the hint says so and Undo "
    + "brings the tubes back",
  `under the mouse: "${shrinking.shown.said}"; picked: ${shrunk.pixels} pixels, ${shrunk.tubes} tubes, `
    + `"${shrunk.said}"; after Undo ${regrown.pixels} with ${regrown.tubes}`);
  expect(fine.shown.lettering?.startsWith("21,13,") === true,
    "with Shift, the caret's mark snaps where a click would, the mouse between GUI units",
    `GUI scale ${fine.gui}, ${fine.scale} units a pixel: the mark at ${fine.shown.lettering || "none"} for the `
      + "mouse just past the middle of pixel 20");
  must(node, "select 1");
  if (openDesigner(node, x, y, row).open !== true) {
    expect(false, "a second blank Neon Sign opens the designer", "not open");
    return;
  }
  const tall = sizeTo(node, "2 × 1", [3, 2]);
  clickButtons(node, "Larger letters");
  clickPixels(node, [[4, 28]]);
  must(node, "type JOE'S; wait 3t");
  const red = designer(node);
  screenshot(node, "lettering-red");
  clickButtons(node, "Smaller letters", "Smaller letters");
  const restyled = designer(node);
  clickPixels(node, [[4, 12]]);
  const joes = designer(node);
  clickButtons(node, "Smaller letters");
  must(node, "type BAR <3; wait 3t; key press escape; wait 3t");
  const named = designer(node);
  screenshot(node, "lettering-two-lines");
  clickPixels(node, [[32, 28]]);
  must(node, "type A; key press enter; type B; wait 3t");
  const lines = designer(node);
  must(node, `key press ${SHORTCUT}+z; wait 3t`);
  const thrown = designer(node);
  clickButtons(node, "Done");
  must(node, "wait 10t");
  const second = held(node);
  expect(tall.pixels === "48,32" && red.letters === 16 && red.lettering === "4,28,off_grid"
    && restyled.letters === 10 && restyled.lettering === "4,28,set" && restyled.typing === "4,28,0,5",
  "JOE'S typed at 16 pixels shows red, and the - button restyles it live to 10, where it fits",
  `${tall.pixels} pixels; at ${red.letters}: ${red.lettering || "none"}; at ${restyled.letters}: `
      + `${restyled.lettering || "none"}, the caret at ${restyled.typing || "none"}`);
  expect(joes.tubes === 6 && joes.typing === "4,12,0,0" && named.letters === 8 && named.tubes === 6 + 7
    && named.typing === "" && second.tubes === 13,
  "a click lower sets JOE'S and puts the caret there, and BAR and a heart typed at 8 are set by Escape and saved",
  `${joes.tubes} tubes after the click, the caret at ${joes.typing || "none"}; ${named.letters} pixels high, `
      + `${named.tubes} tubes set (13 for six and seven); the sign carries ${second.tubes}`);
  expect(lines.line === "A\nB" && lines.typing.endsWith(",1,1") && thrown.typing === "" && thrown.line === ""
    && thrown.tubes === 13,
  "Enter starts a second line, and the shortcut's Z throws the typing away, the history left be",
  `"${lines.line}", the caret at ${lines.typing || "none"}; then ${thrown.typing || "no typing"}, `
      + `${thrown.tubes} tubes`);
  must(node, "select 2");
  if (openDesigner(node, x, y, row).open !== true) {
    expect(false, "a third blank Neon Sign opens the designer", "not open");
    return;
  }
  const wide = sizeTo(node, "2 × 1", [5, 2]);
  clickButtons(node, "Font: Capitals");
  clickOption(node, "Font: Script");
  const script = designer(node);
  clickPixels(node, [[4, 28]]);
  must(node, "type Bar bar; wait 3t");
  const wider = designer(node);
  must(node, "key press backspace; key press backspace; key press backspace; key press backspace; wait 3t");
  const bar = designer(node);
  screenshot(node, "lettering-script");
  must(node, "key press escape; wait 3t");
  const scripted = designer(node);
  clickButtons(node, "Font: Script");
  clickOption(node, "Font: Capitals");
  const capitals = designer(node);
  clickButtons(node, "Done");
  must(node, "wait 10t");
  const third = held(node);
  expect(wide.pixels === "80,32" && script.font === "script" && script.letters === 24
    && script.said === "Script starts at 24 px" && script.tool === "text",
  "the Font menu's Script takes up the text tool and raises 12-pixel letters to its smallest, 24, the hint saying so",
  `${wide.pixels} pixels; ${script.font} at ${script.letters} pixels, ${script.tool} tool, the hint "${script.said}"`);
  expect(wider.lettering.endsWith(",off_grid")
    && wider.said.startsWith("A line is too wide, even at this font's smallest"),
  "Bar bar in Script runs off the sign's side, the hint saying a line is too wide even at the font's smallest",
  `${wider.lettering || "no fit"}; the hint "${wider.said}"`);
  expect(bar.line === "Bar" && bar.lettering.endsWith(",set") && scripted.tubes === 3 && scripted.typing === ""
    && capitals.font === "tube" && capitals.letters === 12 && third.tubes === 3,
  "Bar typed in Script sets as its three welded tubes, and Capitals again brings back 12 pixels; Done saves it",
  `"${bar.line}" ${bar.lettering || "no fit"}; ${scripted.tubes} tubes after Escape; then ${capitals.font} at `
      + `${capitals.letters}; the sign carries ${third.tubes}`);
  for (const [slot, left, up] of [[0, x - 4, y + 3], [1, x + 2, y + 1], [2, x + 2, y + 4]]) {
    must(node, `select ${slot}; server tp @p ${left + 0.5} ${y} ${row + 3.5} 180 0; wait 5t; use ${left},${up},${row}; `
      + "wait 10t");
  }
  const hung = [placed(node, [x - 4, y + 3, row + 1]), placed(node, [x + 2, y + 1, row + 1]),
    placed(node, [x + 2, y + 4, row + 1])];
  must(node, `server tp @p ${x + 0.5} ${y + 1} ${row + 8.5} 180 0; wait 40t`);
  screenshot(node, "lettering-hung");
  expect(hung.every((one) => one.sign === true), "the three lettered signs hang on the wall",
    hung.map((one) => (one.sign ? "hung" : "not hung")).join(", "));
  must(node, "server time set noon");
}

/** The creative inventory's tab with a label, paging on to find it; null where no page has it. */
function creativeTab(node, label) {
  for (let page = 0; page < 8; page++) {
    const rows = must(node, "screen").rows ?? [];
    const tab = rows.find((row) => row.kind === "tab" && row.label === label);
    const next = rows.find((row) => row.kind === "button" && row.label === ">");
    if (tab || !next) {
      return tab ?? null;
    }
    must(node, `click ${next.key}; wait 5t`);
  }
  return null;
}

// The creative inventory lists one sign, the blank one that opens the designer, in the Redstone tab right after the
// redstone lamp, among the game's lights; the wheel scrolls the tab down until it shows. Screenshotted with its
// tooltip showing (sign-tab), and then the hotbar, a sign carrying a design in hand beside a blank one (sign-hotbar).
function checkSignTab(node) {
  send(node, "?server clear @p");
  must(node, "option hud on; key press key.inventory; wait 10t");
  const tab = creativeTab(node, "Redstone Blocks");
  let items = [];
  if (tab) {
    const [left, top, width, height] = tab.bounds;
    must(node, `click ${left + width / 2},${top + height / 2}; wait 10t`);
    for (let scrolled = 0; scrolled < 12 && !items.some((row) => row.item === SIGN); scrolled++) {
      items = (must(node, "screen").rows ?? []).filter((row) => row.item);
      if (!items.some((row) => row.item === SIGN)) {
        must(node, "scroll -1; wait 3t");
      }
    }
  }
  const signs = items.filter((row) => row.item === SIGN);
  const at = items.findIndex((row) => row.item === SIGN);
  // The game's own items are named without their namespace.
  const before = at > 0 ? items[at - 1].item.replace(/^minecraft:/, "") : "nothing";
  if (signs.length > 0) {
    must(node, `cursor ${signs[0].at.join(",")}; wait 10t`);
    screenshot(node, "sign-tab");
  }
  // A sign carrying a design beside a blank one in the hotbar, the designed one in hand, named over the hotbar: the lit
  // icon and the blank one side by side.
  must(node, `key press escape; wait 5t; server give @p ${signOf(PINK_ARROW)} 1; server give @p ${SIGN} 1; wait 5t; `
    + "select 1; wait 2t; select 0; wait 10t");
  screenshot(node, "sign-hotbar");
  must(node, "option hud off; server clear @p");
  expect(signs.length === 1 && before === "redstone_lamp",
    "the creative inventory's Redstone tab lists the one blank sign, right after the redstone lamp",
    tab ? `${signs.length} signs listed, after ${before}` : "no Redstone Blocks tab on any page");
}

// A survival player who has picked up copper, redstone and glowstone finds the Neon Sign in the recipe book, which
// holding any of them unlocks, and crafts a blank one at a crafting table from three glass panes and the three.
function checkSignCrafted(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  must(node, `server gamemode survival @p; server setblock ${x + 1} ${y} ${z} minecraft:crafting_table; `
    + "server give @p minecraft:glass_pane 3; server give @p minecraft:copper_ingot 1; "
    + "server give @p minecraft:redstone 1; server give @p minecraft:glowstone_dust 1; wait 10t");
  const [crafted] = send(node, `craft ${SIGN}`);
  const blank = itemsIn(node, "entity @p", "container.*", `${SIGN}[!${MOD_ID}:design]`);
  expect(crafted.ok !== false && blank === 1, "a survival player crafts a blank sign through the recipe book",
    crafted.ok === false ? `craft said ${crafted.err} ${crafted.arg ?? ""}` : `${blank} blank signs made`);
}

// The tubes' effects (F09), whose phases follow the game's clock: blink on for ten ticks and off for ten, write-on
// writing over forty of every ninety.
const BLINK = 10;
const WRITING = 40;
const WRITE_ON = 90;

/** A sign three blocks square of six pink bars, from the top: steady, flicker, blink, pulse, chase and write-on. */
const SIX_EFFECTS = {
  width: 3, height: 3, backing: "none",
  tubes: ["steady", "flicker", "blink", "pulse", "chase", "write_on"].map((effect, i) => ({
    points: [[4, 44 - 8 * i], [44, 44 - 8 * i]], closed: false, color: PINK, effect,
  })),
};

/** A sign two blocks square of sixteen flickering pink bars, each stuttering its own way. */
const FLICKERS = {
  width: 2, height: 2, backing: "none",
  tubes: Array.from({ length: 16 }, (_, i) => ({
    points: [[4, 1 + 2 * i], [28, 1 + 2 * i]], closed: false, color: PINK, effect: "flicker",
  })),
};

/** A pink bar across a sign two blocks wide, blinking. */
const BLINKING_BAR = {
  width: 2, height: 1, backing: "none",
  tubes: [{ points: [[4, 8], [28, 8]], closed: false, color: PINK, effect: "blink" }],
};

/**
 * A sign's lights at each detail, from the glow report: for each, how many stretches, each light's count, and their
 * shares times their counts added up.
 */
function levelsOf(report) {
  return (report.levels ?? "").split(" ").filter(Boolean).map(levelOf);
}

/** One detail of a sign's lights, from the glow report's 8:1.00,1.00:2.00. */
function levelOf(level) {
  const [stretches, counts, standsFor] = level.split(":");
  return { stretches: Number(stretches), counts: counts.split(",").filter(Boolean).map(Number),
    standsFor: Number(standsFor) };
}

/** What Neon Art's Blockpilot command says of how bright a hung sign's tubes are now, and its lights. */
function glow(node, x, y, z) {
  const [report] = send(node, `?neonart:glow ${x},${y},${z}`);
  return report;
}

// With Luminel, a wall of 40 signs of eight lights each, ten across and four high, 320 lights against Luminel's 256 a
// frame, seen along it from its west end: after 300 ticks the signs nearest keep all eight (F10's sign detail), the
// farthest are cut to fewer, and none of the near half's lights are left out for the cap; a far sign may be caught
// probing up, some of its lights past the cap until it merges back. With the 28 nearest taken down, the 12 left come
// back to eight, each probing up once its hold is over: the setup leaves no hold past 320 ticks, so 800 cover the climb
// back. While the game's ticks are frozen, or the camera looks away from the street from past its lights' reach, no
// sign's detail changes, and the street's signs keep their meshes, within the renderers' 64 blocks. Luminel's own
// count of Neon Art's lights and what the street costs the frames are reported. Screenshotted both ways.
function checkSignDetail(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 168;
  must(node, `server fill ${x - 2} ${y} ${row} ${x + 30} ${y + 9} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear; fly on");
  const signs = [];
  for (let column = 0; column < 10; column++) {
    for (let up = 0; up < 4; up++) {
      signs.push({ column, at: [x + 3 * column, y + 1 + 2 * up, row] });
    }
  }
  signs.forEach(({ at: [sx, sy] }) => hangSquare(node, PINK_EIGHT, sx, sy, row));
  const view = `server tp @p ${x - 5.5} ${y + 4} ${row + 7.5} 225 0; `
    + `camera at ${x - 5},${y + 4.5},${row + 7} look ${x + 30},${y + 4.5},${row}`;
  must(node, `${view}; wait 300t`);
  const street = signs.map(({ column, at: [sx, sy, sz] }) => ({ column, ...glow(node, sx, sy, sz + 1) }));
  const luminel = luminelOwned(node);
  const inColumn = (rows, column, field) => rows.filter((each) => each.column === column).map((each) => each[field]);
  const byColumn = (rows, field) => [...Array(10).keys()].map((column) => inColumn(rows, column, field).join(","))
    .join(" ");
  const cost = streetCost(node);
  const details = () => signs.map(({ at: [sx, sy, sz] }) => glow(node, sx, sy, sz + 1).detail).join(",");
  must(node, "server tick freeze; wait 20t");
  const frozen = details();
  must(node, "wait 200t");
  const stillFrozen = details();
  const heldBefore = send(node, "?neonart:meshes")[0].held;
  must(node, `server tick unfreeze; camera at ${x - 25},${y + 4.5},${row + 20} look ${x - 60},${y + 4.5},${row + 40}; `
    + "wait 20t");
  const away = details();
  must(node, "wait 300t");
  const stillAway = details();
  const heldAway = send(node, "?neonart:meshes")[0].held;
  must(node, view);
  const near = inColumn(street, 0, "detail");
  const far = inColumn(street, 9, "detail");
  const nearCapped = street.filter((each) => each.column < 5).reduce((sum, each) => sum + each.capped, 0);
  screenshot(node, "sign-detail-street");
  must(node, `server fill ${x - 1} ${y + 1} ${row + 1} ${x + 20} ${y + 9} ${row + 1} minecraft:air; ${view}`);
  const detail = (column) => signs.filter((sign) => sign.column === column)
    .map(({ at: [sx, sy, sz] }) => glow(node, sx, sy, sz + 1).detail);
  let left = [];
  let waited = 0;
  while (waited < 800 && !(left.length > 0 && left.every((each) => each === 8))) {
    must(node, "wait 100t");
    waited += 100;
    left = [7, 8, 9].flatMap(detail);
  }
  screenshot(node, "sign-detail-left");
  must(node, "camera reset; server time set noon");
  // At every detail a sign's lights count alike, as the lights they stand for: their shares times their counts add up
  // to its finest lights' (one each), or they count one where their shares add up to more. What it casts now counts
  // as its detail's lights do.
  const counts = (each) => (each.counts ?? "").split(" ").filter(Boolean).map(Number);
  const finest = (each) => levelsOf(each).find((level) => level.stretches === 8);
  const standsIn = (each) => finest(each)?.counts.every((count) => count === 1) && levelsOf(each).every((level) =>
    level.counts.every((count) => count === level.counts[0])
    && (Math.abs(level.standsFor - finest(each).standsFor) <= 0.05
      || level.standsFor > finest(each).standsFor && level.counts.every((count) => count === 1)));
  const castAsLevel = (each) => counts(each).join() === levelsOf(each)
    .find((level) => level.stretches === each.detail)?.counts.join();
  const counted = street.some((each) => levelsOf(each).some((level) => level.counts[0] > 1));
  const shown = levelsOf(street[0]).map((level) => `${level.stretches}: ${level.counts.length} lights each `
    + `${level.counts[0] ?? "-"}, ${level.standsFor}`);
  expect(street.every(standsIn) && street.every(castAsLevel) && counted,
    "with Luminel, a sign's lights at every detail count as the lights they stand for, standing in as its finest do",
    `a sign's details, its lights each counting so many, their shares times their counts: ${shown.join("; ")}; `
      + `${street.filter(standsIn).length} of ${street.length} signs stand in alike at every detail, `
      + `${street.filter(castAsLevel).length} cast as their detail counts`);
  expect(near.every((each) => each === 8) && far.some((each) => each < 8) && nearCapped === 0
    && frozen === stillFrozen && away === stillAway && heldAway >= heldBefore && left.every((each) => each === 8),
  "with Luminel, a wall of signs past the cap keeps its near signs whole and cuts its far ones, back to whole once "
    + "the near ones go",
  `detail by column, nearest first: ${byColumn(street, "detail")}; capped: `
    + `${byColumn(street, "capped")}; Luminel: ${luminel}; ${cost}; frozen 200 ticks, the detail `
    + `${frozen === stillFrozen ? "held" : `went from ${frozen} to ${stillFrozen}`}; seen from behind 300 ticks, it `
    + `${away === stillAway ? "held" : `went from ${away} to ${stillAway}`}, ${heldAway} of ${heldBefore} meshes still `
    + "held; with the "
    + "28 nearest taken down, the 12 "
    + "left at "
    + `${left.join(",")} after ${waited} ticks`);
}

/** What a street costs the frames over five seconds, in words (frameCost, costWords). */
function streetCost(node) {
  return costWords(frameCost(node, "sign-detail", 5));
}

/**
 * What the frames cost over so many seconds, captured as a Blockpilot perf capture of a name: frames a second and the
 * slowest 1%, frame time and its 95th percentile, GPU time (null where untimed), the signs' drawing a frame and ticking
 * a tick in ms, their board and tube quads drawn a frame, the ms a frame spent writing their halos over a light
 * renderer's light (null where a build does not time it), and the meshes held then, their MiB and how many are coarse.
 * Quads and halo time are counted from just before the capture to just after it, over the capture's frames: a frame
 * or two more than it measured, alike on every build.
 */
function frameCost(node, name, seconds) {
  const meshes = () => send(node, "?neonart:meshes")[0];
  const writing = () => send(node, "?neonart:halos")[0]?.writingNanos;
  const before = meshes().quads;
  const wrote = writing();
  const { client } = must(node, `perf ${seconds}s ${name}`, seconds + REPLY_SECONDS).summary;
  const after = meshes();
  const written = writing();
  const signs = (rows = [], unit) => rows.filter((row) => row.type.includes("neonart")).map((row) => row[unit])
    .reduce((sum, each) => sum + each, 0);
  return {
    fps: client.fps.avg, low1: client.fps.low_1pct, frameMs: client.frame_ms.avg, p95Ms: client.frame_ms.p95,
    gpuMs: client.gpu_ms?.avg ?? null, drawMs: signs(client.block_entity_renderers, "ms_per_frame"),
    tickMs: signs(client.block_entity_ticks, "ms_per_tick"),
    quads: Math.round((after.quads - before) / Math.max(1, client.frames)), held: after.held,
    haloMs: wrote == null || written == null ? null : (written - wrote) / 1e6 / Math.max(1, client.frames),
    mib: after.bytes / (1 << 20), coarse: after.coarse,
  };
}

/** A frame cost in words. */
function costWords(cost) {
  return `${cost.fps} fps (1% low ${cost.low1}), ${cost.frameMs} ms a frame (p95 ${cost.p95Ms}), `
    + `GPU ${cost.gpuMs ?? "untimed"} ms, signs drawn in ${cost.drawMs.toFixed(2)} ms a frame and ticked in `
    + `${cost.tickMs.toFixed(2)} ms a tick, ${cost.quads} quads a frame, `
    + `${cost.haloMs == null ? "" : `halos written in ${cost.haloMs.toFixed(2)} ms a frame, `}`
    + `${cost.held} meshes held in `
    + `${cost.mib.toFixed(2)} MiB, ${cost.coarse} coarse`;
}

/**
 * The tree's commit, short, and where it has changes not committed, marked dirty with a hash of them, files not yet
 * added among them, so two trees with changes of their own on one commit stay apart. Read once, as a run starts, so
 * every reading of a run carries one mark: a tree changed during a run, between nodes, is not told apart.
 */
const treeCommit = (() => {
  let read;
  return () => {
    read ??= treeRead();
    return read;
  };
})();

function treeRead() {
  const git = (...args) => spawnSync("git", args, { cwd: ROOT, maxBuffer: 1 << 28 }).stdout;
  const head = git("rev-parse", "--short", "HEAD").toString().trim();
  const changes = git("status", "--porcelain").toString();
  if (!changes) {
    return head;
  }
  const hash = createHash("sha1").update(git("diff", "HEAD", "--binary")).update(changes);
  const added = git("ls-files", "--others", "--exclude-standard", "-z").toString().split("\0").filter(Boolean);
  added.forEach((file) => hash.update(file).update(contents(join(ROOT, file))));
  return `${head}+dirty-${hash.digest("hex").slice(0, 7)}`;
}

// A file's bytes, or, for what can't be read as a file (a folder, a broken link, one just deleted), why not.
function contents(file) {
  try {
    return readFileSync(file);
  } catch (error) {
    return error.code ?? "unreadable";
  }
}

/**
 * What a scene costs the frames, read with the camera at an eye looking at each place in turn, each named: so many
 * seconds a look (frameCost) and what the look's last frame wrote over a light renderer's light (halosNow), once the
 * look has been shown 15 seconds, the game drawing as fast as it can (unlimited).
 * Kept with the tree's commit, the node, the time and the frame limits lifted as build/playtest/<node>/<scene>.json,
 * and as a round of its own under rounds/, for --costs to set against another build's; given back, each look's cost
 * by its name.
 */
function sceneCost(node, scene, eye, looks, seconds = 10) {
  const lifted = unlimited(node);
  const costs = {};
  for (const [name, at] of Object.entries(looks)) {
    // Each look shown, unmeasured, until what it draws is built and the drawing code warm, and what it no longer
    // draws let go: each sign's meshes and pictures made, shaders compiled, the code compiled as it runs; turned away,
    // the pictures' textures undrawn 5 seconds let go (the meshes are held while their signs are within reach).
    must(node, `camera at ${eye.join(",")} look ${at.join(",")}; wait ${WARM_UP}t`);
    costs[name] = { ...frameCost(node, `${scene}-${name}`, seconds), ...halosNow(node) };
  }
  const at = new Date().toISOString();
  const round = `${JSON.stringify({ scene, node, commit: treeCommit(), at, seconds, lifted, costs }, null, 2)}\n`;
  for (const kept of [join(SHOTS, node, `${scene}.json`),
    join(SHOTS, node, "rounds", `${scene}-${at.replaceAll(":", "-")}.json`)]) {
    mkdirSync(dirname(kept), { recursive: true });
    writeFileSync(kept, round);
  }
  return costs;
}

/**
 * The cells of the signs' glow the last frame wrote over a light renderer's light, and the signs whose halos found
 * no room there, drawn in the frame's pass instead; none where no light renderer draws over its light.
 */
function halosNow(node) {
  const halos = send(node, "neonart:halos")[0];
  return halos?.ok === false || !halos?.drawn ? {} : { haloCells: halos.written, crowded: halos.crowded };
}

// How long each look of a scene is shown before its costs are measured, in ticks: 15 seconds.
const WARM_UP = 300;

// The options that hold the game's frames back, each with the value that lifts its limit: vsync, the frame rate
// limit (260 is the game's "unlimited"), and from 1.21.2 the 30 a second for a player idle a minute.
const FRAME_LIMITS = [["enableVsync", "off"], ["maxFps", "260"], ["inactivityFpsLimit", "minimized"]];

/**
 * Lifts the limits on how fast a node's game draws for as long as the agent stays in the world (Blockpilot puts its
 * options back as it leaves); the names of those the node has and lifted.
 */
function unlimited(node) {
  return FRAME_LIMITS.filter(([name, value]) => send(node, `option ${name} ${value}`)[0]?.ok !== false)
    .map(([name]) => name);
}

// The readings --costs sets side by side, each with its unit, and whether more of it is better.
const COST_READINGS = [["fps", "fps", true], ["low1", "fps 1% low", true], ["frameMs", "ms a frame", false],
  ["p95Ms", "ms p95", false], ["gpuMs", "ms GPU", false], ["drawMs", "ms drawing signs", false],
  ["haloMs", "ms writing halos", false],
  ["quads", "quads a frame", false], ["haloCells", "halo cells over the light", false],
  ["crowded", "signs crowded off the light", false]];
// How wide --costs sets a reading's name: its longest and a space.
const UNIT_WIDTH = Math.max(...COST_READINGS.map(([, unit]) => unit.length)) + 1;

/** Kept scene costs side by side, the first as the base: each look's readings, and each other's change in percent. */
function compareCosts(files) {
  const runs = files.map((file) => ({ file, ...JSON.parse(readFileSync(file, "utf8")) }));
  const [base] = runs;
  runs.forEach((run, i) => console.log(`${i ? `${i}` : "base"}: ${run.scene} on ${run.node} at ${run.commit}, `
    + `${run.at} (${run.file})`));
  for (const look of Object.keys(base.costs)) {
    console.log(`\n${look}`);
    for (const [key, unit, more] of COST_READINGS) {
      const of = (run) => run.costs[look]?.[key];
      const shown = (run) => (of(run) == null ? "-" : Number(of(run).toFixed(2)));
      const change = (run) => (of(run) == null || !of(base) ? ""
        : ` (${of(run) >= of(base) ? "+" : ""}${(100 * (of(run) - of(base)) / of(base)).toFixed(1)}%)`);
      console.log(`  ${unit.padEnd(UNIT_WIDTH)}${runs.map((run, i) => `${shown(run)}${i ? change(run) : ""}`)
        .join("  ")}${more ? "" : "  (lower is better)"}`);
    }
  }
  medians(runs);
}

// How far apart the rounds of one look may lie, as a share of their median, for a change between looks to be judged,
// and how many rounds each must have.
const STEADY = 0.05;
const ROUNDS = 3;

// Where several rounds of a look were kept, each by its node and tree: on each node, each tree's median of each
// reading, the spread of its rounds as a share of the median, and each later tree's change from the first's.
function medians(runs) {
  const groups = Object.values(Object.groupBy(runs, (run) => `${run.node} ${run.commit}`));
  if (groups.every((group) => group.length < 2)) {
    console.log(`\na round of each tree on its node: no change is judged, for want of ${ROUNDS} rounds of each`);
    return;
  }
  for (const node of new Set(runs.map((run) => run.node))) {
    nodeMedians(node, groups.filter(([run]) => run.node === node));
  }
}

// One node's trees' medians, the first as the base.
function nodeMedians(node, groups) {
  const rounds = (group) => `${group.length} round${group.length === 1 ? "" : "s"} of ${group[0].commit}`;
  console.log(`\n${node}: medians over ${groups.map(rounds).join(", ")}`);
  console.log(`(rounds apart: every round of one lies past every round of the base, by more than either's spread)`);
  for (const look of Object.keys(groups[0][0].costs)) {
    console.log(`\n${look}`);
    COST_READINGS.forEach(([key, unit]) => console.log(`  ${unit.padEnd(UNIT_WIDTH)}${groups.map((group, i) =>
      spreadOf(group, look, key, i ? groups[0] : null)).join("  ")}`));
  }
}

// A look's median of a reading over its rounds, the rounds' spread, and its change from another tree's median, if
// given. The change is judged where both have ROUNDS rounds of it and neither's rounds spread past STEADY (as rounds
// with a median of 0 do whenever they differ at all), or where every round of one lies past every round of the other
// and the change is larger than either's spread: rounds apart, as when a noisy machine moves both trees alike but each
// new round beats each old one (by chance 1 in 20 for three of each). Inconclusive otherwise.
function spreadOf(group, look, key, base) {
  const middle = (rounds) => {
    const values = rounds.map((run) => run.costs[look]?.[key]).filter((value) => value != null).sort((a, b) => a - b);
    const half = values.length >> 1;
    const median = values.length % 2 ? values[half] : (values[half - 1] + values[half]) / 2;
    const apart = values.at(-1) - values[0];
    const spread = median ? apart / median : apart && Infinity;
    const [least, most] = [values[0], values.at(-1)];
    return values.length === 0 ? null : { median, spread, rounds: values.length, least, most };
  };
  const now = middle(group);
  if (!now) {
    return "-";
  }
  const wander = now.rounds < 2 ? "(1 round)" : `±${(100 * now.spread).toFixed(1)}%`;
  const shown = `${Number(now.median.toFixed(2))} ${wander}`;
  const was = base && middle(base);
  if (!was || !was.median) {
    return shown;
  }
  const enough = [now, was].every((one) => one.rounds >= ROUNDS);
  const change = (100 * (now.median - was.median)) / was.median;
  const apart = enough && (now.least > was.most || now.most < was.least)
    && Math.abs(change) > 100 * Math.max(now.spread, was.spread);
  const steady = enough && Math.max(now.spread, was.spread) <= STEADY;
  const verdict = steady ? "" : apart ? ", rounds apart" : ", inconclusive";
  return `${shown} (${change >= 0 ? "+" : ""}${change.toFixed(1)}%${verdict})`;
}

// Two 6×4 boards of eight parallel pink tubes, one of rows along it and one of columns up it, and a lettering sign,
// "OPEN", for the light renderer's billboard question (F10): whether a large board of many tubes is lit as well by a
// few lights across it as by its own, one to a tube.
const PINK_ROWS = {
  width: 6, height: 4, backing: "board", tubes: [...Array(8).keys()]
    .map((k) => ({ points: [[3, 4 + 8 * k], [93, 4 + 8 * k]], closed: false, color: PINK })),
};
const PINK_COLUMNS = {
  width: 6, height: 4, backing: "board", tubes: [...Array(8).keys()]
    .map((k) => ({ points: [[6 + 12 * k, 3], [6 + 12 * k, 61]], closed: false, color: PINK })),
};
const PINK_OPEN = {
  width: 4, height: 2, backing: "board", tubes: [
    { points: [[4, 6], [14, 6], [14, 26], [4, 26]], closed: true, color: PINK },
    { points: [[20, 6], [20, 26], [30, 26], [30, 16], [20, 16]], closed: false, color: PINK },
    { points: [[46, 26], [36, 26], [36, 6], [46, 6]], closed: false, color: PINK },
    { points: [[36, 16], [44, 16]], closed: false, color: PINK },
    { points: [[50, 6], [50, 26], [60, 6], [60, 26]], closed: false, color: PINK },
  ],
};
// The layouts tried: the sign's own lights, one to a stretch of its tubes, then the light renderer's candidates, one
// light through each block row at full brightness, one along the edge between each pair of rows, one or two across
// standing in for the sign's every cell (its box), and one upright through its middle doing so, by their count of
// lights on a design.
const LAYOUTS = {
  own: () => 8, middle: () => 1, low: () => 1, two: () => 2, four: () => 4, rows: (design) => design.height,
  edges: (design) => Math.ceil(design.height / 2), box1: () => 1, box2: () => 2, boxv: () => 1,
};
const FAR = [8, 16, 32];

/**
 * The parts of a billboard's street read for its light, at world points in front of a sign x across and h high hung
 * a block up at y on the wall at row: the sidewalk one and three blocks out, every quarter block from two blocks
 * either side of it; the wall under it and the awning's underside over it, every half block.
 */
function streetParts(x, y, row, width, height) {
  const along = (from, to, step) => Array.from({ length: Math.round((to - from) / step) + 1 },
    (_, i) => from + i * step);
  return [
    ...along(x - 2, x + width + 2, 0.25).map((at, i) => [`f1_${i}`, `${at},${y + 0.02},${row + 2}`]),
    ...along(x - 2, x + width + 2, 0.25).map((at, i) => [`f3_${i}`, `${at},${y + 0.02},${row + 4}`]),
    ...along(x - 2, x + width + 2, 0.5).map((at, i) => [`w_${i}`, `${at},${y + 0.5},${row + 1.02}`]),
    ...along(x - 0.5, x + width - 0.5, 0.5).map((at, i) => [`a_${i}`, `${at},${y + height + 0.98},${row + 1.5}`]),
  ];
}

/**
 * The face of a sign x across and h high hung a block up at y on the wall at row, read between its tubes: every three
 * quarters of a block across and half a block up, so between the rows and columns of the billboards' tubes; those in
 * its middle half each way named sc_, the rest se_.
 */
function faceParts(x, y, row, width, height) {
  const across = Array.from({ length: Math.floor((width - 0.2) / 0.75) }, (_, i) => x + 0.75 * (i + 1));
  const up = Array.from({ length: 2 * height - 1 }, (_, j) => y + 1 + 0.5 * (j + 1));
  const middle = (at, from, size) => Math.abs(at - (from + size / 2)) <= size / 4;
  const name = (at, high) => (middle(at, x, width) && middle(high, y + 1, height) ? "sc" : "se");
  return across.flatMap((at, i) => up.map((high, j) => [`${name(at, high)}_${i}_${j}`, `${at},${high},${row + 1.07}`]));
}

/**
 * A block on the wall beside the right edge of a sign x across hung a block up at y on the wall at row, a block above
 * the sign's foot, where the sign's light reaches round it: the command that builds it, a camera beside it, and what
 * that camera reads, its face turned from the sign (t_) and the wall in its lee, round its corner (c_).
 */
function cornerScene(x, y, row, width) {
  const block = x + width;
  return {
    build: `server setblock ${block} ${y + 2} ${row + 1} minecraft:white_concrete`,
    camera: `camera at ${block + 5},${y + 2.5},${row + 5} look ${block + 1.5},${y + 2.5},${row + 1.5}`,
    parts: [
      ...[0.25, 0.5, 0.75].flatMap((up, i) => [0.25, 0.5, 0.75].map((out, j) => [`t_${i}_${j}`,
        `${block + 1.02},${y + 2 + up},${row + 1 + out}`])),
      ...[0.25, 0.75, 1.25].flatMap((past, i) => [0.25, 0.75].map((up, j) => [`c_${i}_${j}`,
        `${block + 1 + past},${y + 2 + up},${row + 1.02}`])),
    ],
  };
}

/** Each part of the last frame by name: its luma, and how far it leans red over green and blue, 0-255. */
function lumas(node, parts) {
  const seen = must(node, `pixels ${parts.map(([name, at]) => `${name}=@${at}`).join(" ")} r=0.1`);
  return Object.fromEntries(parts.map(([name]) => [name, { luma: seen[name]?.luma ?? NaN,
    lean: seen[name] ? leans(seen[name], "r") : NaN }]));
}

const mean = (values) => values.reduce((sum, each) => sum + each, 0) / Math.max(1, values.length);

/**
 * How far a layout's street reads from the sign's own, over the parts named so: its mean luma over the own's, its
 * mean lean to red against the own's, and its mean change in luma.
 */
function against(own, other, prefix = "") {
  const names = Object.keys(own).filter((name) => name.startsWith(prefix));
  const of = (seen, field) => mean(names.map((name) => seen[name][field]));
  return {
    level: of(other, "luma") / Math.max(1, of(own, "luma")),
    lean: of(other, "lean"),
    ownLean: of(own, "lean"),
    change: mean(names.map((name) => Math.abs(other[name].luma - own[name].luma))),
  };
}

/**
 * How striped a row of the sidewalk reads: the mean luma each point stands off the line through its neighbors a
 * quarter block either side, so an even wash or a smooth band reads near 0 and stripes a block or less apart do not.
 */
function ripple(seen, prefix) {
  const row = Object.keys(seen).filter((name) => name.startsWith(prefix)).map((name) => seen[name].luma);
  const off = row.slice(1, -1).map((each, i) => Math.abs(each - (row[i] + row[i + 2]) / 2));
  return off.reduce((sum, each) => sum + each, 0) / Math.max(1, off.length);
}

/**
 * One billboard's street at midnight: a white facade, a light sidewalk six blocks deep, an awning two blocks out over
 * the sign, and, in the screenshots, armor stands a block and three blocks out. For each layout, the street read and
 * screenshotted near, ten blocks out at eye height, and from 8, 16 and 32 blocks out, where a sign swapping its own
 * lights for fewer would pop: each straight out in front of the sign, so every part read is in the picture. What each
 * layout casts is counted from Luminel's owners. Other layouts and distances may be named, and "dark" among the layouts
 * powers the wall behind the sign's anchor, switching off a sign hung off while powered, and "again" lays the finest
 * lights once more; and with a corner, the sign's face is read too, and a block stands on the wall beside the sign's
 * right edge, read near from beside it for each layout.
 */
function billboard(node, design, x, y, row, name, { layouts = Object.keys(LAYOUTS), corner = false, far = FAR } = {}) {
  const { width, height } = design;
  const middle = x + width / 2;
  must(node, `server fill ${x - 4} ${y} ${row} ${x + width + 3} ${y + height + 3} ${row} minecraft:white_concrete; `
    + `server fill ${x - 4} ${y - 1} ${row + 1} ${x + width + 3} ${y - 1} ${row + 8} minecraft:smooth_quartz; `
    + `server fill ${x - 1} ${y + height + 1} ${row + 1} ${x + width} ${y + height + 1} ${row + 2} `
    + "minecraft:white_concrete; server time set midnight; server weather clear");
  hangSquare(node, design, x, y + 1, row);
  const side = corner ? cornerScene(x, y, row, width) : null;
  if (side) {
    must(node, side.build);
  }
  // The stands are summoned for the screenshots alone, so their shadows fall on no part read.
  const shot = (shotName) => {
    must(node, `server summon minecraft:armor_stand ${middle - 1.5} ${y} ${row + 1.5}; `
      + `server summon minecraft:armor_stand ${middle + 1.5} ${y} ${row + 3.5}; wait 10t`);
    screenshot(node, shotName);
    must(node, "server kill @e[type=minecraft:armor_stand]");
  };
  const parts = [...streetParts(x, y, row, width, height), ...(corner ? faceParts(x, y, row, width, height) : [])];
  const near = `server tp @p ${middle} ${y} ${row + 12} 180 0; `
    + `camera at ${middle},${y + 1.7},${row + 11} look ${middle},${y + 1.7},${row + 1}`;
  const out = (d) => `camera at ${middle},${y + 1.7},${row + 1 + d} look ${middle},${y + 1.5},${row + 1}`;
  // A layout laid: "dark" powers the wall behind the sign's anchor, any other powers it no longer, each only where it
  // changes, as setting a block to what it is fails; then the layout, but for the dark sign.
  let powered = false;
  const lay = (layout) => {
    const wall = (layout === "dark") === powered ? ""
      : `server setblock ${x} ${y + 1} ${row} minecraft:${powered ? "white_concrete" : "redstone_block"}; `;
    powered = layout === "dark";
    // "again" lays the finest lights a second time, for how far a reading strays with nothing changed.
    const laid = layout === "again" ? "finest" : layout;
    must(node, `${wall}${powered ? "" : `neonart:lights ${x},${y + 1},${row + 1} ${laid}; `}wait 60t`);
  };
  const report = { near: {}, far: {}, cast: {} };
  must(node, `${near}; wait 40t`);
  for (const layout of layouts) {
    lay(layout);
    report.near[layout] = lumas(node, parts);
    report.cast[layout] = placedLights(node);
    shot(`${name}-${layout}`);
  }
  if (side) {
    report.side = {};
    must(node, `${side.camera}; wait 40t`);
    for (const layout of layouts) {
      lay(layout);
      report.side[layout] = lumas(node, side.parts);
      screenshot(node, `${name}-${layout}-side`);
    }
  }
  for (const d of far) {
    must(node, `server tp @p ${middle} ${y} ${row + 2 + d}; ${out(d)}; wait 20t`);
    report.far[d] = {};
    for (const layout of layouts) {
      lay(layout);
      report.far[d][layout] = lumas(node, parts);
      if (d === 16) {
        shot(`${name}-${layout}-16`);
      }
    }
  }
  lay("own");
  must(node, "camera reset; server time set noon");
  return report;
}

/** How many lights Luminel says Neon Art has placed now. */
function placedLights(node) {
  const since = now(node);
  must(node, "cmd luminel owners");
  const owned = said(node, since, "*neonart:*").map((row) => row.text).join(" ");
  // Luminel lists no row for an owner with no lights placed.
  return owned === "" ? 0 : Number(owned.match(/(\d+) placed/)?.[1] ?? NaN);
}

/** A billboard's report in a line: each layout against the sign's own near, and the pop from it far. */
function billboardLine(report) {
  const one = (value) => value.toFixed(1);
  const layouts = Object.keys(LAYOUTS).filter((layout) => layout !== "own");
  const own = report.near.own;
  const ownLeans = ["f", "w_", "a_"].map((prefix) => one(against(own, own, prefix).lean)).join("/");
  const stripes = (seen) => `${one(ripple(seen, "f1_"))}/${one(ripple(seen, "f3_"))}`;
  const near = layouts.map((layout) => {
    const floor = against(own, report.near[layout], "f");
    const wall = against(own, report.near[layout], "w_");
    const awning = against(own, report.near[layout], "a_");
    const percent = (part) => `${Math.round(100 * part.level)}% leaning ${one(part.lean)}`;
    return `${layout}: floor ${percent(floor)} (±${one(floor.change)} luma), wall ${percent(wall)}, awning `
      + `${percent(awning)}, stripes ${stripes(report.near[layout])}`;
  });
  const pops = layouts.map((layout) => `${layout} ${FAR.map((d) => one(against(report.far[d].own, report.far[d][layout])
    .change)).join("/")}`);
  return `own leaning ${ownLeans} red (floor/wall/awning), stripes ${stripes(own)}; ${near.join("; ")}; `
    + `pop at ${FAR.join("/")} blocks, mean luma: `
    + pops.join(", ");
}

// With Luminel, F10's billboard play test, for the light renderer's question whether area lights are needed: two 6×4
// boards of eight parallel tubes, rows along one and columns up the other, and a lettering sign, each on its own street
// at midnight, side by side 40 blocks apart, so none is in another's view, lit by its own eight lights and by each of
// the renderer's candidates (one across the middle, one low, two at a quarter and three quarters at 0.6, four at 0.25),
// one through each block row and one along the edge between each pair of rows at full brightness, one or two across and
// one upright standing in for the sign's every cell, each taking the place of the sign's own (neonart:lights). Each
// layout casts its count of lights, Luminel's owners say. The street is read near and from 8, 16 and 32 blocks,
// reported against the sign's own, and kept as build/playtest/<node>/billboard.json for a person to judge with the
// screenshots: near for every layout, and from 16 blocks.
function checkBillboard(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  must(node, "fly on");
  const streets = { rows: PINK_ROWS, columns: PINK_COLUMNS, open: PINK_OPEN };
  const reports = {};
  Object.entries(streets).forEach(([name, design], i) => {
    reports[name] = billboard(node, design, x + 40 * i, y, z - 216, `billboard-${name}`);
  });
  const kept = join(SHOTS, node, "billboard.json");
  mkdirSync(dirname(kept), { recursive: true });
  writeFileSync(kept, JSON.stringify(reports, null, 1));
  const counted = Object.entries(reports).every(([name, report]) => Object.entries(LAYOUTS)
    .every(([layout, count]) => report.cast[layout] - report.cast.own === count(streets[name]) - 8));
  expect(counted, "with Luminel, a billboard's lights laid out each of the light renderer's ways cast their count",
    Object.entries(reports).map(([name, report]) => `${name}: ${Object.keys(LAYOUTS)
      .map((layout) => `${layout} ${report.cast[layout]}`).join(", ")} placed`).join("; "));
  Object.entries(reports).forEach(([name, report]) => console.log(`       ${name}: ${billboardLine(report)}`));
}

// The stacked-copies layouts, for the light renderer's countsAs: the sign switched off, for the moonlit street the
// lights' own light is read against; its finest lights, its far one alone, it stacked at one point as many times as the
// finest lights' shares it stands for add up to (n), its two lights a level nearer and its four two levels nearer, each
// stacked so as to light as much together, and the finest lights again, for how far a reading strays with nothing
// changed; then at half brightness, as a tube breathing at its middle, the finest lights, n copies, the two nearer
// lights so stacked, and n/2 copies at full; and each stacked layout again with each light alone counting as its
// copies (Luminel's countsAs, 1.0.0-alpha.5).
const COPIES = ["dark", "finest", "far", "stacked", "two_stacked", "four_stacked", "again", "finest_dim",
  "stacked_dim", "two_stacked_dim", "half_stacked", "counted", "two_counted", "four_counted", "counted_dim",
  "two_counted_dim", "half_counted"];
// The distances the copies are read from: the billboard's, and 64 blocks, as a sign's detail follows the cap rather
// than distance and so steps wherever a street of signs reaches the cap.
const COPIES_FAR = [...FAR, 64];

/** A part's reading kept only for the street, the sign's own face left out. */
const street = (seen) => Object.fromEntries(Object.entries(seen).filter(([name]) => !name.startsWith("s")));

/**
 * How a layout's own light reads against another's over the parts named so: their lumas less a dark sign's, mean on
 * mean.
 */
function ownLevel(dark, base, other, prefix) {
  const names = Object.keys(base).filter((name) => name.startsWith(prefix));
  const lit = (seen) => mean(names.map((name) => seen[name].luma - dark[name].luma));
  return lit(other) / Math.max(1, lit(base));
}

/** The 95th percentile of some values, between the two nearest where it falls between. */
function p95(values) {
  const sorted = [...values].sort((one, other) => one - other);
  const at = 0.95 * (sorted.length - 1);
  const below = Math.floor(at);
  const above = Math.min(below + 1, sorted.length - 1);
  return sorted[below] + (sorted[above] - sorted[below]) * (at - below);
}

/**
 * How far a layout's reading strays from another's at one distance, as each part's luma less the other's, whole: on
 * the street alone and on every part, the sign's face too, the mean, then the 95th percentile, each so.
 */
function popAt(base, other) {
  const strays = (names) => names.map((name) => Math.abs(other[name].luma - base[name].luma));
  const onStreet = strays(Object.keys(street(base)));
  const onAll = strays(Object.keys(base));
  return `${mean(onStreet).toFixed(1)}/${mean(onAll).toFixed(1)}, p95 ${p95(onStreet).toFixed(1)}/`
    + `${p95(onAll).toFixed(1)}`;
}

/**
 * A stacked-copies report in lines: n, the copies a far light stood for, and those of the two lights a level nearer and
 * the four two levels nearer; each against the finest lights near, the floor, wall and awning, then the face, all,
 * middle and edge, as total luma and, in brackets, as the lights' own light (less the dark sign's), and the pop from
 * the finest lights at each distance read, on the street and on every part, mean and 95th percentile; at half
 * brightness, against the finest lights at half, the same for n copies and the two nearer lights, each with the block's
 * turned face and the wall round its corner.
 */
function copiesLines(report) {
  const copies = (layout) => report.cast[layout] - report.cast.far + 1;
  const percent = (value) => `${Math.round(100 * value)}%`;
  const both = (seen, base, layout, prefix) => `${percent(against(seen[base], seen[layout], prefix).level)} `
    + `(${percent(ownLevel(seen.dark, seen[base], seen[layout], prefix))})`;
  const parts = (base, layout, prefixes) => prefixes.map((prefix) => both(report.near, base, layout, prefix)).join("/");
  const pop = (base, layout) => Object.keys(report.far)
    .map((d) => popAt(report.far[d][base], report.far[d][layout])).join("; ");
  const row = (base, layout) => `${layout}: floor/wall/awning ${parts(base, layout, ["f", "w_", "a_"])}, face `
    + `${parts(base, layout, ["s", "sc_", "se_"])} (all/middle/edge), pop at ${Object.keys(report.far).join("/")} `
    + `(street/all, mean and p95) ${pop(base, layout)}`;
  const turned = (layout) => ["t_", "c_"].map((prefix) => both(report.side, "finest_dim", layout, prefix)).join("/");
  return [
    `n ${copies("stacked")} (two_stacked ${copies("two_stacked")}, four_stacked ${copies("four_stacked")}, half `
      + `${copies("half_stacked")}); against finest, total (own): ${row("finest", "far")}; `
      + `${row("finest", "stacked")}; ${row("finest", "two_stacked")}; ${row("finest", "four_stacked")}; `
      + `${row("finest", "again")}`,
    `at half, against finest_dim: ${row("finest_dim", "stacked_dim")}, turned/round ${turned("stacked_dim")}; `
      + `${row("finest_dim", "two_stacked_dim")}, turned/round ${turned("two_stacked_dim")}; `
      + `${row("finest_dim", "half_stacked")}, turned/round ${turned("half_stacked")}`,
    `counted, against finest, total (own): ${row("finest", "counted")}; ${row("finest", "two_counted")}; `
      + `${row("finest", "four_counted")}; against the copies: ${row("stacked", "counted")}; `
      + `${row("two_stacked", "two_counted")}; ${row("four_stacked", "four_counted")}`,
    `counted at half, against finest_dim: ${row("finest_dim", "counted_dim")}, turned/round ${turned("counted_dim")}; `
      + `${row("finest_dim", "two_counted_dim")}, turned/round ${turned("two_counted_dim")}; `
      + `${row("finest_dim", "half_counted")}, turned/round ${turned("half_counted")}`,
  ];
}

// With Luminel, the light renderer's stacked-copies test, whether a light should count as several (countsAs): each
// billboard (rows, columns, OPEN), hung off while powered, on a street of its own, a block on the wall beside its right
// edge, switched off, then lit by its finest lights, by its far light alone, by its far light stacked at one point n
// times, n the finest lights' shares it stands for added up, and by its two lights a level nearer, each stacked so the
// two light as much as the finest lights, each read near and from 8, 16, 32 and 64 blocks, the sign's face too; then at
// half brightness, as a tube breathing at its middle, by its finest lights, by n copies and by n/2 copies at full, read
// also on the block's face turned from the sign and on the wall round its corner; and each stacked layout again with
// its lights laid once, each counting as its copies (Luminel's countsAs). Kept as build/playtest/<node>/copies.json
// with the screenshots, for the renderer to decide on; held where the dark sign casts nothing, each far light stacks to
// its copies, each counted layout lays one light for each of its level's, and every part reads.
function checkCopies(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  must(node, "fly on");
  const dark = (design) => ({ ...design, switching: "off_while_powered" });
  const streets = { rows: dark(PINK_ROWS), columns: dark(PINK_COLUMNS), open: dark(PINK_OPEN) };
  const reports = {};
  Object.entries(streets).forEach(([name, design], i) => {
    // West of the billboard check's streets, as far out, in chunks the server keeps loaded round the player.
    reports[name] = billboard(node, design, x - 120 + 40 * i, y, z - 216, `copies-${name}`, { layouts: COPIES,
      corner: true, far: COPIES_FAR });
  });
  const kept = join(SHOTS, node, "copies.json");
  mkdirSync(dirname(kept), { recursive: true });
  writeFileSync(kept, JSON.stringify(reports, null, 1));
  const read = (seen) => Object.values(seen).every((part) => Number.isFinite(part.luma));
  const copies = (report, layout) => report.cast[layout] - report.cast.far + 1;
  // Half of n copies, rounded either way, as the shares are rounded before and after halving.
  const halved = (report) => Math.abs(copies(report, "half_stacked") - copies(report, "stacked") / 2) <= 0.5;
  const held = Object.values(reports).every((report) => report.cast.dark === report.cast.far - 1
    && report.cast.again === report.cast.finest && copies(report, "stacked") >= 2
    && copies(report, "two_stacked") >= 2 && copies(report, "four_stacked") >= 4 && halved(report)
    && report.cast.stacked_dim === report.cast.stacked && report.cast.two_stacked_dim === report.cast.two_stacked
    && report.cast.counted === report.cast.far && report.cast.half_counted === report.cast.far
    && report.cast.counted_dim === report.cast.far && report.cast.two_counted - report.cast.dark <= 2
    && report.cast.four_counted - report.cast.dark <= 4
    && report.cast.two_counted_dim === report.cast.two_counted
    && COPIES.every((layout) => read(report.near[layout]) && read(report.side[layout])));
  expect(held, "with Luminel, a billboard switched off casts nothing; its far light stacks to as many copies as the "
    + "shares it stands for, half as many at full, its two and four nearer lights to theirs, each counted layout lays "
    + "one light for each of the level's, and every part of its street, its face and round its corner reads",
    Object.entries(reports).map(([name, report]) => `${name}: ${COPIES.map((layout) => `${layout} `
      + `${report.cast[layout]}`).join(", ")} placed`).join("; "));
  Object.entries(reports).forEach(([name, report]) => copiesLines(report).forEach((line) => console.log(
    `       ${name}: ${line}`)));
  console.log(`       ${luminelOwned(node)}`);
}

/** What Luminel says of Neon Art's lights (placed, drawn, waiting, set aside) and of the most it draws a frame. */
function luminelOwned(node) {
  const since = now(node);
  must(node, "cmd luminel owners; cmd luminel status");
  const owned = said(node, since, "*neonart:*").map((row) => row.text).join(" ");
  const most = said(node, since, "*at*most*").map((row) => row.text.match(/at most \d+ lights[^(;]*/)?.[0])
    .find(Boolean);
  return `${owned || "nothing owned"}; ${most ?? "no cap read"}`;
}

/**
 * Steps the frozen game's clock on to the next tick at a phase of a cycle so many ticks long, as a sign hung at a block
 * keeps it; the glow command's report there then. The server sets the client's clock to its own once a second, frozen
 * or not, so a step that time lands in can end with the sign's ticker a tick off the clock then set. So the steps up
 * to the tick before are waited out past the server's time, and the last is stepped alone, its ticker reading the
 * clock as the server has it; stepped again should it land elsewhere, or its lights be set for another tick, and
 * thrown out after three tries. Frozen, the frames draw the tick after the clock (a whole tick's share), so a pixel
 * read here shows that tick: the phases asked for keep a tick inside an edge.
 */
function stepToPhase(node, [x, y, z], cycle, phase) {
  // Landed: the clock at the phase, and the sign's lights, where it casts any, set for that very tick.
  const landed = (report) => report.tick % cycle === phase && (report.lights === "" || report.litFor === report.tick);
  let report = glow(node, x, y, z);
  for (let tries = 0; tries < 3 && !landed(report); tries++) {
    const before = (((phase - 1 - report.tick) % cycle) + cycle) % cycle;
    // The server steps at its own rate, 20 ticks a second, and sends its time each 20 ticks.
    if (before > 0) {
      must(node, `server tick step ${before}; wait ${before + 25}t`);
    }
    must(node, "server tick step 1; wait 20t");
    report = glow(node, x, y, z);
  }
  if (!landed(report)) {
    throw new Error(`the clock never landed on phase ${phase} of ${cycle}: tick ${report.tick}, lights set for `
      + `${report.litFor}`);
  }
  return report;
}

/**
 * Waits out the next buzz due of the sign hung at a block (neonart:glow), at most four minutes off: how many ticks off
 * it fell due, -1 for none, and how many buzzes this client played meanwhile.
 */
function buzzWaited(node, [x, y, z]) {
  const before = glow(node, x, y, z);
  const due = before.buzzNext < 0 ? -1 : before.buzzNext - before.tick;
  if (due >= 0) {
    must(node, `wait ${due + 10}t`, due / 20 + 60);
  }
  return { due, heard: glow(node, x, y, z).buzzes - before.buzzes };
}

// The tubes' effects (F09), at midnight on a white wall. A sign of six pink bars, one for each effect, hangs, and with
// the game's ticks frozen and stepped to chosen ticks, its blinking bar is lit at a tick it is on and dull at one it is
// off, while its steady bar reads the same at both, as Neon Art's glow command says each tube is; its write-on bar,
// half written, lit at its start and dull at its end. Unfrozen, a sign of sixteen flickering tubes buzzes as the first
// of them stutters, as neonart:glow says one falls due, with the player beside it, and not with the player 20 blocks
// off. In the designer, the effect button sets the next tube
// blinking, and the picture of a tube drawn so is painted again tick by tick, but no longer once it is undone.
// Screenshotted on and off, half written, four times running over two seconds, and in the designer.
function checkEffects(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 128;
  must(node, `server fill ${x - 9} ${y} ${row} ${x + 9} ${y + 6} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  hangSquare(node, SIX_EFFECTS, x - 1, y + 1, row);
  const sign = [x - 1, y + 1, row + 1];
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 7.5} 180 0; `
    + `camera at ${x + 0.5},${y + 2.5},${row + 6} look ${x + 0.5},${y + 2.5},${row + 1}; wait 20t; server tick freeze`);
  // A point on a bar, its middle unless told how many pixels across, at the tubes' axis off the wall.
  const bar = (i, across = 24) => `@${onSign(x, y, row, across, 44 - 8 * i, 1.5)}`;
  const read = () => must(node, `pixels steady=${bar(0)} blink=${bar(2)} start=${bar(5, 6)} end=${bar(5, 42)} `
    + "r=0.04");
  const on = stepToPhase(node, sign, 2 * BLINK, 2);
  const lit = read();
  screenshot(node, "effects-on");
  const off = stepToPhase(node, sign, 2 * BLINK, BLINK + 2);
  const dull = read();
  screenshot(node, "effects-off");
  const writing = stepToPhase(node, sign, WRITE_ON, WRITING / 2);
  const written = read();
  screenshot(node, "effects-writing");
  must(node, "server tick unfreeze; wait 5t");
  // Watched running, as no one frame shows an effect: four frames over two seconds.
  for (const frame of [1, 2, 3, 4]) {
    must(node, "wait 7t");
    screenshot(node, `effects-running-${frame}`);
  }
  const told = (report) => `tick ${report.tick}: ${report.effects} at ${report.brightness}`;
  expect(on.effects === "steady flicker blink pulse chase write_on" && lit.blink.luma > 2 * dull.blink.luma
    && Math.abs(lit.steady.luma - dull.steady.luma) <= lit.steady.luma / 10
    && on.brightness.split(" ")[2] === "1.00" && off.brightness.split(" ")[2] === "0.00",
  "a blinking bar is lit while it is on and dull while it is off, a steady one alike at both",
  `blink ${Math.round(lit.blink.luma)} on and ${Math.round(dull.blink.luma)} off, steady `
    + `${Math.round(lit.steady.luma)} and ${Math.round(dull.steady.luma)}; ${told(on)}; ${told(off)}`);
  expect(written.start.luma > 2 * written.end.luma,
    "a write-on bar half written is lit at its start and dull at its end",
    `start ${Math.round(written.start.luma)}, end ${Math.round(written.end.luma)}; ${told(writing)}`);
  hangSquare(node, FLICKERS, x + 4, y + 1, row);
  const flickers = [x + 4, y + 1, row + 1];
  must(node, `server tp @p ${x + 5} ${y} ${row + 4.5} 180 0; wait 5t`);
  const near = buzzWaited(node, flickers);
  must(node, `server tp @p ${x + 5} ${y} ${row + 24.5} 180 0; wait 5t`);
  const far = buzzWaited(node, flickers);
  expect(near.due >= 0 && near.heard > 0 && far.due >= 0 && far.heard === 0,
    "flickering tubes buzz as the first of them stutters beside the sign, and not 20 blocks off",
    `${near.heard} buzzes as one fell due ${near.due} ticks on beside it; ${far.heard} as one fell due ${far.due} `
      + "ticks on 20 blocks off");
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, row + 10);
  if (opened.open !== true) {
    expect(false, "the designer opens to set an effect", `not open ${opened.err ?? ""}`);
    return;
  }
  clickButtons(node, "Effect: Steady");
  const listed = designer(node);
  const about = hoverOption(node, "Effect: Blink");
  screenshot(node, "effects-menu");
  clickOption(node, "Effect: Blink");
  const picked = designer(node);
  clickButtons(node, "Effect: Blink");
  must(node, "key press escape; wait 3t");
  const escaped = designer(node);
  clickButtons(node, "Effect: Blink");
  clickPixels(node, [[4, 8]]);
  const clickedOff = designer(node);
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t");
  const blinking = designer(node);
  must(node, "wait 15t");
  const later = designer(node);
  screenshot(node, "effects-designer");
  clickButtons(node, "Undo");
  const undone = designer(node);
  must(node, "wait 15t");
  const still = designer(node);
  clickButtons(node, "Cancel");
  expect(listed.menu === "Steady*|Flicker|Blink|Pulse|Chase|Write-on"
    && about.said === "On and off, once a second at normal speed" && picked.menu === "" && picked.open
    && escaped.menu === "" && escaped.open && clickedOff.menu === "" && clickedOff.drawing === 0,
  "the effect button opens a menu of the effects, the next tube's selected, the hint saying what the one under the "
    + "mouse does, shut by a pick, by Escape and by a click off it, which lays no point",
  `listed ${listed.menu || "nothing"}; Blink under the mouse: "${about.said}"; after a pick ${picked.menu || "shut"}, `
    + "after Escape "
    + `${escaped.menu || "shut"}, after a click off it ${clickedOff.menu || "shut"} with ${clickedOff.drawing} `
    + `${escaped.menu || "shut"}, after a click off it ${clickedOff.menu || "shut"} with ${clickedOff.drawing} `
    + "points laid");
  expect(blinking.effect === "blink" && blinking.effects === "blink" && later.painted > blinking.painted
    && undone.tubes === 0 && still.painted === undone.painted,
  "the effect picked sets the next tube blinking, its picture painted again tick by tick, and not once undone",
  `next ${blinking.effect}, tubes ${blinking.effects || "none"}, painted at ${blinking.painted} then `
    + `${later.painted}; undone ${undone.tubes} tubes, painted at ${undone.painted} then ${still.painted}`);
}

// With Luminel, the light follows its tubes' effect: a blinking bar on a white wall at midnight lights the wall beside
// it pink while it is on and leaves it as the moon has it, pink no longer, while it is off, snapping. The game's ticks
// frozen and stepped to the tick it lights and the tick it goes dark, its light is cast lit whole and then not at all,
// on the very tick its tube is (neonart:glow). Screenshotted on and off.
function checkEffectsLit(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 136;
  must(node, `server fill ${x - 6} ${y} ${row} ${x + 6} ${y + 4} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  hangSquare(node, BLINKING_BAR, x, y + 1, row);
  const sign = [x, y + 1, row + 1];
  // The player stands behind the camera, clear of the effects play's wall a row on (z - 128): inside it, the game
  // draws the wall's face over the whole picture, and the signs before it, now solid, keep the player from being
  // pushed out.
  must(node, `server tp @p ${x + 1} ${y} ${row + 7.5} 180 0; `
    + `camera at ${x + 1},${y + 1.5},${row + 7} look ${x + 1},${y + 1.5},${row + 1}; wait 60t; server tick freeze`);
  const wall = `@${x - 0.5},${y + 1.5},${row + 1.02}`;
  const on = stepToPhase(node, sign, 2 * BLINK, 0);
  const lit = must(node, `pixels wall=${wall} r=0.15`).wall;
  screenshot(node, "effects-lit-on");
  const off = stepToPhase(node, sign, 2 * BLINK, BLINK);
  const dark = must(node, `pixels wall=${wall} r=0.15`).wall;
  screenshot(node, "effects-lit-off");
  must(node, "server tick unfreeze; wait 5t; camera reset; server time set noon");
  expect(leans(lit, "r") >= LIT_LEANS && leans(dark, "r") < LIT_LEANS / 3 && lit.luma > dark.luma,
    "with Luminel, a blinking bar lights the wall pink while it is on and leaves it unlit while it is off",
    `wall ${Math.round(lit.luma)} luma leaning ${Math.round(leans(lit, "r"))} red on, ${Math.round(dark.luma)} `
      + `leaning ${Math.round(leans(dark, "r"))} off`);
  expect(on.lights === "blink:1.00" && on.brightness === "1.00" && off.lights === "blink:0.00"
    && off.brightness === "0.00",
  "its light lights and goes dark on the very tick its tube does",
  `tick ${on.tick}: tube ${on.brightness}, light ${on.lights || "none"}; tick ${off.tick}: tube ${off.brightness}, `
    + `light ${off.lights || "none"}`);
}

// Four pink bars blinking on one sign (F24): plain, set back half a cycle, at double speed, and plain again lowest, so
// a bar's place is not what tells them apart.
const FOUR_TIMINGS = {
  width: 2, height: 2, backing: "none",
  tubes: [{}, { delay: 6 }, { speed: "fast" }, {}].map((timing, i) => ({
    points: [[4, 28 - 8 * i], [28, 28 - 8 * i]], closed: false, color: PINK, effect: "blink", ...timing,
  })),
};
// The ticks of a blink's cycle the timing play reads the bars at, each a tick inside an edge, and how bright each bar
// is then, top to bottom: the plain bars on for the cycle's first half, the delayed one for its second, the fast one
// for the first half of each half.
const TIMING_PHASES = [[2, "1.00 0.00 1.00 1.00"], [6, "1.00 0.00 0.00 1.00"], [12, "0.00 1.00 1.00 0.00"],
  [16, "0.00 1.00 0.00 0.00"]];

// Each tube's timing (F24), at midnight on a white wall. A sign of four blinking bars (FOUR_TIMINGS) hangs, and with
// the game's ticks frozen and stepped to four ticks of the cycle, each bar is lit where neonart:glow says it is on and
// dull where it is off (its least luma lit over twice its most dull), as a delay and a speed tell it: the delayed bar
// lit while the plain ones are dull, the fast one twice in a cycle. With a light renderer, the bars timed apart cast
// lights apart, lit and dark at once. In the designer, the delay and the speed are greyed for a steady tube, take a
// click once Blink is picked, the delay stepped six twelfths on and back one with Shift, the speed on to double; the
// bar then drawn takes them, picking Steady greys them with their values kept, and Done saves the bar's into the sign
// in hand. Screenshotted at each tick and in the designer; the build taken down after.
function checkTiming(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 224;
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 5} ${y + 4} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  hangSquare(node, FOUR_TIMINGS, x, y + 1, row);
  const sign = [x, y + 1, row + 1];
  must(node, `server tp @p ${x + 1} ${y} ${row + 7.5} 180 0; `
    + `camera at ${x + 1},${y + 2},${row + 6} look ${x + 1},${y + 2},${row + 1}; wait 20t; server tick freeze`);
  const bars = [0, 1, 2, 3];
  const bar = (i) => `@${onSign(x + 1, y, row, 16, 28 - 8 * i, 1.5)}`;
  const seen = TIMING_PHASES.map(([phase, expected]) => {
    const report = stepToPhase(node, sign, 2 * BLINK, phase);
    const pixels = must(node, `pixels ${bars.map((i) => `bar${i}=${bar(i)}`).join(" ")} r=0.04`);
    screenshot(node, `timing-${phase}`);
    return { phase, expected, report, lumas: bars.map((i) => Math.round(pixels[`bar${i}`].luma)) };
  });
  must(node, "server tick unfreeze; wait 5t; camera reset");
  const set = timingSet(node, x, y, row + 10);
  send(node, "?server time set noon");
  takeDown(node, [[[x - 4, y, row + 1], [x + 5, y + 4, row + 1]], [[x - 4, y, row], [x + 5, y + 4, row]]]);
  const on = (each, i) => each.expected.split(" ")[i] === "1.00";
  const apart = bars.map((i) => {
    const lit = seen.filter((each) => on(each, i)).map((each) => each.lumas[i]);
    const dull = seen.filter((each) => !on(each, i)).map((each) => each.lumas[i]);
    return Math.min(...lit) > 2 * Math.max(...dull);
  });
  const told = seen.map((each) => `tick ${each.report.tick}: ${each.report.brightness} told, ${each.lumas.join("/")} `
    + "luma").join("; ");
  expect(seen[0].report.timings === "0:normal 6:normal 0:fast 0:normal"
    && seen.every((each) => each.report.brightness === each.expected) && apart.every(Boolean),
  "four blinking bars, plain, delayed half a cycle, at double speed and plain again, are each lit and dull as their "
    + "timing tells, read at four ticks of the cycle",
  `timings ${seen[0].report.timings}; ${told}; ${apart.map((each, i) => `bar ${i} ${each ? "apart" : "not apart"}`)
    .join(", ")}`);
  const casts = seen.every((each) => each.report.lights !== "");
  expect(!casts || seen.every((each) => each.report.lights.includes("blink:1.00")
    && each.report.lights.includes("blink:0.00")),
  `the bars timed apart ${casts ? "cast lights apart, lit and dark at once" : "cast no lights, as no renderer runs"}`,
  seen.map((each) => `tick ${each.report.tick}: ${each.report.lights || "none"}`).join("; "));
  expect(set.steady.delay === "No delay" && !set.steady.delayActive && set.steady.speed === "Speed: normal"
    && !set.steady.speedActive && set.blink.delayActive && set.blink.speedActive
    && set.delays.join(" > ") === "Delay: 1/2 of the cycle > Delay: 5/12 of the cycle > Delay: 1/2 of the cycle"
    && set.sped === "Speed: double" && set.drawn === "6:fast" && set.kept.delay === "Delay: 1/2 of the cycle"
    && !set.kept.delayActive && set.kept.speed === "Speed: double" && !set.kept.speedActive && set.saved === "6:fast",
  "the designer's delay and speed are greyed for steady, stepped on and back with Shift once Blink is picked, taken "
    + "by the bar drawn, greyed with their values kept for steady again, and saved into the sign",
  `steady: ${timingTold(set.steady)}; blink: ${timingTold(set.blink)}; stepped ${set.delays.join(" > ")}, `
    + `${set.sped}; drawn ${set.drawn || "none"}; steady again: ${timingTold(set.kept)}; saved ${set.saved || "none"}`);
}

// The designer's delay and speed buttons as the screen lists them: each one's label, its key and whether it takes a
// click.
function timingButtons(node) {
  const rows = (must(node, "screen").rows ?? []).filter((row) => row.kind === "button");
  const delay = rows.find((row) => row.label === "No delay" || row.label.startsWith("Delay: ")) ?? {};
  const speed = rows.find((row) => row.label.startsWith("Speed: ")) ?? {};
  return { delay: delay.label, delayKey: delay.key, delayActive: delay.active !== false, speed: speed.label,
    speedKey: speed.key, speedActive: speed.active !== false };
}

function timingTold(buttons) {
  return `${buttons.delay}${buttons.delayActive ? "" : " (greyed)"}, ${buttons.speed}`
    + `${buttons.speedActive ? "" : " (greyed)"}`;
}

/**
 * The timing play's turn in the designer, a blank sign in hand: the delay and speed buttons for steady, then for
 * Blink; the delay's labels after six clicks, a Shift-click and a click; the speed's after a click; the bar drawn's
 * timing; the buttons for Steady again; and the timing Done saves into the sign in hand.
 */
function timingSet(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  const missing = { delay: "", delayActive: false, speed: "", speedActive: false };
  if (openDesigner(node, x, y, row).open !== true) {
    return { steady: missing, blink: missing, delays: [], sped: "", drawn: "", kept: missing, saved: "" };
  }
  const steady = timingButtons(node);
  clickButtons(node, "Effect: Steady");
  clickOption(node, "Effect: Blink");
  const blink = timingButtons(node);
  for (let i = 0; i < 6; i++) {
    must(node, `click ${timingButtons(node).delayKey}; wait 3t`);
  }
  const delays = [timingButtons(node).delay];
  must(node, `key down left.shift; wait 2t; click ${timingButtons(node).delayKey}; wait 3t; key up left.shift; `
    + "wait 2t");
  delays.push(timingButtons(node).delay);
  must(node, `click ${timingButtons(node).delayKey}; wait 3t`);
  delays.push(timingButtons(node).delay);
  must(node, `click ${timingButtons(node).speedKey}; wait 3t`);
  const sped = timingButtons(node).speed;
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t");
  const drawn = designer(node).timings;
  screenshot(node, "timing-designer");
  clickButtons(node, "Effect: Blink");
  clickOption(node, "Effect: Steady");
  const kept = timingButtons(node);
  clickButtons(node, "Done");
  must(node, "wait 10t");
  return { steady, blink, delays, sped, drawn, kept, saved: held(node).timings };
}

// A pink bar two blocks across, always on, and F11's night sign: the same bar set off while powered, so a daylight
// sensor beside it lights it only by night.
const DAY_BAR = {
  width: 2, height: 1, backing: "none", tubes: [{ points: [[4, 8], [28, 8]], closed: false, color: PINK }],
};
const NIGHT_BAR = { ...DAY_BAR, switching: "off_while_powered" };
// The ways of answering redstone, as the designer's menu lists them.
const SWITCHING_LABELS = ["Always on", "On while powered", "Off while powered"];

// A night sign (off while powered) hung on a white wall beside a daylight sensor, an always-on bar beside it out of the
// sensor's reach, across a day (F11): at noon, the sensor powered, the night sign is switched off, its cells (on the
// server) and this client agreeing, its tube dull glass beside the other's (at most 0.6 as bright, read on the tubes'
// axis, and told as 0 by neonart:glow), and it casts no light; at midnight it is on again, lit as the other is (at
// least 0.8 as bright, as Luminel on 1.21.1 draws one of two like bars brighter than the other, whichever switched),
// and casts its lights again. The lights are told only with a light renderer, which casts them. Each time read 60 ticks
// after it is set, as a daylight sensor looks at the sky once a second; screenshotted at both. In the designer, the
// redstone menu lists the three ways, always on selected, and on while powered and then off while powered are picked
// from it, which Done saves into the sign in hand; screenshotted. Lit at midnight and switched off at noon again, the
// night sign goes out with a buzz heard with the player 4 blocks before it, and not 20 off. The build is taken down
// after, as it stands in the billboard's sight of its rows street.
function checkRedstone(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 192;
  must(node, `server fill ${x - 6} ${y} ${row} ${x + 7} ${y + 4} ${row} minecraft:white_concrete; `
    + `server fill ${x - 6} ${y - 1} ${row + 1} ${x + 7} ${y - 1} ${row + 9} minecraft:white_concrete; `
    + "server weather clear");
  hangSquare(node, NIGHT_BAR, x - 3, y + 1, row);
  hangSquare(node, DAY_BAR, x + 2, y + 1, row);
  must(node, `server setblock ${x - 4} ${y + 1} ${row + 1} minecraft:daylight_detector`);
  const noon = nightSignAt(node, x, y, row, "noon");
  const midnight = nightSignAt(node, x, y, row, "midnight");
  must(node, "camera reset");
  const near = goneOut(node, x, y, row, 4);
  const far = goneOut(node, x, y, row, 20);
  send(node, "?server time set noon");
  const set = switchingSet(node, x, y, row + 10);
  takeDown(node, [[[x - 6, y, row + 1], [x + 7, y + 4, row + 1]], [[x - 6, y, row], [x + 7, y + 4, row]],
    [[x - 6, y - 1, row + 1], [x + 7, y - 1, row + 9], "minecraft:grass_block"]]);
  const told = (at) => `server ${at.server ? "on" : "off"}, client ${at.night.on ? "on" : "off"} at `
    + `${at.night.brightness}, `
    + `${Math.round(at.lumas.night)} luma against ${Math.round(at.lumas.day)}, lights "${at.night.lights}" against `
    + `"${at.day.lights}"`;
  const casts = noon.day.lights !== "";
  expect(noon.server === false && noon.night.on === false && noon.day.on === true
    && noon.lumas.night <= noon.lumas.day * 0.6 && noon.night.brightness === "0.00" && noon.night.lights === "",
    "a sign set off while powered beside a daylight sensor is switched off by day, dull and casting no light",
    told(noon));
  expect(midnight.server === true && midnight.night.on === true
    && midnight.lumas.night >= midnight.lumas.day * 0.8
    && (!casts || midnight.night.lights !== ""),
    `at midnight it is switched on, lit as an always-on sign is${casts ? ", casting its lights again" : ""}`,
    told(midnight));
  const went = (out) => `${out.heard} heard as it went from ${out.was ? "on" : "off"} to ${out.now ? "on" : "off"}`;
  expect(near.was && !near.now && near.heard === 1 && far.was && !far.now && far.heard === 0,
    "a sign switched off goes out with a buzz heard 4 blocks before it, and not 20 blocks off",
    `4 blocks before it ${went(near)}; 20 blocks off ${went(far)}`);
  expect(set.menu === "Always on*|On while powered|Off while powered"
    && set.labels === "Always on > On while powered > Off while powered" && set.designer === "off_while_powered"
    && set.saved === "off_while_powered",
  "the designer's redstone button opens a menu of the ways of answering redstone, each picked in turn, saved by Done",
  `listed ${set.menu || "nothing"}; ${set.labels || "not open"}; the designer holds ${set.designer}, the sign in `
    + `hand ${set.saved}`);
}

/**
 * A blank sign's designer opened from x y row: on while powered and then off while powered picked from its redstone
 * menu, a bar drawn and the design saved with Done; what the menu listed first, the labels the button showed, and the
 * switching the designer and then the sign in hand held.
 */
function switchingSet(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  if (openDesigner(node, x, y, row).open !== true) {
    return { menu: "", labels: "", designer: "", saved: "" };
  }
  const label = () => (must(node, "screen").rows ?? []).filter((each) => each.kind === "button")
    .map((each) => each.label).find((text) => SWITCHING_LABELS.includes(text)) ?? "none";
  const labels = [label()];
  clickButtons(node, labels[0]);
  const { menu } = designer(node);
  screenshot(node, "redstone-menu");
  clickOption(node, SWITCHING_LABELS[1]);
  labels.push(label());
  clickButtons(node, labels[1]);
  clickOption(node, SWITCHING_LABELS[2]);
  labels.push(label());
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t");
  const report = designer(node);
  screenshot(node, "redstone-designer");
  clickButtons(node, "Done");
  must(node, "wait 10t");
  return { menu, labels: labels.join(" > "), designer: report.switching, saved: held(node).switching };
}

/**
 * The redstone check's night sign lit at midnight and switched off at noon by its daylight sensor, with the player so
 * many blocks before it: whether it was on and is on after, and how many signs this client heard go out meanwhile.
 */
function goneOut(node, x, y, row, away) {
  // From 26.1 on, setting the clock to the time it already shows is refused.
  send(node, "?server time set midnight");
  must(node, `server tp @p ${x - 1.5} ${y} ${row + away + 1.5} 180 0; wait 60t`);
  const before = glow(node, x - 3, y + 1, row + 1);
  send(node, "?server time set noon");
  must(node, "wait 60t");
  const after = glow(node, x - 3, y + 1, row + 1);
  return { was: before.on, now: after.on, heard: after.outs - before.outs };
}

function nightSignAt(node, x, y, row, time) {
  // From 26.1 on, setting the clock to the time it already shows is refused.
  send(node, `?server time set ${time}`);
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 10.5} 180 0; `
    + `camera at ${x + 0.5},${y + 2},${row + 8} look ${x + 0.5},${y + 2},${row + 1}; wait 60t`);
  const [onServer] = send(node, `?server execute if block ${x - 3} ${y + 1} ${row + 1} ${MOD_ID}:neon_sign[on=true]`);
  const bar = (anchor) => `@${onSign(anchor + 1, y, row, 16, 8, 1.5)}`;
  const seen = must(node, `pixels night=${bar(x - 3)} day=${bar(x + 2)} r=0.04`);
  screenshot(node, `redstone-${time}`);
  return {
    server: onServer.ok !== false, night: glow(node, x - 3, y + 1, row + 1), day: glow(node, x + 2, y + 1, row + 1),
    lumas: { night: seen.night.luma, day: seen.day.luma },
  };
}

// Copying a hung sign (F12), at midnight on a white wall: a blank Neon Sign used while sneaking by a survival player on
// a cell of a hung pink heart copies nothing while they carry none of its bill (F20), saying what is missing; given it,
// the sign takes the design, saying so over the hotbar, the bill taken, and the designer stays shut; the copy then
// hangs beside it, carrying the same design. Screenshotted with both hung, then taken down, as the wall stands in the
// billboard's sight of its rows street.
function checkSignCopy(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 200;
  must(node, `server fill ${x - 5} ${y} ${row} ${x + 5} ${y + 4} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  hangSquare(node, PINK_HEART, x - 3, y + 1, row);
  send(node, "?server clear @p");
  // A survival player's reach is shorter than a creative one's: each use from just in front of its sign.
  must(node, `server gamemode survival @p; server give @p ${SIGN} 1; wait 5t; select 0; `
    + `server tp @p ${x - 2} ${y} ${row + 3.5} 180 0; wait 10t`);
  const unpaidSince = now(node);
  must(node, `use ${x - 3},${y + 2},${row + 1} sneak; wait 10t`);
  const missing = said(node, unpaidSince, "Missing*");
  const unpaid = held(node);
  // The heart's bill: three copper ingots, four black concrete, its glass and a magenta dye; 64 of each given.
  const bill = ["copper_ingot", "black_concrete", "glass_pane", "magenta_dye"].map((item) => `minecraft:${item}`);
  must(node, `${bill.map((item) => `server item replace entity @p container.${9 + bill.indexOf(item)} with ${item} 64`)
    .join("; ")}; wait 5t`);
  const since = now(node);
  must(node, `use ${x - 3},${y + 2},${row + 1} sneak; wait 10t`);
  const told = said(node, since, "*copied*").length;
  const shut = designer(node).open !== true;
  const copy = held(node);
  const left = bill.map((item) => itemsIn(node, "entity @p", "container.*", item));
  must(node, `server tp @p ${x + 3} ${y} ${row + 3.5} 180 0; wait 10t; use ${x + 2},${y + 1},${row}; wait 10t; `
    + `camera at ${x + 0.5},${y + 2},${row + 7} `
    + `look ${x + 0.5},${y + 2},${row + 1}; wait 20t`);
  screenshot(node, "sign-copy");
  must(node, "camera reset; server gamemode creative @p");
  const original = placed(node, [x - 3, y + 1, row + 1]);
  const hung = placed(node, [x + 2, y + 1, row + 1]);
  takeDown(node, [[[x - 5, y, row + 1], [x + 5, y + 4, row + 1]], [[x - 5, y, row], [x + 5, y + 4, row]]]);
  const same = (a, b) => a.sign === true && a.size === b.size && a.colors === b.colors && a.points === b.points;
  expect(missing.length === 1 && !(unpaid.tubes > 0), "a blank sign sneak-used on a hung sign by a survival player "
    + "carrying none of its bill copies nothing, saying what is missing",
  `${missing.map((line) => `"${line.text}"`).join(", ") || "nothing said"}; the sign in hand carries `
      + `${unpaid.tubes ?? 0} tubes`);
  expect(left[0] === 61 && left[1] === 60 && left[2] < 64 && left[3] === 63,
    "the copy takes the heart's bill: three copper ingots, four black concrete, its glass and a magenta dye",
    `left of 64: ${left.join(", ")} copper, concrete, panes and dye`);
  expect(told === 1 && shut && copy.size === original.size && copy.colors === original.colors && same(hung, original),
    "a blank sign sneak-used on a hung sign copies its design, which then hangs as the same",
    `${told} message(s) of copying, the designer ${shut ? "shut" : "open"}; the sign in hand ${copy.size} in `
      + `${copy.colors}; hung ${hung.size} in ${hung.colors} with ${hung.points} points, against ${original.size} in `
      + `${original.colors} with ${original.points}`);
}

const CHECKS = {
  loads: { run: checkLoads, smoke: true, about: "the game starts with Neon Art loaded on the node's loader" },
  "in-world": { run: checkInWorld, smoke: true, about: "a fresh flat world is made and joined" },
  "sign-hangs": { run: checkSignHangs, about: "a survival player hangs a framed star, whole and lit" },
  "sign-heard": { run: checkSignHeard, about: "a sculk sensor hears a sign hung" },
  "sign-refused": { run: checkSignRefused, about: "a sign without a wall or room is refused, saying why" },
  "sign-taken-down": { run: checkSignTakenDown, about: "breaking a sign's block takes it down, dropping one" },
  mounts: { run: checkMounts, about: "a sign on a bracket, chains, a post and a base by the look, held by each" },
  preview: { run: checkPreview, about: "a held sign's outline shows where it would go, its mount and its misfits" },
  flat: { run: checkFlat, about: "a sign lies flat on a floor and under a ceiling as looked at steeply" },
  solid: { run: checkSolid, about: "a sign on a base stops a player walking into it; refused over a pig" },
  crossover: { run: checkCrossover, about: "two tubes crossing, the earlier bent back under the later" },
  "crossover-three": {
    run: (node) => checkCrossover(node, CROSSED_THREE, "crossover-three"),
    about: "three tubes crossing at one place, stacked each behind the next",
  },
  glass: { run: checkGlass, about: "a sign inside a window of glass, seen at night from both sides and at noon" },
  claims: { run: checkClaims, needs: "flan",
    about: "with Flan, a sign reaching into a claim from outside is refused; one beside it hangs" },
  "sign-drawn": { run: checkSignDrawn, without: "luminel",
    about: "a sign's tubes are drawn, bright at midnight and at noon" },
  "sign-lit": { run: checkSignLit, needs: "luminel",
    about: "with Luminel, signs light a white wall in their own colors" },
  designer: { run: checkDesigner, about: "the designer draws a loop and a zigzag, undoes, redoes and saves them" },
  clash: { run: checkClash, about: "the designer refuses a tube pressing along another, but lets it cross" },
  "designer-edit": { run: checkDesignerEdit,
    about: "the designer's size picker, editing tools, look, keyboard and GUI scales" },
  "designer-select": { run: checkDesignerSelect,
    about: "several tubes selected: all at once, carried together, one alone, two boxed in" },
  "copy-paste": { run: checkCopyPaste,
    about: "tubes copied, pasted and moved, duplicated, cut, the edit menu, and pasted into another sign" },
  "buttons-centered": { run: checkButtonsCentered,
    about: "every designer button's icon and words measured on screenshots, centered top to bottom, at GUI 2 and 3" },
  "designer-views": { run: checkDesignerViews,
    about: "the designer's canvas, size picker and Saved tab kept whole at GUI 2 and 3 for review" },
  palette: { run: checkPalette, about: "the designer's fifteen colors, and a sign in each hung lit and dark" },
  "sign-copy": { run: checkSignCopy, about: "a blank sign sneak-used on a hung sign copies its design" },
  "sign-edit": { run: checkSignEdit, about: "a hung sign sneak-used opens the designer, recolored, saved on the wall" },
  templates: { run: checkTemplates,
    about: "the library's tabs in English and German, and each template opened, lit and hung on a wall" },
  bill: { run: checkBill, about: "in survival the designer shows what Done would take, and what an edit gives back" },
  paying: { run: checkPaying, about: "a survival player crafts signs and pays for each as Done saves it" },
  "drawing-kept": { run: checkDrawingKept,
    about: "a drawing the server turned down comes back as the designer opens on the same sign again" },
  library: { run: checkLibrary,
    about: "the designer saves a design by name, and lists, scrolls, opens and deletes the saved ones" },
  shapes: { run: checkShapes, about: "the shapes panel; every frame and three symbols placed and recolored" },
  lettering: { run: checkLettering, about: "the text tool; OPEN and two lines typed on the board, set and refused" },
  redstone: { run: checkRedstone,
    about: "a sign set off while powered by a daylight sensor is dark by day and lit by night" },
  "sign-edge": { run: checkSignEdge, needs: "luminel",
    about: "with Luminel, a tube along the edge between a sign's rows stands in for both" },
  effects: { run: checkEffects, about: "each tube's effect drawn by the game's clock, its buzz, and in the designer" },
  "effects-lit": { run: checkEffectsLit, needs: "luminel",
    about: "with Luminel, a blinking tube's light snaps on and off with it" },
  timing: { run: checkTiming,
    about: "each tube's delay and speed: four blinking bars read apart, and in the designer" },
  "sign-detail": { run: checkSignDetail, needs: "luminel",
    about: "with Luminel, a wall of signs past the cap keeps its near signs whole and cuts its far ones" },
  billboard: { run: checkBillboard, needs: "luminel",
    about: "with Luminel, a billboard's light laid out each of the light renderer's ways, read near and far" },
  copies: { run: checkCopies, needs: "luminel",
    about: "with Luminel, a billboard's far light stacked as copies at one point, against its finest lights" },
  "sign-shared": { run: checkSignShared, needs: "luminel",
    about: "with Luminel, a sign of many lights lights as one light to each cell" },
  "sign-picked": { run: checkSignPicked, about: "picking a sign in creative gives its design" },
  "sign-tab": { run: checkSignTab, about: "the Redstone tab lists the blank sign after the redstone lamp" },
  "sign-crafted": { run: checkSignCrafted, about: "a survival player crafts a sign from the recipe book" },
  "glow-close": { run: checkGlowClose,
    about: "Shop Frame's glow up close, its corner from a block, the sign from eight and in fog, at midnight" },
  "glow-staggered": { run: checkGlowStaggered,
    about: "a sign's glow past its board in front of another sign, hung at midnight, for the order signs draw in" },
  "small-lettering": { run: checkSmallLettering,
    about: "OPEN 24 set at 8 and 12 pixels high, hung at midnight and screenshotted up close for its counters" },
  "wall-cost": { run: checkWallCost,
    about: "what a wall of 24 signs, the templates twice and four of the most a design holds, costs the frames" },
};

// --- Frame cost ------------------------------------------------------------------------------------------------------

/** The most a design holds, lit steady: 64 bold tubes of 16 smooth points each, zigzagging across an 8×3 board. */
const MOST_STEADY = {
  width: 8, height: 3, backing: "board", tubes: Array.from({ length: 64 }, (_, tube) => ({
    points: Array.from({ length: 16 }, (_, i) => [i % 2 ? 127 : 1, 2 + ((Math.floor(i / 2) * 7 + tube) % 44), false]),
    closed: false, color: PINK, thickness: "bold",
  })),
};

/** A template's sign as a give names it, and its size, across and up, from neonart:template, by its TEMPLATES name. */
function templateSign(node, name) {
  const report = must(node, `neonart:template ${name.toLowerCase().replaceAll(" ", "_")}`);
  expect(report.found, `the template ${name} is found`);
  return { item: `${SIGN}[${MOD_ID}:design=${report.design}]`, size: report.size.split("x").map(Number) };
}

/**
 * Takes the player a dozen blocks in front of a row of blocks at x y, facing it, and waits until the chunks round them
 * have loaded and drawn, so a check can build there however far it lies from where every check starts, and however
 * near the node's view distance reaches.
 */
function standBefore(node, x, y, row) {
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 12.5} 180 0; wait 20t; settle timeout=60s`, 60 + REPLY_SECONDS);
}

/**
 * Waits up to two minutes until a node holds the meshes of so many signs at least, and has built every mesh it holds
 * as last asked for, as they land off-thread; fails where it has not.
 */
function meshesLanded(node, signs) {
  const meshes = () => must(node, "wait 20t; neonart:meshes");
  const done = ({ held, landed }) => held >= signs && landed === held;
  let now = meshes();
  for (let poll = 1; poll < 120 && !done(now); poll++) {
    now = meshes();
  }
  if (!done(now)) {
    throw new Error(`${now.landed} of ${now.held} meshes held landed in two minutes, for ${signs} signs`);
  }
}

/**
 * A wall of signs at midnight: rows of sign items, each with its size across and up as hangSign takes them, the first
 * row lowest, hung a block apart and a block between rows, each row centered on x, the lowest a block over y, on black
 * concrete at a row of blocks, the player brought before it first (standBefore). Waits for every sign's mesh to
 * land, the camera at an eye 18 blocks off looking at the wall's middle. Where the wall reaches, its concrete and the
 * air in front, for takeDown; the eye, the wall's middle, and a place as far behind the eye, turned away; how many
 * signs hang; and where each hangs, row by row, its left, bottom and the face of the wall it hangs on.
 */
function signWall(node, rows, [x, y, row]) {
  const widths = rows.map((signs) => signs.reduce((sum, { size: [across] }) => sum + across + 1, -1));
  const tops = rows.map((signs) => Math.max(...signs.map(({ size: [, up] }) => up)));
  const width = Math.max(...widths);
  const height = tops.reduce((sum, up) => sum + up + 1, 1);
  const box = [[x - Math.ceil(width / 2) - 1, y, row], [x + Math.ceil(width / 2) + 1, y + height, row + 1]];
  standBefore(node, x, y, row);
  must(node, `server fill ${box[0].join(" ")} ${box[1][0]} ${box[1][1]} ${row} minecraft:black_concrete; `
    + "server time set midnight; server weather clear; fly on");
  const hung = [];
  try {
    let bottom = y + 1;
    rows.forEach((signs, i) => {
      let left = x - Math.floor(widths[i] / 2);
      for (const { item, size } of signs) {
        hangSign(node, item, size, left, bottom, row);
        hung.push([left, bottom, row + 1]);
        left += size[0] + 1;
      }
      bottom += tops[i] + 1;
    });
  } catch (error) {
    takeDown(node, [box]);
    throw error;
  }
  const middle = y + height / 2;
  const eye = [x + 0.5, middle, row + 18];
  must(node, `camera at ${eye.join(",")} look ${x + 0.5},${middle},${row}`);
  const count = rows.flat().length;
  try {
    meshesLanded(node, count);
  } catch (error) {
    takeDown(node, [box]);
    throw error;
  }
  return { box, eye, toward: [x + 0.5, middle, row], away: [x + 0.5, middle, row + 36], count, hung };
}

// A wall of 24 signs (signWall): four of the most a design holds lit steady along the bottom, each 8×3, and the ten
// templates twice above them, a row each. Once every mesh has landed, screenshotted, and what it costs the frames
// read (sceneCost), the whole wall in view and then turned away from it; then taken down. Reported, not judged: kept as
// wall-cost.json, to set against the same wall on another build with --costs.
function checkWallCost(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const most = { item: signOf(MOST_STEADY), size: [MOST_STEADY.width, MOST_STEADY.height] };
  const templates = TEMPLATES.map(([name]) => templateSign(node, name));
  let wall;
  try {
    wall = signWall(node, [[most, most, most, most], templates, templates], [x, y, z - 248]);
    must(node, "wait 40t");
    screenshot(node, "wall-cost");
    const costs = sceneCost(node, "wall-cost", wall.eye, { "in-view": wall.toward, away: wall.away });
    // The first of the fullest signs from a block off its middle, once its costs are read: the detail they cost.
    const [left, bottom, face] = wall.hung[0];
    const middle = `${left + MOST_STEADY.width / 2},${bottom + MOST_STEADY.height / 2}`;
    must(node, `camera at ${middle},${face + 1} look ${middle},${face}; wait 20t`);
    screenshot(node, "wall-cost-most-close");
    expect(true, `what a wall of ${wall.count} signs costs the frames`,
      `in view: ${costWords(costs["in-view"])}; turned away: ${costWords(costs.away)}`);
  } finally {
    send(node, "?camera reset");
    if (wall) {
      takeDown(node, [wall.box]);
    }
  }
}

// The Open template's red.
const NEON_RED = 0xFF3A1A;

// At midnight on black concrete, "OPEN 24" set in red at 8 and at 12 pixels high, each on the smallest sign it fits
// (neonart:lettered), hung one over the other and screenshotted up close, each filling the frame, where the counters of
// its O, P and 4 should read as holes, dark between their tubes' glows; then taken down.
function checkSmallLettering(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 256;
  standBefore(node, x, y, row);
  must(node, `server fill ${x - 5} ${y} ${row} ${x + 5} ${y + 4} ${row} minecraft:black_concrete; `
    + "server time set midnight; server weather clear; fly on");
  try {
    const signs = [[12, y + 1], [8, y + 3]].map(([height, bottom]) => {
      const report = must(node, `neonart:lettered ${height} OPEN 24`);
      expect(report.fits, `OPEN 24 fits a sign at ${height} pixels high`, report.size);
      const design = JSON.parse(report.design);
      design.tubes.forEach((tube) => {
        tube.color = NEON_RED;
      });
      const size = report.size.split("x").map(Number);
      const left = x - Math.floor(size[0] / 2);
      hangSign(node, `${SIGN}[${MOD_ID}:design=${JSON.stringify(design)}]`, size, left, bottom, row);
      return { height, left, bottom, size };
    });
    for (const { height, left, bottom, size: [across, up] } of signs) {
      const middle = `${left + across / 2},${bottom + up / 2}`;
      must(node, `camera at ${middle},${row + 1 + 0.6 * across} look ${middle},${row + 1}; wait 40t`);
      screenshot(node, `small-lettering-${height}`);
    }
  } finally {
    send(node, "?camera reset");
    takeDown(node, [[[x - 5, y, row], [x + 5, y + 4, row + 1]]]);
  }
}

/**
 * Shop Frame hung at midnight on black concrete, a row of blocks 264 south, and its glow screenshotted up close: its
 * upper left corner from a block off, where the frame's two tubes' glows meet, the whole sign from eight, and from
 * three blinded, its glow fading into the fog as the tubes do. Up close its glow must fade out smoothly: along a row
 * out from the frame and one inside it, clear of the tubes, no two neighboring pixels may differ by more than
 * GLOW_STEP, as they do where the glow is cut off. With a light renderer, whose light the halo gives way to, the
 * corner is shot too as soon as a frame writes the halo over the light as the sign is hung (neonart:halos), kept for
 * review with its steps measured; else it says why not.
 */
function checkGlowClose(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 264;
  standBefore(node, x, y, row);
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 4} ${row} minecraft:black_concrete; `
    + "server time set midnight; server weather clear; fly on");
  try {
    const shop = templateSign(node, "Shop Frame");
    const left = x - Math.floor(shop.size[0] / 2);
    const corner = `${left + 0.5},${y + 1 + shop.size[1] - 0.5}`;
    const atCorner = `camera at ${corner},${row + 2} look ${corner},${row + 1} fov=70`;
    // Shot as soon as a frame writes the halo over the light as it is hung, the light fading in over a few ticks:
    // in the click's own script, or the light shows whole first.
    const [, fading, shot] = hangSign(node, shop.item, shop.size, left, y + 1, row, `${atCorner}; `
      + "wait neonart:halos until drawn>0 written>0 whole>0 every=1t timeout=5s; screenshot 1280");
    fadingShot(node, fading, shot);
    must(node, `${atCorner}; wait 40t`);
    screenshot(node, "glow-close-corner");
    const steps = glowSteps(join(SHOTS, node, "glow-close-corner.png"));
    expect(steps.most <= GLOW_STEP, "Shop Frame's glow fades out smoothly up close, never cut off", steps.text);
    const middle = `${left + shop.size[0] / 2},${y + 1 + shop.size[1] / 2}`;
    must(node, `camera at ${middle},${row + 9} look ${middle},${row + 1}; wait 40t`);
    screenshot(node, "glow-close-8-blocks");
    must(node, `server effect give @a minecraft:blindness 30 0 true; camera at ${middle},${row + 4} look ${middle},`
      + `${row + 1}; wait 60t`);
    screenshot(node, "glow-close-fog");
  } finally {
    send(node, "?server effect clear @a minecraft:blindness");
    send(node, "?camera reset");
    takeDown(node, [[[x - 4, y, row], [x + 4, y + 4, row + 1]]]);
  }
}

// With a light renderer, Shop Frame's corner shot as a frame first wrote its halo over the light as it was hung, kept
// for review with its steps measured, not judged: the halo's strength then, as the light fades in, is not told, so a
// faint one would pass however it was cut. Else what kept it from being shot, said.
function fadingShot(node, fading, shot) {
  const missed = [[fading, `no halo written over a light (${fading?.err ?? "skipped"})`],
    [shot, `the screenshot failed (${shot?.err ?? "skipped"})`]].find(([reply]) => !answered(reply))?.[1];
  if (missed) {
    console.log(`       the halo over a light as Shop Frame was hung not shot: ${missed}`);
    return;
  }
  const steps = glowSteps(keepShot(node, "glow-close-fading", shot.file));
  console.log(`       the halo over a light as Shop Frame was hung, shot as a frame first wrote it (`
    + `${fading.written} of ${fading.whole} cells, at a strength not told), for review: ${steps.text}`);
}

// The most a glow's color may change between neighboring pixels of a row, 0-255, seen from a block off: far past
// what its fading gives (3 at most), far short of the step where a texel cutout or a nearest filter cuts it (19 on).
const GLOW_STEP = 8;

/**
 * The steepest steps of Shop Frame's glow in a shot of its corner from a block off, at 70 degrees: along a row out
 * from the frame, ending short of the board's edge, and one inside it, clear of the tubes; the most, and in words.
 */
function glowSteps(file) {
  const shot = readPng(file);
  const outer = steepest(shot, 0.7, 0, 0.28);
  const inner = steepest(shot, 0.83, 0.48, 0.99);
  return { most: Math.max(outer.step, inner.step), text: `steepest step between neighboring pixels ${outer.step} out `
    + `from the frame (x ${outer.x}), ${inner.step} inside it (x ${inner.x}), of ${GLOW_STEP} at most` };
}

/**
 * The steepest step along a row of a screenshot, a share of its height down, between shares of its width: the most
 * any channel changes from a pixel to the next, and the x it does at.
 */
function steepest(shot, down, from, to) {
  const y = Math.round(down * (shot.height - 1));
  let most = { step: 0, x: 0 };
  for (let x = Math.round(from * shot.width); x < Math.round(to * shot.width) - 1; x++) {
    const [a, b] = [shot.rgb(x, y), shot.rgb(x + 1, y)];
    const step = Math.max(...[16, 8, 0].map((shift) => Math.abs(((a >> shift) & 255) - ((b >> shift) & 255))));
    most = step > most.step ? { step, x } : most;
  }
  return most;
}

/**
 * Two signs staggered at midnight, for the order the glow of signs is drawn in (F04): the Open template, which chases,
 * hung on black concrete a row of blocks 280 south, and 3 blocks in front of it the pink arrow on a board, hung on
 * chains under a bar of stone, its glow reaching past its board over open air in front of Open's tubes. Screenshotted
 * from 8 blocks in front, from 8 at an angle and from 4: from 1.21.11 every sign's glow pictures are drawn before every
 * sign's glass and chase cells, so there the farther sign's tubes are drawn over the nearer one's glow past its board;
 * a build drawing the glow as cells, in one batch with the glass sorted by distance, gives the reference shots on 26.3.
 */
function checkGlowStaggered(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 280;
  standBefore(node, x, y, row);
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 4} ${row} minecraft:black_concrete; `
    + `server fill ${x - 1} ${y + 4} ${row + 4} ${x + 1} ${y + 4} ${row + 4} minecraft:stone; `
    + "server time set midnight; server weather clear; fly on");
  try {
    const open = templateSign(node, "Open");
    hangSign(node, open.item, open.size, x - Math.floor(open.size[0] / 2), y + 1, row);
    send(node, "?server clear @p");
    must(node, `server give @p ${signOf(PINK_ARROW_BOARD)} 1; wait 5t; select 0; `
      + `server tp @p ${x + 0.5} ${y + 1} ${row + 7.5} 180 0; wait 5t; use ${x},${y + 4},${row + 4} at 0.5,0,0.5; `
      + "wait 5t");
    const far = must(node, `block ${x},${y + 1},${row + 1}`).id === SIGN;
    const near = must(node, `block ${x},${y + 3},${row + 4}`).id === SIGN;
    const looked = `${x + 1},${y + 3},${row + 4}`;
    must(node, `server tp @p ${x + 0.5} ${y} ${row + 14.5} 180 0; `
      + `camera at ${x + 1},${y + 3.5},${row + 12} look ${looked}; wait 40t`);
    screenshot(node, "glow-staggered-front");
    must(node, `camera at ${x + 6.5},${y + 3.5},${row + 10.5} look ${looked}; wait 20t`);
    screenshot(node, "glow-staggered-angle");
    must(node, `camera at ${x + 3},${y + 3.2},${row + 7.5} look ${looked}; wait 20t`);
    screenshot(node, "glow-staggered-near");
    expect(far && near, "a sign hung on chains in front of another, both drawn at midnight for the shots",
      `Open on the wall ${far ? "hung" : "missing"}, the arrow on chains ${near ? "hung" : "missing"}`);
  } finally {
    send(node, "?camera reset");
    takeDown(node, [[[x - 4, y, row], [x + 4, y + 4, row + 4]]]);
  }
}

// The designer's views that show every button between them: the text tool in hand, its letters' buttons shown, with
// the effect menu open; the redstone menu open; the library open on Saved, its tabs and Save shown. Each opened by its
// buttons' labels, and shut by Escape, which shuts a menu, or by its button.
const BUTTON_VIEWS = [
  { name: "effects", open: ["Text", "Effect: Steady"], shut: (node) => must(node, "key press escape; wait 3t") },
  { name: "redstone", open: ["Always on"], shut: (node) => must(node, "key press escape; wait 3t") },
  { name: "library", open: ["Open", "Saved"], shut: (node) => clickButtons(node, "Open") },
];
// The designer's views kept whole for review (designer-views), each opened from the canvas and shut back to it, the
// mouse off every control but where a view puts it: the size picker's on a size of 8 × 6, too large for a sign.
const DESIGNER_VIEWS = [
  { name: "canvas", open: (node) => must(node, "cursor 1,1; wait 3t"), shut: () => {} },
  { name: "picker", open: (node) => hoverSize(node, "2 × 1", [8, 6]), shut: (node) => pickSize(node, [2, 1]) },
  { name: "saved", open: (node) => { clickButtons(node, "Open", "Saved"); must(node, "cursor 1,1; wait 3t"); },
    shut: (node) => clickButtons(node, "Open") },
];

// A button's face's units clear of its top and bottom where nothing it shows is drawn: its ink border, a selected
// one's rim and the bar of two along its foot.
const FACE_EDGE = 2;
const FACE_FOOT = 3;
// A label's capitals and their shadow, in units: 7 of the font's line and the shadow a unit under them.
const CAPITALS = 8;
// What a button's face shows inside its edges, in units from its left: all of it at least its inset from either side,
// an icon 10 units across, and words 3 units after it.
const FACE_INSET = 5;
const ICON_CELL = 10;
const ICON_GAP = 3;
// How far a unit's color, its pixels' mean, may stray from the face's, in any of red, green and blue, and still be
// face: up to 1.21.11 a screenshot is resampled even at its own size, which bleeds an edge up to 6 into the next
// unit's mean, while ink, a disabled button's shadow the faintest, lies 17 or more off.
const FACE_STRAY = 10;

/**
 * Every button of the designer measured on screenshots at GUI scales 2 and 3, in each of the views that show them
 * all: what it draws as many units clear of its top as of its bottom, its icon and its words each apart where it shows
 * both. Words are measured by their capitals and the shadow under them, so words with tails below the line, as in
 * Steady, have their capitals where words without tails stand.
 */
function checkButtonsCentered(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  if (openDesigner(node, x, y, z - 272).open !== true) {
    expect(false, "a blank Neon Sign opens the designer to measure its buttons", "not open");
    return;
  }
  const off = [];
  const measured = new Set();
  try {
    for (const gui of [2, 3]) {
      must(node, `option guiScale ${gui}; wait 5t`);
      for (const view of BUTTON_VIEWS) {
        clickButtons(node, ...view.open);
        must(node, "cursor 1,1; wait 3t");
        const report = designer(node);
        const shot = wholeFrame(node, `buttons-centered-${view.name}-gui-${gui}`);
        // The game reckons its screen a unit wider for a part of one left over.
        const whole = Math.ceil(shot.width / gui) === Number(report.screen.split(",")[0]);
        off.push(...(whole ? report.faces.split("|").flatMap((face) => faceOff(shot, gui, face))
          : [`a screenshot ${shot.width} wide, not the screen's ${report.screen} units at GUI scale ${gui}`]));
        report.faces.split("|").forEach((face) => measured.add(face.split(",").slice(5).join(",")));
        view.shut(node);
      }
    }
  } finally {
    send(node, "?option guiScale 0; wait 5t");
    send(node, "?close");
  }
  expect(off.length === 0, "every designer button's icon and words stand as many units clear of its top as of its "
    + "bottom, measured on screenshots at GUI scales 2 and 3",
  `${measured.size} buttons measured; ${off.join("; ") || "none off"}`);
}

/**
 * The last frame pixel for pixel, as its left and right halves, each kept as build/playtest/<node>/<name>-left.png and
 * -right.png: a screenshot keeps at most 1280 pixels across, so a frame up to 2560 wide is never scaled.
 */
function wholeFrame(node, name) {
  const [left, right] = [["left", "0,0,0.5,1"], ["right", "0.5,0,1,1"]].map(([side, crop]) => readPng(keepShot(node,
    `${name}-${side}`, must(node, `wait 5t; screenshot 1280 crop=${crop}`).file)));
  const rgb = (x, y) => (x < left.width ? left.rgb(x, y) : right.rgb(x - left.width, y));
  return { width: left.width + right.width, height: left.height, rgb };
}

/**
 * The designer's views kept whole at GUI scales 2 and 3, for a reviewer's eye (DESIGNER_VIEWS): the canvas with its
 * top bar and inspector, the size picker with a size too large under the mouse, and the library's Saved tab, each as
 * build/playtest/<node>/designer-views-<view>-gui-<scale>-left.png and -right.png. Judged by what the hint says in the
 * last two: the most blocks a sign may have, and how a design is saved.
 */
function checkDesignerViews(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  if (openDesigner(node, x, y, z - 280).open !== true) {
    expect(false, "a blank Neon Sign opens the designer to show its views", "not open");
    return;
  }
  const said = {};
  try {
    for (const gui of [2, 3]) {
      must(node, `option guiScale ${gui}; wait 5t`);
      for (const view of DESIGNER_VIEWS) {
        view.open(node);
        said[`${view.name} at ${gui}`] = designer(node).said;
        wholeFrame(node, `designer-views-${view.name}-gui-${gui}`);
        view.shut(node);
      }
    }
  } finally {
    send(node, "?option guiScale 0; wait 5t");
    send(node, "?close");
  }
  expect([2, 3].every((gui) => said[`picker at ${gui}`] === "At most 24 blocks"
    && said[`saved at ${gui}`]?.startsWith("Type a name and press Save.")),
  "the designer's views kept whole at GUI scales 2 and 3: a size too large under the mouse says the most blocks a sign "
    + "may have, and the Saved tab how a design is saved",
  Object.entries(said).map(([view, words]) => `${view}: ${words}`).join("; "));
}

// What is off center in a button's face on a screenshot so many pixels a unit, the face as the designer reports it:
// x,y,width,height, what it shows (icon, words or both) and its words.
function faceOff(shot, scale, face) {
  const [left, top, width, height, shows, ...words] = face.split(",");
  const box = [left, top, width, height].map(Number);
  const said = words.join(",");
  const parts = {
    icon: [["icon", FACE_INSET, box[2] - FACE_INSET]],
    words: [["words", FACE_INSET, box[2] - FACE_INSET]],
    both: [["icon", FACE_INSET, FACE_INSET + ICON_CELL], ["words", FACE_INSET + ICON_CELL + ICON_GAP,
      box[2] - FACE_INSET]],
  }[shows];
  return parts.flatMap(([part, from, to]) => {
    const ink = inkRows(shot, scale, box, from, to);
    const centered = ink && (part === "words" && /[gjpqy,;]/.test(said) ? ink[0] === (box[3] - CAPITALS) / 2
      : ink[0] === box[3] - 1 - ink[1]);
    return centered ? [] : [`${said}'s ${part} ${ink ? `${ink[0]} above, ${box[3] - 1 - ink[1]} below` : "unseen"}`];
  });
}

// The first and last units down a button's box, x,y,width,height, that something is drawn in between columns so far
// from its left, inside its top and bottom edges, on a screenshot so many pixels a unit: each unit its pixels' mean
// color, what differs from the face's, the one most there, by more than FACE_STRAY; none where nothing does.
function inkRows(shot, scale, [left, top, , height], from, to) {
  const rows = Array.from({ length: height - FACE_EDGE - FACE_FOOT }, (_, i) => top + FACE_EDGE + i);
  const means = rows.map((y) => Array.from({ length: to - from },
    (_, i) => unitColor(shot, scale, left + from + i, y)));
  const counts = new Map();
  means.flat().forEach((color) => counts.set(color.join(), (counts.get(color.join()) ?? 0) + 1));
  const face = [...counts].reduce((most, each) => (each[1] > most[1] ? each : most))[0].split(",").map(Number);
  const strays = (color) => color.some((channel, i) => Math.abs(channel - face[i]) > FACE_STRAY);
  const drawn = rows.filter((y, i) => means[i].some(strays));
  return drawn.length === 0 ? null : [drawn[0] - top, drawn.at(-1) - top];
}

// A unit's color on a screenshot so many pixels a unit: its pixels' mean red, green and blue, each rounded.
function unitColor(shot, scale, x, y) {
  const pixels = Array.from({ length: scale * scale },
    (_, i) => shot.rgb(x * scale + (i % scale), y * scale + Math.floor(i / scale)));
  return [16, 8, 0].map((shift) => Math.round(pixels.reduce((sum, rgb) => sum + ((rgb >> shift) & 255), 0)
    / pixels.length));
}

// --- Bill ------------------------------------------------------------------------------------------------------------

/** A 2×1 sign with a short upright tube in each of the game's 16 dye colors, so its bill names every dye. */
const DYED = {
  width: 2, height: 1, backing: "none", tubes: [0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA,
    0x474F52, 0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21]
    .map((color, i) => ({ points: [[1 + 2 * i, 2], [1 + 2 * i, 14]], closed: false, color })),
};

/** A 6×4 sign with two tubes zigzagging 100 points across it each, over 1000 blocks of tube in all. */
const ZIGZAG = {
  width: 6, height: 4, backing: "none", tubes: [0, 32].map((down) => ({ points: Array.from({ length: 100 }, (_, i) =>
    [i % 2 ? 94 : 2, 2 + down + Math.floor(i * 28 / 99)]), closed: false, color: PINK })),
};

/** A 2×1 sign on a board: a pink tube across its left block. */
const BOARD_SIGN = { width: 2, height: 1, backing: "board", tubes: [{ points: [[2, 8], [14, 8]], closed: false,
  color: PINK }] };

// The bill (docs/backlog/19-survival-bill.md), played in survival on a white wall: a blank sign opens the designer at
// 2 × 1, billed nothing until drawn on; a 24-pixel tube drawn bills the copper ingot the player carries, two glass
// panes, one carried, and a pink dye, none carried, the hint naming the panes and how many more are needed; in
// creative there is no bill, the title back in its place. A hung sign on a board, edited in survival with the board
// turned off, gives back its two black concrete. A held sign in all 16 dye colors, cleared, gives back 17 kinds of
// item, more than fit at the smallest screen: at GUI scales 1 to 4 the icons drawn, and the count of the rest, stay on
// the screen and clear of every widget. A held 6 × 4 sign zigzagging over 1000 blocks of tube, cleared, gives back its
// panes in thousands. Screenshotted, then taken down.
function checkBill(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 160;
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 4} ${row} minecraft:white_concrete`);
  try {
    billDrawn(node, x, y, row);
    billEdited(node, x, y, row);
    billCrowded(node, x, y, row);
    billThousands(node, x, y, row);
  } finally {
    must(node, "server gamemode creative @p");
    takeDown(node, [[[x - 4, y, row], [x + 4, y + 4, row + 1]]]);
  }
}

// The bill of a blank sign drawn on in survival, and none in creative.
function billDrawn(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server gamemode survival @p; server give @p ${SIGN} 1; server give @p minecraft:copper_ingot 1; `
    + "server give @p minecraft:glass_pane 1; wait 5t; select 0");
  const blank = openDesigner(node, x, y, row);
  if (blank.open !== true) {
    expect(false, "a blank Neon Sign used in the air in survival opens the designer", "not open");
    return;
  }
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t");
  const drawn = designer(node);
  const [left, top, step] = drawn.billAt.split(",").map(Number);
  must(node, `cursor ${left + step + 8},${top + 8}; wait 3t`);
  const hovered = designer(node);
  screenshot(node, "bill-survival");
  clickButtons(node, "Cancel");
  must(node, "server gamemode creative @p; wait 5t");
  const creative = openDesigner(node, x, y, row);
  const [titleLeft, titleRight] = (creative.title ?? "0,0").split(",").map(Number);
  must(node, "key press escape; wait 5t");
  expect(blank.bill === "" && drawn.bill === "copper_ingot=1 glass_pane=2/1 pink_dye=1/1"
    && hovered.said === "2 × Glass Pane: one for each block of tube; 1 more needed",
    "in survival the designer bills a blank 2 × 1 sign nothing until drawn on, then a 24-pixel tube a copper ingot, "
      + "two glass panes and a dye, naming what is missing",
    `blank: "${blank.bill}"; drawn: "${drawn.bill}"; the panes say "${hovered.said}"`);
  expect(creative.open === true && creative.bill === "" && titleRight > titleLeft,
    "in creative the designer shows no bill, the title in its place",
    `bill "${creative.bill}", the title from ${titleLeft} to ${titleRight}`);
}

// The bill of a hung board sign's edit in survival: nothing until the board is turned off, then its concrete back.
function billEdited(node, x, y, row) {
  hangSquare(node, BOARD_SIGN, x, y + 1, row);
  send(node, "?server clear @p");
  must(node, `server gamemode survival @p; server tp @p ${x + 0.5} ${y} ${row + 4.5} 180 0; wait 10t; `
    + `use ${x},${y + 1},${row + 1} sneak; wait 10t`);
  const opened = designer(node);
  if (opened.open !== true) {
    expect(false, "a sneak-use on a hung sign in survival opens the designer", "not open");
    return;
  }
  clickButtons(node, "Board: on");
  const edited = designer(node);
  screenshot(node, "bill-edit");
  clickButtons(node, "Cancel");
  expect(opened.fixed === true && opened.bill === "" && edited.backing === "none"
    && edited.bill === "black_concrete=+2",
    "an edit of a hung sign bills nothing until it changes, and turning its board off gives back two black concrete",
    `opened: fixed ${opened.fixed}, bill "${opened.bill}"; board off: "${edited.bill}"`);
}

// A bill of more items than the span holds, at GUI scales 1 to 4: what is drawn stays clear of the widgets.
function billCrowded(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server gamemode survival @p; server give @p ${signOf(DYED)} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, row);
  if (opened.open !== true) {
    expect(false, "a Neon Sign with a design used in the air in survival opens the designer", "not open");
    return;
  }
  clickButtons(node, "Clear");
  const scales = [];
  for (const scale of [1, 2, 3, 4]) {
    must(node, `option guiScale ${scale}; wait 5t`);
    scales.push(`${scale}: ${billFits(node)}`);
    if (scale === 4) {
      screenshot(node, "bill-crowded");
    }
  }
  must(node, "option guiScale 0; wait 5t");
  const cleared = designer(node);
  clickButtons(node, "Cancel");
  const items = cleared.bill.split(" ");
  expect(items.length === 17 && items.every((item) => item.includes("=+")) && cleared.bill.includes("glass_pane=+12")
    && scales.every((line) => !line.includes("(does not fit)")),
    "clearing a sign in all 16 dye colors gives back each dye and its 12 glass panes; at GUI scales 1 to 4 the icons "
      + "drawn and the count of the rest stay on the screen, clear of every widget",
    `${items.length} items: "${cleared.bill}"; ${scales.join("; ")}`);
}

// A bill counting over 1000 of an item: a held sign of a long zigzag, cleared, gives its panes back.
function billThousands(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server gamemode survival @p; server give @p ${signOf(ZIGZAG)} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, row);
  if (opened.open !== true) {
    expect(false, "a 6 × 4 Neon Sign used in the air in survival opens the designer", "not open");
    return;
  }
  clickButtons(node, "Clear");
  const cleared = designer(node);
  const [left, top] = cleared.billAt.split(",").map(Number);
  must(node, `cursor ${left + 8},${top + 8}; wait 3t`);
  const hovered = designer(node);
  screenshot(node, "bill-thousands");
  clickButtons(node, "Cancel");
  const panes = Number((/glass_pane=\+(\d+)/.exec(cleared.bill) ?? [])[1]);
  expect(panes >= 1000 && cleared.bill === `glass_pane=+${panes} magenta_dye=+1` && hovered.said === `${panes} × Glass `
    + "Pane given back",
    "clearing a sign of over 1000 blocks of tube gives back its panes, the hint saying how many in full",
    `"${cleared.bill}", the panes say "${hovered.said}"`);
}

// Where the open designer draws its bill, and whether it fits: on the screen, clear of every widget.
function billFits(node) {
  const shown = designer(node);
  const [left, top, step, drawn] = (shown.billAt || "0,0,0,0").split(",").map(Number);
  const more = drawn < shown.bill.split(" ").length ? 1 : 0;
  const box = [left, top, (drawn + more) * step - 2, 16];
  const [width] = shown.screen.split(",").map(Number);
  const hit = (must(node, "screen").rows ?? []).filter((row) => row.bounds && overlaps(box, row.bounds))
    .map((row) => row.label ?? row.kind);
  const fits = drawn > 0 && left >= 0 && box[0] + box[2] <= width && !hit.length;
  return `${drawn}${more ? " and a count of the rest" : ""} from ${left} to ${box[0] + box[2]} of ${width}`
    + `${hit.length ? `, over ${hit.join(", ")}` : ""}${fits ? "" : " (does not fit)"}`;
}

// --- Paying ---------------------------------------------------------------------------------------------------------

// Paying for a sign (docs/backlog/20-paying-for-signs.md), in survival before a wide white wall: the player, given
// three signs' materials, crafts them at a table. Drawn on, a 1 × 1 sign bills a pane and a dye the player lacks, and
// Done waits, saying so, until they are given; it designs one sign of the three, the other two given back, and hangs.
// A 3 × 1 and a 6 × 4 sign take their bills as Done saves them, and hang. An edit adding a tube to the hung 3 × 1 pays
// its glass; one clearing it gives back the glass and the dye. In creative, and with the game rule neonart:free_signs
// on, the designer bills nothing and Done takes nothing; the rule turned off again, the bill is back. Screenshotted,
// then taken down.
function checkPaying(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 184;
  must(node, `server fill ${x - 12} ${y} ${row} ${x + 12} ${y + 6} ${row} minecraft:white_concrete; `
    + `server setblock ${x + 1} ${y} ${row + 6} minecraft:crafting_table`);
  try {
    payingCrafted(node, x, y, row);
    payingHung(node, x, y, row);
    payingEdited(node, x, y, row);
    payingFree(node, x, y, row);
  } finally {
    send(node, "?server gamerule neonart:free_signs false");
    must(node, "server gamemode creative @p");
    takeDown(node, [[[x - 12, y, row], [x + 12, y + 6, row + 1]], [[x + 1, y, row + 6], [x + 1, y, row + 6]]]);
  }
}

// How many of an item the player carries in their inventory's slots.
function carriedBy(node, item) {
  return itemsIn(node, "entity @p", "container.*", item);
}

// The player stood before the wall at a column, facing it, close enough to use it.
function standAt(node, x, y, row) {
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 3.5} 180 0; wait 5t`);
}

// Three signs crafted from what the player is given, at the table behind them.
function payingCrafted(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server gamemode survival @p; server tp @p ${x + 1.5} ${y} ${row + 4.5} 0 0; `
    + "server give @p minecraft:glass_pane 9; server give @p minecraft:copper_ingot 3; "
    + "server give @p minecraft:redstone 3; server give @p minecraft:glowstone_dust 3; wait 5t");
  send(node, `?craft ${SIGN} x3`);
  // The table opened again, so the server sends every slot: crafting through the recipe book, the client sometimes
  // keeps one recipe's ingredients the server took, and the bill counts what the client sees.
  send(node, `?close; wait 5t; open ${x + 1},${y},${row + 6}; wait 10t; close; wait 5t`);
  const signs = carriedBy(node, SIGN);
  const left = ["glass_pane", "copper_ingot", "redstone", "glowstone_dust"]
    .map((item) => carriedBy(node, `minecraft:${item}`));
  expect(signs === 3 && left.every((count) => count === 0),
    "a survival player crafts three Neon Signs at a table from what three take",
    `${signs} signs; left: ${left.join(", ")} of panes, copper, redstone and glowstone`);
}

// A 1 × 1 sign waiting for its pane and dye, then hung; a 3 × 1 and a 6 × 4 sign paid and hung.
function payingHung(node, x, y, row) {
  must(node, `select ${SIGN}`);
  openDesigner(node, x, y, row);
  sizeTo(node, "2 × 1", [1, 1]);
  clickPixels(node, [[2, 8], [14, 8]]);
  must(node, "key press enter; wait 3t");
  const billed = designer(node);
  clickButtons(node, "Done");
  const waited = designer(node);
  screenshot(node, "paying-waiting");
  must(node, "server give @p minecraft:glass_pane 1; server give @p minecraft:pink_dye 1; wait 5t");
  clickButtons(node, "Done");
  must(node, "wait 5t");
  const one = { held: held(node), blanks: carriedBy(node, SIGN) - 1, panes: carriedBy(node, "minecraft:glass_pane") };
  expect(billed.bill === "glass_pane=1/1 pink_dye=1/1" && waited.open === true
    && waited.said === "Gather what the bill shows in red, then press Done; closing keeps your drawing"
    && one.held.size === "1x1" && one.blanks === 2 && one.panes === 0,
    "Done on a 1 × 1 sign billing a pane and a dye the player lacks waits, saying why; given them, it takes them and "
      + "designs one sign of the three, the other two given back",
    `bill "${billed.bill}"; Done: ${waited.open ? "open" : "closed"}, "${waited.said}"; then ${one.held.size}, `
      + `${one.blanks} blank signs besides, ${one.panes} panes left`);
  standAt(node, x - 9, y, row);
  must(node, `use ${x - 9},${y + 1},${row}; wait 10t`);
  const three = paidAndHung(node, x, y, row, [3, 1], [[4, 8], [44, 8]], ["copper_ingot 2", "glass_pane 3"],
    [x - 5, y + 1]);
  const six = paidAndHung(node, x, y, row, [6, 4], [[4, 8], [92, 8]], ["copper_ingot 23", "glass_pane 6"],
    [x + 4, y + 2]);
  must(node, `server tp @p ${x + 0.5} ${y + 2} ${row + 12.5} 180 0; wait 40t`);
  screenshot(node, "paying-hung");
  const hung = [[x - 9, y + 1], [x - 5, y + 1], [x + 4, y + 2]].map(([at, up]) => placed(node, [at, up, row + 1]));
  expect(three.bill === "copper_ingot=2 glass_pane=3 pink_dye=1" && six.bill === "copper_ingot=23 glass_pane=6 "
    + "pink_dye=1" && three.left === 0 && six.left === 0 && hung.map((sign) => sign.size).join(" ") === "1x1 3x1 6x4",
    "a 3 × 1 and a 6 × 4 sign take their bills from the inventory as Done saves them, and the three signs hang",
    `3 × 1 "${three.bill}", ${three.left} left; 6 × 4 "${six.bill}", ${six.left} left; hung `
      + hung.map((sign) => sign.size ?? "none").join(", "));
}

// A blank sign sized and drawn on, given what its bill takes, saved by Done and hung by its click: what it billed and
// how many of its items are left.
function paidAndHung(node, x, y, row, size, tube, items, [atX, atY]) {
  must(node, `select ${SIGN}; ${items.map((item) => `server give @p minecraft:${item}`).join("; ")}; `
    + "server give @p minecraft:pink_dye 1; wait 5t");
  openDesigner(node, x, y, row);
  sizeTo(node, "2 × 1", size);
  clickPixels(node, tube);
  must(node, "key press enter; wait 3t");
  const bill = designer(node).bill;
  clickButtons(node, "Done");
  must(node, "wait 5t");
  const left = ["copper_ingot", "glass_pane", "pink_dye"].map((item) => carriedBy(node, `minecraft:${item}`))
    .reduce((sum, count) => sum + count, 0);
  standAt(node, atX, y, row);
  must(node, `use ${atX},${atY},${row}; wait 10t`);
  return { bill, left };
}

// The hung 3 × 1 sign edited: a tube added pays its glass; the sign cleared gives the glass and the dye back.
function payingEdited(node, x, y, row) {
  // The panes above the hotbar: a sneak-use opens a placed sign's designer only with both hands empty.
  send(node, "?server clear @p");
  must(node, "server item replace entity @p container.9 with minecraft:glass_pane 2; wait 5t");
  standAt(node, x - 5, y, row);
  must(node, `use ${x - 5},${y + 1},${row + 1} sneak; wait 10t`);
  // A placed sign's designer opens in Edit.
  clickButtons(node, "Draw");
  clickPixels(node, [[4, 4], [44, 4]]);
  must(node, "key press enter; wait 3t");
  const added = designer(node).bill;
  clickButtons(node, "Done");
  must(node, "wait 20t");
  const afterAdding = { tubes: placed(node, [x - 5, y + 1, row + 1]).tubes,
    panes: carriedBy(node, "minecraft:glass_pane") };
  must(node, `use ${x - 5},${y + 1},${row + 1} sneak; wait 10t`);
  clickButtons(node, "Clear");
  const cleared = designer(node).bill;
  clickButtons(node, "Done");
  must(node, "wait 5t");
  const back = { tubes: placed(node, [x - 5, y + 1, row + 1]).tubes, panes: carriedBy(node, "minecraft:glass_pane"),
    dye: carriedBy(node, "minecraft:pink_dye") };
  // The bill is the whole design's: two 40-pixel tubes are 5 blocks of tube, against one's 3.
  expect(added === "glass_pane=2" && afterAdding.tubes === 2 && afterAdding.panes === 0 && cleared === "glass_pane=+5 "
    + "pink_dye=+1" && back.tubes === 0 && back.panes === 5 && back.dye === 1,
    "an edit adding a tube to a hung sign pays the glass it adds; clearing the sign gives back the glass and the dye",
    `added "${added}": ${afterAdding.tubes} tubes, ${afterAdding.panes} panes left; cleared "${cleared}": `
      + `${back.tubes} tubes, ${back.panes} panes and ${back.dye} dye back`);
}

// Nothing billed in creative, nor with the game rule on, Done taking nothing, and still nothing once the world is left
// and joined again, as the server tells a client joining (it forgets out of any world); the bill back with the rule
// off.
function payingFree(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server give @p ${SIGN} 4; wait 5t; select ${SIGN}`);
  const creative = drawnAndDone(node, x, y, row);
  must(node, `server gamemode survival @p; server gamerule neonart:free_signs true; wait 10t; select ${SIGN}`);
  const free = drawnAndDone(node, x, y, row, "paying-free");
  send(node, "?leave", WORLD_SECONDS);
  must(node, `join world ${WORLD}`, WORLD_SECONDS);
  must(node, `wait 40t; settle timeout=${WORLD_SECONDS}s; select ${SIGN}`, WORLD_SECONDS + REPLY_SECONDS);
  const rejoined = drawnAndDone(node, x, y, row);
  must(node, `server gamerule neonart:free_signs false; wait 10t; select ${SIGN}`);
  openDesigner(node, x, y, row);
  clickPixels(node, [[2, 8], [14, 8]]);
  must(node, "key press enter; wait 3t");
  const billedAgain = designer(node).bill;
  // Undone before Cancel: a drawing closed while Done waits on its bill would be kept for the next blank sign.
  clickButtons(node, "Undo", "Cancel");
  expect(creative.bill === "" && creative.tubes === 1 && free.bill === "" && free.tubes === 1
    && rejoined.bill === "" && rejoined.tubes === 1 && billedAgain === "copper_ingot=1/1 glass_pane=1/1 pink_dye=1/1",
    "in creative, and with the game rule neonart:free_signs on, the designer bills nothing and Done saves with "
      + "nothing carried, the world left and joined again too; the rule turned off, the bill is back",
    `creative: bill "${creative.bill}", ${creative.tubes} tube saved; rule on: bill "${free.bill}", `
      + `${free.tubes} tube saved; joined again: bill "${rejoined.bill}", ${rejoined.tubes} tube saved; rule off: `
      + `"${billedAgain}"`);
}

// A blank sign drawn on and saved by Done with nothing else carried: what it billed and what the sign took.
function drawnAndDone(node, x, y, row, shot) {
  openDesigner(node, x, y, row);
  clickPixels(node, [[2, 8], [14, 8]]);
  must(node, "key press enter; wait 3t");
  const bill = designer(node).bill;
  if (shot) {
    screenshot(node, shot);
  }
  clickButtons(node, "Done");
  must(node, "wait 5t");
  const { tubes } = held(node);
  must(node, "server item replace entity @p weapon.mainhand with minecraft:air; wait 3t");
  return { bill, tubes };
}

// A drawing the server turned down kept for the player, so a Done that did not save loses nothing: a creative player
// draws on a blank sign in hand, a command takes the sign out of their hand while the designer is open, and Done's edit
// is turned down (no sign in that hand); a blank sign in hand again, the designer opens on the drawing, saying so, a
// change Undo takes back. Discarded by Escape, it is gone at the next opening. Turned down again and brought back, it
// saves by Done, and another blank sign then opens blank, nothing brought back. Then in survival, the bill red: Done
// waits, and one Escape closes the designer, keeping the drawing; another sign opened in that hand leaves it kept, and
// given what the bill takes, the blank sign opens on the drawing, which Done pays for and saves. Last, a drawing the
// game closes, the player killed while drawing (keeping their inventory), is back once they respawn. Played in the
// air: nothing is built.
function checkDrawingKept(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 192;
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server give @p ${SIGN} 1; wait 5t; select 0`);
  try {
    // A drawing an earlier check left kept for the hand, as one closed while Done waited on a bill, undone and
    // discarded first.
    if (openDesigner(node, x, y, row).said.startsWith("Back")) {
      clickButtons(node, "Undo");
    }
    clickButtons(node, "Cancel");
    keptRefused(node, x, y, row);
    must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
    const back = openDesigner(node, x, y, row);
    clickButtons(node, "Undo");
    const undone = designer(node);
    clickButtons(node, "Redo");
    // Escape asks first where the design changed, and closes at once where it did not, as with nothing brought back.
    must(node, "key press escape; wait 3t");
    if (designer(node).open !== false) {
      must(node, "key press escape; wait 3t");
    }
    const discarded = openDesigner(node, x, y, row);
    must(node, "key press escape; wait 3t");
    expect(back.tubes === 1 && back.said.startsWith("Back as you left it") && undone.tubes === 0
      && discarded.open !== false && discarded.tubes === 0 && !discarded.said.startsWith("Back"),
    "a drawing the server turned down comes back as the designer opens on the same sign, Undo taking it back; "
      + "discarded by Escape, it stays gone",
    `back: ${back.tubes} tube, "${back.said}"; undone: ${undone.tubes}; after discarding: ${discarded.tubes} tubes, `
      + `"${discarded.said}"`);
    keptRefused(node, x, y, row);
    must(node, `server give @p ${SIGN} 2; wait 5t; select 0`);
    const again = openDesigner(node, x, y, row);
    clickButtons(node, "Done");
    must(node, "wait 5t");
    const saved = held(node);
    send(node, "?server clear @p");
    must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
    const next = openDesigner(node, x, y, row);
    must(node, "key press escape; wait 3t");
    expect(again.tubes === 1 && saved.tubes === 1 && next.tubes === 0 && !next.said.startsWith("Back"),
      "turned down again, the drawing brought back saves by Done; another blank sign then opens blank",
      `brought back: ${again.tubes} tube; saved: ${saved.tubes} tube; the next blank sign: ${next.tubes} tubes, `
        + `"${next.said}"`);
    keptWaiting(node, x, y, row);
    keptDying(node, x, y, row);
  } finally {
    send(node, "?close");
    send(node, "?server clear @p");
    send(node, `?server gamerule ${vanillaRule(node, "keepInventory")} false`);
    must(node, "server gamemode creative @p");
  }
}

/**
 * A vanilla game rule's name on a node: in camel case up to 1.21.1, keepInventory, and from 1.21.11, where game rules
 * are a registry, as its id's path, keep_inventory.
 */
function vanillaRule(node, camel) {
  const [major, minor, patch = 0] = nodeProperties(node).minecraft_version.split(".").map(Number);
  const registered = major > 1 || minor > 21 || patch >= 11;
  return registered ? camel.replace(/[A-Z]/g, (letter) => `_${letter.toLowerCase()}`) : camel;
}

// In creative, keeping their inventory, a player killed with a tube drawn on a blank sign: the death screen takes the
// designer's place, and once they respawn the blank sign opens on the drawing.
function keptDying(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server gamerule ${vanillaRule(node, "keepInventory")} true; `
    + `server give @p ${SIGN} 1; wait 5t; select 0`);
  openDesigner(node, x, y, row);
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t; server kill @p; wait 40t");
  clickButtons(node, "Respawn");
  must(node, "wait 20t; select 0");
  const back = openDesigner(node, x, y, row);
  clickButtons(node, "Undo", "Cancel");
  expect(back.tubes === 1 && back.said.startsWith("Back as you left it"),
    "a drawing the game closes, the player killed while drawing, is back once they respawn",
    `back: ${back.tubes} tube, "${back.said}"`);
}

// In survival with nothing carried, a tube drawn on a blank sign: Done waits on the bill, one Escape closes the
// designer, the drawing kept; a framed star opened in the same hand meanwhile leaves it kept; with a copper ingot, the
// glass and a pink dye, the blank sign opens on the drawing, and Done saves it.
function keptWaiting(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server gamemode survival @p; server give @p ${SIGN} 1; wait 5t; select 0`);
  openDesigner(node, x, y, row);
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t");
  clickButtons(node, "Done");
  const waiting = designer(node);
  must(node, "key press escape; wait 3t");
  const closed = designer(node).open === false;
  must(node, `server item replace entity @p hotbar.1 with ${signOf(FRAMED_STAR)}; wait 5t; select 1`);
  const star = held(node);
  const other = openDesigner(node, x, y, row);
  clickButtons(node, "Cancel");
  const bill = ["copper_ingot", "glass_pane", "pink_dye"];
  must(node, `${bill.map((item, at) => `server item replace entity @p container.${9 + at} with minecraft:${item} 8`)
    .join("; ")}; wait 5t; select 0`);
  const back = openDesigner(node, x, y, row);
  clickButtons(node, "Done");
  must(node, "wait 5t");
  const saved = held(node);
  expect(waiting.open === true && waiting.said.startsWith("Gather") && closed && other.tubes === star.tubes
    && !other.said.startsWith("Back") && back.tubes === 1 && back.said.startsWith("Back as you left it")
    && saved.tubes === 1,
  "in survival, a drawing closed while Done waits on the bill is kept, one Escape closing; another sign in that "
    + "hand leaves it kept; given the bill, the drawing is back and Done saves it",
  `waiting: ${waiting.open ? "open" : "closed"}, "${waiting.said}"; after one Escape ${closed ? "closed" : "open"}; `
    + `a framed star of ${star.tubes} tubes opened with ${other.tubes}; back: ${back.tubes} tube, "${back.said}"; `
    + `saved: ${saved.tubes} tube`);
}

// A tube drawn on the blank sign in hand, the sign taken out of the hand while the designer is open, and Done pressed:
// the server turns the edit down, and the designer is shut.
function keptRefused(node, x, y, row) {
  openDesigner(node, x, y, row);
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t; server item replace entity @p weapon.mainhand with minecraft:air; wait 5t");
  clickButtons(node, "Done");
  must(node, "wait 10t");
}

// --- Library ---------------------------------------------------------------------------------------------------------

/** Whether a file in a node's saved designs is one a library check makes: its own designs, and a broken file. */
function libraryFile(name) {
  return name.startsWith("Playtest ") || name === "broken.json";
}

// The library (docs/backlog/12-saved-designs.md), played on a blank design opened in the air: Save with no name typed
// is refused; a loop drawn is saved by Enter in the name field, its file kept in the client's config folder; twelve
// copies of it and a broken file put beside it; Open lists the saved designs in order, the broken one left out and
// logged, and the wheel scrolls it; a click opens a design in place of the one cleared, undone as one change; a right
// click on a saved design asks, and a second deletes it.
function checkLibrary(node) {
  const folder = join(nodeDir(node), "run", "config", "neonart", "designs");
  mkdirSync(folder, { recursive: true });
  readdirSync(folder).filter(libraryFile).forEach((name) => rmSync(join(folder, name)));
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, z - 4);
  if (opened.open !== true) {
    expect(false, "a blank Neon Sign used in the air opens the designer", `not open ${opened.err ?? ""}`);
    return;
  }
  try {
    saveAndList(node, folder);
  } finally {
    readdirSync(folder).filter(libraryFile).forEach((name) => rmSync(join(folder, name)));
  }
}

// The library check's saving, listing, opening and deleting, the designer open on a blank design. The name field and
// Save show under the library panel's tabs on Saved, which is picked first, and which Open opens on again after.
function saveAndList(node, folder) {
  clickButtons(node, "Open", "Saved", "Save");
  const unnamed = designer(node);
  clickButtons(node, "Open");
  clickPixels(node, [[4, 8], [8, 12], [12, 8], [8, 4], [4, 8]]);
  clickButtons(node, "Open");
  typeField(node, "Name", "Playtest Loop");
  must(node, "key press enter; wait 3t");
  const saved = designer(node);
  const file = join(folder, "Playtest Loop.json");
  const kept = existsSync(file);
  expect(unnamed.said === "Type a name to save the design under" && saved.said === "Saved as Playtest Loop" && kept,
    "Save with no name typed is refused, saying why; Enter in the name field saves the design under the name, in the "
      + "client's config folder",
    `with no name: "${unnamed.said}"; with one: "${saved.said}", the file ${kept ? "kept" : "missing"}`);
  if (!kept) {
    return;
  }
  must(node, "key press enter; wait 3t");
  const resaved = designer(node);
  clickButtons(node, "Undo");
  typeField(node, "Name", "Playtest Loop");
  must(node, "key press enter; wait 3t");
  const undoneAsks = designer(node).said;
  clickButtons(node, "Redo");
  const copies = Array.from({ length: 12 }, (_, i) => `Playtest Copy ${String(i + 1).padStart(2, "0")}`);
  copies.forEach((name) => copyFileSync(file, join(folder, `${name}.json`)));
  typeField(node, "Name", "Playtest Copy 01");
  must(node, "key press enter; wait 3t");
  const askedFirst = designer(node).said;
  clickButtons(node, "Templates", "Saved", "Save");
  const switched = designer(node).said;
  typeField(node, "Name", "Playtest Copy 01");
  must(node, "wait 70t; key press enter; wait 3t");
  const late = designer(node).said;
  must(node, "key press enter; wait 3t");
  const replaced = designer(node).said;
  // The hint cuts a long name short, as it does Playtest Copy 01.
  const asks = askedFirst.startsWith("Playtest Copy")
    && askedFirst.endsWith(" is saved already: Save again to replace it");
  expect(resaved.said === "Saved as Playtest Loop" && undoneAsks === "Playtest Loop is saved already: Save again to "
    + "replace it" && asks && switched === askedFirst && late === askedFirst
    && replaced.startsWith("Replaced Playtest Copy"),
    "the design just saved saves again unasked, and asks once undone; under another saved design's name Save asks, a "
      + "second Save after a tab is picked or the ask has gone asks again, and one while it shows replaces it",
    `again: "${resaved.said}"; undone: "${undoneAsks}"; another's name: "${askedFirst}"; after the tabs: `
      + `"${switched}"; 3.5 s later: "${late}"; at once: "${replaced}"`);
  writeFileSync(join(folder, "broken.json"), "{ not a design");
  clickButtons(node, "Open", "Clear", "Open");
  const listed = designer(node);
  const ours = listed.library.split("|").filter((name) => name.startsWith("Playtest "));
  const first = cellMiddle(listed, 0);
  must(node, `scroll -1 ${first}; wait 3t`);
  const scrolled = designer(node);
  must(node, `scroll -20 ${first}; wait 3t`);
  const bottom = designer(node);
  const [, , , end, shown, across] = bottom.libraryPanel.split(",").map(Number);
  const last = Math.ceil(listed.library.split("|").length / across) - shown;
  const loop = cellMiddle(bottom, listed.library.split("|").indexOf("Playtest Loop"));
  const skipped = logged(node, "Skipped the saved design broken.json");
  expect(ours.join("|") === [...copies, "Playtest Loop"].join("|") && !listed.library.includes("broken") && skipped
    && listed.tubes === 0 && scrolled.libraryPanel.split(",")[3] === "1" && end === last && last > 1,
    "Open lists the saved designs by name in order, a broken file left out and logged, and the wheel scrolls it a row "
      + "a notch, to its last rows and no further",
    `listed ${ours.length} of ours: ${ours.slice(-2).join(", ")}; broken ${listed.library.includes("broken")
      ? "listed" : "left out"}, ${skipped ? "logged" : "not logged"}; scrolled ${scrolled.libraryPanel}, then `
      + `${bottom.libraryPanel} (the last rows from ${last})`);
  must(node, `cursor ${loop}; wait 3t`);
  const hovered = designer(node);
  screenshot(node, "library-panel");
  must(node, `click ${loop}; wait 3t`);
  const openedOne = designer(node);
  clickButtons(node, "Undo");
  const undone = designer(node);
  clickButtons(node, "Redo");
  const redone = designer(node);
  screenshot(node, "library-opened");
  expect(hovered.said === "Playtest Loop: click to open it, right click to delete it" && openedOne.tubes === 1
    && openedOne.said === "Opened Playtest Loop" && openedOne.libraryPanel === "" && undone.tubes === 0
    && redone.tubes === 1,
    "a click on a saved design opens it in place of the one in the designer, shutting the panel, undone as one change",
    `hovered: "${hovered.said}"; opened: ${openedOne.tubes} tubes, "${openedOne.said}", the panel `
      + `${openedOne.libraryPanel ? "open" : "shut"}; undone ${undone.tubes}, redone ${redone.tubes}`);
  clickButtons(node, "Open");
  const reopened = designer(node);
  const again = cellMiddle(reopened, reopened.library.split("|").indexOf("Playtest Loop"));
  must(node, `cursor ${again}; click ${again} right; wait 3t`);
  const asked = designer(node);
  const askedKept = existsSync(file);
  screenshot(node, "library-delete-asked");
  must(node, `click ${again} right; wait 3t`);
  const deleted = designer(node);
  must(node, "key press escape; wait 3t");
  const shut = designer(node);
  expect(asked.said === "Right click Playtest Loop again to delete it" && askedKept
    && deleted.said === "Deleted Playtest Loop" && !existsSync(file) && !deleted.library.includes("Playtest Loop")
    && shut.open === true && shut.libraryPanel === "",
    "a right click on a saved design asks, a second deletes it, and Escape shuts the panel, the designer still open",
    `first: "${asked.said}", the file ${askedKept ? "kept" : "gone"}; second: "${deleted.said}", the file `
      + `${existsSync(file) ? "kept" : "gone"}; after Escape the designer ${shut.open ? "open" : "shut"}, the panel `
      + `${shut.libraryPanel ? "open" : "shut"}`);
  clickButtons(node, "Cancel");
}

/**
 * The templates that come with the mod, by the names the library lists them by, with their size and the effects their
 * tubes light with, each once, in order: shop fronts in a row over food, drink and decor.
 */
const TEMPLATES = [["Open", 4, 2, "chase steady"], ["Shop Frame", 4, 2, "steady"], ["Arrow", 3, 1, "chase"],
  ["Cocktail", 2, 2, "blink steady"], ["Beer", 2, 2, "steady"], ["Coffee", 2, 2, "steady write_on"],
  ["Pizza", 2, 2, "blink steady"], ["Heart", 2, 2, "pulse"], ["Moon and Stars", 2, 2, "flicker steady"],
  ["Storm Cloud", 2, 2, "flicker steady"]];

// The templates (docs/backlog/12-saved-designs.md). First the library's tabs, in English and then German: Templates
// lists every template and hides the name and Save, Saved shows them, and the panel opens on the tab last picked.
// Then, at midnight on a black wall, for each template a blank sign used in the air opens the designer, the template
// clicked under Templates opens it with its effects, Done keeps it in the sign, and the sign is hung, the shop fronts
// in a row over the rest, each the same as Done kept, lit with the same effects. Screenshotted together with the ticks
// frozen, the cocktail's straw stepped on and then off, Open up close, for its letters' corners, closer still inside
// its O and P, the heart's dip and the cocktail's V, where two parts' glows meet, and all from eight blocks off, where
// a glow reads or does not; then taken down.
function checkTemplates(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 152;
  checkTemplateTabs(node, x, y, row);
  const rows = [TEMPLATES.slice(0, 3), TEMPLATES.slice(3)];
  const widths = rows.map((templates) => templates.reduce((sum, [, across]) => sum + across + 1, -1));
  const width = Math.max(...widths);
  const from = x - Math.floor(width / 2);
  must(node, `server fill ${from - 1} ${y} ${row} ${from + width} ${y + 6} ${row} minecraft:black_concrete; `
    + "server time set midnight; server weather clear");
  const lines = [];
  const signs = {};
  let on;
  let off;
  try {
    rows.forEach((templates, i) => {
      let left = from + Math.floor((width - widths[i]) / 2);
      const bottom = i === 0 ? y + 4 : y + 1;
      for (const template of templates) {
        lines.push(hangTemplate(node, template, [left, bottom, row], x, i === 0));
        signs[template[0]] = [left, bottom, row + 1];
        left += template[1] + 1;
      }
    });
    must(node, `server tp @p ${from + width / 2} ${y} ${row + 13.5} 180 -8; wait 40t; server tick freeze`);
    on = stepToPhase(node, signs.Cocktail, 2 * BLINK, 2);
    screenshot(node, "templates-hung");
    off = stepToPhase(node, signs.Cocktail, 2 * BLINK, BLINK + 2);
    screenshot(node, "templates-hung-later");
    const [openLeft, openBottom, openZ] = signs.Open;
    must(node, `camera at ${openLeft + 2},${openBottom + 1},${openZ + 4} look ${openLeft + 2},${openBottom + 1},`
      + `${openZ}; wait 20t`);
    screenshot(node, "templates-open-close");
    for (const [name, sign, [px, py]] of [["op", "Open", [17, 16]], ["e", "Open", [39, 16]],
      ["heart-dip", "Heart", [16, 20]], ["cocktail-v", "Cocktail", [15, 20]]]) {
      const [left, bottom, front] = signs[sign];
      const at = `${left + px / 16},${bottom + py / 16}`;
      must(node, `camera at ${at},${front + 1.2} look ${at},${front}; wait 20t`);
      screenshot(node, `templates-${name}-close`);
    }
    must(node, `camera at ${from + width / 2},${y + 3},${row + 9} look ${from + width / 2},${y + 3},${row}; wait 20t`);
    screenshot(node, "templates-8-blocks");
    must(node, "camera reset; wait 5t");
  } finally {
    send(node, "?server tick unfreeze");
    takeDown(node, [[[from - 1, y, row], [from + width, y + 6, row + 1]]]);
  }
  expect(lines.every((line) => line.endsWith("same")),
    "each template opens from the library with its effects, is kept by Done and hangs on the wall as it was opened, "
      + "lit with the same effects",
    lines.join("; "));
  const straw = (report) => report.brightness.split(" ").at(-1);
  expect(straw(on) === "1.00" && straw(off) === "0.00",
    "the hung cocktail's straw is lit and then out as its blink turns",
    `tick ${on.tick}: ${on.brightness}; tick ${off.tick}: ${off.brightness}`);
}

// The library's tabs on a blank design, in English and then in German, screenshotted on each tab in each; the game's
// language put back to English after.
function checkTemplateTabs(node, x, y, row) {
  const english = templateTabs(node, [x, y, row], "en_us");
  const shows = ({ naming }) => `shown on Templates: ${naming.templates.join(", ") || "neither"}, on Saved: `
    + `${naming.saved.join(", ") || "neither"}`;
  const top = (report) => Number(report.libraryPanel.split(",")[1]);
  expect(english.templates.libraryTab === "templates" && english.templates.library === english.names
    && english.saved.libraryTab === "saved" && top(english.templates) < top(english.saved)
    && english.naming.templates.length === 0 && english.naming.saved.length === 2 && english.reopened === "saved"
    && english.hovered === "Arrow, a template: click to open a copy of it",
    "Templates lists every template from under the tabs, the name field and Save hidden, Saved its designs under "
      + "those, the panel opens on the tab last picked, and the hint says a template opens as a copy",
    `templates: ${english.templates.libraryTab}, ${english.templates.library.split("|").length} listed from `
      + `${top(english.templates)}; saved: ${english.saved.libraryTab} from ${top(english.saved)}; ${shows(english)}; `
      + `reopened on ${english.reopened}; hovered: "${english.hovered}"`);
  let german;
  try {
    must(node, "neonart:language de_de; wait 5s");
    german = templateTabs(node, [x, y, row], "de_de");
  } finally {
    must(node, "neonart:language en_us; wait 5s");
  }
  expect(german.templates.libraryTab === "templates" && german.saved.libraryTab === "saved"
    && german.templates.library === german.names && german.naming.templates.length === 0
    && german.naming.saved.length === 2
    && german.hovered === "Pfeil, eine Vorlage: Klick öffnet eine Kopie",
    "in German the tabs read Vorlagen and Gespeichert, the templates go by their German names, and the hint says a "
      + "template opens as a copy",
    `tabs ${german.templates.libraryTab}, ${german.saved.libraryTab}; listed ${german.templates.library}; `
      + `${shows(german)}; hovered: "${german.hovered}"`);
}

/**
 * The library opened on a blank design in a language, Templates and then Saved picked, each reported and screenshotted,
 * Templates with its third template hovered, then the panel shut and opened again; what it showed, the tab it opened
 * on again, and what the hint said of the hovered template; the templates' names in the language, as the library
 * lists them; and of the name field and Save, by their labels, those shown on each tab.
 */
function templateTabs(node, [x, y, row], language) {
  const words = JSON.parse(readFileSync(join(ROOT, "neonart", "src", "generated", "1.21.1", "assets", MOD_ID,
    "lang", `${language}.json`), "utf8"));
  const label = (key) => words[`${MOD_ID}.designer.${key}`];
  const names = TEMPLATES.map(([name]) => `${label(`template.${name.toLowerCase().replaceAll(" ", "_")}`)}*`)
    .join("|");
  const naming = (report) => [label("name"), label("save")].filter((one) => report.widgets.split("|").includes(one));
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  openDesigner(node, x, y, row - 12);
  clickButtons(node, label("open"), label("library.tab.templates"));
  const templates = designer(node);
  must(node, `cursor ${cellMiddle(templates, 2)}; wait 3t`);
  const hovered = designer(node).said;
  screenshot(node, `templates-tab-${language}`);
  clickButtons(node, label("library.tab.saved"));
  const saved = designer(node);
  screenshot(node, `saved-tab-${language}`);
  clickButtons(node, label("open"), label("open"));
  const reopened = designer(node).libraryTab;
  clickButtons(node, label("open"), label("cancel"));
  return { templates, saved, reopened, hovered, names, naming: { templates: naming(templates), saved: naming(saved) } };
}

/**
 * A template opened from the library of a designer a blank sign opens in the air, by its name, scrolled to where it
 * isn't shown; Done; the sign hung with its anchor in front of a wall block, the player stood on a barrier where the
 * sign hangs above their reach. What came of it, in a line ending "same" where the template opened with its effects
 * and the hung design is the one the library opened, each tube lit with the effect it opened with.
 */
function hangTemplate(node, [name, across, up, effects], [left, bottom, row], x, raised) {
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, bottom - 1, row - 12);
  if (opened.open !== true) {
    return `${name}: no designer`;
  }
  clickButtons(node, "Open", "Templates");
  const listed = designer(node);
  const index = listed.library.split("|").indexOf(`${name}*`);
  if (index < 0) {
    must(node, "key press escape; wait 3t; key press escape; wait 3t");
    return `${name}: not listed in ${listed.library}`;
  }
  must(node, `click ${cellMiddle(scrolledTo(node, listed, index), index)}; wait 3t`);
  const shown = designer(node);
  const lit = [...new Set(shown.effects.split(" "))].sort().join(" ");
  clickButtons(node, "Done");
  must(node, "wait 10t");
  const kept = held(node);
  const clickX = left + Math.floor((across - 1) / 2);
  const clickY = bottom + Math.floor((up - 1) / 2);
  const stand = [clickX, bottom - 2, row + 3];
  if (raised) {
    must(node, `server setblock ${stand.join(" ")} minecraft:barrier`);
  }
  must(node, `server tp @p ${clickX + 0.5} ${bottom - 1} ${row + 3.5} 180 0; wait 5t; use ${clickX},${clickY},${row}; `
    + "wait 10t");
  if (raised) {
    must(node, `server setblock ${stand.join(" ")} minecraft:air`);
  }
  const hung = placed(node, [left, bottom, row + 1]);
  const glowing = glow(node, left, bottom, row + 1).effects;
  const same = hung.size === kept.size && hung.tubes === kept.tubes && hung.points === kept.points
    && kept.size === `${across}x${up}` && shown.tubes === kept.tubes && kept.tubes > 0 && lit === effects
    && glowing === shown.effects;
  return `${name}: opened with ${shown.tubes} tubes lit ${lit}, kept ${kept.size} with ${kept.tubes} `
    + `(${kept.points} points), hung ${hung.size} with ${hung.tubes} (${hung.points} points)`
    + (glowing === shown.effects ? "" : ` lit ${glowing}`) + (same ? ", the same" : "");
}

/**
 * The library panel scrolled by the wheel over its first card shown until a design's card, by its place among those
 * listed, is in a row shown; the designer's report then.
 */
function scrolledTo(node, report, index) {
  const [, , , scroll, shown, across] = report.libraryPanel.split(",").map(Number);
  const row = Math.floor(index / across);
  const up = row < scroll ? scroll - row : row >= scroll + shown ? scroll + shown - 1 - row : 0;
  if (up === 0) {
    return report;
  }
  must(node, `scroll ${up} ${cellMiddle(report, scroll * across)}; wait 3t`);
  return designer(node);
}

/** The middle of a design's card in the library panel, by its place among those listed, as the report has it. */
function cellMiddle(report, index) {
  const [left, top, card, scroll, , across, stepX, stepY] = report.libraryPanel.split(",").map(Number);
  const row = Math.floor(index / across) - scroll;
  return `${left + (index % across) * stepX + Math.floor(card / 2)},${top + row * stepY + Math.floor(stepY / 2)}`;
}

/** Whether the node's client log has a line saying something. */
function logged(node, said) {
  const log = join(nodeDir(node), "run", "logs", "latest.log");
  return existsSync(log) && readFileSync(log, "utf8").includes(said);
}

// --- Running ---------------------------------------------------------------------------------------------------------

/** Plays the checks chosen on one node, starting its client if need be and closing it again unless kept. */
function playNode(node, chosen, clientProperties, keep) {
  console.log(`\n${node}`);
  let started = false;
  let reached = true;
  const failedBefore = failures.length;
  try {
    started = reachGame(node, clientProperties.map((property) => property.replaceAll("{node}", node)));
    const start = freshWorld(node);
    chosen.forEach((name) => runCheck(name, node, start));
    leaveWorld(node, failures.length === failedBefore);
  } catch (error) {
    if (!(error instanceof GameGone)) {
      throw error;
    }
    console.error(`  ${error.message}`);
    reached = false;
  }
  for (let failed = failedBefore; failed < failures.length; failed++) {
    failures[failed] = `${node}: ${failures[failed]}`;
  }
  if (started && !keep) {
    closeGame(node);
  }
  return reached;
}

/**
 * The ids of the mods --mods brings: a Modrinth project's, before its version; a jar's, its name up to the first dash
 * (luminel-1.1.0+1.21.1-neoforge.jar brings luminel).
 */
function broughtMods(mods) {
  return (mods ?? "").split(",").filter(Boolean)
    .map((mod) => (mod.endsWith(".jar") ? basename(mod).split("-")[0] : mod.split(":")[0]).toLowerCase());
}

/** Why a check does not play beside the mods brought, or nothing where it does. */
function whyNot({ needs, without }, brought) {
  if (needs && !brought.includes(needs)) {
    return `it needs ${needs}, which --mods does not bring`;
  }
  if (without && brought.includes(without)) {
    return `it reads what is drawn without ${without}, which --mods brings`;
  }
  return null;
}

function main() {
  const args = process.argv.slice(2);
  if (args.includes("--costs")) {
    compareCosts(args.slice(args.indexOf("--costs") + 1));
    return 0;
  }
  if (!args.includes("--list")) {
    treeCommit();
  }
  if (args.includes("--list")) {
    Object.entries(CHECKS).forEach(([name, check]) => console.log(
      `${name.padEnd(20)}${check.smoke ? "smoke " : "      "}${check.about}`));
    return 0;
  }
  const valueOf = (option) => (args.includes(option) ? args[args.indexOf(option) + 1] : undefined);
  if (args.includes("--nodes") && valueOf("--nodes") !== "all") {
    console.error("--nodes takes only all, to play every Blockpilot node; --node <node> plays one");
    return 2;
  }
  const playing = args.includes("--nodes") ? blockpilotNodes() : [valueOf("--node") ?? checkedIn()];
  // A jar is built for one Minecraft version and loader, named for it (blockpilot-<version>+<node>.jar), so it plays
  // that one node; Gradle would read a relative path from the node's folder, so it goes on whole.
  const blockpilotJar = valueOf("--blockpilot-jar") && resolve(valueOf("--blockpilot-jar"));
  const forNode = blockpilotJar && playing.length === 1 && basename(blockpilotJar).endsWith(`+${playing[0]}.jar`);
  if (blockpilotJar && (!existsSync(blockpilotJar) || !forNode)) {
    console.error("--blockpilot-jar takes one node and a jar there for it, blockpilot-<version>+<node>.jar: "
      + blockpilotJar);
    return 2;
  }
  const takesValue = ["--node", "--nodes", "--blockpilot-jar", "--mods"];
  const named = args.filter((arg, i) => !arg.startsWith("--") && !takesValue.includes(args[i - 1]));
  const unknown = named.filter((name) => !CHECKS[name]);
  if (unknown.length) {
    console.error(`No such check: ${unknown.join(", ")}. See --list.`);
    return 2;
  }
  const wanted = (name) => (named.length ? named.includes(name) : !args.includes("--smoke") || CHECKS[name].smoke);
  const brought = broughtMods(valueOf("--mods"));
  const chosen = Object.keys(CHECKS).filter(wanted).filter((name) => {
    const why = whyNot(CHECKS[name], brought);
    if (why) {
      console.log(`skipping ${name}: ${why}`);
    }
    return !why;
  });
  const clientProperties = [blockpilotJar ? `-Pneonart.blockpilotJar=${blockpilotJar}`
    : `-Pneonart.blockpilot=${BLOCKPILOT_VERSION}`];
  // A jar is named by its whole path, as Gradle would read a relative one from the node's folder.
  const mods = (valueOf("--mods") ?? "").split(",").filter(Boolean)
    .map((mod) => (mod.endsWith(".jar") ? resolve(mod) : mod));
  if (mods.length) {
    clientProperties.push(`-Pneonart.runMods=${mods.join(",")}`);
  }
  const unreached = playing.filter((node) => !playNode(node, chosen, clientProperties, args.includes("--keep")));
  if (failures.length) {
    console.log(`\n${failures.length} failed:\n  ${failures.join("\n  ")}`);
  }
  if (unreached.length) {
    console.log(`\nNot played, the game not reached: ${unreached.join(", ")}.`);
    return 2;
  }
  if (shotsKept.length) {
    console.log(`\nScreenshots:\n  ${shotsKept.join("\n  ")}`);
  }
  if (failures.length === 0) {
    console.log("\nEvery check held.");
  }
  return failures.length === 0 ? 0 : 1;
}

process.exit(main());
