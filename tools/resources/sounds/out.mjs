#!/usr/bin/env node
// Makes the sound of a sign going out (docs/backlog/09-effects.md), tools/resources/sounds/out.ogg, which the resource
// generator copies into each data format's assets: the tube's hum (synth.mjs) steady a moment, then failing, its
// runs lit growing shorter and dimmer and its dark ones longer while the gas crackles more, until the relay opens with
// a click and the last of the gas fizzes away. Run by hand, only to change the sound; its .ogg is committed.
//
//   node tools/resources/sounds/out.mjs
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { crackle, humAt, humPhases, peaked, RATE, seeded, writeOgg } from "./synth.mjs";

const SECONDS = 0.6;
// How loud the sound peaks, of full scale.
const PEAK = 0.5;
// When the hum starts failing and when the relay opens, in seconds.
const FAILS = 0.06;
const OPENS = 0.46;
// The failing: runs lit from the longest to the shortest and dark from the shortest to the longest, in seconds, as
// it goes, each lit run as loud as what is left of the hum, at least the faintest.
const LIT_RUNS = [0.05, 0.012];
const DARK_RUNS = [0.012, 0.06];
const FAINTEST = 0.12;
// The crackle while it fails: how many bursts, each how long at most, in seconds, and how loud, of the hum.
const CRACKLES = 14;
const LONGEST_CRACKLE = 0.012;
const CRACKLE = 0.4;
// The click: how loud, of the hum, and how fast it dies, in seconds; then the fizz, the same.
const CLICK = 1.8;
const CLICK_DIES = 0.0015;
const FIZZ = 0.3;
const FIZZ_DIES = 0.03;
// How long it takes to rise, in seconds.
const ATTACK = 0.01;

/** Between two numbers, so far from the first, from 0 to 1. */
const between = ([from, to], far) => from + (to - from) * far;

/** How far the hum has failed at a time, in seconds, from 0 to 1. */
const failed = (t) => Math.min(1, Math.max(0, (t - FAILS) / (OPENS - FAILS)));

/** The hum's level at each sample: steady, then failing in runs lit and dark, then off once the relay opens. */
function failing(random, samples) {
  const level = new Float64Array(samples);
  level.fill(1, 0, Math.round(FAILS * RATE));
  let lit = true;
  for (let at = Math.round(FAILS * RATE); at < OPENS * RATE;) {
    const far = failed(at / RATE);
    const run = Math.max(1, Math.round(between(lit ? LIT_RUNS : DARK_RUNS, far * (0.7 + 0.6 * random())) * RATE));
    const loud = Math.max(FAINTEST, (1 - far) ** 1.5);
    level.fill(lit ? loud : 0, at, Math.min(Math.round(OPENS * RATE), at + run));
    at += run;
    lit = !lit;
  }
  return level;
}

/** Adds noise to a sound from a sample on, so loud and dying away so fast, in seconds. */
function burst(sound, random, from, loud, dies) {
  let last = 0;
  for (let i = from; i < sound.length; i++) {
    last = 0.5 * last + 0.5 * (2 * random() - 1);
    sound[i] += loud * last * Math.exp(-(i - from) / RATE / dies);
  }
}

/** The sign going out, sample by sample, from -1 to 1. */
function out() {
  const random = seeded(0x6f757421);
  const samples = Math.round(SECONDS * RATE);
  const phases = humPhases(random);
  const level = failing(random, samples);
  const sound = new Float64Array(samples);
  for (let i = 0; i < samples; i++) {
    const t = i / RATE;
    sound[i] = humAt(t, phases) * level[i] * Math.min(1, t / ATTACK);
  }
  // Placed through the failing, more of them the further it has failed.
  const placed = (drawn) => (FAILS + Math.sqrt(drawn) * (OPENS - FAILS)) / SECONDS;
  crackle(sound, random, { bursts: CRACKLES, longest: LONGEST_CRACKLE, loudness: CRACKLE, placed });
  const opens = Math.round(OPENS * RATE);
  burst(sound, random, opens, CLICK, CLICK_DIES);
  burst(sound, random, opens, FIZZ, FIZZ_DIES);
  return peaked(sound, PEAK);
}

writeOgg(out(), join(dirname(fileURLToPath(import.meta.url)), "out.ogg"));
