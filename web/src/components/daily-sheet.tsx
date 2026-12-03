"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { api, type DailyResult, type DailySubject, type DailyToday, type PuzzleGame } from "@/lib/api";
import { SUBJECT_LABEL, type Subject } from "@/lib/subjects";
import { GameIcon, type GameId } from "@/components/game-icons";
import { Calendar, Check, ChevronRight, Trophy } from "@/components/icons";
import { PUZZLE_NAME } from "@/components/daily-puzzle";

// Today's sheet: every Daily on one OMR-style answer sheet. Each subject
// is a row of five bubbles that fill in once you've played it (right ones
// in the subject's colour, wrong ones crossed), with your rank; the Daily
// Puzzle is the sixth row. "Your Daily" (the subject you play most) is
// first and biggest, so playing is still one tap. Fill all five rows for
// a clean sweep.

export const DAILY_LOOK: Record<Subject, { glyph: string; hex: string; badge: string; text: string; row: string; fill: string; pop: string }> = {
  aptitude: {
    glyph: "Σ",
    hex: "#c8f135",
    badge: "bg-lime text-ink",
    text: "text-lime",
    row: "border-[#3d4a14] bg-[linear-gradient(120deg,#222a10_0%,#151a26_75%)] [--pop:#3b4a12]",
    fill: "border-lime bg-lime text-ink",
    pop: "[--pop:#5f7710]",
  },
  coding: {
    glyph: "</>",
    hex: "#a594ff",
    badge: "bg-violet text-ink",
    text: "text-violet",
    row: "border-violet-strong bg-[linear-gradient(120deg,#241f45_0%,#151a26_75%)] [--pop:#2c2660]",
    fill: "border-violet bg-violet text-ink",
    pop: "[--pop:#4b3fa6]",
  },
  english: {
    glyph: "Aa",
    hex: "#ff8a4c",
    badge: "bg-orange text-ink",
    text: "text-orange",
    row: "border-[#5a3420] bg-[linear-gradient(120deg,#2a1c12_0%,#151a26_75%)] [--pop:#4a2612]",
    fill: "border-orange bg-orange text-ink",
    pop: "[--pop:#9c4a1f]",
  },
  gk: {
    glyph: "?",
    hex: "#6cc7ff",
    badge: "bg-sky text-ink",
    text: "text-sky",
    row: "border-sky-strong bg-[linear-gradient(120deg,#10222c_0%,#151a26_75%)] [--pop:#0b2a3a]",
    fill: "border-sky bg-sky text-ink",
    pop: "[--pop:#1f5f80]",
  },
};

const GAME_ICON: Record<PuzzleGame, { id: GameId; color: string }> = {
  dart: { id: "dart", color: "#c8f135" },
  code: { id: "code", color: "#5ce1e6" },
  words: { id: "word", color: "#ff8ad1" },
  seat: { id: "seat", color: "#a594ff" },
  lock: { id: "lock", color: "#ff8a4c" },
};

const ORDER: Subject[] = ["aptitude", "coding", "english", "gk"];

// Open a subject's Daily: your result if you've played it, else the run.
export function useOpenDaily() {
  const router = useRouter();
  const [busy, setBusy] = useState<Subject | "puzzle" | null>(null);
  const [error, setError] = useState<string | null>(null);
  async function open(subject: Subject, row?: DailySubject) {
    if (row?.done && row.duel_id) return router.push(`/duel/${row.duel_id}/result`);
    setBusy(subject);
    setError(null);
    try {
      const { duel_id } = await api.dailyIn(subject);
      router.push(`/duel/${duel_id}`);
    } catch (e) {
      setError((e as Error).message);
      setBusy(null);
    }
  }
  function puzzle(game: PuzzleGame) {
    setBusy("puzzle");
    router.push(`/games/${game}?daily=1`);
  }
  return { open, puzzle, busy, error };
}

