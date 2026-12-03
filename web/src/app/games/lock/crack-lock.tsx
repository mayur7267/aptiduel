"use client";

import { useEffect, useRef, useState } from "react";
import { Burst, ClayBall, Confetti, GameTopBar, SUN, buzz, clay, records } from "@/components/game-fx";
import { GameIcon } from "@/components/game-icons";
import { ClayButton, RivalChip, RunClock, RunIntro, RunOver, RunToast, TikoSays, tikoRival } from "@/components/run-kit";
import { clueLine, fits, lockSize, makeLock, ruledOut, type LockPuzzle } from "@/lib/games/lock";

// Crack the Lock: a 3-minute run of code locks. Roll the dials to the code
// the clues point to and tap UNLOCK. A wrong try costs 5 seconds, then the
// clues show which ones your code breaks. Locks go from 3 digits to 4 and
// the clues get sneakier. One hint per run; Tiko posts a score to beat.
// Same game as the iOS app.

const RUN = 180;
const PENALTY = 5;
const HINTS = 2;
const GOLD = "#ffc23d";
const nowMs = () => Date.now();
type Phase = "intro" | "playing" | "cleared" | "over";

function Shackle({ open }: { open: boolean }) {
  return (
    <svg viewBox="0 0 150 90" width={150} height={90} className="relative z-0 -mb-4 block overflow-visible" aria-hidden="true">
      <defs>
        <linearGradient id="lock-steel" x1="0" x2="1"><stop offset="0" stopColor="#f4f6fb" /><stop offset="0.5" stopColor="#b3bccd" /><stop offset="1" stopColor="#8a93a8" /></linearGradient>
      </defs>
      <g style={{ transition: "transform 0.45s cubic-bezier(0.34,1.56,0.64,1)", transformOrigin: "139px 90px", transform: open ? "translateY(-26px) rotate(-12deg)" : "none" }}>
        <path d="M11 90 V64 A64 64 0 0 1 139 64 V90" fill="none" stroke="#5d6578" strokeWidth="22" strokeLinecap="round" transform="translate(0 4)" />
        <path d="M11 90 V64 A64 64 0 0 1 139 64 V90" fill="none" stroke="url(#lock-steel)" strokeWidth="22" strokeLinecap="round" />
        <path d="M7 70 V62 A66 66 0 0 1 40 12" fill="none" stroke="#fff" strokeOpacity="0.55" strokeWidth="4.5" strokeLinecap="round" />
      </g>
    </svg>
  );
}

