"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { Tiko } from "@/components/tiko";
import { Burst, Confetti, GameTopBar, PopText, SUN, buzz, clay, mix, records } from "@/components/game-fx";
import { ClayButton, RunClock, RunOver, runSeconds, tikoRival, useRunClock } from "@/components/run-kit";
import { HIT, botGuess, dartMore, dartRound, dartStep, hitFor, snapAim, type DartHit, type DartQuestion } from "@/lib/games/dart";

// Dart Range: estimate the answer by throwing a dart at a number line.
// One 5-minute clock: throw at as many questions as you can against Tiko,
// whose dart shows as a ghost (and who teases you when it lands closer).
// The clock only runs while you aim. Closer throws score more, a fast
// throw adds a speed bonus, and great throws in a row build a combo.
// Same game as the iOS app.

const RUN = 300;
const LIME = "#c8f135", VIOLET = "#a594ff", ORANGE = "#ff8a4c", RED = "#ff6b7a";
type Phase = "aiming" | "flying" | "landed" | "finished";

// A dart pointing down: glossy fins, a steel shaft and tip.
function Dart({ fins, width = 24 }: { fins: string; width?: number }) {
  const h = width * 3.2;
  const id = fins.slice(1);
  return (
    <svg viewBox="0 0 24 76" width={width} height={h} className="block overflow-visible" style={{ filter: "drop-shadow(2px 4px 3px rgb(0 0 0 / 0.35))" }}>
      <defs>
        <linearGradient id={`fin-${id}`} x1="0" y1="0" x2="1" y2="0.4"><stop offset="0" stopColor={mix(fins, "#ffffff", 0.45)} /><stop offset="0.5" stopColor={fins} /><stop offset="1" stopColor={mix(fins, "#000000", 0.25)} /></linearGradient>
        <linearGradient id="dart-steel" x1="0" x2="1"><stop offset="0" stopColor="#ffffff" /><stop offset="0.5" stopColor="#c3cad8" /><stop offset="1" stopColor="#7e889e" /></linearGradient>
      </defs>
      <path d="M12 4 L24 0 L12 24 L0 0 Z" fill={mix(fins, "#000000", 0.4)} transform="translate(0 2)" />
      <path d="M12 4 L24 0 L12 24 L0 0 Z" fill={`url(#fin-${id})`} />
      <rect x="9" y="14" width="6" height="44" rx="3" fill="url(#dart-steel)" />
      <path d="M8 56 L16 56 L12 76 Z" fill="url(#dart-steel)" />
    </svg>
  );
}

