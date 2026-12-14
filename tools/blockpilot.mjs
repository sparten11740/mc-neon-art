// Drives a node's dev client through the Blockpilot launcher it writes as it starts (run/blockpilot/blockpilot).

import { blockpilot } from "mod-tooling/blockpilot";
import { project } from "./nodes.mjs";

export { GameGone, REPLY_SECONDS, USE_DELAY } from "mod-tooling/blockpilot";
export const { launcher, send, must, mustAll, answers } = blockpilot(project);
