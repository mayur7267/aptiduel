import type { Metadata } from "next";
import { GamesHub } from "./games-hub";

export const metadata: Metadata = { title: "Games", description: "Quick brain games: Dart Range and Seat Them." };

export default function GamesPage() {
  return <GamesHub />;
}
