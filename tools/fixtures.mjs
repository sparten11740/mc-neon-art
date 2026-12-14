#!/usr/bin/env node
// Freezes a release's save fixtures. Every GameTest run records its node's signs as that build saves them into
// neonart/versions/<node>/build/fixture/ (SaveFixtures); this copies each node's recording to
// neonart/src/test/resources/fixtures/<mod_version>/<node>/, where every later build's GameTests load it on the same
// node and on every newer Minecraft version's. A version's fixtures are frozen once: a version already there is
// refused, so a fixture is never recorded over, and so is a tree with changes not committed, whose build is no
// commit's, or a recording another commit's build made, or this commit's with changes not committed.
//
//   node tools/fixtures.mjs
//
// Run it on a release's commit straight after `./gradlew build`, so every node's recording is that commit's.
import { execFileSync } from "node:child_process";
import { cpSync, existsSync, readdirSync, readFileSync } from "node:fs";
import { join, relative } from "node:path";
import { nodeDir, nodes, ROOT, TREE, treeProperties } from "./nodes.mjs";

// The files a recording holds: the structure, and what each sign and item in it is.
const FILES = ["fixture.nbt", "fixture.json"];

const changed = execFileSync("git", ["status", "--porcelain"], { cwd: ROOT, encoding: "utf8" }).trim();
if (changed !== "") {
  console.error(`The tree has changes not committed, so its build is no release's:\n${changed}`);
  process.exit(1);
}
const version = treeProperties().mod_version;
const frozen = join(TREE, "src", "test", "resources", "fixtures", version);
if (existsSync(frozen)) {
  console.error(`${relative(ROOT, frozen)} is frozen already: a version's fixtures are recorded once`);
  process.exit(1);
}
const missing = nodes().filter((node) => !FILES.every((file) => existsSync(join(recordingOf(node), file))));
if (missing.length > 0) {
  console.error(`No recording for ${missing.join(", ")}: run ./gradlew build first`);
  process.exit(1);
}
const head = execFileSync("git", ["rev-parse", "HEAD"], { cwd: ROOT, encoding: "utf8" }).trim();
const stale = nodes().filter((node) => commitOf(node) !== head);
if (stale.length > 0) {
  console.error(`The recordings of ${stale.join(", ")} are not this commit's clean build: run ./gradlew build`);
  process.exit(1);
}
for (const node of nodes()) {
  cpSync(recordingOf(node), join(frozen, node), { recursive: true });
}
console.log(`Froze ${nodes().length} nodes' fixtures in ${relative(ROOT, frozen)}: ${readdirSync(frozen).join(", ")}`);

/** Where a node's GameTests record its fixture. */
function recordingOf(node) {
  return join(nodeDir(node), "build", "fixture");
}

/** The commit whose build made a node's recording. */
function commitOf(node) {
  return JSON.parse(readFileSync(join(recordingOf(node), FILES[1]), "utf8")).commit;
}
