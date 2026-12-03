"use client";

import Link from "next/link";
import { useCallback, useEffect, useRef, useState } from "react";
import { api, type SprintBoard, type SprintDone, type SprintLive, type SprintSubject } from "@/lib/api";
import { OptionButton, type Phase } from "@/app/duel/[id]/duel-play";
import { Tiko } from "@/components/tiko";
import { Bolt, Close, Flame, Trophy } from "@/components/icons";
import { ErrorNote, Spinner } from "@/components/ui";
import { DAILY_LOOK } from "@/components/daily-sheet";
import { SUBJECT_LABEL } from "@/lib/subjects";

// Sprint: three minutes, as many questions as you can. Right answers in a
// row build a combo: x2 from the third, x3 from the sixth; a wrong answer
// or a skip resets it. The server checks every answer (sprint_answer,
// 0032_daily_subjects.sql) and keeps a weekly board per subject.

const SUBJECTS: { id: SprintSubject; blurb: string }[] = [
  { id: "aptitude", blurb: "Quick quant and reasoning" },
  { id: "english", blurb: "Words, grammar, idioms" },
  { id: "gk", blurb: "India, science, the world" },
];

type Stage =
  | { k: "pick" }
  | { k: "count"; n: number; subject: SprintSubject }
  | { k: "run"; s: SprintLive; deadline: number }
  | { k: "done"; s: SprintDone };

