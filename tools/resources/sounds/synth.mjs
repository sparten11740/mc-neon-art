// What the signs' sounds are made of (docs/backlog/09-effects.md), shared by the scripts beside this that make each:
// a failing neon tube's transformer hum, its mains frequency doubled with its harmonics, softly clipped as an iron
// core hums; the crackle where its gas arcs; numbers drawn from a fixed seed, so a sound is the same each run; and
// writing a sound as Vorbis, mono, as the game plays a sound placed in the world only from one channel, by oggenc,
// which this needs on the path.
import { execFileSync } from "node:child_process";
import { mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

/** How many samples a second the sounds are made at. */
export const RATE = 22050;
// The hum: twice the mains' 60 Hz, and how many harmonics of it, each weaker by a power of its number.
const HUM = 120;
const HARMONICS = 12;
const ROLL_OFF = 0.8;
// How hard the hum is clipped, softly.
const DRIVE = 1.8;

/** A generator of numbers from 0 to 1, the same from the same seed (mulberry32). */
export function seeded(seed) {
  let state = seed >>> 0;
  return () => {
    state = (state + 0x6d2b79f5) >>> 0;
    let z = state;
    z = Math.imul(z ^ (z >>> 15), z | 1);
    z ^= z + Math.imul(z ^ (z >>> 7), z | 61);
    return ((z ^ (z >>> 14)) >>> 0) / 4294967296;
  };
}

/** The phases the hum's harmonics start at, drawn in turn. */
export function humPhases(random) {
  return Array.from({ length: HARMONICS }, () => random() * 2 * Math.PI);
}

/** The hum at a time, in seconds, from -1 to 1: its harmonics at their phases, softly clipped. */
export function humAt(t, phases) {
  let hum = 0;
  for (let k = 1; k <= HARMONICS; k++) {
    hum += Math.sin(2 * Math.PI * HUM * k * t + phases[k - 1]) / k ** ROLL_OFF;
  }
  return Math.tanh(DRIVE * hum / 3);
}

/**
 * Adds bursts of crackle to a sound, so many, each at most so long in seconds and so loud, fading out over its
 * length, each starting at a sample a placing function picks from a number from 0 to 1.
 */
export function crackle(sound, random, { bursts, longest, loudness, placed = (drawn) => drawn }) {
  for (let burst = 0; burst < bursts; burst++) {
    const start = Math.floor(placed(random()) * sound.length);
    const length = Math.floor(random() * longest * RATE);
    let last = 0;
    for (let i = start; i < Math.min(sound.length, start + length); i++) {
      last = 0.6 * last + 0.4 * (2 * random() - 1);
      sound[i] += loudness * last * (1 - (i - start) / length);
    }
  }
}

/** A sound scaled so its loudest sample is so loud, of full scale. */
export function peaked(sound, peak) {
  const loudest = sound.reduce((most, value) => Math.max(most, Math.abs(value)), 0);
  return sound.map((value) => value / loudest * peak);
}

/** A sound as a 16-bit mono WAV file. */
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

/** Writes a sound, from -1 to 1, as an .ogg file at a path, the same bytes each run. */
export function writeOgg(sound, out) {
  const folder = mkdtempSync(join(tmpdir(), "sign-sound-"));
  try {
    const raw = join(folder, "sound.wav");
    writeFileSync(raw, wav(sound));
    execFileSync("oggenc", ["--quiet", "--quality", "3", "--serial", "1", "--output", out, raw]);
    console.log(`wrote ${out}`);
  } finally {
    rmSync(folder, { recursive: true });
  }
}
