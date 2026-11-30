"use client";

import { useEffect, useRef, useState } from "react";
import { Burst, CYAN, ClayBall, Confetti, GameTopBar, INK, PINK, SUN, buzz, clay, mix, records } from "@/components/game-fx";
import { GameIcon } from "@/components/game-icons";
import { RivalChip, RunClock, RunIntro, RunOver, RunToast, tikoRival } from "@/components/run-kit";
import { check, clueText, makePuzzle, solved, type SeatPuzzle } from "@/lib/games/seat";

// Seat Them: a 2-minute run of round-table puzzles. Tables grow from 4
// friends to 10 and the clues get trickier each time. Drag friends (or
// tap one, then a seat) until every clue turns green. Clues check
// themselves live; holding someone seated shows their left and right
// seats, facing the centre. One hint per run, and Tiko's score to beat.
// Same game as the iOS app.

const COLORS = ["#c8f135", "#a594ff", "#ff8a4c", CYAN, PINK, SUN, "#6ea8ff", "#7ef0b5", "#e2b6ff", "#d9b38c"];
const RUN = 120;
const SIZES = [4, 5, 6, 7, 8, 9, 10];
const size = (round: number) => SIZES[Math.min(round, SIZES.length - 1)];
const nowMs = () => Date.now();
const TABLE_H = 330;
const WOOD = "#b9773f";
type Phase = "intro" | "playing" | "cleared" | "over";

