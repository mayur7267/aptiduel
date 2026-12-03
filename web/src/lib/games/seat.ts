// Seat Them: people around a round table, all facing the centre, and
// clues that fix exactly one arrangement (up to turning the table).
// Same rules as the iOS app (GamesFeature/Logic/SeatPuzzle.swift).
//
// Seats are numbered clockwise as seen from above. Facing the centre, a
// person's right hand points anticlockwise: the person immediately to
// your right sits one seat back (seat - 1).
//
// Puzzles get harder with `level`: the clue pool loses "between" and
// "next to", and leans on "second / third to the right", "opposite" and
// "not next to". Every puzzle is trimmed to the fewest clues that still
// give one answer.
import { rand } from "./rng";

type Pair = "rightOf" | "leftOf" | "secondRightOf" | "secondLeftOf" | "thirdRightOf" | "thirdLeftOf" | "opposite" | "nextTo" | "notNextTo";
export type Clue = { kind: Pair; a: number; b: number } | { kind: "between"; a: number; b: number; c: number };

export type SeatPuzzle = { names: string[]; clues: Clue[]; solution: number[] }; // solution[seat] = person

export const NAMES = ["Aarav", "Bela", "Chirag", "Diya", "Esha", "Farhan", "Gauri", "Hari", "Ishaan", "Jaya"];

const people = (c: Clue) => (c.kind === "between" ? [c.a, c.b, c.c] : [c.a, c.b]);

function holds(c: Clue, seat: (p: number) => number, n: number): boolean {
  const d = (x: number, y: number) => (((seat(x) - seat(y)) % n) + n) % n; // clockwise steps from y to x
  const adj = (x: number, y: number) => d(x, y) === 1 || d(x, y) === n - 1;
  switch (c.kind) {
    case "rightOf": return d(c.a, c.b) === n - 1;
    case "leftOf": return d(c.a, c.b) === 1;
    case "secondRightOf": return d(c.a, c.b) === n - 2;
    case "secondLeftOf": return d(c.a, c.b) === 2;
    case "thirdRightOf": return d(c.a, c.b) === n - 3;
    case "thirdLeftOf": return d(c.a, c.b) === 3;
    case "opposite": return d(c.a, c.b) === n / 2;
    case "nextTo": return adj(c.a, c.b);
    case "notNextTo": return !adj(c.a, c.b);
    case "between": return adj(c.a, c.b) && adj(c.a, c.c);
  }
}

// null until everyone it mentions is seated. seatOf[person] = seat.
export function check(c: Clue, seatOf: (number | null)[], n: number): boolean | null {
  if (people(c).some((p) => seatOf[p] === null)) return null;
  return holds(c, (p) => seatOf[p] as number, n);
}

export function clueText(c: Clue, names: string[]) {
  const [a, b] = [names[c.a], names[c.b]];
  switch (c.kind) {
    case "rightOf": return `${a} sits immediately to the right of ${b}.`;
    case "leftOf": return `${a} sits immediately to the left of ${b}.`;
    case "secondRightOf": return `${a} is second to the right of ${b}.`;
    case "secondLeftOf": return `${a} is second to the left of ${b}.`;
    case "thirdRightOf": return `${a} is third to the right of ${b}.`;
    case "thirdLeftOf": return `${a} is third to the left of ${b}.`;
    case "opposite": return `${a} sits opposite ${b}.`;
    case "nextTo": return `${a} sits next to ${b}.`;
    case "notNextTo": return `${a} does not sit next to ${b}.`;
    case "between": return `${a} sits between ${b} and ${names[c.c]}.`;
  }
}

// Every seating with person 0 in seat 0, as seat numbers per person,
// flattened (n bytes each): 9! = 362,880 seatings for 10 people. Cached.
const cache = new Map<number, Uint8Array>();
function arrangements(n: number): Uint8Array {
  const hit = cache.get(n);
  if (hit) return hit;
  let total = 1;
  for (let k = 2; k < n; k++) total *= k;
  const out = new Uint8Array(total * n);
  const seats = Array.from({ length: n - 1 }, (_, i) => i + 1);
  let at = 0;
  const permute = (k: number) => {
    if (k === seats.length) {
      out[at++] = 0;
      for (const s of seats) out[at++] = s;
      return;
    }
    for (let i = k; i < seats.length; i++) {
      [seats[k], seats[i]] = [seats[i], seats[k]];
      permute(k + 1);
      [seats[k], seats[i]] = [seats[i], seats[k]];
    }
  };
  permute(0);
  cache.set(n, out);
  return out;
}