export function filledCount(t: DailyToday) {
  return t.subjects.filter((s) => s.done).length + (t.puzzle.done ? 1 : 0);
}

export function TodaySheet({
  today,
  resetsIn,
  big = false,
  week,
  onCalendar,
}: {
  today: DailyToday;
  resetsIn: string;
  big?: boolean;
  week?: { days: boolean[]; todayIdx: number };
  onCalendar?: () => void;
}) {
  const { open, puzzle, busy, error } = useOpenDaily();
  const rows = [...ORDER]
    .sort((a, b) => (a === today.main ? -1 : b === today.main ? 1 : 0))
    .map((s) => today.subjects.find((x) => x.subject === s)!)
    .filter(Boolean);
  const filled = filledCount(today);

  return (
    <section
      data-tour="daily"
      aria-labelledby="sheet-title"
      style={{ animationDelay: "140ms" }}
      className="sticker relative isolate flex flex-col gap-3 overflow-hidden rounded-[22px] border-2 border-line-strong bg-[repeating-linear-gradient(0deg,transparent_0_31px,rgb(255_255_255/0.025)_31px_32px),linear-gradient(160deg,#1a2030_0%,#131824_80%)] p-[18px] [--pop:#0b0e17] motion-safe:animate-rise sm:p-[22px]"
    >
      {/* The sheet's red margin rule, like exam paper. */}
      <span aria-hidden="true" className="absolute inset-y-0 left-[13px] w-px bg-red/25 sm:left-[15px]" />
      <div className="flex items-start justify-between gap-3">
        <div className="flex min-w-0 flex-col gap-1">
          <h2 id="sheet-title" className="font-display text-[20px] leading-tight font-bold sm:text-[22px]">
            {filled === 5 ? "Clean sweep!" : "Daily set"}
          </h2>
          <p className="text-[13px] text-muted">
            {big ? "Pick a subject · 5 questions, same for everyone · " : "Pick a subject · "}
            <span className="font-mono">new in {resetsIn}</span>
          </p>
        </div>
        <div className="flex items-center gap-2">
          {onCalendar && (
            <button onClick={onCalendar} aria-label="Daily calendar" className="flex size-10 items-center justify-center rounded-xl border border-line bg-ink/50 text-muted hover:text-text">
              <Calendar size={18} strokeWidth={2.2} />
            </button>
          )}
          <SheetMeter today={today} />
        </div>
      </div>

      {error && <p className="text-sm text-red">{error}</p>}

      {!big ? (
        // Home: a compact grid, so the card stays the size of the old Daily one.
        <div className="flex flex-col gap-2">
          <ol className="grid grid-cols-2 gap-2">
            {rows.map((row, i) => (
              <li key={row.subject} className="motion-safe:animate-rise" style={{ animationDelay: `${200 + i * 50}ms` }}>
                <SubjectTile row={row} main={row.subject === today.main} busy={busy === row.subject} onOpen={() => open(row.subject, row)} />
              </li>
            ))}
          </ol>
          <PuzzleSlim p={today.puzzle} busy={busy === "puzzle"} onOpen={() => puzzle(today.puzzle.game)} />
        </div>
      ) : (
      <ol className="flex flex-col gap-2">
        {rows.map((row, i) => (
          <li key={row.subject} className="motion-safe:animate-rise" style={{ animationDelay: `${200 + i * 60}ms` }}>
            <SubjectRow row={row} main={row.subject === today.main} big={big || row.subject === today.main} busy={busy === row.subject} onOpen={() => open(row.subject, row)} />
          </li>
        ))}
        <li className="motion-safe:animate-rise" style={{ animationDelay: `${200 + rows.length * 60}ms` }}>
          <PuzzleRow p={today.puzzle} big={big} busy={busy === "puzzle"} onOpen={() => puzzle(today.puzzle.game)} />
        </li>
      </ol>
      )}

      {filled === 5 && (
        <span
          aria-hidden="true"
          style={{ ["--tilt" as string]: "-14deg" }}
          className="pointer-events-none absolute top-16 right-6 rotate-[-14deg] rounded-lg border-[3px] border-lime px-2.5 py-1 font-display text-lg font-black tracking-wide text-lime opacity-90 motion-safe:animate-stamp"
        >
          CLEAN SWEEP
        </span>
      )}

      {week && big && <WeekRow days={week.days} todayIdx={week.todayIdx} />}
    </section>
  );
}

