// What a scene costs the frames: a Blockpilot perf capture read and put in words, and a scene's costs kept with
// the tree's commit for --costs.

import { spawnSync } from "node:child_process";
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { createHash } from "node:crypto";
import { must, REPLY_SECONDS, send } from "../blockpilot.mjs";
import { ROOT } from "../nodes.mjs";
import { SHOTS } from "./shots.mjs";

/**
 * What the frames cost over so many seconds, captured as a Blockpilot perf capture of a name: frames a second and the
 * slowest 1%, frame time and its 95th percentile, GPU time (null where untimed), the signs' drawing a frame and ticking
 * a tick in ms, their board and tube quads drawn a frame, the ms a frame spent writing their halos over a light
 * renderer's light (null where a build does not time it), and the meshes held then, their MiB and how many are coarse.
 * Quads and halo time are counted from just before the capture to just after it, over the capture's frames: a frame
 * or two more than it measured, alike on every build.
 */
export function frameCost(node, name, seconds) {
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
export function costWords(cost) {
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
export const treeCommit = (() => {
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
export function sceneCost(node, scene, eye, looks, seconds = 10) {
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
 * The cells of the signs' glow the last frame wrote over a light renderer's light, those of them kept as their lights
 * show, the signs whose halos found no room there, drawn in the frame's pass instead, and those whose halos gave way
 * whole for want of room to keep part; none where no light renderer draws over its light, and nothing kept where a
 * build keeps none.
 */
function halosNow(node) {
  const halos = send(node, "neonart:halos")[0];
  return halos?.ok === false || !halos?.drawn ? {} : { haloCells: halos.written, crowded: halos.crowded,
    ...(halos.kept == null ? {} : { keptCells: halos.kept, unkept: halos.unkept, unkeptAt: halos.unkeptAt }) };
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
