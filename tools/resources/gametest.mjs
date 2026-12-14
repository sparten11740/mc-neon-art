// The GameTests' resources: the empty site each test stands in, neonart:empty, and its size for the GameTests to
// clear it by (NeonArtTests), which never reach the jar.
import { nbtCompound, nbtFile, nbtInt, nbtList } from "./encoding.mjs";

// The empty site, in blocks across, up and along: room for a wall and a sign hung on it, with space in front, and
// for the save fixture's signs (SaveFixtures).
const SITE_SIZE = [16, 8, 16];

/** Writes the site for a data format, at the data version that format's structures are saved at. */
export function gameTestResources(out) {
  const site = nbtFile(nbtCompound({
    DataVersion: nbtInt(out.format.dataVersion),
    size: nbtList(SITE_SIZE.map(nbtInt)),
    palette: nbtList([]),
    blocks: nbtList([]),
    entities: nbtList([]),
  }));
  out.write("gametest", `data/${out.modId}/${out.format.structures}/empty.nbt`, site);
  out.json("gametest", `${out.modId}/gametest_site.json`, { size: SITE_SIZE });
}
