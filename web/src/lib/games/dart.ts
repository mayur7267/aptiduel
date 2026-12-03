// Dart Range: estimate the answer by throwing a dart at a number line.
// Same rules as the iOS app (GamesFeature/Logic/DartQuestions.swift).
import { rand } from "./rng";

export type DartQuestion = { prompt: string; unit: string; answer: number; lineMax: number; tip: string };
export type DartHit = "bullseye" | "great" | "good" | "close" | "miss";

export const HIT: Record<DartHit, { points: number; label: string; combo: boolean }> = {
  bullseye: { points: 150, label: "BULL'S EYE!", combo: true },
  great: { points: 110, label: "GREAT!", combo: true },
  good: { points: 70, label: "GOOD", combo: false },
  close: { points: 30, label: "CLOSE", combo: false },
  miss: { points: 0, label: "MISS", combo: false },
};

export function hitFor(error: number, lineMax: number): DartHit {
  const e = Math.abs(error) / lineMax;
  return e <= 0.015 ? "bullseye" : e <= 0.04 ? "great" : e <= 0.08 ? "good" : e <= 0.15 ? "close" : "miss";
}

const int = (a: number, b: number) => a + Math.floor(rand() * (b - a + 1));
const pick = <T,>(xs: T[]) => xs[Math.floor(rand() * xs.length)];
const n = (x: number) => (Math.round(x) === x ? String(x) : x.toFixed(1));

// A round number comfortably past the answer: 1.35 to 2.4 times it.
function lineEnd(answer: number) {
  const raw = answer * (1.35 + rand() * 1.05);
  const mag = Math.pow(10, Math.floor(Math.log10(Math.max(raw, 1))));
  for (const step of [1, 1.5, 2, 2.5, 3, 4, 5, 6, 8, 10]) if (step * mag >= raw) return step * mag;
  return 10 * mag;
}

function percent(): DartQuestion {
  const p = pick([5, 12, 15, 18, 22, 25, 35, 45, 60, 75, 85]);
  const base = int(6, 49) * 20;
  const a = (p * base) / 100;
  const ten = base / 10;
  let tip: string;
  if (p === 5) tip = `10% is ${n(ten)}, so 5% is half: ${n(a)}.`;
  else if (p === 25 || p === 75) tip = `${p}% is ${p === 25 ? "a quarter" : "three quarters"}: ${n(a)}.`;
  else {
    const tens = Math.floor(p / 10), rest = p % 10;
    tip = `10% is ${n(ten)}. ${tens} × that is ${n(ten * tens)}` + (rest === 0 ? "." : `, plus ${rest}% (${n((ten * rest) / 10)}) = ${n(a)}.`);
  }
  return { prompt: `${p}% of ${base}`, unit: "", answer: a, lineMax: lineEnd(a), tip };
}

function fraction(): DartQuestion {
  const [num, den] = pick([[1, 3], [2, 3], [3, 4], [3, 8], [5, 8], [2, 5], [4, 5], [5, 6], [7, 8]]);
  const base = int(4, 40) * den * 3;
  const a = (base * num) / den;
  return { prompt: `${num}/${den} of ${base}`, unit: "", answer: a, lineMax: lineEnd(a), tip: `${base} ÷ ${den} = ${n(base / den)}, × ${num} = ${n(a)}.` };
}

function speed(): DartQuestion {
  const v = int(6, 18) * 5, t = int(3, 9) / 2, a = v * t;
  return { prompt: `${v} km/h for ${n(t)} h`, unit: "km", answer: a, lineMax: lineEnd(a), tip: `Distance = speed × time: ${v} × ${n(t)} = ${n(a)} km.` };
}

function average(): DartQuestion {
  const xs = [0, 0, 0, 0].map(() => int(21, 99));
  const sum = xs.reduce((s, x) => s + x, 0), a = sum / 4;
  return { prompt: `Average of ${xs.join(", ")}`, unit: "", answer: a, lineMax: lineEnd(a), tip: `Sum ${sum} ÷ 4 = ${n(a)}. It always sits between the smallest and largest.` };
}

