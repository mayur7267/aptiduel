import type { Metadata } from "next";
import { SeatThem } from "./seat-them";

export const metadata: Metadata = { title: "Seat Them", robots: { index: false } };

export default function SeatThemPage() {
  return <SeatThem />;
}
