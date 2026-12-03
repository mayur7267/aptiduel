"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState, useSyncExternalStore } from "react";
import { api, type DailyToday, type Duel } from "@/lib/api";
import { untilIstMidnight } from "@/lib/format";
import { Tiko } from "@/components/tiko";
import { TodaySheet } from "@/components/daily-sheet";
import { ErrorNote, Spinner } from "@/components/ui";

const subscribeMinute = (cb: () => void) => {
  const t = setInterval(cb, 20_000);
  return () => clearInterval(t);
};
const currentMinute = () => Math.floor(Date.now() / 60_000);

// The Daily page. With today's sheet (0032): every subject's Daily and the
// Daily Puzzle, each one tap. On an older server, today's one Daily: a
// finished run opens its result; otherwise you see what it is and press
// Start, since the clock begins as soon as the first question opens.
export function DailyStart() {
  const router = useRouter();
  const [today, setToday] = useState<DailyToday | null | undefined>(undefined);
  const [ready, setReady] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [attempt, setAttempt] = useState(0);
  const minute = useSyncExternalStore(subscribeMinute, currentMinute, () => 0);

  useEffect(() => {
    let active = true;
    api
      .dailyToday()
      .then(async (t) => {
        if (!active) return;
        setToday(t);
        if (t) return;
        const me = await api.getMe();
        if (!active) return;
        if (me.quests.daily === 0) return setReady(true);
        const d: Duel = await api.getDuel((await api.dailyChallenge()).duel_id);
        if (active) router.replace(d.me.finished ? `/duel/${d.id}/result` : `/duel/${d.id}`);
      })
      .catch((e: Error) => active && setError(e.message));
    return () => {
      active = false;
      // Next keeps this page mounted (hidden); load fresh when shown again.
      setReady(false);
      setBusy(false);
      setToday(undefined);
    };
  }, [router, attempt]);

  async function start() {
    setBusy(true);
    try {
      const { duel_id } = await api.dailyChallenge();
      router.push(`/duel/${duel_id}`);
    } catch (e) {
      setError((e as Error).message);
      setBusy(false);
    }
  }

  if (error) return <ErrorNote message={error} onRetry={() => (setError(null), setAttempt((n) => n + 1))} />;
  if (today === undefined && !ready) return <Spinner label="Opening Daily set" />;

  if (today) {
    return (
      <div className="flex flex-col gap-4">
        <div className="flex items-end gap-3">
          <Tiko mood="wave" size={64} />
          <div className="flex flex-col gap-1 pb-1">
            <h1 className="font-display text-2xl font-bold">Daily set</h1>
            <p className="text-[14px] text-muted">
              Four subjects and a puzzle. Five questions each, easy to hard, the same for everyone. One try each.
            </p>
          </div>
        </div>
        <TodaySheet today={today} big resetsIn={untilIstMidnight(minute * 60_000)} />
        <p className="text-center text-[13px] text-faint">Any one Daily keeps your streak alive.</p>
      </div>
    );
  }

  return (
    <div className="flex flex-col items-start gap-4 rounded-[22px] border-2 border-violet-strong bg-[linear-gradient(150deg,#251f4a_0%,#151a26_70%)] p-6">
      <Tiko mood="wave" size={76} />
      <div className="flex flex-col gap-1.5">
        <h1 className="font-display text-2xl font-bold">Today&apos;s Daily Challenge</h1>
        <p className="text-[15px] text-violet-soft/80">
          5 questions, the same for everyone today. You get one try, and the clock starts when you press Start.
        </p>
      </div>
      <button
        onClick={start}
        disabled={busy}
        className="h-12 rounded-2xl bg-text px-6 text-[15px] font-bold text-ink hover:bg-soft disabled:opacity-70"
      >
        {busy ? "Starting…" : "Start"}
      </button>
    </div>
  );
}