function multiply(): DartQuestion {
  const x = int(13, 49), y = int(12, 29), r = Math.round(x / 10) * 10, a = x * y;
  return { prompt: `${x} × ${y}`, unit: "", answer: a, lineMax: lineEnd(a), tip: `${r} × ${y} = ${r * y}, then ${x > r ? "add" : "take off"} ${Math.abs(x - r)} × ${y} = ${Math.abs(x - r) * y}. Exact: ${a}.` };
}

function divide(): DartQuestion {
  const d = int(3, 9), q = int(24, 140), total = d * q + int(0, d - 1), a = total / d;
  return { prompt: `${total} ÷ ${d}`, unit: "", answer: a, lineMax: lineEnd(a), tip: `${d} × ${q} = ${d * q}, so it's just over ${q}: ${n(Math.round(a * 10) / 10)}.` };
}

function root(): DartQuestion {
  const r = int(12, 48), x = r * r + int(-Math.floor(r / 2), Math.floor(r / 2)), a = Math.sqrt(x);
  return { prompt: `√${x}`, unit: "", answer: a, lineMax: lineEnd(a), tip: `${r}² = ${r * r}, so √${x} is about ${r} (${n(Math.round(a * 10) / 10)}).` };
}

function interest(): DartQuestion {
  const p = int(4, 30) * 500, r = pick([4, 5, 6, 8, 10, 12]), t = int(2, 5), a = (p * r * t) / 100;
  return { prompt: `Simple interest: ₹${p}, ${r}% for ${t} yrs`, unit: "₹", answer: a, lineMax: lineEnd(a), tip: `${r}% of ${p} is ${n((p * r) / 100)} a year, × ${t} = ₹${n(a)}.` };
}

// Ten questions, getting a little harder as the round goes on.
export function dartRound(count = 10): DartQuestion[] {
  const easy = [percent, fraction, speed, average];
  const hard = [percent, multiply, divide, root, interest, fraction, speed];
  const out: DartQuestion[] = [];
  while (out.length < count) {
    const q = pick(out.length < 4 ? easy : hard)();
    if (!out.some((o) => o.prompt === q.prompt)) out.push(q);
  }
  return out;
}

// Ten more harder questions for a long run, none repeating what came before.
export function dartMore(seen: DartQuestion[], count = 10): DartQuestion[] {
  const hard = [percent, multiply, divide, root, interest, fraction, speed, average];
  const prompts = new Set(seen.map((q) => q.prompt));
  const out: DartQuestion[] = [];
  let tries = 0;
  while (out.length < count) {
    tries++;
    const q = pick(hard)();
    if (!prompts.has(q.prompt) || tries > 200) {
      prompts.add(q.prompt);
      out.push(q);
    }
  }
  return out;
}

// The aim moves in clean steps: about 1/200 of the line, rounded to a
// friendly number (1000 → 5, 150 → 1, 40 → 0.2), so a throw reads 578, not
// 577.3, and the − / + buttons can still reach the bull's-eye.
export function dartStep(lineMax: number) {
  const raw = lineMax / 200;
  const s = [0.1, 0.2, 0.5, 1, 2, 5, 10, 20, 50, 100].find((x) => x >= raw) ?? 100;
  return lineMax >= 100 ? Math.max(1, s) : s; // whole-number lines show whole steps
}
export function snapAim(f: number, lineMax: number) {
  const s = dartStep(lineMax);
  return Math.min(1, Math.max(0, (Math.round((f * lineMax) / s) * s) / lineMax));
}

// The practice bot: a decent guesser that's sometimes way off.
export function botGuess(q: DartQuestion) {
  const u1 = Math.max(Math.random(), 1e-4), u2 = Math.random();
  const z = Math.sqrt(-2 * Math.log(u1)) * Math.cos(2 * Math.PI * u2);
  const spread = Math.random() < 0.15 ? 0.15 : 0.055;
  return Math.min(Math.max(q.answer + z * spread * q.lineMax, 0), q.lineMax);
}
