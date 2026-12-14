// Reads a screenshot's PNG into its pixels' colors, for plays that measure what a frame shows.

import { readFileSync } from "node:fs";
import { inflateSync } from "node:zlib";

/**
 * A PNG as the game's screenshots are written, 8 bits a channel, RGB or RGBA, not interlaced: its size, and its
 * pixels' colors as 0xRRGGBB by x and y from the top left, for checks that measure what a frame shows.
 */
export function readPng(file) {
  const bytes = readFileSync(file);
  const chunks = [];
  let header;
  for (let at = 8; at < bytes.length; at += 12 + bytes.readUInt32BE(at)) {
    const type = bytes.toString("latin1", at + 4, at + 8);
    const data = bytes.subarray(at + 8, at + 8 + bytes.readUInt32BE(at));
    header = type === "IHDR" ? data : header;
    chunks.push(...(type === "IDAT" ? [data] : []));
  }
  const [width, height] = [header.readUInt32BE(0), header.readUInt32BE(4)];
  const channels = { 2: 3, 6: 4 }[header[9]];
  if (header[8] !== 8 || !channels || header[12] !== 0) {
    throw new Error(`${file} is not an 8 bit RGB or RGBA PNG without interlacing`);
  }
  const raw = inflateSync(Buffer.concat(chunks));
  const stride = width * channels;
  const pixels = Buffer.alloc(height * stride);
  for (let y = 0; y < height; y++) {
    unfilterRow(raw, y, stride, channels, pixels);
  }
  const rgb = (x, y) => pixels.readUIntBE(y * stride + x * channels, 3);
  return { width, height, rgb };
}

// A PNG's row undone from its filter into the pixels, by the row above it, already undone.
function unfilterRow(raw, y, stride, channels, pixels) {
  const filter = raw[y * (stride + 1)];
  for (let i = 0; i < stride; i++) {
    const left = i >= channels ? pixels[y * stride + i - channels] : 0;
    const up = y > 0 ? pixels[(y - 1) * stride + i] : 0;
    const corner = y > 0 && i >= channels ? pixels[(y - 1) * stride + i - channels] : 0;
    pixels[y * stride + i] = (raw[y * (stride + 1) + 1 + i] + predicted(filter, left, up, corner)) & 0xff;
  }
}

// What a PNG filter predicts a byte from the byte left of it, the one above and the one above that left.
function predicted(filter, left, up, corner) {
  const guess = left + up - corner;
  const nearest = [left, up, corner].reduce((best, each) => (Math.abs(guess - each) < Math.abs(guess - best) ? each
    : best));
  return [0, left, up, (left + up) >> 1, nearest][filter];
}

/**
 * How much the luma of two shots of one size changes between them on average, 0-255, over the pixels lit in either
 * past a luma of 16, a sign and its glow over a dark wall; and over how many, in words.
 */
export function lumaChange(one, other) {
  const luma = (rgb) => 0.2126 * ((rgb >> 16) & 255) + 0.7152 * ((rgb >> 8) & 255) + 0.0722 * (rgb & 255);
  let sum = 0;
  let count = 0;
  for (let y = 0; y < one.height; y++) {
    for (let x = 0; x < one.width; x++) {
      const [a, b] = [luma(one.rgb(x, y)), luma(other.rgb(x, y))];
      if (Math.max(a, b) > 16) {
        sum += Math.abs(a - b);
        count++;
      }
    }
  }
  return `${count ? (sum / count).toFixed(2) : "none"} over ${count} pixels`;
}
