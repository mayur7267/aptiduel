import type { Metadata } from "next";
import { DailyPuzzleGate } from "@/components/daily-puzzle";
import { CrackLock } from "./crack-lock";

export const metadata: Metadata = { title: "Crack the Lock", robots: { index: false } };

// ?daily=1 opens it as today's Daily Puzzle (seeded, one try).
export default function CrackLockPage() {
  return (
    <DailyPuzzleGate game="lock">
      <CrackLock />
    </DailyPuzzleGate>
  );
}
