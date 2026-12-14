#!/usr/bin/env node
// node tools/lint.mjs [--root <dir>] [file...]
// Lints the files given, read under the root (default: the working directory), or else every file git holds or would
// add. The rules are mod-tooling's: width 120, no tabs, Java indents of four, loops and ifs at most two deep, no lambda
// of more than one statement in a call, enums saved by name, a doc comment on every type, and Stonecutter's active
// node left on the one the sources are checked in for. Exits 1 on any finding.

import { runLint } from "mod-tooling/lint";

process.exitCode = runLint({ tree: "neonart" }, process.argv.slice(2));
