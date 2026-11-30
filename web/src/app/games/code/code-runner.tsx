"use client";

import { useEffect, useRef, useState } from "react";
import { Tiko } from "@/components/tiko";
import { Burst, CYAN, Confetti, GameTopBar, PINK, PopText, SUN, buzz, clay, mix, records } from "@/components/game-fx";
import { ClayChest } from "@/components/game-icons";
import { GateBoard, gatesOf } from "@/components/gate-board";
import { ClayButton, RunClock, RunOver, runSeconds, tikoRival, useRunClock } from "@/components/run-kit";
import { codeRun, type CodeStep } from "@/lib/games/code";
import { makeGates, wires } from "@/lib/games/gates";

// Code Runner: Tiko runs a short C snippet line by line and stops at the
// print. Pick the gem with the value it prints to open the chest. One
// 5-minute clock for the whole game: solve as many as you can against
// Tiko's score. A wrong gem costs 10 seconds. Some games slip in one or
// two gate puzzles (AND / OR / NOT) as surprise rounds. The clock only
// runs while a question is open. Same game as the iOS app.

const LIME = "#c8f135", VIOLET = "#a594ff", ORANGE = "#ff8a4c", RED = "#ff6b7a";
const GEMS = [CYAN, LIME, PINK, VIOLET];
const RUN = 300, PENALTY = 10, LINE_H = 36;
type Phase = "running" | "asking" | "answered" | "finished";