const shuffle = <T,>(xs: T[]) => {
  const a = [...xs];
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(rand() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
};
const plain = (c: Clue) => c.kind === "rightOf" || c.kind === "leftOf" || c.kind === "nextTo" || c.kind === "between";

// Every true fact about the arrangement, ordered for the level.
function pool(pos: number[], arrangement: number[], n: number, level: number): Clue[] {
  let facts: Clue[] = [];
  for (let a = 0; a < n; a++) {
    for (let b = 0; b < n; b++) {
      if (a === b) continue;
      const d = (((pos[a] - pos[b]) % n) + n) % n;
      const adj = d === 1 || d === n - 1;
      if (d === n - 1) facts.push({ kind: "rightOf", a, b });
      if (d === 1) facts.push({ kind: "leftOf", a, b });
      if (n > 4 && d === n - 2) facts.push({ kind: "secondRightOf", a, b });
      if (n > 4 && d === 2) facts.push({ kind: "secondLeftOf", a, b });
      if (n >= 7 && d === n - 3) facts.push({ kind: "thirdRightOf", a, b });
      if (n >= 7 && d === 3) facts.push({ kind: "thirdLeftOf", a, b });
      if (n % 2 === 0 && d === n / 2 && a < b) facts.push({ kind: "opposite", a, b });
      if (adj && a < b) facts.push({ kind: "nextTo", a, b });
      if (!adj && a < b) facts.push({ kind: "notNextTo", a, b });
    }
    const l = arrangement[(pos[a] + 1) % n], r = arrangement[(pos[a] + n - 1) % n];
    if (l !== r) facts.push({ kind: "between", a, b: Math.min(l, r), c: Math.max(l, r) });
  }
  facts = shuffle(facts);
  const tier = level <= 1 ? 0 : level <= 3 ? 1 : 2;
  if (tier >= 1) facts = facts.filter((c) => c.kind !== "between");
  if (tier === 2) facts = facts.filter((c) => c.kind !== "nextTo");
  const easy = facts.filter(plain);
  const twisty = facts.filter((c) => !plain(c) && c.kind !== "notNextTo");
  const nots = facts.filter((c) => c.kind === "notNextTo");
  if (tier === 0) return [...easy, ...twisty, ...nots];
  if (tier === 1) return [...shuffle([...easy, ...twisty]), ...nots];
  return [...twisty, ...nots, ...easy];
}

// Seatings (person 0 in seat 0) that satisfy every clue, up to 2.
function count(all: Uint8Array, n: number, clues: Clue[]) {
  let found = 0;
  for (let base = 0; base < all.length && found < 2; base += n) {
    if (clues.every((c) => holds(c, (p) => all[base + p], n))) found++;
  }
  return found;
}

// A fresh puzzle with exactly one answer.
export function makePuzzle(n: number, level: number): SeatPuzzle {
  const names = NAMES.slice(0, n);
  const all = arrangements(n);
  const total = all.length / n;
  for (;;) {
    const arrangement = shuffle([...Array(n).keys()]);
    const pos = Array(n).fill(0);
    arrangement.forEach((person, seat) => (pos[person] = seat));
    // Keep each clue that rules out some seatings, until one is left.
    let cand = Int32Array.from({ length: total }, (_, i) => i);
    let clues: Clue[] = [];
    for (const c of pool(pos, arrangement, n, level)) {
      if (cand.length <= 1) break;
      const kept = cand.filter((i) => holds(c, (p) => all[i * n + p], n));
      if (kept.length < cand.length) { clues.push(c); cand = kept; }
    }
    if (cand.length !== 1) continue;
    // Drop clues the others already imply.
    for (const c of [...clues].reverse()) {
      const rest = clues.filter((x) => x !== c);
      if (count(all, n, rest) === 1) clues = rest;
    }
    return { names, clues: shuffle(clues), solution: arrangement };
  }
}

export const solved = (p: SeatPuzzle, seatOf: (number | null)[]) =>
  seatOf.every((s) => s !== null) && p.clues.every((c) => check(c, seatOf, p.names.length) === true);
