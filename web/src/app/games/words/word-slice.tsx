"use client";

import { useEffect, useRef, useState } from "react";
import { Tiko } from "@/components/tiko";
import { Burst, Confetti, GameTopBar, PopText, SUN, buzz, clay, records } from "@/components/game-fx";
import { ClayButton, RunClock, RunOver, runSeconds, tikoRival, useRunClock } from "@/components/run-kit";
import { sentence, sliceRound, type Slice } from "@/lib/games/words";

// Word Slice: a sentence drops in as word tiles. Swipe through the words
// that add nothing (returned back, free gift, 9 pm in the night) and
// leave the rest standing. One 3-minute clock for the whole game: clean
// as many sentences as you can against Tiko. Slicing a word the sentence
// needs costs 5 seconds. The clock pauses while Tiko explains. Same game
// as the iOS app.

const LIME = "#c8f135", VIOLET = "#a594ff", ORANGE = "#ff8a4c", RED = "#ff6b7a", CORAL = "#ff7a8a";
const RUN = 180, PENALTY = 5;
type Phase = "playing" | "answered" | "finished";

export function WordSlice() {
  const [round, setRound] = useState<Slice[]>([]);
  const [index, setIndex] = useState(0);
  const [phase, setPhase] = useState<Phase>("playing");
  const [sliced, setSliced] = useState<boolean[]>([]); // flying apart now
  const [gone, setGone] = useState<boolean[]>([]); // out of the sentence
  const [bad, setBad] = useState<number | null>(null);
  const [clean, setClean] = useState<boolean | null>(null);
  const [runTime] = useState(() => runSeconds(RUN));
  const [minus, setMinus] = useState(false);
  const [you, setYou] = useState(0);
  const [bot, setBot] = useState(0);
  const [combo, setCombo] = useState(0);
  const [bestCombo, setBestCombo] = useState(0);
  const [cleanCount, setCleanCount] = useState(0);
  const [pop, setPop] = useState<{ key: number; x: number; y: number; text: string } | null>(null);
  const [trail, setTrail] = useState<{ x: number; y: number }[]>([]);
  const [confetti, setConfetti] = useState(0);
  const [winBurst, setWinBurst] = useState(0);
  const [newBest, setNewBest] = useState(false);
  const [tikoLine, setTikoLine] = useState("");
  const [tease, setTease] = useState<string | null>(null);
  const boardRef = useRef<HTMLDivElement>(null);
  const mainRef = useRef<HTMLElement>(null);
  const stroke = useRef<{ hit: Set<number>; moved: boolean; hurt: boolean } | null>(null);
  const shownAt = useRef(0); // when this sentence appeared, for the speed bonus

  useEffect(() => {
    const id = requestAnimationFrame(() => {
      const r = sliceRound();
      setRound(r);
      setSliced(r[0].chunks.map(() => false));
      setGone(r[0].chunks.map(() => false));
      shownAt.current = performance.now();
    });
    return () => cancelAnimationFrame(id);
  }, []);

  const s = round[index];
  const [timeLeft, setTimeLeft] = useRunClock(runTime, phase === "playing" && !!s, () => endRun());

  function finishSentence(ok: boolean) {
    setClean(ok);
    setPhase("answered");
    if (Math.random() < 0.7 && s) setBot((b) => b + 60 * s.cut.filter(Boolean).length + 20 + Math.floor(Math.random() * 30));
  }

  function shakeScreen() {
    if (!window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
      mainRef.current?.animate([0, -7, 6, -4, 2, 0].map((px) => ({ transform: `translateX(${px}px)` })), { duration: 350 });
    }
  }

  function slice(i: number, at: { x: number; y: number }) {
    if (!s || phase !== "playing" || sliced[i]) return;
    if (!s.cut[i]) {
      // That word was needed. One swipe costs 5 seconds at most.
      setBad(i);
      setTimeout(() => setBad((b) => (b === i ? null : b)), 500);
      if (stroke.current?.hurt) return;
      if (stroke.current) stroke.current.hurt = true;
      setTimeLeft((l) => Math.max(0, l - PENALTY));
      setMinus(true);
      setTimeout(() => setMinus(false), 1100);
      setCombo(0);
      setTease(["Hey, that word was working! 😂", "Ouch. The sentence needed that 😬", "Not that one! 🙈"][Math.floor(Math.random() * 3)]);
      buzz([60, 40, 60]);
      shakeScreen();
      return;
    }
    const nextSliced = sliced.map((v, j) => v || j === i);
    setSliced(nextSliced);
    setTimeout(() => setGone((g) => g.map((v, j) => v || j === i)), 450);
    const c = combo + 1;
    setCombo(c);
    setBestCombo((b) => Math.max(b, c));
    const pts = 60 + (c >= 2 ? 10 * (c - 1) : 0);
    setYou((y) => y + pts);
    setPop({ key: Date.now(), x: at.x, y: at.y, text: `+${pts}` });
    buzz(25);
    if (s.cut.every((cut, j) => !cut || nextSliced[j])) {
      const bonus = Math.round(30 * Math.max(0, 1 - (performance.now() - shownAt.current) / 15000)); // speed bonus
      setYou((y) => y + bonus);
      setCleanCount((k) => k + 1);
      setConfetti((k) => k + 1);
      buzz([25, 30, 40]);
      setTimeout(() => finishSentence(true), 380);
    }
  }

  // Swipe handling: whatever tile the finger crosses gets sliced.
  const local = (e: React.PointerEvent) => {
    const r = boardRef.current!.getBoundingClientRect();
    return { x: e.clientX - r.left, y: e.clientY - r.top };
  };
  const tileAt = (e: React.PointerEvent) => {
    const el = document.elementFromPoint(e.clientX, e.clientY)?.closest("[data-chunk]");
    return el ? Number(el.getAttribute("data-chunk")) : null;
  };
  function onDown(e: React.PointerEvent) {
    if (phase !== "playing") return;
    (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
    stroke.current = { hit: new Set(), moved: false, hurt: false };
    setTrail([local(e)]);
  }
  function onMove(e: React.PointerEvent) {
    const st = stroke.current;
    if (!st) return;
    st.moved = true;
    const p = local(e);
    setTrail((t) => [...t.slice(-9), p]);
    const i = tileAt(e);
    if (i !== null && !st.hit.has(i)) { st.hit.add(i); slice(i, p); }
  }
  function onUp(e: React.PointerEvent) {
    const st = stroke.current;
    stroke.current = null;
    if (st && !st.moved) {
      const i = tileAt(e);
      if (i !== null) slice(i, local(e)); // a tap slices too
    }
    setTimeout(() => setTrail([]), 120);
  }

  function endRun() {
    if (phase === "finished") return;
    setNewBest(you > 0 && records.submit("words", you));
    setTikoLine(tikoRival.line(you, bot, ["Your sentences need a diet 😂✂️", "Too many words, not enough slicing 😂"]));
    setPhase("finished");
    if (you > bot) { setWinBurst((k) => k + 1); buzz([20, 40, 20, 40, 80]); } else buzz([60, 40, 60]);
  }

  function next() {
    if (timeLeft <= 0) return endRun();
    const all = index + 1 >= round.length ? [...round, ...sliceRound()] : round; // the whole bank done: go round again
    if (all !== round) setRound(all);
    const n = all[index + 1];
    shownAt.current = performance.now();
    setIndex((i) => i + 1);
    setSliced(n.chunks.map(() => false));
    setGone(n.chunks.map(() => false));
    setClean(null);
    setTease(null);
    setPop(null);
    setPhase("playing");
  }

  function restart() {
    const r = sliceRound();
    setRound(r);
    setIndex(0); setYou(0); setBot(0); setTimeLeft(runTime); setMinus(false); setCombo(0); setBestCombo(0); setCleanCount(0);
    shownAt.current = performance.now();
    setSliced(r[0].chunks.map(() => false)); setGone(r[0].chunks.map(() => false));
    setClean(null); setTease(null); setPop(null); setNewBest(false);
    setPhase("playing");
  }

  if (!s) return <main className="min-h-dvh" />;

  const share = you + bot === 0 ? 50 : (you / (you + bot)) * 100;
  const done = phase === "answered";
  const reveal = done && !clean;

  return (
    <main ref={mainRef} className="relative flex min-h-dvh flex-col items-center overflow-hidden px-4 pt-5 pb-5">
      <div className="flex w-full max-w-md flex-1 flex-col gap-3">
        <GameTopBar
          title="Word Slice"
          right={
            <span className="relative">
              <RunClock left={timeLeft} live={phase === "playing"} />
              {minus && <span className="game-pop-in absolute top-5 right-0 font-mono text-[13px] font-black whitespace-nowrap text-red">−5s</span>}
            </span>
          }
        />

        <div className="flex items-center justify-between">
          {[["You", you, LIME], ["Tiko", bot, VIOLET]].map(([name, score, color], i) => (
            <div key={name as string} className={`flex items-center gap-2 ${i ? "flex-row-reverse text-right" : ""}`}>
              <div className="clay clay-gloss relative grid size-10 place-items-center rounded-xl font-display text-lg font-black text-ink" style={clay(color as string, 3)}>
                {i ? <Tiko mood={tease ? "giggle" : "happy"} size={34} still interactive={false} /> : "★"}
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
          <span className={combo >= 2 ? "text-orange" : "text-faint"}>{combo >= 2 ? `✂️ SLICE ×${combo}` : "✂️ Slice the extra words"}</span>
          <span className="text-lime">✨ {cleanCount} clean</span>
        </div>
        <div className="h-2 overflow-hidden rounded-full bg-line" style={{ opacity: phase === "playing" ? 1 : 0.4 }}>
          <div className="h-full" style={{ width: `${Math.max(0, timeLeft / runTime) * 100}%`, background: timeLeft <= 20 ? RED : ORANGE }} />
        </div>
        <div className="text-center text-[14px] font-bold text-soft">Swipe through the words that add nothing</div>

        {/* The board */}
        <div
          ref={boardRef}
          key={index}
          className="game-pop-in relative min-h-[230px] touch-none rounded-[24px] p-4 select-none"
          style={clay("#1a2030", 6)}
          onPointerDown={onDown}
          onPointerMove={onMove}
          onPointerUp={onUp}
          onPointerCancel={() => { stroke.current = null; setTrail([]); }}
        >
          <div className="flex flex-wrap content-start gap-x-2.5 gap-y-3.5 pt-2">
            {s.chunks.map((w, i) => {
              if (gone[i]) return null;
              const isCut = sliced[i];
              const tile = (extra: React.CSSProperties = {}, cls = "") => (
                <span
                  className={`clay clay-gloss relative inline-block rounded-[14px] px-3.5 py-2.5 text-[17px] font-extrabold whitespace-nowrap ${cls}`}
                  style={{
                    ...clay(isCut ? CORAL : bad === i ? RED : reveal && s.cut[i] ? "#5a2a36" : "#2a3142", 5),
                    color: isCut ? "#0b0e17" : "#f2f4f8",
                    textDecoration: reveal && s.cut[i] ? `wavy underline ${RED}` : undefined,
                    ...extra,
                  }}
                >
                  {w}
                </span>
              );
              return (
                <span
                  key={i}
                  data-chunk={i}
                  className={`relative inline-block ${bad === i ? "game-shake" : "game-pop-in"}`}
                  style={{ animationDelay: bad === i ? undefined : `${i * 0.06}s` }}
                >
                  {isCut ? (
                    <>
                      <span className="invisible">{tile()}</span>
                      <span className="game-split-l absolute inset-0" style={{ clipPath: "polygon(0 0, 58% 0, 42% 100%, 0 100%)" }}>{tile()}</span>
                      <span className="game-split-r absolute inset-0" style={{ clipPath: "polygon(58% 0, 100% 0, 100% 100%, 42% 100%)" }}>{tile()}</span>
                    </>
                  ) : (
                    tile()
                  )}
                </span>
              );
            })}
          </div>

          {/* The blade trail */}
          {trail.length > 1 && (
            <svg className="pointer-events-none absolute inset-0 h-full w-full overflow-visible" aria-hidden="true">
              <polyline points={trail.map((p) => `${p.x},${p.y}`).join(" ")} fill="none" stroke="#fff" strokeOpacity="0.35" strokeWidth="12" strokeLinecap="round" strokeLinejoin="round" style={{ filter: "blur(3px)" }} />
              <polyline points={trail.map((p) => `${p.x},${p.y}`).join(" ")} fill="none" stroke="#fff" strokeWidth="3.5" strokeLinecap="round" strokeLinejoin="round" />
            </svg>
          )}
          {pop && (
            <div key={pop.key} className="game-rise pointer-events-none absolute z-20" style={{ left: pop.x - 20, top: pop.y - 50 }}>
              <PopText size={26} color={SUN}>{pop.text}</PopText>
            </div>
          )}
          {done && clean && (
            <div className="pointer-events-none absolute right-2 bottom-2 z-20">
              <Burst text="CLEAN CUT!" size={120} fill={LIME} tilt={-10} />
            </div>
          )}
          <div className="pointer-events-none absolute top-1/2 left-1/2"><Confetti burst={confetti} count={40} /></div>
        </div>

        {/* Your sentence */}
        <div className="rounded-[18px] px-4 py-3" style={{ ...clay("#1d2410", 4), outline: `2px solid ${LIME}`, outlineOffset: -2 }}>
          <div className="font-mono text-[11px] font-black tracking-wider" style={{ color: LIME }}>YOUR SENTENCE</div>
          <div className="mt-1 text-[16px] font-bold">{sentence(s, reveal ? s.cut : sliced)}</div>
        </div>

        <div className="mt-auto flex flex-col gap-3">
          {(done || tease) && (
            <div className="game-pop-in flex items-center gap-3 rounded-[18px] p-3" style={clay("#151a26", 5)}>
              <Tiko mood={done && clean ? "cheer" : "giggle"} size={46} />
              <p className="text-sm font-semibold">{done ? (clean ? s.why : `Cut: ${s.chunks.filter((_, i) => s.cut[i]).map((w) => `“${w}”`).join(", ")}. ${s.why}`) : tease}</p>
            </div>
          )}
          {done && <ClayButton onClick={next}>{timeLeft <= 0 ? "SEE RESULTS" : "NEXT →"}</ClayButton>}
          {phase === "playing" && (
            // Stuck? Show the answer and move on (no points for it).
            <ClayButton onClick={() => { setCombo(0); finishSentence(false); }} color="#1d2333" text="#c4cad8" className="mx-auto h-11 px-5 text-[15px]">
              Skip →
            </ClayButton>
          )}
        </div>
      </div>

      {phase === "finished" && (
        <>
          <RunOver
            score={you}
            tiko={bot}
            tikoLine={tikoLine}
            stats={[["You", String(you), LIME], ["Tiko", String(bot), VIOLET], ["Clean", String(cleanCount), SUN]]}
            newBest={newBest}
            best={`Best ever: ${records.best("words") ?? you} · best combo ×${bestCombo}`}
            onAgain={restart}
          />
          <div className="pointer-events-none absolute inset-x-0 top-1/3 z-50 flex justify-center"><Confetti burst={winBurst} count={60} /></div>
        </>
      )}
    </main>
  );
}
