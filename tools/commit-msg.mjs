#!/usr/bin/env node
// node tools/commit-msg.mjs <message file>
// Checks a commit message as Neon Art writes them: a Conventional Commits subject of at most 120 characters, a blank
// line before any body, and body lines of at most 120 characters but for one holding a URL.

import { commitStyles, runCommitMessage } from "mod-tooling/commit-message";

process.exitCode = runCommitMessage(process.argv[2], commitStyles.relaxed);