export function DartRange() {
  const [questions, setQuestions] = useState<DartQuestion[]>([]);
  const [index, setIndex] = useState(0);
  const [aim, setAim] = useState(0.5);
  const [phase, setPhase] = useState<Phase>("aiming");
  const [runTime] = useState(() => runSeconds(RUN));
  const [you, setYou] = useState(0);
  const [bot, setBot] = useState(0);
  const [combo, setCombo] = useState(0);
  const [bestCombo, setBestCombo] = useState(0);
  const [bulls, setBulls] = useState(0);
  const [hit, setHit] = useState<DartHit | null>(null);
  const [gained, setGained] = useState(0);
  const [ghost, setGhost] = useState(0);
  const [flight, setFlight] = useState(0);
  const [confetti, setConfetti] = useState(0);
  const [winBurst, setWinBurst] = useState(0);
  const [newBest, setNewBest] = useState(false);
  const [tikoCloser, setTikoCloser] = useState(false);
  const [tikoLine, setTikoLine] = useState("");
  const [width, setWidth] = useState(360);
  const rangeRef = useRef<HTMLDivElement>(null);
  const mainRef = useRef<HTMLElement>(null);
  const lastStep = useRef(-1);
  const dragging = useRef(false);
  const aimedAt = useRef(0); // when this question appeared, for the speed bonus

  // Questions are random, so make them in the browser (not during server rendering).
  useEffect(() => {
    const id = requestAnimationFrame(() => setQuestions(dartRound()));
    return () => cancelAnimationFrame(id);
  }, []);

  useEffect(() => {
    const el = rangeRef.current;
    if (!el) return;
    const ro = new ResizeObserver(() => setWidth(el.clientWidth));
    ro.observe(el);
    return () => ro.disconnect();
  }, [questions.length]);

  const q = questions[index];
  const [timeLeft, setTimeLeft] = useRunClock(runTime, phase === "aiming" && !!q, () => endRun());
  useEffect(() => {
    if (phase === "aiming") aimedAt.current = performance.now();
  }, [phase, index]);
  const H = 300, PAD = 26, BOARD_Y = 176;
  const x = useCallback((f: number) => PAD + f * (width - PAD * 2), [width]);
  const fmt = (v: number) => (!q || q.lineMax >= 100 || Math.round(v) === v ? String(Math.round(v)) : v.toFixed(1));

  const throwDart = useCallback(() => {
    if (phase !== "aiming" || !q) return;
    setPhase("flying");
    setFlight(0);
    buzz(8);
    const t0 = performance.now();
    const step = (t: number) => {
      const p = Math.min(1, (t - t0) / 420);
      setFlight(p * p); // ease in, like a throw
      if (p < 1) requestAnimationFrame(step);
      else land();
    };
    requestAnimationFrame(step);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [phase, q, aim, combo]);

  function land() {
    if (!q) return;
    const guess = aim * q.lineMax;
    const h = hitFor(guess - q.answer, q.lineMax);
    const c = HIT[h].combo ? combo + 1 : 0;
    // Speed bonus: up to 30 for a quick throw, gone after 12 s.
    const speed = h === "miss" ? 0 : Math.round(30 * Math.max(0, 1 - (performance.now() - aimedAt.current) / 12000));
    const pts = HIT[h].points + speed + (c >= 2 ? 10 * (c - 1) : 0);
    const g = botGuess(q);
    const bh = hitFor(g - q.answer, q.lineMax);
    setCombo(c);
    setBestCombo((b) => Math.max(b, c));
    if (h === "bullseye") setBulls((b) => b + 1);
    setGained(pts);
    setGhost(g);
    setTikoCloser(Math.abs(g - q.answer) < Math.abs(guess - q.answer) && h !== "bullseye");
    setHit(h);
    setPhase("landed");
    setYou((y) => y + pts);
    setBot((b) => b + HIT[bh].points + (bh === "miss" ? 0 : 5 + Math.floor(Math.random() * 18)));
    // A small screen shake as the dart thuds in.
    if (!window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
      mainRef.current?.animate([0, -7, 6, -4, 2, 0].map((px) => ({ transform: `translateX(${px}px)` })), { duration: 350 });
    }
    if (h === "bullseye") { buzz([30, 40, 60]); setConfetti((k) => k + 1); }
    else if (h === "great") buzz([25, 30, 25]);
    else if (h === "miss") buzz(10);
    else buzz(35);
  }

  // Space or Enter throws, arrow keys aim.
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (phase === "aiming" && (e.key === "ArrowLeft" || e.key === "ArrowRight")) {
        nudge(e.key === "ArrowLeft" ? -1 : 1);
      } else if (e.key === " " || e.key === "Enter") {
        e.preventDefault();
        if (phase === "aiming") throwDart();
        else if (phase === "landed") next();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  });

  function nudge(dir: number) {
    if (phase !== "aiming" || !q) return;
    setAim((a) => snapAim(a + (dir * dartStep(q.lineMax)) / q.lineMax, q.lineMax));
    buzz(4);
  }

  function aimAt(clientX: number) {
    const el = rangeRef.current;
    if (!el || phase !== "aiming") return;
    const r = el.getBoundingClientRect();
    const f = snapAim(Math.min(1, Math.max(0, (clientX - r.left - PAD) / (r.width - PAD * 2))), q!.lineMax);
    setAim(f);
    const s = Math.floor(f * 40);
    if (s !== lastStep.current) { lastStep.current = s; buzz(s % 10 === 0 ? 6 : 2); }
  }

  function endRun() {
    if (phase === "finished") return;
    setNewBest(you > 0 && records.submit("dart", you));
    setTikoLine(tikoRival.line(you, bot, ["My ghost dart says hi 👻🎯", "Maybe estimate before you throw? 😂"]));
    setPhase("finished");
    if (you > bot) { setWinBurst((k) => k + 1); buzz([20, 40, 20, 40, 80]); } else buzz([60, 40, 60]);
  }

  function next() {
    if (timeLeft <= 0) return endRun();
    if (index + 2 >= questions.length) setQuestions((qs) => [...qs, ...dartMore(qs)]);
    setHit(null);
    setTikoCloser(false);
    setAim(0.5);
    setFlight(0);
    setIndex((i) => i + 1);
    setPhase("aiming");
  }

  function restart() {
    setQuestions(dartRound());
    setIndex(0); setYou(0); setBot(0); setCombo(0); setBestCombo(0); setBulls(0);
    setHit(null); setTikoCloser(false); setAim(0.5); setFlight(0); setNewBest(false); setTimeLeft(runTime); setPhase("aiming");
  }

  if (!q) return <main className="min-h-dvh" />;

  const target = { x: x(aim), y: BOARD_Y };
  // The throw: a curve from the thrower (bottom left) over the top into the board.
  const from = { x: width * 0.12, y: H + 60 }, peak = { x: (width * 0.12 + target.x) / 2, y: -40 };
  const t = flight, u = 1 - t;
  const fx = u * u * from.x + 2 * u * t * peak.x + t * t * target.x;
  const fy = u * u * from.y + 2 * u * t * peak.y + t * t * target.y;
  const dx = 2 * u * (peak.x - from.x) + 2 * t * (target.x - peak.x);
  const dy = 2 * u * (peak.y - from.y) + 2 * t * (target.y - peak.y);
  const angle = t >= 1 ? 16 : (Math.atan2(dy, dx) * 180) / Math.PI - 90;
  const share = you + bot === 0 ? 50 : (you / (you + bot)) * 100;
  const quarters = q.lineMax % 4 === 0 ? [0, 1, 2, 3, 4] : [0, 2, 4];
  const landedish = phase === "landed" || phase === "finished";

  return (
    <main ref={mainRef} className="relative flex min-h-dvh flex-col items-center overflow-hidden px-4 pt-5 pb-6">
      <div className="flex w-full max-w-md flex-1 flex-col gap-3">
        <GameTopBar title="Dart Range" right={<RunClock left={timeLeft} live={phase === "aiming"} />} />

        {/* Score */}
        <div className="flex items-center justify-between">
          {[["You", you, LIME], ["Tiko", bot, VIOLET]].map(([name, score, color], i) => (
            <div key={name as string} className={`flex items-center gap-2 ${i ? "flex-row-reverse text-right" : ""}`}>
              <div className="clay clay-gloss relative grid size-10 place-items-center rounded-xl font-display text-lg font-black text-ink" style={clay(color as string, 3)}>
                {i ? <Tiko mood={tikoCloser && phase === "landed" ? "giggle" : "happy"} size={34} still interactive={false} /> : "★"}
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
        <div className="flex justify-between px-1 text-[13px] font-extrabold">
          <span className={combo >= 2 ? "text-orange" : "text-faint"}>{combo >= 2 ? `🔥 COMBO ×${combo}` : "🎯 Aim close"}</span>
          <span style={{ color: SUN }}>Bull&apos;s eyes {bulls}</span>
        </div>

        {/* Question */}
        <div key={index} className="game-pop-in rounded-[20px] px-4 py-4 text-center" style={clay("#1d2333", 5)}>
          <div className={`font-display font-black ${q.prompt.length > 18 ? "text-[22px]" : "text-[34px]"}`}>{q.prompt}</div>
          <div className="mx-auto mt-2 h-2 w-56 overflow-hidden rounded-full bg-line" style={{ opacity: phase === "aiming" ? 1 : 0.4 }}>
            <div className="h-full" style={{ width: `${Math.max(0, timeLeft / runTime) * 100}%`, background: timeLeft <= 30 ? RED : ORANGE }} />
          </div>
        </div>

        {/* Range */}
        <div
          ref={rangeRef}
          className="relative w-full touch-none select-none"
          style={{ height: H }}
          onPointerDown={(e) => { dragging.current = true; (e.target as HTMLElement).setPointerCapture?.(e.pointerId); aimAt(e.clientX); }}
          onPointerMove={(e) => dragging.current && aimAt(e.clientX)}
          onPointerUp={() => (dragging.current = false)}
          role="slider"
          aria-label="Aim"
          aria-valuemin={0}
          aria-valuemax={q.lineMax}
          aria-valuenow={Math.round(aim * q.lineMax)}
          tabIndex={0}
        >
          {phase === "aiming" && (
            <>
              <div className="absolute w-0 border-l-[2.5px] border-dashed border-lime/70" style={{ left: target.x - 1, top: 30, height: BOARD_Y - 30 }} />
              <div
                className="absolute rounded-[10px] px-2.5 py-1 font-mono text-[15px] font-black text-ink"
                style={{ ...clay(LIME, 3), left: Math.min(Math.max(target.x, 50), width - 50), top: 0, transform: "translateX(-50%)" }}
              >
                ≈ {fmt(aim * q.lineMax)}{q.unit === "km" ? " km" : ""}
              </div>
              <div className="absolute opacity-85" style={{ left: target.x - 12, top: BOARD_Y - 116 }}>
                <Dart fins={LIME} />
              </div>
            </>
          )}
          {/* Board */}
          <div
            className="absolute right-1.5 left-1.5 h-10 overflow-hidden rounded-[14px]"
            style={{ top: BOARD_Y, ...clay("#d39558", 7), background: `repeating-linear-gradient(90deg, rgb(255 255 255 / 0.06) 0 16.66%, transparent 16.66% 33.33%), ${clay("#d39558").background}` }}
          />
          {Array.from({ length: 21 }, (_, i) => (
            <div key={i} className="absolute" style={{ left: x(i / 20) - (i % 5 ? 1 : 1.5), top: BOARD_Y + (i % 5 ? 6 : 5), width: i % 5 ? 2 : 3, height: i % 5 ? 14 : 30, background: `rgba(11,14,23,${i % 5 ? 0.25 : 0.55})` }} />
          ))}
          {quarters.map((i) => (
            <div key={i} className="absolute -translate-x-1/2 font-mono text-xs font-bold text-muted" style={{ left: x(i / 4), top: BOARD_Y + 48 }}>
              {fmt((q.lineMax * i) / 4)}
            </div>
          ))}
          {landedish && (
            <>
              <div className="absolute" style={{ left: x(q.answer / q.lineMax) - Math.max(3, (width - PAD * 2) * 0.015), top: BOARD_Y, width: Math.max(6, (width - PAD * 2) * 0.03), height: 40, background: "rgba(200,241,53,0.45)" }} />
              <div className="game-pop-in absolute flex -translate-x-1/2 flex-col items-center" style={{ left: Math.min(Math.max(x(q.answer / q.lineMax), 50), width - 50), top: BOARD_Y + 72 }}>
                <div className="rounded-lg px-2 py-1 font-mono text-xs font-black text-ink" style={{ background: SUN }}>exact {fmt(q.answer)}</div>
              </div>
              <div className="absolute opacity-50" style={{ left: x(ghost / q.lineMax) - 10, top: BOARD_Y - 60, transform: "rotate(14deg)", transformOrigin: "50% 100%" }}>
                <Dart fins={VIOLET} width={20} />
              </div>
              <div className="absolute -translate-x-1/2 font-mono text-[10px] font-black whitespace-nowrap" style={{ left: Math.min(Math.max(x(ghost / q.lineMax) + 10, 50), width - 50), top: BOARD_Y - 82, color: VIOLET }}>Tiko</div>
            </>
          )}
          {phase !== "aiming" && (
            <div className="absolute" style={{ left: fx - 12, top: fy - 76, transform: `rotate(${angle}deg)`, transformOrigin: "50% 100%" }}>
              <Dart fins={LIME} />
            </div>
          )}
          {hit && phase === "landed" && (
            <>
              <div className="absolute z-20 -translate-x-1/2" style={{ left: Math.min(Math.max(target.x, 80), width - 80), top: BOARD_Y - 160 }}>
                {hit === "bullseye" ? (
                  <Burst text="BULL'S EYE!" size={124} />
                ) : (
                  <div className="game-slam" style={{ ["--tilt" as string]: "-5deg" }}>
                    <PopText color={hit === "miss" ? RED : hit === "great" ? LIME : ORANGE} size={26}>{HIT[hit].label}</PopText>
                  </div>
                )}
              </div>
              {gained > 0 && (
                <div className="game-rise absolute z-20" style={{ left: Math.min(Math.max(target.x + 26, 20), width - 90), top: BOARD_Y - 64 }}>
                  <PopText size={24}>+{gained}</PopText>
                </div>
              )}
            </>
          )}
          <div className="absolute" style={{ left: target.x, top: BOARD_Y - 40 }}>
            <Confetti burst={confetti} count={40} />
          </div>
        </div>

        {/* Footer */}
        <div className="mt-auto flex flex-col gap-3">
          {hit && phase === "landed" && (
            <div className="game-pop-in flex items-center gap-3 rounded-[18px] p-3" style={clay("#151a26", 5)}>
              <Tiko mood={tikoCloser ? "giggle" : HIT[hit].combo ? "cheer" : hit === "miss" ? "sad" : "happy"} size={48} />
              <p className="text-sm font-semibold">{tikoCloser ? `Mine's closer 😏 ${q.tip}` : q.tip}</p>
            </div>
          )}
          {/* Fine aim: drag to get close, then step to the exact number. Hold to repeat. */}
          {phase === "aiming" && (
            <div className="flex items-center gap-2.5">
              <NudgeButton label="−" aria="Aim lower" onStep={() => nudge(-1)} />
              <div className="grid h-[52px] flex-1 place-items-center rounded-2xl font-mono text-xl font-black text-lime" style={clay("#151a26", 4)}>
                ≈ {fmt(aim * q.lineMax)}{q.unit === "km" ? " km" : ""}
              </div>
              <NudgeButton label="+" aria="Aim higher" onStep={() => nudge(1)} />
            </div>
          )}
          <ClayButton onClick={() => (phase === "aiming" ? throwDart() : next())} disabled={phase === "flying"}>
            {phase === "aiming" ? "THROW 🎯" : timeLeft <= 0 ? "SEE RESULTS" : "NEXT →"}
          </ClayButton>
        </div>
      </div>

      {phase === "finished" && (
        <>
          <RunOver
            score={you}
            tiko={bot}
            tikoLine={tikoLine}
            stats={[["You", String(you), LIME], ["Tiko", String(bot), VIOLET], ["Bull's eyes", String(bulls), SUN]]}
            newBest={newBest}
            best={`Best ever: ${records.best("dart") ?? you} · best combo ×${bestCombo}`}
            onAgain={restart}
          />
          <div className="pointer-events-none absolute inset-x-0 top-1/3 z-50 flex justify-center"><Confetti burst={winBurst} count={60} /></div>
        </>
      )}
    </main>
  );
}

// A − / + button that keeps stepping while held.
function NudgeButton({ label, aria, onStep }: { label: string; aria: string; onStep: () => void }) {
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const step = useRef(onStep);
  useEffect(() => {
    step.current = onStep;
  });
  const stop = () => {
    if (timer.current) clearTimeout(timer.current);
    timer.current = null;
  };
  useEffect(() => stop, []);
  const start = () => {
    stop();
    step.current();
    const repeat = () => {
      step.current();
      timer.current = setTimeout(repeat, 70);
    };
    timer.current = setTimeout(repeat, 350);
  };
  return (
    <button
      aria-label={aria}
      onPointerDown={(e) => { e.preventDefault(); start(); }}
      onPointerUp={stop}
      onPointerLeave={stop}
      onPointerCancel={stop}
      onKeyDown={(e) => { if (e.key === " " || e.key === "Enter") { e.preventDefault(); e.stopPropagation(); step.current(); } }}
      className="clay clay-gloss clay-press relative grid size-[52px] shrink-0 touch-none place-items-center rounded-2xl font-display text-[26px] font-black text-text select-none"
      style={clay("#1d2333")}
    >
      {label}
    </button>
  );
}
