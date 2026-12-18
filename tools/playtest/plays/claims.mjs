// With Flan, a sign reaching into a claim from outside is refused, and one beside it hangs.

import { must, send, USE_DELAY } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { signsIn } from "../items.mjs";
import { now, said, standing, takeDown } from "../sign.mjs";
import { faceWallWithFramedStar, FRAMED_STAR, framedStarCells } from "../framed-star.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  claims: { run: checkClaims, needs: "flan",
    about: "with Flan, a sign reaching into a claim from outside is refused; one beside it hangs" },
};

// With Flan, a Fabric claim mod implementing the Common Protection API, a survival player's framed star hung from
// outside another player's claim that its two right cells reach into is refused with "You can't build here" over the
// hotbar and stays in hand, nothing of it placed, though the block clicked and the one in front of it lie outside, the
// only ones Flan itself hears of; used three blocks west, wholly outside the claim, it hangs. Screenshotted with the
// refusal showing. The claim, made for a player named Alex sixty blocks west of the other checks, must be deleted
// after.
function checkClaims(node) {
  const [start, y, z] = must(node, "status").pos.map(Math.floor);
  // Sixty blocks west of where the other checks play, so no claim left behind stands in their way.
  const x = start - 60;
  const row = z - 32;
  faceWallWithFramedStar(node, x, y, row, "survival");
  const claim = must(node, `server flan add ${x + 1} ${y - 2} ${row + 1} ${x + 10} ${y + 6} ${row + 10} `
    + "minecraft:overworld Alex");
  const before = now(node);
  send(node, `use ${x},${y + 1},${row}; option hud on`);
  screenshot(node, "claims-refused");
  must(node, "option hud off");
  const refused = said(node, before, "*build*").length;
  const reaching = standing(node, framedStarCells(x, y, row));
  const kept = signsIn(node, "weapon.mainhand", FRAMED_STAR);
  must(node, `server tp @p ${x - 2.5} ${y} ${row + 3.5} 180 0; wait ${USE_DELAY}; `
    + `use ${x - 3},${y + 1},${row}; wait 5t`);
  const outside = standing(node, framedStarCells(x - 3, y, row));
  const deleted = must(node, `server tp @p ${x + 3.5} ${y} ${row + 3.5}; wait 5t; server as=player flan adminDelete`)
    .rows?.some((line) => line.line.includes("Claim deleted")) ?? false;
  must(node, "server gamemode creative @p");
  takeDown(node, [[[x - 4, y, row], [x + 4, y + 3, row + 1]]]);
  const made = (claim.rows ?? []).map((line) => line.line).join(" ");
  expect(refused > 0 && reaching === 0 && kept === 1 && outside === 6 && deleted,
    "a sign reaching into a claim from outside is refused, saying why, and kept; one wholly outside hangs",
    `the claim made: "${made}"; "can't build here" said ${refused} times, ${reaching} blocks placed, ${kept} in `
    + `hand; ${outside} of 6 blocks hung outside; the claim ${deleted ? "deleted" : "left standing"}`);
}
