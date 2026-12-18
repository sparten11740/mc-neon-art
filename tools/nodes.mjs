// Neon Art's Stonecutter tree, as mod-tooling reads it: its nodes (<minecraft>-<loader>), each node's properties and
// jar, and the node the sources are checked in for. The other tools take the project from here.

import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { defineProject } from "mod-tooling/project";

export const ROOT = join(dirname(fileURLToPath(import.meta.url)), "..");
export const project = defineProject({ root: ROOT, tree: "neonart" });
export const TREE = project.tree;
export const PACKAGE = "dev/neonart";

export const LOADED_ON = "Neon Art loaded on";
export const LOADER_NAMES = { neoforge: "NeoForge", fabric: "Fabric", forge: "Forge" };

export const { nodes, nodeDir, checkedIn, loaderOf, nodeProperties, treeProperties, jarOf } = project;
