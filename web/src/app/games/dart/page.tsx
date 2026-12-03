import type { Metadata } from "next";
import { DailyPuzzleGate } from "@/components/daily-puzzle";
import { DartRange } from "./dart-range";

export const metadata: Metadata = { title: "Dart Range", robots: { index: false } };

// ?daily=1 opens it as today's Daily Puzzle (seeded, one try).
export default function DartRangePage() {
  return (
    <DailyPuzzleGate game="dart">
      <DartRange />
    </DailyPuzzleGate>
  );
}
