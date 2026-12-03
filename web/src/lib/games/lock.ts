// Crack the Lock: find the code from clues like "682: one number is
// correct and well placed". No digit repeats. Same rules as the iOS app
// (GamesFeature/Logic/LockPuzzle.swift).
//
// The code only uses numbers shown in the clues, and the dials and the
// notepad offer only those (puzzle.keys), so nothing hides in the other
// digits. Every lock has exactly one answer among codes made from them.
//
// Locks stay at 3 digits for the first eight, then 4. The first two use
// only plain clues ("nothing is correct", "one is correct and well /
// wrongly placed") and always start from a "nothing is correct" one, which
// rules out three digits at once. Locks 3-4 still start from it; 5-6 lead
// with two plain clues and add mixed ones ("one well placed, one wrongly
// placed"); from lock 7 mixed clues lead.
import { rand } from "./rng";

export type LockClue = { guess: number[]; right: number; moved: number };
export type LockPuzzle = { digits: number; clues: LockClue[]; code: number[]; keys: number[] };

export const lockSize = (level: number) => (level < 8 ? 3 : 4);

// The digits the clues show, smallest first.
const keysOf = (clues: LockClue[]) => [...new Set(clues.flatMap((c) => c.guess))].sort((a, b) => a - b);

// Codes made only from those digits that fit every clue.
const answers = (all: number[][], clues: LockClue[]) => {
  const keys = new Set(keysOf(clues));
  return all.filter((x) => x.every((d) => keys.has(d)) && clues.every((c) => fits(c, x)));
};

export function score(code: number[], guess: number[]) {
  let right = 0, moved = 0;
  guess.forEach((g, i) => {
    if (code[i] === g) right++;
    else if (code.includes(g)) moved++;
  });
  return { right, moved };
}

export const fits = (c: LockClue, code: number[]) => {
  const s = score(code, c.guess);
  return s.right === c.right && s.moved === c.moved;
};

const WORD = ["No", "One", "Two", "Three", "Four"];
export function clueLine(c: LockClue) {
  const { right: r, moved: m } = c;
  if (r === 0 && m === 0) return "Nothing is correct";
  if (m === 0) return `${WORD[r]} number${r > 1 ? "s are" : " is"} correct and well placed`;
  if (r === 0) return `${WORD[m]} number${m > 1 ? "s are" : " is"} correct but wrongly placed`;
  return `${WORD[r + m]} numbers are correct: ${WORD[r].toLowerCase()} well placed, ${WORD[m].toLowerCase()} wrongly placed`;
}

// Every code with distinct digits.
const cache = new Map<number, number[][]>();
function codes(len: number) {
  const hit = cache.get(len);
  if (hit) return hit;
  const out: number[][] = [];
  const build = (cur: number[]) => {
    if (cur.length === len) { out.push(cur); return; }
    for (let d = 0; d <= 9; d++) if (!cur.includes(d)) build([...cur, d]);
  };
  build([]);
  cache.set(len, out);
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

export function makeLock(level: number): LockPuzzle {
  const len = lockSize(level);
  const all = codes(len);
  const easy = level <= 1;
  const maxClues = len === 3 ? 4 : 5;
  for (;;) {
    const code = shuffle([...Array(10).keys()]).slice(0, len);
    const pool = shuffle(all)
      .slice(0, 400)
      .map((guess) => ({ guess, ...score(code, guess) }))
      .filter((c) => c.right + c.moved < len); // never give the code away
    const nothing = pool.filter((c) => c.right + c.moved === 0);
    const onePlaced = pool.filter((c) => c.right === 1 && c.moved === 0);
    const oneMoved = pool.filter((c) => c.right === 0 && c.moved === 1);
    const plain = (c: LockClue) => c.right + c.moved <= 1;
    const mixed = pool.filter((c) => !plain(c));
    if (level <= 3 && nothing.length === 0) continue; // easy locks start from "nothing is correct"
    const order =
      easy ? [nothing[0], ...onePlaced, ...oneMoved]
      : level <= 3 ? [nothing[0], ...onePlaced, ...oneMoved, ...mixed]
      : level <= 5 ? [...onePlaced.slice(0, 1), ...oneMoved.slice(0, 1), ...mixed]
      : [...mixed, ...onePlaced.slice(0, 2), ...nothing.slice(0, 1)];
    let cand = all;
    let clues: LockClue[] = [];
    for (const c of order) {
      if (cand.length <= 1) break;
      const kept = cand.filter((x) => fits(c, x));
      if (kept.length < cand.length) { clues.push(c); cand = kept; }
    }
    if (cand.length !== 1) continue;
    // Every digit of the code shows up in a clue.
    if (!code.every((d) => clues.some((c) => c.guess.includes(d)))) continue;
    // Drop clues the others already imply among the clue digits (but keep
    // the "nothing is correct" clue an easy lock starts from).
    for (const c of [...clues]) {
      if (level <= 3 && c === nothing[0]) continue;
      const rest = clues.filter((x) => x !== c);
      const shown = new Set(keysOf(rest));
      if (code.every((d) => shown.has(d)) && answers(all, rest).length === 1) clues = rest;
    }
    if (clues.length > maxClues || clues.length < 3) continue;
    return { digits: len, clues: shuffle(clues), code, keys: keysOf(clues) };
  }
}

// Digits a "nothing is correct" clue rules out, for Tiko's first tip.
export const ruledOut = (p: LockPuzzle) => p.clues.find((c) => c.right + c.moved === 0)?.guess ?? [];