export function SprintClient() {
  const [subject, setSubject] = useState<SprintSubject>("aptitude");
  const [stage, setStage] = useState<Stage>({ k: "pick" });
  const [boards, setBoards] = useState<Partial<Record<SprintSubject, SprintBoard>>>({});
  const [error, setError] = useState<string | null>(null);

  // This week's board for the subject on show.
  useEffect(() => {
    if (boards[subject]) return;
    let active = true;
    api.sprintBoard(subject).then((b) => active && setBoards((x) => ({ ...x, [subject]: b })), () => {});
    return () => {
      active = false;
    };
  }, [subject, boards]);

  // 3, 2, 1, then the run starts (the clock starts on the server).
  useEffect(() => {
    if (stage.k !== "count") return;
    if (stage.n > 0) {
      const t = setTimeout(() => setStage({ ...stage, n: stage.n - 1 }), 650);
      return () => clearTimeout(t);
    }
    let active = true;
    api
      .sprintStart(stage.subject)
      .then((s) => {
        if (!active) return;
        if (s.done) setStage({ k: "done", s });
        else setStage({ k: "run", s, deadline: performance.now() + s.remaining_ms });
      })
      .catch((e: Error) => {
        if (!active) return;
        setError(e.message);
        setStage({ k: "pick" });
      });
    return () => {
      active = false;
    };
  }, [stage]);

  const finished = useCallback((s: SprintDone) => {
    setStage({ k: "done", s });
    setBoards((b) => ({ ...b, [s.subject]: undefined }));
  }, []);

  if (stage.k === "count") return <Countdown n={stage.n} subject={stage.subject} />;
  if (stage.k === "run") return <Run initial={stage.s} deadline={stage.deadline} onDone={finished} onError={setError} />;
  if (stage.k === "done")
    return (
      <Done
        s={stage.s}
        board={boards[stage.s.subject]}
        onAgain={() => setStage({ k: "count", n: 3, subject: stage.s.subject })}
        onPick={() => setStage({ k: "pick" })}
      />
    );

  const look = DAILY_LOOK[subject];
  const board = boards[subject];
  return (
    <main className="mx-auto flex w-full max-w-xl flex-1 flex-col gap-5 px-4 pt-5 pb-10">
      <div className="flex items-center justify-between">
        <Link href="/" aria-label="Back to home" className="flex size-11 items-center justify-center rounded-full border border-line bg-surface hover:bg-raised">
          <Close size={18} strokeWidth={2.2} />
        </Link>
        <span className="rounded-full border border-line bg-surface px-3 py-1.5 font-mono text-[11px] font-bold tracking-wider text-muted">WEEKLY BOARD</span>
      </div>

      <div className="flex items-end gap-3">
        <Tiko mood="point" size={70} />
        <div className="flex flex-col gap-1 pb-1">
          <span className="-rotate-2 self-start rounded-md bg-orange px-1.5 py-0.5 font-mono text-[10px] font-black tracking-wider text-ink">3 MINUTES</span>
          <h1 className="font-display text-[30px] leading-none font-bold">Sprint</h1>
          <p className="text-[14px] text-muted">As many as you can. Three right in a row doubles your points.</p>
        </div>
      </div>

      {error && <ErrorNote message={error} />}

      <div role="radiogroup" aria-label="Subject" className="grid grid-cols-3 gap-2">
        {SUBJECTS.map((s) => {
          const on = s.id === subject;
          const l = DAILY_LOOK[s.id];
          return (
            <button
              key={s.id}
              role="radio"
              aria-checked={on}
              onClick={() => setSubject(s.id)}
              className={`pressable flex flex-col items-start gap-1 rounded-2xl border-2 p-3 text-left transition-colors ${on ? `${l.fill} ${l.pop}` : `border-line bg-surface [--pop:#0b0e17] hover:border-line-strong`}`}
            >
              <span className={`font-mono text-lg font-black ${on ? "" : l.text}`}>{l.glyph}</span>
              <span className="font-display text-[15px] font-bold">{SUBJECT_LABEL[s.id]}</span>
              <span className={`text-[11px] leading-snug font-semibold ${on ? "opacity-75" : "text-muted"}`}>{s.blurb}</span>
            </button>
          );
        })}
      </div>

      <div className="grid grid-cols-3 gap-2 text-center">
        {[
          ["×1", "1-2 in a row"],
          ["×2", "3-5 in a row"],
          ["×3", "6+ in a row"],
        ].map(([m, t], i) => (
          <div key={m} className="rounded-xl border border-line bg-surface px-2 py-2.5">
            <div className={`flex items-center justify-center gap-0.5 font-display text-lg font-black ${i === 0 ? "text-soft" : i === 1 ? "text-orange" : "text-red"}`}>
              {i > 0 && <Flame size={15} strokeWidth={2.4} />}
              {m}
            </div>
            <div className="text-[11px] text-muted">{t}</div>
          </div>
        ))}
      </div>

      <button
        onClick={() => {
          setError(null);
          setStage({ k: "count", n: 3, subject });
        }}
        className={`pressable flex h-14 items-center justify-center gap-2 rounded-2xl bg-text text-[17px] font-bold text-ink ${look.pop}`}
      >
        <Bolt size={19} strokeWidth={2.4} />
        Start {SUBJECT_LABEL[subject]} sprint
      </button>

      <WeekBoard board={board} subject={subject} />
    </main>
  );
}

function Countdown({ n, subject }: { n: number; subject: SprintSubject }) {
  const look = DAILY_LOOK[subject];
  return (
    <main className="grid flex-1 place-items-center">
      <div className="flex flex-col items-center gap-4">
        <span className={`font-mono text-[12px] font-bold tracking-[0.2em] ${look.text}`}>{SUBJECT_LABEL[subject].toUpperCase()} SPRINT</span>
        <span key={n} className="font-display text-[110px] leading-none font-black motion-safe:animate-stamp" style={{ ["--tilt" as string]: "0deg" }}>
          {n > 0 ? n : "GO!"}
        </span>
      </div>
    </main>
  );
}

function Run({
  initial,
  deadline,
  onDone,
  onError,
}: {
  initial: SprintLive;
  deadline: number;
  onDone: (s: SprintDone) => void;
  onError: (m: string) => void;
}) {
  const [s, setS] = useState(initial);
  const [phase, setPhase] = useState<Phase>("question");
  const [chosen, setChosen] = useState<number | null>(null);
  const [result, setResult] = useState<{ correct: boolean; correct_idx: number } | null>(null);
  const [pop, setPop] = useState<{ key: number; text: string; good: boolean } | null>(null);
  const [left, setLeft] = useState(() => Math.max(0, deadline - performance.now()));
  const ending = useRef(false);
  const [total] = useState(() => Math.max(1, initial.remaining_ms));

  const end = useCallback(() => {
    if (ending.current) return;
    ending.current = true;
    api.sprintFinish(s.run_id).then((x) => x.done && onDone(x), (e: Error) => onError(e.message));
  }, [s.run_id, onDone, onError]);

  useEffect(() => {
    const id = setInterval(() => {
      const l = Math.max(0, deadline - performance.now());
      setLeft(l);
      if (l <= 0) end();
    }, 100);
    return () => clearInterval(id);
  }, [deadline, end]);

  const answer = useCallback(
    async (choice: number | null) => {
      if (phase !== "question" || !s.question || ending.current) return;
      setChosen(choice);
      setPhase("submitting");
      try {
        const r = await api.sprintAnswer(s.run_id, s.question.idx, choice);
        if (r.state.done) return onDone(r.state);
        if (r.result && !r.result.skipped) {
          setResult({ correct: r.result.correct, correct_idx: r.result.correct_idx });
          setPhase("reveal");
          setPop({ key: Date.now(), text: r.result.correct ? `+${r.result.points}` : "✕", good: r.result.correct });
          // A short look at the answer, quicker when you got it right.
          await new Promise((res) => setTimeout(res, r.result!.correct ? 320 : 700));
        }
        setS(r.state);
        setChosen(null);
        setResult(null);
        setPhase("question");
      } catch (e) {
        onError((e as Error).message);
        setPhase("question");
      }
    },
    [phase, s, onDone, onError],
  );

  // Keys 1-4 / A-D answer, S skips.
  useEffect(() => {
    const handler = (e: KeyboardEvent) => {
      const k = e.key.toLowerCase();
      const i = "1234".indexOf(k) >= 0 ? "1234".indexOf(k) : "abcd".indexOf(k);
      if (i >= 0) answer(i);
      else if (k === "s") answer(null);
    };
    window.addEventListener("keydown", handler);
    return () => window.removeEventListener("keydown", handler);
  }, [answer]);

  const look = DAILY_LOOK[s.subject];
  const mult = s.combo >= 6 ? 3 : s.combo >= 3 ? 2 : 1;
  const toNext = s.combo >= 6 ? 0 : s.combo >= 3 ? 6 - s.combo : 3 - s.combo;
  const urgent = left < 15_000;
  const secs = Math.ceil(left / 1000);
  const q = s.question;

  return (
    <main className="mx-auto flex w-full max-w-xl flex-1 flex-col gap-4 px-4 pt-4 pb-6">
      <div className="flex items-center justify-between gap-3">
        <button onClick={end} aria-label="End sprint" className="flex size-10 items-center justify-center rounded-full border border-line bg-surface hover:bg-raised">
          <Close size={16} strokeWidth={2.2} />
        </button>
        <span className={`font-mono text-2xl font-black tabular-nums ${urgent ? "text-orange motion-safe:animate-pulse" : "text-text"}`}>
          {Math.floor(secs / 60)}:{String(secs % 60).padStart(2, "0")}
        </span>
        <span className="relative flex items-baseline gap-1">
          <span key={s.score} className={`font-display text-3xl font-black tabular-nums motion-safe:animate-pop ${look.text}`}>
            {s.score}
          </span>
          {pop && (
            <span
              key={pop.key}
              className={`pointer-events-none absolute -top-6 right-0 font-display text-lg font-black motion-safe:animate-rise ${pop.good ? "text-lime" : "text-red"}`}
            >
              {pop.text}
            </span>
          )}
        </span>
      </div>

      {/* The fuse: one bar for the whole run. */}
      <div className="h-3 overflow-hidden rounded-full bg-line" role="progressbar" aria-label="Time left" aria-valuemin={0} aria-valuemax={180} aria-valuenow={secs}>
        <div
          className={`h-full rounded-full bg-[repeating-linear-gradient(90deg,transparent_0_12px,rgb(11_14_23/0.4)_12px_14px)] transition-[width] duration-100 ${urgent ? "bg-orange" : "bg-lime"}`}
          style={{ width: `${(left / total) * 100}%` }}
        />
      </div>

      {/* The combo: flames for the multiplier, dots to the next one. */}
      <div className="flex items-center justify-between rounded-2xl border border-line bg-surface px-3.5 py-2.5">
        <span className="flex items-center gap-1.5">
          {[1, 2, 3].map((m) => (
            <Flame
              key={m}
              size={m <= mult ? 20 : 16}
              strokeWidth={2.4}
              className={`transition-all ${m <= mult ? (m === 3 ? "text-red motion-safe:animate-wiggle" : m === 2 ? "text-orange" : "text-soft") : "text-line-strong"}`}
            />
          ))}
          <span key={mult} className={`ml-1 font-display text-lg font-black motion-safe:animate-pop ${mult === 3 ? "text-red" : mult === 2 ? "text-orange" : "text-soft"}`}>
            ×{mult}
          </span>
        </span>
        <span className="text-xs font-semibold text-muted">
          {s.combo > 0 ? `${s.combo} in a row` : "Get 3 in a row for ×2"}
          {toNext > 0 && s.combo > 0 ? ` · ${toNext} to ×${mult + 1}` : ""}
        </span>
      </div>

      {q ? (
        <div key={q.idx} className="flex flex-1 flex-col gap-4 motion-safe:animate-enter-right">
          <div className="flex flex-wrap gap-2">
            <span className="rounded-lg bg-raised px-2.5 py-1 text-xs font-semibold text-soft">{q.topic}</span>
            <span className="rounded-lg bg-raised px-2.5 py-1 font-mono text-xs font-semibold text-faint">#{q.idx + 1}</span>
          </div>
          <p className="text-lg leading-relaxed font-semibold whitespace-pre-line">{q.body}</p>
          <div className="mt-auto flex flex-col gap-2.5 pt-2 sm:mt-2">
            {q.options.map((text, i) => (
              <OptionButton key={i} index={i} text={text} phase={phase} chosen={chosen} result={result} onPick={() => answer(i)} />
            ))}
            <button
              onClick={() => answer(null)}
              disabled={phase !== "question"}
              className="h-11 rounded-xl text-sm font-semibold text-muted hover:text-text disabled:opacity-50"
            >
              Skip (resets the combo)
            </button>
          </div>
        </div>
      ) : (
        <Spinner label="Next question" />
      )}
    </main>
  );
}

function Done({ s, board, onAgain, onPick }: { s: SprintDone; board?: SprintBoard; onAgain: () => void; onPick: () => void }) {
  const look = DAILY_LOOK[s.subject];
  const pb = s.score > 0 && (s.best_before === null || s.score > s.best_before);
  const acc = s.answered ? Math.round((100 * s.correct) / s.answered) : 0;
  const [b, setB] = useState<SprintBoard | undefined>(board);
  useEffect(() => {
    let active = true;
    api.sprintBoard(s.subject).then((x) => active && setB(x), () => {});
    return () => {
      active = false;
    };
  }, [s.subject]);
  return (
    <main className="mx-auto flex w-full max-w-xl flex-1 flex-col items-center gap-4 px-4 pt-8 pb-10">
      <span className="rotate-[-6deg] rounded-xl bg-orange px-4 py-2 font-display text-3xl font-black text-ink motion-safe:animate-stamp" style={{ ["--tilt" as string]: "-6deg" }}>
        TIME!
      </span>
      <div className="flex flex-col items-center">
        <span className={`font-mono text-[11px] font-bold tracking-[0.2em] ${look.text}`}>{SUBJECT_LABEL[s.subject].toUpperCase()} SPRINT</span>
        <span className={`font-display text-[72px] leading-none font-black tabular-nums ${look.text}`}>{s.score}</span>
        {pb && (
          <span className="mt-2 rotate-[-3deg] rounded-md bg-[#ffd66b] px-2 py-0.5 font-mono text-[12px] font-black text-ink motion-safe:animate-pop" style={{ animationDelay: "400ms" }}>
            NEW BEST
          </span>
        )}
      </div>
      <div className="grid w-full grid-cols-3 gap-2">
        {[
          ["Right", `${s.correct}/${s.answered}`],
          ["Accuracy", `${acc}%`],
          ["Best combo", `${s.best_combo}`],
        ].map(([l, v]) => (
          <div key={l} className="rounded-2xl border border-line bg-surface py-3 text-center">
            <div className="text-xs font-semibold text-muted">{l}</div>
            <div className="font-mono text-2xl font-black">{v}</div>
          </div>
        ))}
      </div>
      {s.week_rank && (
        <p className="text-sm text-soft">
          <Trophy size={14} className="mr-1 inline text-[#ffd66b]" />
          <span className="font-bold text-text">#{s.week_rank}</span> of {s.week_players} this week
        </p>
      )}
      <div className="flex w-full gap-2.5">
        <button onClick={onAgain} className={`pressable flex h-14 flex-1 items-center justify-center gap-2 rounded-2xl bg-text text-base font-bold text-ink ${look.pop}`}>
          <Bolt size={18} strokeWidth={2.4} />
          Again
        </button>
        <button onClick={onPick} className="pressable h-14 rounded-2xl border-2 border-line bg-surface px-5 text-base font-bold [--pop:#0b0e17]">
          Subject
        </button>
      </div>
      <WeekBoard board={b} subject={s.subject} />
    </main>
  );
}

function WeekBoard({ board, subject }: { board?: SprintBoard; subject: SprintSubject }) {
  const look = DAILY_LOOK[subject];
  if (!board) return null;
  return (
    <section className="flex w-full flex-col gap-2 rounded-[20px] border-2 border-line bg-surface p-4" aria-label="This week's board">
      <div className="flex items-baseline justify-between">
        <span className="font-mono text-[11px] font-bold tracking-wider text-faint">THIS WEEK · {SUBJECT_LABEL[subject].toUpperCase()}</span>
        {board.best_ever !== null && <span className="text-xs text-muted">Your best ever: {board.best_ever}</span>}
      </div>
      {board.top.length === 0 ? (
        <p className="text-sm text-muted">No one yet this week. Set the score to beat.</p>
      ) : (
        <ol className="flex flex-col gap-1">
          {board.top.map((r) => (
            <li key={`${r.rank}-${r.name}`} className={`flex items-center gap-2.5 rounded-xl px-3 py-1.5 text-sm ${r.is_me ? look.fill : "bg-ink/60"}`}>
              <span className="w-5 font-mono text-xs font-black">{r.rank}</span>
              <span className="flex-1 truncate font-semibold">{r.is_me ? "You" : r.name}</span>
              <span className="font-mono font-black">{r.score}</span>
            </li>
          ))}
        </ol>
      )}
      {board.me && !board.top.some((r) => r.is_me) && (
        <p className="text-xs text-muted">
          You: #{board.me.rank} with {board.me.score}
        </p>
      )}
    </section>
  );
}
