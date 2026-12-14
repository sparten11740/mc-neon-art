// node --test tools/*.test.mjs
// The git hooks refusing commits with a planted mistake, in a repository of their own made for each test: holding
// copies of the hooks, the lint and the commit message checker, as the commit stages them, not as the working tree
// has them.

import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { cpSync, mkdirSync, mkdtempSync, readFileSync, rmSync, symlinkSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { dirname, join } from "node:path";
import { afterEach, beforeEach, test } from "node:test";
import { fileURLToPath } from "node:url";
import { vcsVersion } from "mod-tooling/lint";

const ROOT = join(dirname(fileURLToPath(import.meta.url)), "..");
const CHECKED_IN = vcsVersion(readFileSync(join(ROOT, "settings.gradle.kts"), "utf8"));
/** What the hooks need to run, from this repository; mod-tooling comes from its node_modules, linked in. */
const COPIED = [".githooks", "tools/lint.mjs", "tools/commit-msg.mjs", "settings.gradle.kts",
  "neonart/stonecutter.gradle.kts", `neonart/versions/${CHECKED_IN}/gradle.properties`];
/**
 * The environment with none of the variables git sets for a hook, so a test run by one never reaches its index, nor
 * the one node's test runner sets for what it runs, which would have the hooks' own run of the tests report to it.
 */
const ENV = {
  ...Object.fromEntries(Object.entries(process.env).filter(([name]) => !/^(GIT_|NODE_TEST_CONTEXT$)/.test(name))),
  GIT_AUTHOR_NAME: "Hooks test", GIT_AUTHOR_EMAIL: "hooks@test.invalid",
  GIT_COMMITTER_NAME: "Hooks test", GIT_COMMITTER_EMAIL: "hooks@test.invalid",
};
const PLANTED = "neonart/src/main/java/dev/neonart/Planted.java";
const CLEAN = "/** A sign's count. */\nfinal class Planted {\n    private int count;\n}\n";
const NESTED = "/** Three deep. */\nfinal class Planted {\n    /** Each. */\n    void each(int[] all) {\n"
  + "        for (int one : all) {\n            if (one > 0) {\n                while (one > 1) {\n"
  + "                    one--;\n                }\n            }\n        }\n    }\n}\n";

let repo;

/** Runs git in the test's repository; its exit code and everything it and the hooks printed. */
function git(...args) {
  const run = spawnSync("git", ["-c", "commit.gpgsign=false", ...args], { cwd: repo, env: ENV, encoding: "utf8" });
  return { status: run.status, output: run.stdout + run.stderr };
}

function write(path, text) {
  mkdirSync(dirname(join(repo, path)), { recursive: true });
  writeFileSync(join(repo, path), text);
}

beforeEach(() => {
  repo = mkdtempSync(join(tmpdir(), "neonart-hooks-"));
  COPIED.forEach((path) => cpSync(join(ROOT, path), join(repo, path), { recursive: true }));
  symlinkSync(join(ROOT, "node_modules"), join(repo, "node_modules"));
  writeFileSync(join(repo, ".gitignore"), "node_modules\n");
  git("init", "--quiet");
  git("config", "core.hooksPath", ".githooks");
  git("add", ".");
  assert.equal(git("commit", "--quiet", "-m", "chore: the hooks and what they run").status, 0);
});

afterEach(() => {
  rmSync(repo, { recursive: true, force: true });
});

test("a clean file passes", () => {
  write(PLANTED, CLEAN);
  git("add", PLANTED);
  assert.equal(git("commit", "-m", "feat(sign): a sign counts").status, 0);
});

test("a staged loop three deep is refused, naming the rule and the line", () => {
  write(PLANTED, NESTED);
  git("add", PLANTED);
  const commit = git("commit", "-m", "feat(sign): a sign counts");
  assert.notEqual(commit.status, 0);
  assert.match(commit.output, /Planted\.java:7 nesting/);
});

test("a staged line of the docs past 120 columns is refused", () => {
  write("docs/Wide.md", `${"x".repeat(121)}\n`);
  git("add", "docs/Wide.md");
  const commit = git("commit", "-m", "docs: a wide line");
  assert.notEqual(commit.status, 0);
  assert.match(commit.output, /docs\/Wide\.md:1 width/);
});

test("the staged file is linted, not the working tree's", () => {
  write(PLANTED, NESTED);
  git("add", PLANTED);
  write(PLANTED, CLEAN);
  assert.notEqual(git("commit", "-m", "feat(sign): a sign counts").status, 0);
  git("add", PLANTED);
  write(PLANTED, NESTED);
  assert.equal(git("commit", "-m", "feat(sign): a sign counts").status, 0);
});

test("a change to the tools runs the tools' own tests, and a failing one refuses the commit", () => {
  write("tools/planted.test.mjs", `import { test } from "node:test";\ntest("a planted failure", () => {\n`
    + `    throw new Error("planted to fail");\n});\n`);
  git("add", ".");
  const commit = git("commit", "-m", "test(tools): a planted failure");
  assert.notEqual(commit.status, 0);
  assert.match(commit.output, /planted to fail/);
});

test("a message without its type is refused", () => {
  write(PLANTED, CLEAN);
  git("add", PLANTED);
  const commit = git("commit", "-m", "a sign counts");
  assert.notEqual(commit.status, 0);
  assert.match(commit.output, /commit-msg: the subject is not/);
});
