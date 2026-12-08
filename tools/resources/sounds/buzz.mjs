#!/usr/bin/env node
// Makes flicker's buzz (docs/backlog/09-effects.md), tools/resources/sounds/buzz.ogg, which the resource generator
// copies into each data format's assets: a failing neon tube's transformer hum, its mains frequency doubled with its
// harmonics, softly clipped as an iron core hums, stuttering with the tube, and crackling where the gas arcs. Made
// from a fixed seed, so the same each run; encoded by oggenc (Vorbis, mono, as the game plays a sound placed in the
// world only from one channel), which this needs on the path. Run by hand, only to change the sound; its .ogg is
// committed.
//
//   node tools/resources/sounds/buzz.mjs
import { execFileSync } from "node:child_process";
import { mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const RATE = 22050;
const SECONDS = 0.7;
// The hum: twice the mains' 60 Hz, and how many harmonics of it, each weaker by a power of its number.
const HUM = 120;
const HARMONICS = 12;
const ROLL_OFF = 0.8;
// How hard the hum is clipped, softly, and how loud the sound peaks, of full scale.
const DRIVE = 1.8;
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

/** A generator of numbers from 0 to 1, the same from the same seed (mulberry32). */
function seeded(seed) {
  let state = seed >>> 0;
  return () => {
    state = (state + 0x6d2b79f5) >>> 0;
    let z = state;
    z = Math.imul(z ^ (z >>> 15), z | 1);
    z ^= z + Math.imul(z ^ (z >>> 7), z | 61);
    return ((z ^ (z >>> 14)) >>> 0) / 4294967296;
  };
}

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
  const phases = Array.from({ length: HARMONICS }, () => random() * 2 * Math.PI);
  const level = stutter(random, samples);
  const sound = new Float64Array(samples);
  for (let i = 0; i < samples; i++) {
    const t = i / RATE;
    let hum = 0;
    for (let k = 1; k <= HARMONICS; k++) {
      hum += Math.sin(2 * Math.PI * HUM * k * t + phases[k - 1]) / k ** ROLL_OFF;
    }
    const envelope = Math.min(1, t / ATTACK, (SECONDS - t) / RELEASE);
    sound[i] = Math.tanh(DRIVE * hum / 3) * level[i] * envelope;
  }
  for (let burst = 0; burst < CRACKLES; burst++) {
    const start = Math.floor(random() * samples);
    const length = Math.floor(random() * LONGEST_CRACKLE * RATE);
    let last = 0;
    for (let i = start; i < Math.min(samples, start + length); i++) {
      last = 0.6 * last + 0.4 * (2 * random() - 1);
      sound[i] += CRACKLE * last * (1 - (i - start) / length);
    }
  }
  const loudest = sound.reduce((most, value) => Math.max(most, Math.abs(value)), 0);
  return sound.map((value) => value / loudest * PEAK);
}

/** The sound as a 16-bit mono WAV file. */
function wav(sound) {
  const data = Buffer.alloc(2 * sound.length);
  sound.forEach((value, i) => data.writeInt16LE(Math.round(value * 32767), 2 * i));
  const header = Buffer.alloc(44);
  header.write("RIFF", 0);
  header.writeUInt32LE(36 + data.length, 4);
  header.write("WAVEfmt ", 8);
  header.writeUInt32LE(16, 16);
  header.writeUInt16LE(1, 20);
  header.writeUInt16LE(1, 22);
  header.writeUInt32LE(RATE, 24);
  header.writeUInt32LE(2 * RATE, 28);
  header.writeUInt16LE(2, 32);
  header.writeUInt16LE(16, 34);
  header.write("data", 36);
  header.writeUInt32LE(data.length, 40);
  return Buffer.concat([header, data]);
}

const folder = mkdtempSync(join(tmpdir(), "buzz-"));
try {
  const raw = join(folder, "buzz.wav");
  writeFileSync(raw, wav(buzz()));
  const out = join(dirname(fileURLToPath(import.meta.url)), "buzz.ogg");
  execFileSync("oggenc", ["--quiet", "--quality", "3", "--serial", "1", "--output", out, raw]);
  console.log(`wrote ${out}`);
} finally {
  rmSync(folder, { recursive: true });
}
