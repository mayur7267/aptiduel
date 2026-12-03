// The games' dice. Normally Math.random; the Daily Puzzle seeds it with
// the day, so everyone gets the same puzzles in the same order (the iOS
// app does the same with GamesFeature/Shared/DailySeed.swift).
import type { PuzzleGame } from "@/lib/api";

let gen: (() => number) | null = null;
let daily: PuzzleGame | null = null;

export function rand(): number {
  return gen ? gen() : Math.random();
}

// mulberry32: small, fast and the same on every device.
function mulberry32(seed: number) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

// Start a run: seeded for today's puzzle, or plain random.
export function seedRun(seed: number | null, game: PuzzleGame | null = null) {
  gen = seed === null ? null : mulberry32(seed * 2654435761);
  daily = seed === null ? null : game;
}

// The puzzle being played as today's Daily Puzzle, if any.
export function dailyPuzzleGame(): PuzzleGame | null {
  return daily;
}

const GAMES: PuzzleGame[] = ["dart", "code", "words", "seat", "lock"];
// Days since 1 Jan 2026 in India time: the same seed and game as the
// server's _puzzle_game (0032_daily_subjects.sql).
export function todaySeed(now = Date.now()): number {
  const ist = new Date(now + 5.5 * 3600_000);
  return Math.floor((Date.UTC(ist.getUTCFullYear(), ist.getUTCMonth(), ist.getUTCDate()) - Date.UTC(2026, 0, 1)) / 86_400_000);
}
export function todayGame(now = Date.now()): PuzzleGame {
  return GAMES[((todaySeed(now) % 5) + 5) % 5];
}
