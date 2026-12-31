// The plays' registry: every family of plays, imported in the order the families run. A family's plays build at
// fixed offsets from where every play starts, and some rely on what an earlier family left, so the order matters.
// A family is taken out by deleting its file, its import here and its line in CHECKS.

import { plays as smoke } from "./smoke.mjs";
import { plays as signs } from "./signs.mjs";
import { plays as mounts } from "./mounts.mjs";
import { plays as backings } from "./backings.mjs";
import { plays as windows } from "./windows.mjs";
import { plays as crossover } from "./crossover.mjs";
import { plays as openGlass } from "./open-glass.mjs";
import { plays as claims } from "./claims.mjs";
import { plays as lit } from "./lit.mjs";
import { plays as hud } from "./hud.mjs";
import { plays as designer } from "./designer.mjs";
import { plays as designerEdit } from "./designer-edit.mjs";
import { plays as copyPaste } from "./copy-paste.mjs";
import { plays as views } from "./views.mjs";
import { plays as palette } from "./palette.mjs";
import { plays as signCopy } from "./sign-copy.mjs";
import { plays as signEdit } from "./sign-edit.mjs";
import { plays as templates } from "./templates.mjs";
import { plays as frames } from "./frames.mjs";
import { plays as bill } from "./bill.mjs";
import { plays as paying } from "./paying.mjs";
import { plays as drawingKept } from "./drawing-kept.mjs";
import { plays as library } from "./library.mjs";
import { plays as shapes } from "./shapes.mjs";
import { plays as lettering } from "./lettering.mjs";
import { plays as redstone } from "./redstone.mjs";
import { plays as hours } from "./hours.mjs";
import { plays as signEdge } from "./sign-edge.mjs";
import { plays as effects } from "./effects.mjs";
import { plays as timing } from "./timing.mjs";
import { plays as signDetail } from "./sign-detail.mjs";
import { plays as billboard } from "./billboard.mjs";
import { plays as copies } from "./copies.mjs";
import { plays as signShared } from "./sign-shared.mjs";
import { plays as creative } from "./creative.mjs";
import { plays as glow } from "./glow.mjs";
import { plays as farSigns } from "./far-signs.mjs";
import { plays as smallLettering } from "./small-lettering.mjs";
import { plays as wallCost } from "./wall-cost.mjs";
import { plays as standIn } from "./stand-in.mjs";
import { plays as gallery } from "./gallery.mjs";
import { plays as pixels } from "./pixels.mjs";

/** Every play by name, in the order they run: the families' in the order imported, each family's in its own. */
export const CHECKS = {
  ...smoke,
  ...signs,
  ...mounts,
  ...backings,
  ...windows,
  ...crossover,
  ...openGlass,
  ...claims,
  ...lit,
  ...hud,
  ...designer,
  ...designerEdit,
  ...copyPaste,
  ...views,
  ...palette,
  ...signCopy,
  ...signEdit,
  ...templates,
  ...frames,
  ...bill,
  ...paying,
  ...drawingKept,
  ...library,
  ...shapes,
  ...lettering,
  ...redstone,
  ...hours,
  ...signEdge,
  ...effects,
  ...timing,
  ...signDetail,
  ...billboard,
  ...copies,
  ...signShared,
  ...creative,
  ...glow,
  ...farSigns,
  ...smallLettering,
  ...wallCost,
  ...standIn,
  ...gallery,
  ...pixels,
};