export function SeatThem() {
  const [phase, setPhase] = useState<Phase>("intro");
  const [round, setRound] = useState(0);
  const [puzzle, setPuzzle] = useState<SeatPuzzle | null>(null);
  const [seatOf, setSeatOf] = useState<(number | null)[]>([]);
  const [selected, setSelected] = useState<number | null>(null);
  const [drag, setDrag] = useState<{ person: number; x: number; y: number } | null>(null);
  const [hover, setHover] = useState<number | null>(null);
  const [runStart, setRunStart] = useState(0);
  const [now, setNow] = useState(0);
  const [hints, setHints] = useState(1);
  const [cleared, setCleared] = useState(0);
  const [biggest, setBiggest] = useState(0);
  const [newBest, setNewBest] = useState(false);
  const [confetti, setConfetti] = useState(0);
  const [best, setBest] = useState<number | null>(null);
  const [width, setWidth] = useState(360);
  const [tiko, setTiko] = useState(3);
  const [tikoLine, setTikoLine] = useState("");
  const [toast, setToast] = useState<string | null>(null);
  const boardRef = useRef<HTMLDivElement>(null);
  const press = useRef<{ person: number; x: number; y: number; moved: boolean } | null>(null);
  const prevStatus = useRef<(boolean | null)[]>([]);
  const upcoming = useRef<SeatPuzzle | null>(null);
  const lastWarn = useRef(-1);

  // Make puzzles in the browser, a table ahead, so the next one is ready.
  function prefetch(r: number) {
    setTimeout(() => (upcoming.current = makePuzzle(size(r), r)), 50);
  }
  function setUp() {
    // Development only: ?round=6 starts at the 10-friend table, for checking big tables.
    const first = process.env.NODE_ENV === "development" ? Number(new URLSearchParams(location.search).get("round")) || 0 : 0;
    setRound(first);
    const p = makePuzzle(size(first), first);
    setPuzzle(p);
    setSeatOf(Array(p.names.length).fill(null));
    setBest(records.best("seatRun"));
    const t = tikoRival.target("seatRun", 3);
    setTiko(t);
    setTikoLine(`I cleared ${t} tables. Beat that! 😎`);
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
    if (process.env.NODE_ENV === "development") (window as Window & { __seatSolution?: number[] }).__seatSolution = puzzle?.solution;
  }, [puzzle]);

  const ready = puzzle !== null;
  useEffect(() => {
    const el = boardRef.current;
    if (!el) return;
    const ro = new ResizeObserver(() => setWidth(el.clientWidth));
    ro.observe(el);
    return () => ro.disconnect();
  }, [ready, round]);

  const n = puzzle?.names.length ?? size(round);
  const status = puzzle ? puzzle.clues.map((c) => check(c, seatOf, n)) : [];
  const left = phase === "intro" ? RUN : phase === "over" ? 0 : Math.max(0, RUN - (now - runStart) / 1000);

  function endRun(total = cleared) {
    if (phase === "over") return;
    const better = records.submit("seatRun", total);
    setNewBest(better && total > 0);
    setBest(records.best("seatRun"));
    setTikoLine(tikoRival.line(total, tiko, ["Even the chairs were confused 🪑😂", "Seating is hard. For you 😂"]));
    if (total > tiko) { setConfetti((k) => k + 1); buzz([20, 40, 20, 40, 90]); } else buzz([60, 40, 60]);
    setPhase("over");
  }

  // Buzz when a clue turns green or red; tick through the last 10 seconds; end the run.
  useEffect(() => {
    const old = prevStatus.current;
    if (phase === "playing" && old.length === status.length) {
      if (status.some((s, i) => s === false && old[i] !== false)) buzz([15, 40, 15]);
      else if (status.some((s, i) => s === true && old[i] !== true)) buzz(12);
    }
    prevStatus.current = status;
  });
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

  const token = n <= 6 ? 50 : n <= 8 ? 42 : 36;
  const perRow = n <= 6 ? n : Math.ceil(n / 2);
  const trayH = n <= 6 ? 104 : 150;
  const center = { x: width / 2, y: TABLE_H / 2 + 4 };
  const ring = Math.min(width * 0.38, TABLE_H * 0.42);
  const table = ring - token * 0.95;
  const seatPoint = (s: number) => {
    const a = -Math.PI / 2 + (s / n) * 2 * Math.PI;
    return { x: center.x + Math.cos(a) * ring, y: center.y + Math.sin(a) * ring };
  };
  const place = (p: number) => {
    const s = seatOf[p];
    if (s !== null && s !== undefined) {
      const pt = seatPoint(s);
      return { x: pt.x, y: pt.y + 9 };
    }
    const row = Math.floor(p / perRow), col = p % perRow;
    const inRow = Math.min(perRow, n - row * perRow);
    const slot = (width - 40) / perRow;
    const x0 = 20 + (width - 40 - slot * inRow) / 2;
    return { x: x0 + slot * (col + 0.5), y: TABLE_H + (n <= 6 ? trayH / 2 - 4 : 38 + row * 66) };
  };
  const holding = drag?.person ?? selected;
  const holdSeat = holding !== null ? seatOf[holding] : null;
  const sideTag = (s: number) =>
    phase !== "playing" || holdSeat === null || holdSeat === undefined ? null : s === (holdSeat + n - 1) % n ? "R" : s === (holdSeat + 1) % n ? "L" : null;

  function start() {
    if (!puzzle) return;
    setSeatOf(Array(puzzle.names.length).fill(null));
    setRunStart(nowMs());
    setNow(nowMs());
    lastWarn.current = -1;
    buzz(30);
    setPhase("playing");
  }

  function seat(person: number, s: number) {
    const next = [...seatOf];
    const from = next[person];
    const other = next.findIndex((x) => x === s);
    if (other >= 0 && other !== person) next[other] = from; // swap, or back to the tray
    next[person] = s;
    setSeatOf(next);
    setSelected(null);
    buzz(18);
    clearIfSolved(next);
  }

  function clearIfSolved(next: (number | null)[]) {
    if (!puzzle || !solved(puzzle, next)) return;
    const total = cleared + 1;
    setCleared(total);
    setBiggest((b) => Math.max(b, n));
    if (total === tiko + 1) { setToast("You passed Tiko! 😤"); setTimeout(() => setToast(null), 1800); }
    setConfetti((k) => k + 1);
    buzz([25, 30, 40]);
    setPhase("cleared");
    setTimeout(() => {
      if (RUN - (nowMs() - runStart) / 1000 <= 0) return endRun(total);
      const r = round + 1;
      const p = upcoming.current && upcoming.current.names.length === size(r) ? upcoming.current : makePuzzle(size(r), r);
      upcoming.current = null;
      setRound(r);
      setPuzzle(p);
      setSeatOf(Array(p.names.length).fill(null));
      setSelected(null);
      prevStatus.current = [];
      setPhase("playing");
      prefetch(r + 1);
    }, 850);
  }

  function hint() {
    if (!puzzle || phase !== "playing" || hints === 0) return;
    const solSeat = (p: number) => puzzle.solution.indexOf(p);
    const anchor = seatOf.findIndex((s) => s !== null);
    const rot = anchor >= 0 ? ((seatOf[anchor] as number) - solSeat(anchor) + n) % n : 0;
    const want = (p: number) => (solSeat(p) + rot) % n;
    const p = [...Array(n).keys()].find((q) => seatOf[q] !== want(q));
    if (p === undefined) return;
    const next = [...seatOf];
    const other = next.findIndex((x) => x === want(p));
    if (other >= 0) next[other] = null;
    next[p] = want(p);
    setSeatOf(next);
    setSelected(null);
    setHints(0);
    buzz(15);
    clearIfSolved(next);
  }

  function restart() {
    setRound(0); setCleared(0); setBiggest(0); setHints(1); setNewBest(false); setSelected(null); setToast(null);
    upcoming.current = null;
    prevStatus.current = [];
    setPhase("intro");
    setUp();
  }

  // Pointer handling: a short press is a tap, a move is a drag.
  const local = (e: React.PointerEvent) => {
    const r = boardRef.current!.getBoundingClientRect();
    return { x: e.clientX - r.left, y: e.clientY - r.top };
  };
  const nearestSeat = (pt: { x: number; y: number }) => {
    let bestSeat = -1, bd = 1e9;
    for (let s = 0; s < n; s++) {
      const q = seatPoint(s), d = Math.hypot(q.x - pt.x, q.y - pt.y);
      if (d < bd) { bd = d; bestSeat = s; }
    }
    return bd < token + 2 ? bestSeat : null;
  };
  function onDown(e: React.PointerEvent, person: number) {
    if (phase !== "playing") return;
    (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
    const p = local(e);
    press.current = { person, x: p.x, y: p.y, moved: false };
  }
  function onMove(e: React.PointerEvent) {
    const pr = press.current;
    if (!pr) return;
    const p = local(e);
    if (!pr.moved && Math.hypot(p.x - pr.x, p.y - pr.y) < 6) return;
    if (!pr.moved) { pr.moved = true; setSelected(null); buzz(10); }
    setDrag({ person: pr.person, x: p.x, y: p.y - 18 });
    const h = nearestSeat(p);
    if (h !== hover) { setHover(h); if (h !== null) buzz(5); }
  }
  function onUp(e: React.PointerEvent) {
    const pr = press.current;
    press.current = null;
    if (!pr || phase !== "playing") return;
    if (!pr.moved) {
      if (selected !== null && selected !== pr.person && seatOf[pr.person] !== null) seat(selected, seatOf[pr.person] as number);
      else { setSelected(selected === pr.person ? null : pr.person); buzz(8); }
      return;
    }
    const p = local(e);
    const h = nearestSeat(p);
    if (h !== null) seat(pr.person, h);
    else if (p.y > TABLE_H - 10 && seatOf[pr.person] !== null) {
      const next = [...seatOf]; next[pr.person] = null; setSeatOf(next); buzz(8);
    }
    setDrag(null);
    setHover(null);
  }

  const allSeated = seatOf.every((s) => s !== null);

  return (
    <main className="relative flex min-h-dvh flex-col items-center overflow-hidden px-4 pt-5 pb-6">
      <div className="flex w-full max-w-md flex-1 flex-col gap-3">
        <GameTopBar
          title="Seat Them"
          right={<RunClock left={left} live={phase === "playing"} />}
        />
        <div className="flex items-center gap-2">
          <span className="rounded-lg px-2 py-1 font-mono text-xs font-black text-ink" style={clay("#c8f135", 3)}>TABLE {round + 1}</span>
          <span className="flex flex-col font-mono leading-tight">
            <span className="text-[10px] tracking-wider text-faint">{n} FRIENDS</span>
            <span className="text-[11px] font-black">CLEARED {cleared}</span>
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

        {/* Clues */}
        <div key={round} className="game-pop-in overflow-y-auto rounded-[18px] p-3.5" style={{ ...clay("#151a26", 5), maxHeight: n >= 8 ? 230 : 190 }}>
          <ul className="flex flex-col gap-2">
            {puzzle.clues.map((c, i) => {
              const s = status[i];
              return (
                <li key={i} className={`flex items-start gap-2.5 font-semibold ${n >= 8 ? "text-[13px]" : "text-sm"}`}>
                  <span
                    className={`mt-px grid size-5 shrink-0 place-items-center rounded-full text-[11px] font-black text-ink transition-transform ${s === null ? "" : "scale-110"}`}
                    style={{ background: s === true ? "#c8f135" : s === false ? "#ff6b7a" : "transparent", border: `1.5px solid ${s === true ? "#c8f135" : s === false ? "#ff6b7a" : "#3a4256"}` }}
                  >
                    {s === true ? "✓" : s === false ? "✕" : ""}
                  </span>
                  <span className={s === true ? "text-muted" : "text-text"}>
                    {clueText(c, puzzle.names).split(" ").map((w, j) => {
                      const who = puzzle.names.indexOf(w.replace(/[.,]/g, ""));
                      return (
                        <span key={j} style={who >= 0 ? { color: COLORS[who % COLORS.length], fontWeight: 800 } : undefined}>
                          {j ? " " : ""}{w}
                        </span>
                      );
                    })}
                  </span>
                </li>
              );
            })}
          </ul>
        </div>

        {/* Board */}
        <div key={`b${round}`} ref={boardRef} className="game-pop-in relative w-full touch-none select-none" style={{ height: TABLE_H + trayH }}>
          <div className="absolute rounded-full" style={{ left: center.x - table, top: center.y - table + 9, width: table * 2, height: table * 2, background: mix(WOOD, "#000000", 0.4), boxShadow: "0 14px 28px rgb(0 0 0 / 0.45)" }} />
          <div
            className="absolute grid place-items-center rounded-full text-center"
            style={{
              left: center.x - table, top: center.y - table, width: table * 2, height: table * 2,
              background: `radial-gradient(circle at 40% 30%, ${mix(WOOD, "#ffffff", 0.32)}, ${WOOD} 55%, ${mix(WOOD, "#000000", 0.22)})`,
              boxShadow: `inset 0 -8px 16px rgb(0 0 0 / 0.25), inset 0 0 0 ${table * 0.16}px transparent`,
            }}
          >
            <div className="pointer-events-none absolute rounded-full border-2 border-white/20" style={{ inset: table * 0.16 }} />
            <div>
              <div className={n >= 8 ? "text-lg" : "text-[22px]"}>☕️ 🍪</div>
              <div className="font-mono text-[10px] leading-tight font-black" style={{ color: "#f3d9bd" }}>FACING<br />CENTRE</div>
            </div>
          </div>
          {[...Array(n).keys()].map((s) => {
            const p = seatPoint(s);
            const lit = hover === s;
            const tag = sideTag(s);
            const r = (token + 8) / 2;
            return (
              <div key={s}>
                <button
                  aria-label={`Seat ${s + 1}`}
                  onClick={() => selected !== null && phase === "playing" && seat(selected, s)}
                  className={`absolute rounded-full transition-transform ${lit || selected !== null ? "scale-105" : ""}`}
                  style={{
                    left: p.x - r, top: p.y - r, width: r * 2, height: r * 2,
                    border: `${lit ? 3 : 1.5}px solid ${lit ? "#c8f135" : "rgb(255 255 255 / 0.08)"}`,
                    background: `radial-gradient(circle at 50% 35%, rgb(11 14 23 / 0.85), ${lit ? "rgb(200 241 53 / 0.3)" : "#151a26"})`,
                  }}
                />
                {tag && (
                  <div
                    className="game-pop-in absolute grid size-[22px] place-items-center rounded-full font-display text-[11px] font-black text-ink"
                    style={{ left: p.x + (p.x - center.x) * 0.36 - 11, top: p.y + (p.y - center.y) * 0.36 - 11, background: SUN, border: `2px solid ${INK}` }}
                  >
                    {tag}
                  </div>
                )}
              </div>
            );
          })}
          <div
            className="absolute rounded-[20px] border-[1.5px] border-dashed border-line bg-surface"
            style={{ left: 16, right: 16, top: TABLE_H + 6, height: trayH - 12, boxShadow: "inset 0 4px 12px rgb(0 0 0 / 0.45)" }}
            onClick={() => {
              if (selected !== null && seatOf[selected] !== null) {
                const next = [...seatOf]; next[selected] = null; setSeatOf(next); setSelected(null); buzz(8);
              }
            }}
          />
          {allSeated && phase === "playing" && (
            <div className="pointer-events-none absolute right-0 left-0 text-center text-[13px] font-semibold text-muted" style={{ top: TABLE_H + trayH / 2 - 9 }}>
              Everyone&apos;s seated. Fix the red clues.
            </div>
          )}
          {puzzle.names.map((name, p) => {
            const dragging = drag?.person === p;
            const pos = dragging ? { x: drag.x, y: drag.y } : place(p);
            const scale = dragging ? 1.18 : selected === p ? 1.12 : 1;
            const w = token + 16, h = token + 24;
            return (
              <div
                key={name}
                role="button"
                aria-label={name}
                onPointerDown={(e) => onDown(e, p)}
                onPointerMove={onMove}
                onPointerUp={onUp}
                onPointerCancel={() => { press.current = null; setDrag(null); setHover(null); }}
                className="absolute flex cursor-grab flex-col items-center gap-0.5 active:cursor-grabbing"
                style={{
                  left: pos.x - w / 2, top: pos.y - h / 2, width: w,
                  transform: `scale(${scale})`,
                  transition: dragging ? "transform 0.15s" : "left 0.38s cubic-bezier(0.34,1.3,0.64,1), top 0.38s cubic-bezier(0.34,1.3,0.64,1), transform 0.2s",
                  zIndex: dragging ? 10 : selected === p ? 5 : 1,
                }}
              >
                <span className="rounded-full" style={{ boxShadow: selected === p ? "0 0 0 3px #0b0e17, 0 0 0 6px #f2f4f8" : undefined }}>
                  <ClayBall color={COLORS[p % COLORS.length]} size={token}>
                    <span className="font-display font-black" style={{ fontSize: token * 0.4, color: `${INK}d9` }}>{name[0]}</span>
                  </ClayBall>
                </span>
                <div className={`rounded-full bg-ink/75 px-1.5 font-extrabold ${n >= 8 ? "text-[9.5px]" : "text-[11px]"}`}>{name}</div>
              </div>
            );
          })}
        </div>
      </div>

      <div className="pointer-events-none absolute top-1/2 left-1/2 z-30">
        <Confetti burst={confetti} count={50} />
      </div>

      {toast && <RunToast text={toast} />}

      {phase === "cleared" && (
        <div className="pointer-events-none absolute inset-0 z-30 flex flex-col items-center justify-center gap-3">
          <Burst text="TABLE CLEARED!" size={150} fill="#c8f135" />
          <div className="game-pop-in rounded-full bg-ink/85 px-3 py-1.5 font-display text-base font-black">Next: {size(round + 1)} friends</div>
        </div>
      )}

      {phase === "intro" && (
        <RunIntro
          title="Seat Them"
          icon={<GameIcon game="seat" size={96} color="#a594ff" />}
          rules={[
            ["⏱", "2 minutes. Clear as many tables as you can."],
            ["👥", "Starts with 4 friends, grows to 10."],
            ["🧩", "Every table's clues get trickier."],
            ["💡", "Just 1 hint for the whole run."],
            ["↺", "Facing the centre, your right is anticlockwise."],
          ]}
          tikoLine={tikoLine}
          best={best !== null ? `Your best run: ${best} table${best === 1 ? "" : "s"}` : null}
          ready
          onStart={start}
        />
      )}
      {phase === "over" && (
        <RunOver
          score={cleared}
          tiko={tiko}
          tikoLine={tikoLine}
          stats={[["Tables cleared", String(cleared), "#c8f135"], ["Tiko", String(tiko), "#a594ff"], ["Biggest", biggest ? String(biggest) : "–", CYAN]]}
          newBest={newBest}
          best={best !== null ? `Best run: ${best} table${best === 1 ? "" : "s"}` : null}
          onAgain={restart}
        />
      )}
    </main>
  );
}
