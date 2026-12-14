// node --test tools/*.test.mjs
// The node the sources are checked in for, as settings.gradle.kts names it, is one of the tree's nodes.

import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { join } from "node:path";
import { test } from "node:test";
import { vcsVersion } from "mod-tooling/lint";
import { checkedIn, nodes, ROOT } from "./nodes.mjs";

test("the node the sources are checked in for is one of the nodes, and Stonecutter is left on it", () => {
  const node = vcsVersion(readFileSync(join(ROOT, "settings.gradle.kts"), "utf8"));
  assert.ok(nodes().includes(node), node);
  assert.equal(checkedIn(), node);
});
