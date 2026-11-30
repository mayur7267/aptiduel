"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { Tiko } from "@/components/tiko";
import { INK, clay, records } from "@/components/game-fx";
import { GameIcon, type GameId } from "@/components/game-icons";

// The Games tab: quick brain games beside the duels. Each card shows the
// game, what it trains and your best in this browser.
const GAMES: { id: GameId; href: string; title: string; pitch: string; color: string; tags: string[]; record: string; unit: string }[] = [
  { id: "dart", href: "/games/dart", title: "Dart Range", pitch: "Estimate fast and throw. Closer darts score more.", color: "#c8f135", tags: ["APTITUDE", "5-MIN RUN"], record: "dart", unit: "PTS" },
  { id: "code", href: "/games/code", title: "Code Runner", pitch: "Tiko runs the code. Pick the gem with the right value. Watch out for gate puzzles!", color: "#5ce1e6", tags: ["CODING", "5-MIN RUN"], record: "code", unit: "PTS" },
  { id: "word", href: "/games/words", title: "Word Slice", pitch: "Swipe through the words that add nothing. Keep the sentence clean.", color: "#ff8ad1", tags: ["ENGLISH", "3-MIN RUN"], record: "words", unit: "PTS" },
  { id: "seat", href: "/games/seat", title: "Seat Them", pitch: "Seat 4 to 10 friends as the clues get trickier.", color: "#a594ff", tags: ["REASONING", "2-MIN RUN"], record: "seatRun", unit: "TABLE" },
  { id: "lock", href: "/games/lock", title: "Crack the Lock", pitch: "Read the clues, roll the dials, open the lock.", color: "#ff8a4c", tags: ["LOGIC", "3-MIN RUN"], record: "lockRun", unit: "LOCK" },
];
const SOON = [
  ["⚔️", "Duel a friend in Dart Range", "Same 10 throws, higher score wins"],
  ["📅", "Daily Seat Them", "One puzzle for everyone, fastest time on top"],
  ["🏆", "Weekly game leaderboard", "Your college against the rest"],
];

export function GamesHub() {
  const [best, setBest] = useState<Record<string, number | null>>({});
  useEffect(() => {
    const id = requestAnimationFrame(() => setBest(Object.fromEntries(GAMES.map((g) => [g.record, records.best(g.record)]))));
    return () => cancelAnimationFrame(id);
  }, []);
  const line = (g: (typeof GAMES)[number]) => {
    const b = best[g.record];
    if (g.unit === "PTS") return b ? `BEST ${b} PTS` : "NO SCORE YET";
    return b ? `BEST RUN ${b} ${g.unit}${b === 1 ? "" : "S"}` : "NO RUN YET";
  };

  return (
    <main className="mx-auto flex w-full max-w-2xl flex-col gap-5 px-4 pt-8 pb-10">
      <header className="flex items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-3xl font-black">Games</h1>
          <p className="mt-1 text-sm text-muted">Quick brain games. Beat Tiko, then beat your best.</p>
        </div>
        <Tiko mood="wave" size={64} />
      </header>

      <div className="grid gap-4 md:grid-cols-2">
        {GAMES.map((g, i) => (
          <Link
            key={g.href}
            href={g.href}
            className="clay-press group flex flex-col gap-4 rounded-3xl p-4 text-text hover:text-text"
            style={{ ...clay("#151a26", 5), outline: `1.5px solid ${g.color}59`, outlineOffset: -1.5 }}
          >
            <div className="flex items-start gap-3.5">
              <span className="transition-transform group-hover:scale-105">
                <GameIcon game={g.id} color={g.color} tilt={i % 2 ? 5 : -6} />
              </span>
              <span className="flex flex-col gap-1.5">
                <span className="font-display text-[21px] font-black">{g.title}</span>
                <span className="text-[13.5px] text-muted">{g.pitch}</span>
                <span className="flex gap-1.5">
                  {g.tags.map((t) => (
                    <span key={t} className="rounded-md border-[1.5px] px-1.5 py-0.5 font-mono text-[10px] font-black" style={{ color: g.color, borderColor: `${g.color}99` }}>
                      {t}
                    </span>
                  ))}
                </span>
              </span>
            </div>
            <div className="flex items-center justify-between">
              <span className="font-mono text-xs font-bold text-faint">{line(g)}</span>
              <span className="clay clay-gloss relative rounded-xl px-4 py-2 font-display text-sm font-black" style={{ ...clay(g.color, 4), color: INK }}>PLAY ▶</span>
            </div>
          </Link>
        ))}
      </div>

      <section className="flex flex-col gap-3 rounded-[20px] border border-line bg-surface/60 p-4">
        <h2 className="font-mono text-xs tracking-[0.16em] text-faint">COMING NEXT</h2>
        {SOON.map(([icon, title, sub]) => (
          <div key={title} className="flex items-center gap-3">
            <span className="grid size-10 place-items-center rounded-full bg-raised text-xl">{icon}</span>
            <span>
              <span className="block text-sm font-bold">{title}</span>
              <span className="block text-xs text-muted">{sub}</span>
            </span>
          </div>
        ))}
      </section>
    </main>
  );
}
