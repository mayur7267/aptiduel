"use client";

import Link from "next/link";
import { useEffect, useRef, useState, type ReactNode } from "react";
import { Tiko, type TikoMood } from "@/components/tiko";
import { SUN, clay, records } from "@/components/game-fx";
import { DailyRunResult } from "@/components/daily-puzzle";
import { dailyPuzzleGame } from "@/lib/games/rng";

// Tiko is the rival in every game. In the timed runs Tiko posts a
// score near your best; beat it and Tiko sulks, miss it and Tiko teases.
// Same as the iOS app (GamesFeature/Shared/RunKit.swift).

const pick = <T,>(xs: T[]) => xs[Math.floor(Math.random() * xs.length)];

export const tikoRival = {
  // About your best (or `start` on a first run), so there's always a race.
  target(key: string, start: number) {
    return Math.max(2, (records.best(key) ?? start) + Math.floor(Math.random() * 3) - 1);
  },
  line(you: number, tiko: number, extra: string[] = []) {
    if (you > tiko)
      return pick(["Hmph. Beginner's luck 😤", "Okay okay, you're good. Rematch?", "Fine. You win this one. I'm not crying, you are 😭", "I let you win. Obviously. 🙄"]);
    if (you === tiko) return pick(["A tie?! Next time I'm winning 😤", "Same score. Rematch to settle it?"]);
    return pick([
      "Is that all? I did that with one eye closed 😴",
      "Too slow! My snack break was longer than that 🍪",
      "Tiko 1, Human 0. Want a rematch? 😏",
      "I'd say good game… but I won 😂",
      "Don't worry, I'll go easy on you next time. Maybe 😜",
      "You blinked. I won. 👀",
      ...extra,
    ]);
  },
};

// Tiko with a speech bubble.
export function TikoSays({ text, mood = "giggle", size = 76 }: { text: string; mood?: TikoMood; size?: number }) {
  return (
    <div className="flex items-center gap-1.5">
      <Tiko mood={mood} size={size} interactive={false} />
      <div className="relative rounded-[18px] px-3.5 py-2.5 text-sm font-bold text-ink" style={clay("#f4f1ff", 4)}>
        <span className="absolute top-1/2 -left-2 size-0 -translate-y-1/2 border-y-[7px] border-r-[10px] border-y-transparent border-r-[#f4f1ff]" />
        {text}
      </div>
    </div>
  );
}

// "TIKO 4": Tiko's score to beat, shown during a run.
export function RivalChip({ tiko, you }: { tiko: number; you: number }) {
  const ahead = you > tiko;
  return (
    <span className="flex items-center gap-1 rounded-[10px] py-0.5 pr-2 pl-0.5 font-mono text-[11px] font-black text-ink" style={{ ...clay(ahead ? "#3a4256" : "#a594ff", 3), opacity: ahead ? 0.75 : 1 }} aria-label={`Tiko's score to beat: ${tiko}`}>
      <Tiko mood={ahead ? "sad" : "giggle"} size={22} still interactive={false} />
      TIKO {tiko}
    </span>
  );
}

export function ClayButton({ children, onClick, color = "#c8f135", text = "#0b0e17", disabled, className = "h-[58px] w-full text-lg" }: { children: ReactNode; onClick?: () => void; color?: string; text?: string; disabled?: boolean; className?: string }) {
  return (
    <button onClick={onClick} disabled={disabled} className={`clay clay-gloss clay-press relative rounded-[18px] font-display font-black disabled:opacity-60 ${className}`} style={{ ...clay(color), color: text }}>
      {children}
    </button>
  );
}

// The card before a timed run: rules, Tiko's score, START.
export function RunIntro({ title, icon, rules, tikoLine, best, ready, onStart }: { title: string; icon: ReactNode; rules: [string, string][]; tikoLine: string; best: string | null; ready: boolean; onStart: () => void }) {
  const daily = dailyPuzzleGame() !== null;
  return (
    <div className="absolute inset-0 z-40 grid place-items-center overflow-y-auto bg-ink/92 p-6">
      <div className="game-pop-in flex w-full max-w-sm flex-col items-center gap-3.5">
        {daily && (
          <div className="game-slam rounded-lg px-3 py-1.5 font-mono text-[12px] font-black tracking-wider text-ink" style={{ ...clay("#6cc7ff", 3), ["--tilt" as string]: "-3deg" }}>
            DAILY PUZZLE · SAME FOR ALL · ONE TRY
          </div>
        )}
        <div style={{ transform: "rotate(-6deg)" }}>{icon}</div>
        <div className="font-display text-3xl font-black">{title}</div>
        <div className="flex w-full flex-col gap-2.5 rounded-[20px] p-4" style={clay("#151a26", 5)}>
          {rules.map(([i, t]) => (
            <div key={t} className="flex items-center gap-3 text-sm font-semibold">
              <span className="w-6 shrink-0 text-center text-lg font-bold">{i}</span>
              {t}
            </div>
          ))}
        </div>
        <TikoSays text={tikoLine} mood="point" size={62} />
        {best && <div className="text-[13px] font-semibold text-muted">{best}</div>}
        <ClayButton onClick={onStart} disabled={!ready}>{ready ? "START ▶" : "Getting ready…"}</ClayButton>
      </div>
    </div>
  );
}