// Home's tile for a subject: its name, then Play, or how you did.
function SubjectTile({ row, main, busy, onOpen }: { row: DailySubject; main: boolean; busy: boolean; onOpen: () => void }) {
  const look = DAILY_LOOK[row.subject];
  return (
    <button
      onClick={onOpen}
      disabled={busy}
      aria-label={`${SUBJECT_LABEL[row.subject]} Daily${main ? ", your pick" : ""}`}
      className={`pressable group flex w-full min-w-0 flex-col gap-2 rounded-2xl border-2 px-3 py-2.5 text-left disabled:opacity-70 ${look.row}`}
    >
      <span className="flex items-center gap-2">
        <span className={`grid size-7 shrink-0 place-items-center rounded-lg font-mono font-black ${look.badge} ${row.subject === "coding" ? "text-[9px]" : "text-[12px]"}`}>
          {look.glyph}
        </span>
        <span className="truncate font-display text-[14px] font-bold">{SUBJECT_LABEL[row.subject]}</span>
        {main && <span aria-hidden="true" className={`ml-auto rounded px-1 font-mono text-[8px] font-black tracking-wider ${look.badge}`}>YOU</span>}
      </span>
      {row.done ? (
        <span className="flex items-center justify-between gap-1">
          <Bubbles grid={row.grid} subject={row.subject} size={12} />
          <span className={`font-mono text-[11px] font-black ${look.text}`}>#{row.rank}</span>
        </span>
      ) : (
        <span className="flex items-center justify-between text-[12px] font-semibold text-muted group-hover:text-text">
          {busy ? "Opening…" : row.started ? "Continue" : "Play"}
          <ChevronRight size={14} strokeWidth={2.6} />
        </span>
      )}
    </button>
  );
}

// Home's slim puzzle row.
function PuzzleSlim({ p, busy, onOpen }: { p: DailyToday["puzzle"]; busy: boolean; onOpen: () => void }) {
  return (
    <button
      onClick={onOpen}
      disabled={busy}
      className="pressable flex w-full items-center gap-2.5 rounded-2xl border-2 border-dashed border-[#6b5a22] bg-[#1d1a10] px-3 py-2 text-left [--pop:#4a3e14] disabled:opacity-70"
    >
      <span aria-hidden="true" className="text-[#ffd66b]">★</span>
      <span className="min-w-0 flex-1 truncate text-[13px] font-bold">
        Puzzle · <span className="text-[#ffd66b]">{PUZZLE_NAME[p.game]}</span>
      </span>
      <span className="shrink-0 font-mono text-[11px] font-bold text-muted">
        {busy ? "Opening…" : p.done ? `#${p.rank} · ${p.score}` : "one try"}
      </span>
    </button>
  );
}

