import type { Metadata } from "next";
import { DailyPuzzleGate } from "@/components/daily-puzzle";
import { SeatThem } from "./seat-them";

export const metadata: Metadata = { title: "Seat Them", robots: { index: false } };

// ?daily=1 opens it as today's Daily Puzzle (seeded, one try).
export default function SeatThemPage() {
  return (
    <DailyPuzzleGate game="seat">
      <SeatThem />
    </DailyPuzzleGate>
  );
}