// The card when the clock runs out: how you did against Tiko.
export function RunOver({ score, tiko, tikoLine, stats, newBest, best, onAgain }: { score: number; tiko: number; tikoLine: string; stats: [string, string, string][]; newBest: boolean; best: string | null; onAgain: () => void }) {
  const won = score > tiko;
  // Today's Daily Puzzle: one try, so the end card is the day's board.
  const daily = dailyPuzzleGame() !== null;
  return (
    <div className="absolute inset-0 z-40 grid place-items-center overflow-y-auto bg-ink/92 p-6">
      <div className="flex w-full max-w-sm flex-col items-center gap-3.5">
        <div className="game-slam rounded-[18px] px-5 py-2.5 font-display text-4xl font-black text-ink" style={{ ...clay("#ff8a4c", 6), ["--tilt" as string]: "-6deg" }}>
          TIME&apos;S UP!
        </div>
        <div className="font-display text-2xl font-black" style={{ color: won ? "#c8f135" : "#f2f4f8" }}>
          {won ? "You beat Tiko!" : score === tiko ? "Tie with Tiko!" : "Tiko wins!"}
        </div>
        <TikoSays text={tikoLine} mood={won ? "sad" : score === tiko ? "confused" : "giggle"} size={84} />
        <div className="grid w-full gap-3" style={{ gridTemplateColumns: `repeat(${stats.length}, 1fr)` }}>
          {stats.map(([l, v, c]) => (
            <div key={l} className="rounded-2xl py-3 text-center" style={clay("#151a26", 4)}>
              <div className="text-xs font-semibold text-muted">{l}</div>
              <div className="font-mono text-[26px] font-black" style={{ color: c }}>{v}</div>
            </div>
          ))}
        </div>
        {newBest ? (
          <div className="game-slam rounded-lg px-3 py-1.5 font-mono text-[13px] font-black text-ink" style={{ ...clay(SUN, 3), ["--tilt" as string]: "-4deg" }}>NEW BEST RUN</div>
        ) : best ? (
          <div className="text-[13px] font-semibold text-muted">{best}</div>
        ) : null}
        {daily ? (
          <>
            <DailyRunResult score={score} />
            <Link href="/daily" className="clay clay-press clay-gloss grid h-14 w-full place-items-center rounded-[18px] font-display text-lg font-black text-ink hover:text-ink" style={clay("#c8f135")}>
              Back to Daily set
            </Link>
          </>
        ) : (
          <>
            <ClayButton onClick={onAgain} className="h-14 w-full text-lg">Play again</ClayButton>
            <Link href="/games" className="clay clay-press grid h-12 w-full place-items-center rounded-[18px] font-bold text-text hover:text-text" style={clay("#1d2333", 5)}>Done</Link>
          </>
        )}
      </div>
    </div>
  );
}

// A banner that drops in mid-run, like "You passed Tiko!".
export function RunToast({ text }: { text: string }) {
  return (
    <div className="game-pop-in pointer-events-none absolute top-24 left-1/2 z-30 flex -translate-x-1/2 items-center gap-2 rounded-[20px] py-1 pr-3.5 pl-1.5 font-display text-[15px] font-black whitespace-nowrap text-ink" style={clay("#c8f135", 4)}>
      <Tiko mood="sad" size={34} still interactive={false} />
      {text}
    </div>
  );
}

// The run clock, red and pulsing in the last 10 seconds.
export function RunClock({ left, live }: { left: number; live: boolean }) {
  const s = Math.ceil(left);
  return (
    <span className={`font-mono text-base font-black ${left <= 10 && live ? "game-pulse text-red" : "text-lime"}`}>
      {Math.floor(s / 60)}:{String(s % 60).padStart(2, "0")}
    </span>
  );
}

// How long a run lasts. In development `?secs=n` shortens it for testing.
export function runSeconds(normal: number) {
  if (process.env.NODE_ENV === "development" && typeof window !== "undefined") {
    const v = Number(new URLSearchParams(window.location.search).get("secs"));
    if (v > 0) return v;
  }
  return normal;
}

// One clock for a whole game. It ticks only while `live` (a question is
// open) and calls `onEnd` when it reaches zero. The setter takes penalties.
export function useRunClock(total: number, live: boolean, onEnd: () => void) {
  const [left, setLeft] = useState(total);
  const endRef = useRef(onEnd);
  useEffect(() => {
    endRef.current = onEnd;
  });
  useEffect(() => {
    if (!live) return;
    let last = performance.now();
    const id = setInterval(() => {
      const now = performance.now();
      const dt = (now - last) / 1000;
      last = now;
      setLeft((l) => Math.max(0, l - dt));
    }, 100);
    return () => clearInterval(id);
  }, [live]);
  useEffect(() => {
    if (live && left <= 0) endRef.current();
  }, [live, left]);
  return [left, setLeft] as const;
}
