#!/usr/bin/env node
// Makes flicker's buzz (docs/backlog/09-effects.md), tools/resources/sounds/buzz.ogg, which the resource generator
// copies into each data format's assets: a failing neon tube's hum (synth.mjs), stuttering with the tube, and
// crackling where the gas arcs. Run by hand, only to change the sound; its .ogg is committed.
//
//   node tools/resources/sounds/buzz.mjs
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { crackle, humAt, humPhases, peaked, RATE, seeded, writeOgg } from "./synth.mjs";

const SECONDS = 0.7;
// How loud the sound peaks, of full scale.
const PEAK = 0.5;
// The stutter: runs on and dimmed, each from the shortest to the longest, in seconds, and how dim a dimmed run is.
const SHORTEST_RUN = 0.04;
const LONGEST_RUN = 0.09;
const DIMMED = 0.25;
// The crackle: how many bursts, each how long at most, in seconds, and how loud, of the hum.
const CRACKLES = 9;
const LONGEST_CRACKLE = 0.015;
const CRACKLE = 0.35;
// How long it takes to rise and to fall away, in seconds.
const ATTACK = 0.02;
const RELEASE = 0.12;

/** The stutter's level at each sample: runs on and dimmed in turn, of random lengths. */
function stutter(random, samples) {
  const level = new Float64Array(samples);
  let on = true;
  for (let at = 0; at < samples;) {
    const run = Math.round((SHORTEST_RUN + random() * (LONGEST_RUN - SHORTEST_RUN)) * RATE);
    level.fill(on ? 1 : DIMMED, at, Math.min(samples, at + run));
    at += run;
    on = !on;
  }
  return level;
}

/** The buzz, sample by sample, from -1 to 1. */
function buzz() {
  const random = seeded(0x6e656f6e);
  const samples = Math.round(SECONDS * RATE);
  const phases = humPhases(random);
  const level = stutter(random, samples);
  const sound = new Float64Array(samples);
  for (let i = 0; i < samples; i++) {
    const t = i / RATE;
    const envelope = Math.min(1, t / ATTACK, (SECONDS - t) / RELEASE);
    sound[i] = humAt(t, phases) * level[i] * envelope;
  }
  crackle(sound, random, { bursts: CRACKLES, longest: LONGEST_CRACKLE, loudness: CRACKLE });
  return peaked(sound, PEAK);
}

writeOgg(buzz(), join(dirname(fileURLToPath(import.meta.url)), "buzz.ogg"));