// Keywords violet, numbers orange, text in quotes yellow.
function Code({ line }: { line: string }) {
  const parts = line.split(/(\b(?:int|for|while|if|else|return|printf|continue|break|char|switch|case|default|do|void|static|double)\b|"[^"]*"|\b\d+\b)/);
  return (
    <span>
      {parts.map((t, i) => {
        const color = /^(int|for|while|if|else|return|printf|continue|break|char|switch|case|default|do|void|static|double)$/.test(t) ? VIOLET : /^\d+$/.test(t) ? ORANGE : t.startsWith('"') ? SUN : undefined;
        return <span key={i} style={color ? { color } : undefined}>{t}</span>;
      })}
    </span>
  );
}

// A faceted clay gem with a number on it.
function Gem({ value, color, shape, state, onClick }: { value: number; color: string; shape: number; state: "idle" | "right" | "wrong" | "dim"; onClick: () => void }) {
  const pts = shape % 2 ? "50,4 95,38 78,94 22,94 5,38" : "28,6 72,6 96,50 72,94 28,94 4,50";
  const id = `gem-${color.slice(1)}`;
  return (
    <button
      onClick={onClick}
      aria-label={`Answer ${value}`}
      className={`relative grid size-[74px] place-items-center transition-transform active:scale-95 ${state === "right" ? "game-pulse" : ""} ${state === "wrong" ? "game-shake" : ""}`}
      style={{ opacity: state === "dim" ? 0.35 : 1, filter: `drop-shadow(0 8px 10px rgb(0 0 0 / 0.45))${state === "right" ? ` drop-shadow(0 0 12px ${LIME})` : ""}` }}
    >
      <svg viewBox="0 0 100 100" className="absolute inset-0 overflow-visible" aria-hidden="true">
        <defs>
          <radialGradient id={id} cx="35%" cy="28%" r="80%">
            <stop offset="0" stopColor={mix(color, "#ffffff", 0.55)} />
            <stop offset="0.5" stopColor={color} />
            <stop offset="1" stopColor={mix(color, "#000000", 0.35)} />
          </radialGradient>
        </defs>
        <polygon points={pts} fill={mix(color, "#000000", 0.45)} transform="translate(0 5)" />
        <polygon points={pts} fill={state === "wrong" ? RED : `url(#${id})`} />
        <polygon points="50,14 70,30 50,44 30,30" fill="#fff" opacity="0.35" />
        <ellipse cx="34" cy="24" rx="9" ry="5" fill="#fff" opacity="0.7" transform="rotate(-30 34 24)" />
      </svg>
      <span className="relative font-display text-[26px] font-black text-ink">{value}</span>
    </button>
  );
}

export function CodeRunner() {
  const [steps, setSteps] = useState<CodeStep[]>([]);
  const [index, setIndex] = useState(0);
  const [phase, setPhase] = useState<Phase>("running");
  const [runLine, setRunLine] = useState(0);
  const [picked, setPicked] = useState<number | null>(null);
  const [place, setPlace] = useState<(number | null)[]>([]);
  const [right, setRight] = useState<boolean | null>(null);
  const [runTime] = useState(() => runSeconds(RUN));
  const [askedAt, setAskedAt] = useState(0);
  const [minus, setMinus] = useState(false);
  const [you, setYou] = useState(0);
  const [bot, setBot] = useState(0);
  const [combo, setCombo] = useState(0);
  const [bestCombo, setBestCombo] = useState(0);
  const [correct, setCorrect] = useState(0);
  const [gained, setGained] = useState(0);
  const [confetti, setConfetti] = useState(0);
  const [winBurst, setWinBurst] = useState(0);
  const [newBest, setNewBest] = useState(false);
  const [tikoLine, setTikoLine] = useState("");
  const mainRef = useRef<HTMLElement>(null);

  useEffect(() => {
    const id = requestAnimationFrame(() => {
      const run = codeRun();
      // Development only: ?gate=1 makes the first round a gate puzzle.
      if (process.env.NODE_ENV === "development" && new URLSearchParams(location.search).get("gate")) run[0] = codeRun(2).find((x) => x.kind === "gates") ?? { kind: "gates", p: makeGates(1) };
      if (run[0].kind === "gates") setPlace(Array(run[0].p.boxes.length + run[0].p.sockets.length).fill(null));
      setSteps(run);
    });
    return () => cancelAnimationFrame(id);
  }, []);

  const step = steps[index];
  const [timeLeft, setTimeLeft] = useRunClock(runTime, phase === "asking", () => endRun());

  // Tiko runs down the code a line at a time, then the question opens.
  useEffect(() => {
    if (!step || phase !== "running") return;
    if (step.kind === "gates") {
      const t = setTimeout(() => { setAskedAt(performance.now()); setPhase("asking"); }, 300);
      return () => clearTimeout(t);
    }
    if (runLine >= step.q.ask) {
      const t = setTimeout(() => { setAskedAt(performance.now()); setPhase("asking"); }, 250);
      return () => clearTimeout(t);
    }
    const t = setTimeout(() => setRunLine((l) => l + 1), 300);
    return () => clearTimeout(t);
  }, [step, phase, runLine]);

  function resolve(ok: boolean) {
    if (phase !== "asking" || !step) return;
    const c = ok ? combo + 1 : 0;
    // Speed bonus: up to 40 for a quick answer, gone by 20 s (40 s on gates).
    const quick = Math.max(0, 1 - (performance.now() - askedAt) / 1000 / (step.kind === "gates" ? 40 : 20));
    const pts = ok ? 100 + Math.round(40 * quick) + (c >= 2 ? 10 * (c - 1) : 0) : 0;
    setCombo(c);
    setBestCombo((b) => Math.max(b, c));
    setRight(ok);
    setGained(pts);
    setYou((y) => y + pts);
    if (Math.random() < 0.7) setBot((b) => b + 100 + Math.floor(Math.random() * 36));
    if (ok) { setCorrect((k) => k + 1); setConfetti((k) => k + 1); buzz([25, 30, 40]); }
    else {
      setTimeLeft((l) => Math.max(0, l - PENALTY));
      setMinus(true);
      setTimeout(() => setMinus(false), 1100);
      if (!window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
        mainRef.current?.animate([0, -7, 6, -4, 2, 0].map((px) => ({ transform: `translateX(${px}px)` })), { duration: 350 });
      }
      buzz([60, 40, 60]);
      // Show the answer on a gate round.
      if (step.kind === "gates") {
        const used = new Set<number>();
        setPlace(step.p.solution.map((g) => {
          if (!g) return null;
          const k = step.p.pieces.findIndex((x, i) => x === g && !used.has(i));
          used.add(k);
          return k;
        }));
      }
    }
    setPhase("answered");
  }
  function pick(i: number) {
    if (phase !== "asking" || step?.kind !== "code") return;
    setPicked(i);
    resolve(step.q.options[i] === step.q.answer);
  }

  function onPlace(next: (number | null)[]) {
    if (phase !== "asking" || step?.kind !== "gates") return;
    setPlace(next);
    const g = gatesOf(step.p, next);
    if (wires(step.p, g)[0] === true) resolve(true);
    else if (next.filter((k) => k !== null).length === step.p.pieces.length) resolve(false);
  }

  function endRun() {
    if (phase === "finished") return;
    setNewBest(you > 0 && records.submit("code", you));
    setTikoLine(tikoRival.line(you, bot, ["Wrong gem, right confidence 😂", "My code runs. Yours… crashed 💥😂"]));
    setPhase("finished");
    if (you > bot) { setWinBurst((k) => k + 1); buzz([20, 40, 20, 40, 80]); } else buzz([60, 40, 60]);
  }

  function next() {
    if (timeLeft <= 0) return endRun();
    const all = index + 1 >= steps.length ? [...steps, ...codeRun()] : steps; // a very fast run
    if (all !== steps) setSteps(all);
    const n = all[index + 1];
    setIndex((i) => i + 1);
    setRunLine(0);
    setPicked(null);
    setRight(null);
    setPlace(n.kind === "gates" ? Array(n.p.boxes.length + n.p.sockets.length).fill(null) : []);
    setPhase("running");
  }

  function restart() {
    setSteps(codeRun());
    setIndex(0); setYou(0); setBot(0); setCombo(0); setBestCombo(0); setCorrect(0); setMinus(false);
    setRunLine(0); setPicked(null); setRight(null); setNewBest(false); setTimeLeft(runTime); setPlace([]);
    setPhase("running");
  }

  if (!step) return <main className="min-h-dvh" />;

  const share = you + bot === 0 ? 50 : (you / (you + bot)) * 100;
  const done = phase === "answered";
  const tip = step.kind === "code" ? step.q.tip : "AND needs both inputs to be 1, OR needs at least one, and NOT flips a wire.";

  return (
    <main ref={mainRef} className="relative flex min-h-dvh flex-col items-center overflow-hidden px-4 pt-5 pb-5">
      <div className="flex w-full max-w-md flex-1 flex-col gap-3">
        <GameTopBar
          title="Code Runner"
          right={
            <span className="relative">
              <RunClock left={timeLeft} live={phase === "asking"} />
              {minus && <span className="game-pop-in absolute top-5 right-0 font-mono text-[13px] font-black whitespace-nowrap text-red">−10s</span>}
            </span>
          }
        />

        {/* Score */}
        <div className="flex items-center justify-between">
          {[["You", you, LIME], ["Tiko", bot, VIOLET]].map(([name, score, color], i) => (
            <div key={name as string} className={`flex items-center gap-2 ${i ? "flex-row-reverse text-right" : ""}`}>
              <div className="clay clay-gloss relative grid size-10 place-items-center rounded-xl font-display text-lg font-black text-ink" style={clay(color as string, 3)}>
                {i ? <Tiko mood={right === false ? "giggle" : "happy"} size={34} still interactive={false} /> : "★"}
              </div>
              <div>
                <div className="text-[13px] font-bold">{name}</div>
                <div className="font-mono text-xl font-bold" style={{ color: color as string }}>{score}</div>
              </div>
            </div>
          ))}
        </div>
        <div className="flex h-1.5 overflow-hidden rounded-full bg-violet">
          <div className="bg-lime transition-[width] duration-500" style={{ width: `${share}%` }} />
        </div>
        <div className="flex items-center justify-between px-1 text-[13px] font-extrabold">
          <span className="text-lime">✅ {correct} solved</span>
          <span className={combo >= 2 ? "text-orange" : "text-cyan"}>{combo >= 2 ? `🔥 COMBO ×${combo}` : step.kind === "gates" ? "⚡ GATE BREAK" : `QUESTION ${index + 1}`}</span>
        </div>
        <div className="h-2 overflow-hidden rounded-full bg-line" style={{ opacity: phase === "asking" ? 1 : 0.4 }}>
          <div className="h-full" style={{ width: `${Math.max(0, timeLeft / runTime) * 100}%`, background: timeLeft <= 30 ? RED : ORANGE }} />
        </div>

        {step.kind === "code" ? (
          <>
            {/* The code, with Tiko hopping down the gutter */}
            <div key={index} className="game-pop-in relative rounded-[20px] py-3 pr-3 pl-11" style={clay("#151a26", 5)}>
              <div
                className="absolute left-1.5 transition-[top] duration-200 ease-out"
                style={{ top: 12 + runLine * LINE_H - 4 }}
              >
                <div key={runLine} className="game-pop-in">
                  <Tiko mood={phase === "running" ? "happy" : done ? (right ? "cheer" : "sad") : "think"} size={32} still interactive={false} />
                </div>
              </div>
              <div className="flex flex-col">
                {step.q.lines.map((l, i) => {
                  const at = i === step.q.ask && phase !== "running";
                  return (
                    <div key={i} className="flex items-center gap-2" style={{ height: LINE_H }}>
                      <div
                        className="flex h-[30px] max-w-full items-center gap-2 overflow-hidden rounded-[10px] px-2 font-mono text-[12.5px] whitespace-pre"
                        style={{
                          background: i <= runLine ? "#1d2333" : "transparent",
                          outline: at ? `2px solid ${LIME}` : undefined,
                          color: i <= runLine ? "#f2f4f8" : "#8089a0",
                        }}
                      >
                        <span className="text-faint">{i + 1}</span>
                        <Code line={l} />
                      </div>
                      {at && (
                        <span className="game-pop-in shrink-0 rounded-lg px-2 py-0.5 font-mono text-[12px] font-black text-ink" style={clay(SUN, 3)}>
                          {done ? step.q.label.replace("?", String(step.q.answer)) : step.q.label}
                        </span>
                      )}
                    </div>
                  );
                })}
              </div>
            </div>

            <div className="flex items-center gap-3">
              <div className="flex-1 text-[15px] font-bold">
                {phase === "running" ? "Tiko is running the code…" : `Tiko stops at line ${step.q.ask + 1}. Pick the gem that opens the chest:`}
              </div>
              <ClayChest size={62} open={done && right === true} />
            </div>
            <div className="relative flex justify-center gap-2.5">
              {step.q.options.map((v, i) => (
                <Gem
                  key={`${index}-${i}`}
                  value={v}
                  color={GEMS[i]}
                  shape={i}
                  onClick={() => pick(i)}
                  state={!done ? (phase === "running" ? "dim" : "idle") : v === step.q.answer ? "right" : picked === i ? "wrong" : "dim"}
                />
              ))}
              {done && right && (
                <div className="game-rise pointer-events-none absolute -top-10 left-1/2 -translate-x-1/2">
                  <PopText size={22} color={SUN}>+{gained} · chest opens!</PopText>
                </div>
              )}
              <div className="pointer-events-none absolute top-0 left-1/2"><Confetti burst={confetti} count={36} /></div>
            </div>
          </>
        ) : (
          <>
            <div key={index} className="game-pop-in flex items-center gap-3 rounded-[18px] px-3.5 py-2.5" style={clay("#2a2440", 4)}>
              <span className="text-2xl">⚡</span>
              <div>
                <div className="font-display text-base font-black" style={{ color: SUN }}>GATE BREAK!</div>
                <div className="text-[13px] font-semibold text-soft">Light the bulb. Use every gate in the tray.</div>
              </div>
            </div>
            <div className="relative">
              <GateBoard puzzle={step.p} place={place} onPlace={onPlace} active={phase === "asking"} maxGap={84} />
              {done && right && (
                <div className="pointer-events-none absolute inset-0 grid place-items-center">
                  <Burst text="BULB LIT!" size={130} fill="#ffd84a" />
                </div>
              )}
              <div className="pointer-events-none absolute top-1/3 left-1/2"><Confetti burst={confetti} count={36} /></div>
            </div>
          </>
        )}

        {/* Footer */}
        <div className="mt-auto flex flex-col gap-3">
          {done && (
            <div className="game-pop-in flex items-center gap-3 rounded-[18px] p-3" style={clay("#151a26", 5)}>
              <Tiko mood={right ? "cheer" : "giggle"} size={46} />
              <p className="text-sm font-semibold">{right ? tip : `Wrong one 😂 −10s. ${tip}`}</p>
            </div>
          )}
          {done && (
            <ClayButton onClick={next}>{timeLeft <= 0 ? "SEE RESULTS" : "NEXT →"}</ClayButton>
          )}
        </div>
      </div>

      {phase === "finished" && (
        <>
          <RunOver
            score={you}
            tiko={bot}
            tikoLine={tikoLine}
            stats={[["You", String(you), LIME], ["Tiko", String(bot), VIOLET], ["Solved", String(correct), SUN]]}
            newBest={newBest}
            best={`Best ever: ${records.best("code") ?? you} · best combo ×${bestCombo}`}
            onAgain={restart}
          />
          <div className="pointer-events-none absolute inset-x-0 top-1/3 z-50 flex justify-center"><Confetti burst={winBurst} count={60} /></div>
        </>
      )}
    </main>
  );
}
