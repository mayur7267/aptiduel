"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState, useSyncExternalStore, type ReactNode } from "react";
import { api, type PuzzleGame, type PuzzleInfo } from "@/lib/api";
import { dailyPuzzleGame, seedRun } from "@/lib/games/rng";
import { Tiko } from "@/components/tiko";
import { clay, SUN } from "@/components/game-fx";
import { ErrorNote, Spinner } from "@/components/ui";

export const PUZZLE_NAME: Record<PuzzleGame, string> = {
  dart: "Dart Range",
  code: "Code Runner",
  words: "Word Slice",
  seat: "Seat Them",
  lock: "Crack the Lock",
};

// A game opened as today's Daily Puzzle (/games/<game>?daily=1): the dice
// are seeded with the day so everyone gets the same puzzles, there's one
// try, and the end of the run posts your score to the day's board. Opened
// any other way, the game is the usual practice run.
const noChanges = () => () => {};
const dailyParam = () => new URLSearchParams(window.location.search).get("daily") === "1";

export function DailyPuzzleGate({ game, children }: { game: PuzzleGame; children: ReactNode }) {
  const router = useRouter();
  // Read in the browser (the page itself stays static).
  const daily = useSyncExternalStore(noChanges, dailyParam, () => false);
  const [info, setInfo] = useState<PuzzleInfo | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    if (!daily) {
      seedRun(null);
      return;
    }
    let active = true;
    api
      .dailyPuzzle()
      .then((p) => {
        if (!active) return;
        if (p.game !== game) return router.replace(`/games/${p.game}?daily=1`);
        setInfo(p);
        if (!p.done) {
          seedRun(p.seed, game);
          setReady(true);
        }
      })
      .catch((e: Error) => active && setError(e.message));
    return () => {
      active = false;
      seedRun(null);
    };
  }, [daily, game, router]);

  if (!daily) return <>{children}</>;
  if (error) return <ErrorNote message={error} />;
  if (info?.done) return <PuzzleDone info={info} />;
  if (!ready) return <Spinner label="Opening today's puzzle" />;
  return <>{children}</>;
}

// Already played today: your score and the day's board.
function PuzzleDone({ info }: { info: PuzzleInfo }) {
  return (
    <div className="grid min-h-dvh place-items-center bg-ink p-6">
      <div className="game-pop-in flex w-full max-w-sm flex-col items-center gap-4">
        <Tiko mood="happy" size={84} />
        <div className="text-center">
          <div className="font-mono text-[11px] font-bold tracking-[0.14em] text-sky">TODAY&apos;S PUZZLE · {PUZZLE_NAME[info.game].toUpperCase()}</div>
          <div className="mt-1 font-display text-2xl font-black">You played this one.</div>
          <div className="mt-1 text-sm text-muted">One try a day. A new puzzle at midnight.</div>
        </div>
        <PuzzleBoard info={info} />
        <Link href="/daily" className="clay clay-press grid h-12 w-full place-items-center rounded-[18px] font-bold text-text hover:text-text" style={clay("#1d2333", 5)}>
          Back to Daily set
        </Link>
      </div>
    </div>
  );
}

// On the run's end card: post the score once, then show where it placed.
export function DailyRunResult({ score }: { score: number }) {
  const game = dailyPuzzleGame();
  const [info, setInfo] = useState<PuzzleInfo | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    if (!game) return;
    let active = true;
    api.submitPuzzle(game, score).then((p) => active && setInfo(p), (e: Error) => active && setError(e.message));
    return () => {
      active = false;
    };
  }, [game, score]);
  if (!game) return null;
  if (error) return <div className="text-sm text-red">{error}</div>;
  if (!info) return <div className="text-sm font-semibold text-muted">Posting your score…</div>;
  return <PuzzleBoard info={info} />;
}

export function PuzzleBoard({ info }: { info: PuzzleInfo }) {
  return (
    <div className="flex w-full flex-col gap-2 rounded-[20px] p-4" style={clay("#151a26", 5)}>
      <div className="flex items-baseline justify-between">
        <span className="font-mono text-[11px] font-bold tracking-wider text-muted">TODAY&apos;S BOARD</span>
        {info.rank && (
          <span className="font-mono text-sm font-black text-lime">
            #{info.rank} <span className="text-muted">of {info.players}</span>
          </span>
        )}
      </div>
      <ol className="flex flex-col gap-1">
        {info.top.slice(0, 5).map((r, i) => (
          <li
            key={i}
            className={`flex items-center gap-2.5 rounded-xl px-2.5 py-1.5 text-sm ${r.is_me ? "bg-lime text-ink" : "bg-ink/60"}`}
            style={r.is_me ? undefined : undefined}
          >
            <span className="w-5 font-mono text-xs font-black" style={{ color: r.is_me ? undefined : i === 0 ? SUN : undefined }}>
              {i + 1}
            </span>
            <span className="flex-1 truncate font-semibold">{r.is_me ? "You" : r.name}</span>
            <span className="font-mono font-black">{r.score}</span>
          </li>
        ))}
      </ol>
    </div>
  );
}