export function CrackLock() {
  const [phase, setPhase] = useState<Phase>("intro");
  const [level, setLevel] = useState(0);
  const [puzzle, setPuzzle] = useState<LockPuzzle | null>(null);
  const [dials, setDials] = useState<number[]>([0, 1, 2]);
  const [fixed, setFixed] = useState<number[]>([]);
  const [tried, setTried] = useState(false);
  const [open, setOpen] = useState(false);
  const [runStart, setRunStart] = useState(0);
  const [now, setNow] = useState(0);
  const [hints, setHints] = useState(HINTS);
  const [crossed, setCrossed] = useState<number[]>([]); // the notepad (clue digits)
  const [cleared, setCleared] = useState(0);
  const [newBest, setNewBest] = useState(false);
  const [confetti, setConfetti] = useState(0);
  const [best, setBest] = useState<number | null>(null);
  const [tiko, setTiko] = useState(3);
  const [tikoLine, setTikoLine] = useState("");
  const [toast, setToast] = useState<string | null>(null);
  const [nudge, setNudge] = useState<string | null>(null);
  const [shakeKey, setShakeKey] = useState(0);
  const [minus, setMinus] = useState(false);
  const upcoming = useRef<LockPuzzle | null>(null);
  const lastWarn = useRef(-1);
  const swipe = useRef<{ i: number; y: number; top: number } | null>(null);

  function fresh(p: LockPuzzle) {
    setDials(p.keys.slice(0, p.digits));
    setFixed([]);
    setTried(false);
    setOpen(false);
    setNudge(null);
    setCrossed([]);
  }
  function prefetch(l: number) {
    setTimeout(() => (upcoming.current = makeLock(l)), 60);
  }
  function setUp() {
    // Development only: ?level=5 starts at the 4-digit locks.
    const first = process.env.NODE_ENV === "development" ? Number(new URLSearchParams(location.search).get("level")) || 0 : 0;
    setLevel(first);
    const p = makeLock(first);
    setPuzzle(p);
    fresh(p);
    setBest(records.best("lockRun"));
    const t = tikoRival.target("lockRun", 2);
    setTiko(t);
    setTikoLine(`I cracked ${t} locks. Bet you can't 😎`);
    prefetch(first + 1);
  }
  useEffect(() => {
    const id = requestAnimationFrame(setUp);
    return () => cancelAnimationFrame(id);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    const id = setInterval(() => setNow(nowMs()), 200);
    return () => clearInterval(id);
  }, []);

  // Development only: lets the automated playthrough read the answer.
  useEffect(() => {
    if (process.env.NODE_ENV === "development") (window as Window & { __lockCode?: number[] }).__lockCode = puzzle?.code;
  }, [puzzle]);

  const left = phase === "intro" ? RUN : phase === "over" ? 0 : Math.max(0, RUN - (now - runStart) / 1000);

  function endRun(total = cleared) {
    const better = records.submit("lockRun", total) && total > 0;
    setNewBest(better);
    setBest(records.best("lockRun"));
    setTikoLine(tikoRival.line(total, tiko, ["The lock's laughing too 🔒😂", "Have you tried 1234? Kidding 😂"]));
    if (total > tiko) { setConfetti((k) => k + 1); buzz([20, 40, 20, 40, 90]); } else buzz([60, 40, 60]);
    setPhase("over");
  }

  useEffect(() => {
    if (phase !== "playing") return;
    const whole = Math.ceil(left);
    if (whole <= 10 && whole > 0 && whole !== lastWarn.current) { lastWarn.current = whole; buzz(8); }
    if (left <= 0) {
      const t = setTimeout(() => endRun(), 0);
      return () => clearTimeout(t);
    }
  });

  if (!puzzle) return <main className="min-h-dvh" />;

  // The clue digit `by` places after `d` on a dial, wrapping round.
  const step = (d: number, by: number) => {
    const k = puzzle.keys, at = Math.max(0, k.indexOf(d));
    return k[(((at + by) % k.length) + k.length) % k.length];
  };

  function roll(i: number, by: number) {
    if (phase !== "playing" || fixed.includes(i)) return;
    // The dials turn through the clue digits only.
    setDials((d) => d.map((v, j) => (j === i ? step(v, by) : v)));
    setNudge(null);
    buzz(6);
  }

  function unlock() {
    if (!puzzle || phase !== "playing") return;
    if (new Set(dials).size < dials.length) {
      setNudge("No digit repeats in this lock");
      buzz([15, 40, 15]);
      return;
    }
    if (dials.every((d, i) => d === puzzle.code[i])) {
      setOpen(true);
      const total = cleared + 1;
      setCleared(total);
      if (total === tiko + 1) { setToast("You passed Tiko! 😤"); setTimeout(() => setToast(null), 1800); }
      setConfetti((k) => k + 1);
      buzz([25, 30, 40]);
      setPhase("cleared");
      setTimeout(() => {
        if (RUN - (nowMs() - runStart) / 1000 <= 0) return endRun(total);
        const l = level + 1;
        const p = upcoming.current ?? makeLock(l);
        upcoming.current = null;
        setLevel(l);
        setPuzzle(p);
        fresh(p);
        setPhase("playing");
        prefetch(l + 1);
      }, 1000);
    } else {
      buzz([60, 40, 60]);
      setRunStart((r) => r - PENALTY * 1000);
      setTried(true);
      setMinus(true);
      setShakeKey((k) => k + 1);
      setTimeout(() => setMinus(false), 1000);
    }
  }

  function hint() {
    if (!puzzle || phase !== "playing" || hints === 0) return;
    const idx = [...Array(puzzle.digits).keys()];
    const i = idx.find((j) => !fixed.includes(j) && dials[j] !== puzzle.code[j]) ?? idx.find((j) => !fixed.includes(j));
    if (i === undefined) return;
    setDials((d) => d.map((v, j) => (j === i ? puzzle.code[i] : v)));
    setFixed((f) => [...f, i]);
    setHints((h) => h - 1);
    buzz(15);
  }

  function start() {
    if (!puzzle) return;
    fresh(puzzle);
    setRunStart(nowMs());
    setNow(nowMs());
    lastWarn.current = -1;
    buzz(30);
    setPhase("playing");
  }

  function restart() {
    setCleared(0); setHints(HINTS); setNewBest(false); setToast(null);
    upcoming.current = null;
    setPhase("intro");
    setUp();
  }

  const dialW = puzzle.digits === 3 ? 64 : 56;
  const keys = puzzle.keys;

  return (
    <main className="relative flex min-h-dvh flex-col items-center overflow-hidden px-4 pt-5 pb-5">
      <div className="flex w-full max-w-md flex-1 flex-col gap-3">
        <GameTopBar
          title="Crack the Lock"
          right={
            <span className="relative">
              <RunClock left={left} live={phase === "playing"} />
              {minus && <span className="game-rise absolute top-5 right-0 font-mono text-[13px] font-black text-red">−5s</span>}
            </span>
          }
        />
        <div className="flex items-center gap-2">
          <span className="rounded-lg px-2 py-1 font-mono text-xs font-black text-ink" style={clay(GOLD, 3)}>LOCK {level + 1}</span>
          <span className="flex flex-col font-mono leading-tight">
            <span className="text-[10px] tracking-wider text-faint">OPENED</span>
            <span className="text-[13px] font-black">{cleared}</span>
          </span>
          <RivalChip tiko={tiko} you={cleared} />
          <button
            onClick={hint}
            disabled={hints === 0 || phase !== "playing"}
            className="clay clay-press ml-auto flex h-[34px] items-center gap-1.5 rounded-xl px-3 text-[13px] font-bold whitespace-nowrap disabled:opacity-60"
            style={{ ...clay("#1d2333", 4), color: hints ? SUN : "#8089a0" }}
          >
            💡 {hints ? "Hint" : "No hints"}
          </button>
        </div>

        {/* The lock */}
        <div key={`${level}-${shakeKey}`} className={`flex flex-col items-center ${shakeKey ? "game-shake" : "game-pop-in"}`}>
          <Shackle open={open} />
          <div className="clay relative z-10 flex flex-col items-center gap-2 rounded-[30px] px-[18px] py-4" style={clay(GOLD, 9)}>
            <div className="flex gap-2.5">
              {dials.map((d, i) => {
                const locked = fixed.includes(i);
                return (
                  <div
                    key={i}
                    role="spinbutton"
                    aria-label={`Dial ${i + 1}`}
                    aria-valuenow={d}
                    aria-valuemin={keys[0]}
                    aria-valuemax={keys[keys.length - 1]}
                    tabIndex={0}
                    onKeyDown={(e) => {
                      if (e.key === "ArrowUp") { e.preventDefault(); roll(i, 1); }
                      if (e.key === "ArrowDown") { e.preventDefault(); roll(i, -1); }
                    }}
                    onPointerDown={(e) => {
                      const r = (e.currentTarget as HTMLElement).getBoundingClientRect();
                      swipe.current = { i, y: e.clientY, top: r.top };
                    }}
                    onPointerUp={(e) => {
                      const s = swipe.current;
                      swipe.current = null;
                      if (!s || s.i !== i) return;
                      const dy = e.clientY - s.y;
                      if (Math.abs(dy) < 8) roll(i, e.clientY - s.top < 58 ? -1 : 1); // tap the number you want
                      else roll(i, dy < 0 ? Math.max(1, Math.floor(-dy / 26)) : -Math.max(1, Math.floor(dy / 26)));
                    }}
                    className="relative flex h-[116px] cursor-pointer touch-none flex-col items-center justify-center gap-0.5 rounded-[14px] select-none"
                    style={{
                      width: dialW,
                      background: "linear-gradient(180deg, #07090f, #2a3142 25%, #394154 50%, #2a3142 75%, #07090f)",
                      border: `${locked ? 3 : 2}px solid ${locked ? GOLD : "#6b4a0e"}`,
                      boxShadow: "0 2px 4px rgb(0 0 0 / 0.4)",
                    }}
                  >
                    <span className="absolute top-1 right-2.5 left-2.5 h-[5px] rounded-full bg-white/20" />
                    <span className="font-mono text-base font-bold text-faint/70">{step(d, -1)}</span>
                    <span key={d} className="game-pop-in font-display text-[40px] leading-[46px] font-black" style={{ color: locked ? GOLD : "#f2f4f8" }}>{d}</span>
                    <span className="font-mono text-base font-bold text-faint/70">{step(d, 1)}</span>
                  </div>
                );
              })}
            </div>
            <div className="font-mono text-[11px] font-black" style={{ color: nudge ? "#ff6b7a" : "#6b4a0e" }}>{nudge ?? "Only numbers from the clues · no repeats"}</div>
          </div>
        </div>

        {/* The notepad: tap a digit to cross it out once a clue rules it out. */}
        <div className="flex justify-between gap-1" aria-label="Notepad: tap a digit to cross it out">
          {keys.map((n) => {
            const out = crossed.includes(n);
            return (
              <button
                key={n}
                onClick={() => { setCrossed((c) => (c.includes(n) ? c.filter((x) => x !== n) : [...c, n])); buzz(4); }}
                aria-pressed={out}
                aria-label={`${n}${out ? ", crossed out" : ""}`}
                className="clay-press relative grid h-9 flex-1 place-items-center rounded-[10px] font-mono text-base font-black"
                style={{ ...clay(out ? "#151a26" : "#2a3142", 3), color: out ? "#4a5266" : "#f2f4f8" }}
              >
                {n}
                {out && <span className="pointer-events-none absolute inset-x-1.5 top-1/2 h-[2.5px] -rotate-12 rounded-full bg-red/80" />}
              </button>
            );
          })}
        </div>

        {/* Tiko's first step on the early locks, until those digits are crossed out. */}
        {level <= 1 && phase === "playing" && (() => {
          const out = ruledOut(puzzle);
          if (out.length === 0 || out.every((n) => crossed.includes(n))) return null;
          return <TikoSays text={`Start here: ${out.join(", ")} aren't in the code. Cross them out ✂️`} mood="point" size={44} />;
        })()}

        {/* Clues */}
        <div className="flex gap-3 px-1 text-[12px] font-semibold text-muted">
          <span className="flex items-center gap-1"><ClayBall color="#c8f135" size={10} floor={false} /> right digit, right place</span>
          <span className="flex items-center gap-1"><ClayBall color={SUN} size={10} floor={false} /> right digit, wrong place</span>
        </div>
        <div key={`c${level}`} className="game-pop-in flex flex-col gap-2">
          {puzzle.clues.map((c, k) => {
            const ok = fits(c, dials);
            return (
              <div key={k} className="flex items-center gap-2.5 rounded-2xl px-3 py-2.5" style={clay("#151a26", 4)}>
                <div className="flex gap-1">
                  {c.guess.map((g, j) => (
                    <span key={j} className="grid h-[34px] w-7 place-items-center rounded-lg font-display text-lg font-black text-ink" style={clay("#f4f1ff", 3)}>{g}</span>
                  ))}
                </div>
                <div className="flex min-w-0 flex-1 flex-col gap-1">
                  <span className="text-[13px] font-semibold">{clueLine(c)}</span>
                  <span className="flex gap-1">
                    {Array.from({ length: c.right }, (_, j) => <ClayBall key={`r${j}`} color="#c8f135" size={11} floor={false} />)}
                    {Array.from({ length: c.moved }, (_, j) => <ClayBall key={`m${j}`} color={SUN} size={11} floor={false} />)}
                    {c.right + c.moved === 0 && <ClayBall color="#3a4256" size={11} floor={false} />}
                  </span>
                </div>
                {tried && (
                  <span className="game-pop-in grid size-[22px] shrink-0 place-items-center rounded-full text-[11px] font-black text-ink" style={{ background: ok ? "#c8f135" : "#ff6b7a" }}>
                    {ok ? "✓" : "✕"}
                  </span>
                )}
              </div>
            );
          })}
        </div>

        <div className="mt-auto pt-2">
          <ClayButton onClick={unlock} disabled={phase !== "playing"}>{open ? "OPEN! 🔓" : "UNLOCK 🔑"}</ClayButton>
        </div>
      </div>

      <div className="pointer-events-none absolute top-1/3 left-1/2 z-30">
        <Confetti burst={confetti} count={50} />
      </div>
      {toast && <RunToast text={toast} />}

      {phase === "cleared" && (
        <div className="pointer-events-none absolute inset-0 z-30 flex flex-col items-center justify-center gap-3">
          <Burst text="CRACKED!" size={150} fill="#c8f135" />
          <div className="game-pop-in rounded-full bg-ink/85 px-3 py-1.5 font-display text-base font-black">Next: {lockSize(level + 1)} digits</div>
        </div>
      )}

      {phase === "intro" && (
        <RunIntro
          title="Crack the Lock"
          icon={<GameIcon game="lock" size={96} color="#ff8a4c" />}
          rules={[
            ["⏱", "3 minutes. Open as many locks as you can."],
            ["🔢", "Each clue checks a guess. Green dot: right number, right place. Yellow: right number, wrong place."],
            ["✍️", "Tap a number under the lock to cross it out once a clue rules it out."],
            ["🚫", "The code only uses numbers shown in the clues, never twice. Locks grow from 3 digits to 4."],
            ["⏳", "A wrong try costs 5 seconds."],
            ["💡", "2 hints for the whole run."],
          ]}
          tikoLine={tikoLine}
          best={best !== null ? `Your best run: ${best} lock${best === 1 ? "" : "s"}` : null}
          ready
          onStart={start}
        />
      )}
      {phase === "over" && (
        <RunOver
          score={cleared}
          tiko={tiko}
          tikoLine={tikoLine}
          stats={[["Locks opened", String(cleared), GOLD], ["Tiko", String(tiko), "#a594ff"]]}
          newBest={newBest}
          best={best !== null ? `Best run: ${best} lock${best === 1 ? "" : "s"}` : null}
          onAgain={restart}
        />
      )}
    </main>
  );
}