// Five arcs round "2/5": one per row, in its colour once filled.
function SheetMeter({ today }: { today: DailyToday }) {
  const parts = [
    ...ORDER.map((s) => ({ on: !!today.subjects.find((x) => x.subject === s)?.done, color: DAILY_LOOK[s].hex })),
    { on: today.puzzle.done, color: "#ffd66b" },
  ];
  const r = 21;
  const c = 2 * Math.PI * r;
  const seg = c / 5;
  const filled = parts.filter((p) => p.on).length;
  return (
    <span className="relative grid size-[54px] shrink-0 place-items-center" aria-label={`${filled} of 5 filled today`}>
      <svg viewBox="0 0 54 54" className="absolute inset-0 -rotate-90">
        {parts.map((p, i) => (
          <circle
            key={i}
            cx="27"
            cy="27"
            r={r}
            fill="none"
            stroke={p.on ? p.color : "rgb(255 255 255 / 0.1)"}
            strokeWidth="6"
            strokeLinecap="round"
            strokeDasharray={`${seg - 5} ${c - seg + 5}`}
            strokeDashoffset={-i * seg}
            className={p.on ? "motion-safe:animate-arc" : ""}
            style={p.on ? { animationDelay: `${300 + i * 90}ms` } : undefined}
          />
        ))}
      </svg>
      <span className="font-mono text-[13px] font-black">
        {filled}
        <span className="text-faint">/5</span>
      </span>
    </span>
  );
}

// The answer bubbles: empty until played, then filled (right) or crossed.
export function Bubbles({ grid, subject, size = 18 }: { grid: boolean[] | null; subject: Subject; size?: number }) {
  const look = DAILY_LOOK[subject];
  return (
    <span className="flex gap-1" aria-label={grid ? `${grid.filter(Boolean).length} of 5 right` : "Not played yet"}>
      {Array.from({ length: 5 }, (_, i) => {
        const v = grid ? grid[i] : undefined;
        return (
          <span
            key={i}
            style={{ width: size, height: size, animationDelay: `${350 + i * 70}ms` }}
            className={`grid place-items-center rounded-full border-2 font-mono text-[9px] font-black ${
              v === true ? `${look.fill} motion-safe:animate-pop` : v === false ? "border-red/70 text-red motion-safe:animate-pop" : "border-white/15 text-faint"
            }`}
          >
            {v === true ? <Check size={size * 0.6} strokeWidth={3.4} /> : v === false ? "✕" : i + 1}
          </span>
        );
      })}
    </span>
  );
}

function SubjectRow({ row, main, big, busy, onOpen }: { row: DailySubject; main: boolean; big: boolean; busy: boolean; onOpen: () => void }) {
  const look = DAILY_LOOK[row.subject];
  const sub = row.done
    ? `#${row.rank} of ${row.players.toLocaleString("en-IN")} today`
    : row.started
      ? "In progress · tap to carry on"
      : row.players > 0
        ? `${row.players.toLocaleString("en-IN")} played today`
        : "Be the first today";
  return (
    <button
      onClick={onOpen}
      disabled={busy}
      className={`pressable group flex w-full items-center gap-3 rounded-2xl border-2 text-left transition-colors disabled:opacity-70 ${look.row} ${
        big ? "px-3.5 py-3" : "px-3 py-2"
      }`}
    >
      <span
        aria-hidden="true"
        className={`sticker grid shrink-0 place-items-center rounded-xl font-mono font-black ${look.badge} ${look.pop} ${
          big ? "size-11 text-[15px]" : "size-9 text-[13px]"
        } ${row.subject === "coding" ? "text-[12px]!" : ""}`}
      >
        {look.glyph}
      </span>
      {/* Three short lines, so nothing is cut off on a phone: the name,
          the five bubbles, then your rank or how many have played. */}
      <span className="flex min-w-0 flex-1 flex-col gap-1">
        <span className="flex min-w-0 items-center gap-1.5">
          <span className={`font-display font-bold ${big ? "text-[16px]" : "text-[14px]"}`}>{SUBJECT_LABEL[row.subject]}</span>
          {main && (
            <span className={`shrink-0 rounded-md bg-ink px-1.5 py-px font-mono text-[9px] font-black tracking-wider ${look.text}`}>YOUR DAILY</span>
          )}
        </span>
        <Bubbles grid={row.done ? row.grid : null} subject={row.subject} size={big ? 18 : 15} />
        <span className={`truncate text-[12px] font-semibold ${row.done ? look.text : "text-muted"}`}>{busy ? "Opening…" : sub}</span>
      </span>
      {row.done ? (
        <ChevronRight size={18} className="shrink-0 text-muted group-hover:text-text" />
      ) : (
        <span className={`shrink-0 rounded-xl bg-text px-3 py-1.5 text-[13px] font-bold text-ink ${big ? "" : "max-sm:px-2.5"}`}>
          {row.started ? "Go" : "Play"}
        </span>
      )}
    </button>
  );
}

