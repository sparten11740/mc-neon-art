// node --test tools/*.test.mjs
// The node the sources are checked in for, as settings.gradle.kts names it, is one of the tree's nodes.

import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { join } from "node:path";
import { test } from "node:test";
import { bootsOf } from "mod-tooling/boot";
import { vcsVersion } from "mod-tooling/lint";
import { bootServers, checkedIn, jarOf, nodes, project, ROOT } from "./nodes.mjs";

test("the node the sources are checked in for is one of the nodes, and Stonecutter is left on it", () => {
  const node = vcsVersion(readFileSync(join(ROOT, "settings.gradle.kts"), "utf8"));
  assert.ok(nodes().includes(node), node);
  assert.equal(checkedIn(), node);
});

test("Fabric boots the 26.1.2 jar on all three releases with their own Fabric API", () => {
  const node = "26.1.2-fabric";
  const boots = bootsOf({ project, servers: bootServers, expect: [] }, node);
  assert.equal(boots.length, 3);
  for (const minecraft of ["26.1", "26.1.1", "26.1.2"]) {
    const boot = boots.find(({ server }) => server.launcher.includes(`/loader/${minecraft}/`));
    assert.deepEqual(boot.jars, [jarOf(node)]);
    assert.ok(boot.server.mods.some((url) => url.endsWith(`+${minecraft}.jar`)), minecraft);
  }
});

test("NeoForge boots both betas with the same jar and keeps the new break event on 26.1.2", () => {
  const plan = (node) => bootsOf({ project, servers: bootServers, expect: [] }, node);
  const betas = plan("26.1.1-neoforge");
  assert.equal(betas.length, 2);
  for (const version of ["26.1.0", "26.1.1"]) {
    const boot = betas.find(({ server }) => server.installer.includes(`/neoforge/${version}.`));
    assert.deepEqual(boot.jars, [jarOf("26.1.1-neoforge")]);
  }
  const stable = plan("26.1.2-neoforge");
  assert.equal(stable.length, 1);
  assert.ok(stable[0].server.installer.includes("/neoforge/26.1.2."));
});
