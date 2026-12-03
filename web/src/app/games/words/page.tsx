import type { Metadata } from "next";
import { DailyPuzzleGate } from "@/components/daily-puzzle";
import { WordSlice } from "./word-slice";

export const metadata: Metadata = { title: "Word Slice", robots: { index: false } };

// ?daily=1 opens it as today's Daily Puzzle (seeded, one try).
export default function WordSlicePage() {
  return (
    <DailyPuzzleGate game="words">
      <WordSlice />
    </DailyPuzzleGate>
  );
}