function PuzzleRow({ p, big, busy, onOpen }: { p: DailyToday["puzzle"]; big: boolean; busy: boolean; onOpen: () => void }) {
  const icon = GAME_ICON[p.game];
  return (
    <button
      onClick={onOpen}
      disabled={busy}
      className={`pressable group flex w-full items-center gap-3 rounded-2xl border-2 border-dashed border-[#6b5a22] bg-[linear-gradient(120deg,#2a2410_0%,#151a26_75%)] text-left [--pop:#4a3e14] disabled:opacity-70 ${
        big ? "px-3.5 py-3" : "px-3 py-2"
      }`}
    >
      <GameIcon game={icon.id} color={icon.color} size={big ? 44 : 36} tilt={-6} />
      <span className="flex min-w-0 flex-1 flex-col gap-1">
        <span className={`font-display font-bold ${big ? "text-[16px]" : "text-[14px]"}`}>Daily Puzzle</span>
        <span className="self-start rounded-md bg-ink px-1.5 py-px font-mono text-[9px] font-black tracking-wider text-[#ffd66b]">{PUZZLE_NAME[p.game].toUpperCase()}</span>
        <span className={`truncate text-[12px] font-semibold ${p.done ? "text-[#ffd66b]" : "text-muted"}`}>
          {busy ? "Opening…" : p.done ? `#${p.rank} of ${p.players} · ${p.score} pts` : p.players > 0 ? `${p.players} played · one try` : "Same puzzle for all · one try"}
        </span>
      </span>
      {p.done ? (
        <Trophy size={18} className="shrink-0 text-[#ffd66b]" />
      ) : (
        <span className="shrink-0 rounded-xl bg-[#ffd66b] px-3 py-1.5 text-[13px] font-bold text-ink">Play</span>
      )}
    </button>
  );
}

const DAYS = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];

// This week as a row of bubbles: a day is filled when you played any Daily.
function WeekRow({ days, todayIdx }: { days: boolean[]; todayIdx: number }) {
  return (
    <div className="mt-1 flex items-center justify-between gap-2 border-t border-dashed border-line pt-3">
      <span className="font-mono text-[10px] font-bold tracking-[0.12em] text-faint">THIS WEEK</span>
      <ol className="flex gap-1.5" aria-label="Dailies this week">
        {DAYS.map((d, i) => (
          <li
            key={d}
            className={`grid size-6 place-items-center rounded-full border-2 font-mono text-[9px] font-bold ${
              days[i] ? "border-lime bg-lime text-ink" : i === todayIdx ? "border-dashed border-lime text-lime" : "border-white/15 text-faint"
            }`}
          >
            {days[i] ? <Check size={11} strokeWidth={3.2} /> : d[0]}
            <span className="sr-only">{d}{days[i] ? ", played" : ""}</span>
          </li>
        ))}
      </ol>
    </div>
  );
}

