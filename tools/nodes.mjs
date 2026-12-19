// Neon Art's Stonecutter tree, as mod-tooling reads it: its nodes (<minecraft>-<loader>), each node's properties and
// jar, and the node the sources are checked in for. The other tools take the project from here.

import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { combine, servers } from "mod-tooling/boot";
import { defineProject } from "mod-tooling/project";

export const ROOT = join(dirname(fileURLToPath(import.meta.url)), "..");
export const project = defineProject({ root: ROOT, tree: "neonart" });
export const TREE = project.tree;
export const PACKAGE = "dev/neonart";

export const LOADED_ON = "Neon Art loaded on";
export const LOADER_NAMES = { neoforge: "NeoForge", fabric: "Fabric", forge: "Forge" };

export const { nodes, nodeDir, checkedIn, loaderOf, nodeProperties, treeProperties, jarOf } = project;

/** Share the same Minecraft versions between the server tests and the release listings. */
function earlierReleases(loader, properties) {
  const key = loader === "fabric" ? "fabric_api_version" : "neo_version";
  const prefix = key + ".";
  return Object.keys(properties).filter((name) => name.startsWith(prefix)).map((name) => {
    return { ...properties, minecraft_version: name.slice(prefix.length), [key]: properties[name] };
  });
}

/** Boot the same jar on earlier Minecraft releases with their matching Fabric API or NeoForge. */
function additionalReleases(context) {
  return earlierReleases(context.loader, context.properties).map((properties) => {
    const [{ server }] = servers.ownLoader({ ...context, properties });
    return { suffix: `on-${properties.minecraft_version}`, server };
  });
}

export const bootServers = combine(servers.ownLoader, servers.withLegacyNeoforge, additionalReleases);

/** Each jar gets one upload, even if it runs on multiple Minecraft versions or loaders. */
export function releaseMatrix() {
  const include = nodes().map((node) => {
    const properties = nodeProperties(node);
    const loader = loaderOf(node);
    const games = [...earlierReleases(loader, properties), properties].map((p) => p.minecraft_version)
      .sort((a, b) => a.localeCompare(b, "en", { numeric: true }));
    return {
      node, loader, minecraft: properties.minecraft_version, java: properties.java_version,
      loaderName: LOADER_NAMES[loader], games: games.join(","),
      loaders: properties.boot_neoforge_version ? "forge,neoforge" : loader,
    };
  });
  return { include };
}
