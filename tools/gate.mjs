#!/usr/bin/env node
// node tools/gate.mjs            gates the commit checked out, booting where it differs so from its upstream
// node tools/gate.mjs --push     as .githooks/pre-push runs it: gates each commit git's lines on standard input send
// Runs the generator, lint, the tools' tests, every node's build and GameTests and the jar audit on a commit, and the
// boot test where the commit changes what loads, once per commit: a commit that passed is remembered in the git dir.

import { check, runGate, stonecutterBootPatterns } from "mod-tooling/gate";
import { PACKAGE } from "./nodes.mjs";

const passed = runGate({
  name: "neonart",
  generator: check("the generator", "node", "tools/generate_resources.mjs"),
  checks: [
    check("lint", "node", "tools/lint.mjs"),
    check("the tools' own tests", "node", "--test", "tools/*.test.mjs", "tools/resources/*.test.mjs"),
    check("every node's build and GameTests", "./gradlew", "build", "--console=plain"),
    check("the jars", "node", "tools/audit.mjs"),
  ],
  boot: check("every jar's boot", "node", "tools/boot.mjs"),
  bootFor: stonecutterBootPatterns("neonart", PACKAGE),
}, process.argv.slice(2));

process.exitCode = passed ? 0 : 1;