// On a Daily's result: how you did next to everyone who played the same
// set, then the rest of today's sheet.
export function DailyInsights({ duelId, grid, subject }: { duelId: string; grid: boolean[]; subject: Subject }) {
  const [r, setR] = useState<DailyResult | null | undefined>(undefined);
  const [today, setToday] = useState<DailyToday | null>(null);
  useEffect(() => {
    let active = true;
    api.dailyResult(duelId).then((x) => active && setR(x), () => active && setR(null));
    api.dailyToday().then((t) => active && setToday(t), () => {});
    return () => {
      active = false;
    };
  }, [duelId]);
  const look = DAILY_LOOK[subject];
  if (!r) return today ? <RestOfSheet today={today} /> : null;

  const others = r.players - 1;
  const rates = r.q_rates ?? [];
  const hardest = rates.length ? rates.indexOf(Math.min(...rates)) : -1;
  return (
    <section aria-label="How everyone did" className="flex flex-col gap-3">
      <div className="sticker flex flex-col gap-4 rounded-[22px] border-2 border-line bg-surface p-5 [--pop:#0b0e17]">
        <div className="flex items-end justify-between gap-3">
          <div className="flex flex-col gap-1">
            <span className={`font-mono text-[11px] font-bold tracking-[0.12em] ${look.text}`}>
              {SUBJECT_LABEL[subject].toUpperCase()} DAILY · {r.players.toLocaleString("en-IN")} PLAYED
            </span>
            {others > 0 && r.beat_pct !== null ? (
              <p className="font-display text-[22px] leading-tight font-bold">
                You beat <CountUp to={r.beat_pct} />% of {others.toLocaleString("en-IN")} {others === 1 ? "player" : "players"}
              </p>
            ) : (
              <p className="font-display text-[22px] leading-tight font-bold">You set today&apos;s score to beat.</p>
            )}
          </div>
          <span className={`sticker shrink-0 rotate-3 rounded-xl px-3 py-2 font-display text-xl font-black ${look.badge} ${look.pop}`}>#{r.rank}</span>
        </div>
        {others > 0 && r.beat_pct !== null && (
          <div className="h-2.5 overflow-hidden rounded-full bg-ink">
            <div
              className="h-full rounded-full motion-safe:animate-xp-fill"
              style={{ width: `${Math.max(3, r.beat_pct)}%`, ["--xp-width" as string]: `${Math.max(3, r.beat_pct)}%`, background: look.hex }}
            />
          </div>
        )}
        {r.college && r.college.players > 1 && (
          <p className="text-sm text-soft">
            <span className="font-bold text-text">#{r.college.rank}</span> of {r.college.players} in {r.college.name}
          </p>
        )}

        {rates.length === 5 && (
          <div className="flex flex-col gap-2">
            <span className="font-mono text-[11px] font-bold tracking-wider text-faint">HOW EVERYONE DID</span>
            <div className="grid grid-cols-5 items-end gap-2" style={{ height: 112 }}>
              {rates.map((rate, i) => (
                <div key={i} className="flex h-full flex-col items-center justify-end gap-1">
                  <span className="font-mono text-[11px] font-bold text-muted">{rate}%</span>
                  <div
                    className="w-full origin-bottom rounded-t-lg motion-safe:animate-grow-up"
                    style={{
                      height: `${Math.max(6, rate * 0.72)}px`,
                      background: i === hardest ? "#ff6b7a" : look.hex,
                      opacity: i === hardest ? 1 : 0.55 + rate / 250,
                      animationDelay: `${i * 80}ms`,
                    }}
                  />
                </div>
              ))}
            </div>
            <div className="grid grid-cols-5 gap-2">
              {rates.map((_, i) => (
                <span key={i} className="flex flex-col items-center gap-0.5">
                  <span className="font-mono text-[10px] font-bold text-faint">Q{i + 1}</span>
                  <span className={`text-sm font-black ${grid[i] ? look.text : "text-red"}`}>{grid[i] ? "✓" : "✕"}</span>
                </span>
              ))}
            </div>
            {hardest >= 0 && rates[hardest] < 60 && (
              <p className="text-[13px] text-muted">
                Q{hardest + 1} was the boss: only {rates[hardest]}% got it{grid[hardest] ? " — and you did." : "."}
              </p>
            )}
          </div>
        )}

        {r.top && r.top.length > 1 && (
          <ol className="flex flex-col gap-1">
            {r.top.map((t, i) => (
              <li key={i} className={`flex items-center gap-2.5 rounded-xl px-3 py-1.5 text-sm ${t.is_me ? `${look.fill} border-0` : "bg-ink/60"}`}>
                <span className="w-5 font-mono text-xs font-black">{i + 1}</span>
                <span className="flex-1 truncate font-semibold">{t.is_me ? "You" : t.name}</span>
                <span className="font-mono text-xs font-bold">{t.correct}/5</span>
              </li>
            ))}
          </ol>
        )}
      </div>
      {today && <RestOfSheet today={today} />}
    </section>
  );
}

