import type { Metadata } from "next";
import { DailyPuzzleGate } from "@/components/daily-puzzle";
import { CodeRunner } from "./code-runner";

export const metadata: Metadata = { title: "Code Runner", robots: { index: false } };

// ?daily=1 opens it as today's Daily Puzzle (seeded, one try).
export default function CodeRunnerPage() {
  return (
    <DailyPuzzleGate game="code">
      <CodeRunner />
    </DailyPuzzleGate>
  );
}
