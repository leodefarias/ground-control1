// Generates 3 minimal WAV tones for Ground Control UI sounds
// Run: node gen.js
const fs = require('fs');
const path = require('path');

const RATE = 22050;

function writeWav(filename, samples) {
  const dataLen = samples.length * 2;
  const buf = Buffer.alloc(44 + dataLen);
  buf.write('RIFF', 0);
  buf.writeUInt32LE(36 + dataLen, 4);
  buf.write('WAVE', 8);
  buf.write('fmt ', 12);
  buf.writeUInt32LE(16, 16);       // chunk size
  buf.writeUInt16LE(1, 20);        // PCM
  buf.writeUInt16LE(1, 22);        // mono
  buf.writeUInt32LE(RATE, 24);     // sample rate
  buf.writeUInt32LE(RATE * 2, 28); // byte rate
  buf.writeUInt16LE(2, 32);        // block align
  buf.writeUInt16LE(16, 34);       // bits per sample
  buf.write('data', 36);
  buf.writeUInt32LE(dataLen, 40);
  for (let i = 0; i < samples.length; i++) {
    buf.writeInt16LE(Math.max(-32768, Math.min(32767, Math.round(samples[i] * 32767))), 44 + i * 2);
  }
  fs.writeFileSync(path.join(__dirname, filename), buf);
  console.log(`✓ ${filename} (${(dataLen / 1024).toFixed(1)} KB)`);
}

function envelope(i, n, attack = 0.05, release = 0.2) {
  const t = i / n;
  if (t < attack) return t / attack;
  if (t > 1 - release) return (1 - t) / release;
  return 1;
}

// order-sent: descending chirp 900→400 Hz, 280ms
{
  const n = Math.round(RATE * 0.28);
  const s = new Float32Array(n);
  for (let i = 0; i < n; i++) {
    const t = i / RATE;
    const freq = 900 - 500 * (i / n);
    s[i] = 0.45 * Math.sin(2 * Math.PI * freq * t) * envelope(i, n, 0.02, 0.3);
  }
  writeWav('order-sent.wav', s);
}

// comms-incoming: two-tone ping (600Hz then 900Hz), 380ms
{
  const n = Math.round(RATE * 0.38);
  const half = Math.floor(n / 2);
  const s = new Float32Array(n);
  for (let i = 0; i < n; i++) {
    const t = i / RATE;
    const freq = i < half ? 600 : 900;
    const phase = i < half ? i : (i - half);
    s[i] = 0.45 * Math.sin(2 * Math.PI * freq * (phase / RATE)) * envelope(i < half ? i : i - half, half, 0.03, 0.25);
  }
  writeWav('comms-incoming.wav', s);
}

// tick-advance: very short soft beep 500Hz, 120ms
{
  const n = Math.round(RATE * 0.12);
  const s = new Float32Array(n);
  for (let i = 0; i < n; i++) {
    const t = i / RATE;
    s[i] = 0.25 * Math.sin(2 * Math.PI * 500 * t) * envelope(i, n, 0.05, 0.4);
  }
  writeWav('tick-advance.wav', s);
}

// click: ultra-short UI tap 800Hz, 55ms — very fast release
{
  const n = Math.round(RATE * 0.055);
  const s = new Float32Array(n);
  for (let i = 0; i < n; i++) {
    const t = i / RATE;
    // blend sine + slight noise for tactile feel
    const sine = Math.sin(2 * Math.PI * 800 * t);
    const noise = (Math.random() * 2 - 1) * 0.08;
    s[i] = 0.35 * (sine + noise) * envelope(i, n, 0.01, 0.6);
  }
  writeWav('click.wav', s);
}

// ambient-loop: 8s seamless spacecraft hum — layered low-freq harmonics with slow wobble
// Loopable: starts and ends at amplitude 0 to avoid clicks on loop
{
  const dur = 8.0;
  const n = Math.round(RATE * dur);
  const s = new Float32Array(n);
  // Base frequency ratios: fundamental 55Hz + harmonics at 110, 165, 220, 330Hz
  const partials = [
    { f: 55,  a: 0.40 },
    { f: 110, a: 0.25 },
    { f: 165, a: 0.12 },
    { f: 220, a: 0.08 },
    { f: 330, a: 0.04 },
    { f: 440, a: 0.02 }, // barely audible upper harmonic
  ];
  for (let i = 0; i < n; i++) {
    const t = i / RATE;
    // Slow amplitude modulation: 0.07Hz pulse (14s period) — very subtle
    const modA = 1.0 + 0.18 * Math.sin(2 * Math.PI * 0.07 * t);
    // Second slower wobble: 0.13Hz
    const modB = 1.0 + 0.10 * Math.sin(2 * Math.PI * 0.13 * t + 1.2);
    // Slow pitch micro-modulation: ±0.3% at 0.05Hz — simulates engine fluctuation
    const pitchMod = 1.0 + 0.003 * Math.sin(2 * Math.PI * 0.05 * t);

    let val = 0;
    for (const p of partials) {
      val += p.a * Math.sin(2 * Math.PI * p.f * pitchMod * t);
    }
    val *= modA * modB;

    // Fade in/out 0.3s to make loop seamless
    const fadeLen = Math.round(RATE * 0.3);
    let fade = 1;
    if (i < fadeLen) fade = i / fadeLen;
    else if (i > n - fadeLen) fade = (n - i) / fadeLen;

    s[i] = val * fade * 0.20; // master volume: quiet background
  }
  writeWav('ambient-loop.wav', s);
}