// The rest of today's sheet, under a result: the rows still empty.
function RestOfSheet({ today }: { today: DailyToday }) {
  const { open, puzzle, busy, error } = useOpenDaily();
  const left = today.subjects.filter((s) => !s.done);
  const filled = filledCount(today);
  if (filled === 5) {
    return (
      <div className="sticker flex items-center gap-3 rounded-[22px] border-2 border-lime/40 bg-lime-tint p-4 [--pop:#3b4a12]">
        <span className="rotate-[-10deg] rounded-md border-2 border-lime px-2 py-0.5 font-display text-sm font-black text-lime motion-safe:animate-stamp">
          CLEAN SWEEP
        </span>
        <p className="text-sm text-soft">All five done today. See you tomorrow.</p>
      </div>
    );
  }
  return (
    <div className="flex flex-col gap-2 rounded-[22px] border-2 border-dashed border-line p-4">
      <div className="flex items-center justify-between">
        <span className="font-mono text-[11px] font-bold tracking-wider text-faint">DAILY SET · {filled}/5</span>
        <Link href="/daily" className="text-[13px] font-semibold text-muted hover:text-text">
          See it all
        </Link>
      </div>
      {error && <p className="text-sm text-red">{error}</p>}
      <div className="flex flex-wrap gap-2">
        {left.map((s) => {
          const look = DAILY_LOOK[s.subject];
          return (
            <button
              key={s.subject}
              onClick={() => open(s.subject, s)}
              disabled={busy !== null}
              className={`pressable flex h-11 items-center gap-2 rounded-xl border-2 px-3 text-sm font-bold disabled:opacity-70 ${look.row}`}
            >
              <span className={`grid size-6 place-items-center rounded-md font-mono text-[11px] font-black ${look.badge}`}>{look.glyph}</span>
              {busy === s.subject ? "Opening…" : `${SUBJECT_LABEL[s.subject]} Daily`}
            </button>
          );
        })}
        {!today.puzzle.done && (
          <button
            onClick={() => puzzle(today.puzzle.game)}
            disabled={busy !== null}
            className="pressable flex h-11 items-center gap-2 rounded-xl border-2 border-dashed border-[#6b5a22] bg-[#2a2410] px-3 text-sm font-bold [--pop:#4a3e14] disabled:opacity-70"
          >
            <span className="text-[#ffd66b]">★</span>
            {busy === "puzzle" ? "Opening…" : `Puzzle: ${PUZZLE_NAME[today.puzzle.game]}`}
          </button>
        )}
      </div>
    </div>
  );
}

const reducedMotion = () => typeof window !== "undefined" && window.matchMedia("(prefers-reduced-motion: reduce)").matches;

function CountUp({ to }: { to: number }) {
  const [v, setV] = useState(() => (reducedMotion() ? to : 0));
  useEffect(() => {
    if (reducedMotion()) return;
    const start = performance.now();
    let id = 0;
    const tick = (now: number) => {
      const t = Math.min(1, (now - start) / 900);
      setV(Math.round(to * (1 - Math.pow(1 - t, 3))));
      if (t < 1) id = requestAnimationFrame(tick);
    };
    id = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(id);
  }, [to]);
  return <span className="font-mono">{v}</span>;
}
