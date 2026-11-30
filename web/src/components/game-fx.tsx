"use client";

import Link from "next/link";
import { useMemo, type ReactNode } from "react";
import { Close } from "@/components/icons";

// Effects shared by the mind games: confetti, a starburst sticker, points
// that pop, a vibration helper, best scores and the soft 3D clay look.
// Animations live in globals.css (game-*, clay-*) and are skipped for
// people who prefer reduced motion.

export const INK = "#0b0e17";
export const SUN = "#ffd66b";
export const PINK = "#ff8ad1";
export const CYAN = "#5ce1e6";

// A short vibration on phones that support it (Android browsers).
export function buzz(pattern: number | number[]) {
  try {
    if (typeof navigator !== "undefined" && "vibrate" in navigator) navigator.vibrate(pattern);
  } catch {}
}

const CONFETTI = ["#c8f135", "#ff8a4c", "#a594ff", CYAN, SUN, PINK];

// A small seeded random, so a burst looks the same if it re-renders.
function seeded(seed: number) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

// Confetti from the middle of its box. Re-mounts (and fires) when `burst` changes.
export function Confetti({ burst, count = 36 }: { burst: number; count?: number }) {
  const pieces = useMemo(() => {
    const random = seeded(burst * 7919 + count);
    return burst === 0
        ? []
        : Array.from({ length: count }, (_, i) => {
            const a = -Math.PI * random();
            const v = 140 + random() * 220;
            return {
              key: `${burst}-${i}`,
              dx: Math.cos(a) * v,
              dy: Math.sin(a) * v + 260,
              rot: (random() - 0.5) * 900,
              size: 6 + random() * 6,
              round: random() > 0.5,
              color: CONFETTI[i % CONFETTI.length],
              delay: random() * 0.08,
            };
          });
  }, [burst, count]);
  return (
    <div className="pointer-events-none absolute top-1/2 left-1/2 z-30" aria-hidden="true">
      {pieces.map((p) => (
        <span
          key={p.key}
          className="game-confetti absolute block"
          style={{
            width: p.size,
            height: p.round ? p.size : p.size * 1.8,
            borderRadius: p.round ? "50%" : 2,
            background: p.color,
            animationDelay: `${p.delay}s`,
            ["--dx" as string]: `${p.dx}px`,
            ["--dy" as string]: `${p.dy}px`,
            ["--rot" as string]: `${p.rot}deg`,
          }}
        />
      ))}
    </div>
  );
}

// A comic starburst with a word on it.
export function Burst({ text, size = 130, fill = SUN, tilt = -8 }: { text: string; size?: number; fill?: string; tilt?: number }) {
  const pts = Array.from({ length: 28 }, (_, i) => {
    const a = (i / 28) * 2 * Math.PI - Math.PI / 2, r = i % 2 ? 36 : 50;
    return `${50 + Math.cos(a) * r},${50 + Math.sin(a) * r}`;
  }).join(" ");
  return (
    <div className="game-slam relative" style={{ width: size, height: size, ["--tilt" as string]: `${tilt}deg`, filter: "drop-shadow(0 10px 12px rgb(0 0 0 / 0.4))" }}>
      <svg viewBox="-6 -6 112 112" width={size} height={size} className="absolute inset-0">
        <defs>
          <radialGradient id={`burst-${fill.slice(1)}`} cx="40%" cy="30%" r="70%">
            <stop offset="0" stopColor={mix(fill, "#ffffff", 0.45)} />
            <stop offset="0.55" stopColor={fill} />
            <stop offset="1" stopColor={mix(fill, "#000000", 0.18)} />
          </radialGradient>
        </defs>
        <polygon points={pts} fill={mix(fill, "#000000", 0.4)} transform="translate(0 6)" />
        <polygon points={pts} fill={`url(#burst-${fill.slice(1)})`} stroke="rgb(255 255 255 / 0.35)" strokeWidth="1.5" />
      </svg>
      <div className="absolute inset-0 grid place-items-center text-center font-display leading-none font-black text-ink" style={{ fontSize: size * 0.14 }}>
        {text}
      </div>
    </div>
  );
}

// Big outlined text, like a score popping out of a hit.
export function PopText({ children, color = "#c8f135", size = 28, className = "" }: { children: ReactNode; color?: string; size?: number; className?: string }) {
  return (
    <span
      className={`font-display font-black whitespace-nowrap ${className}`}
      style={{ fontSize: size, color, WebkitTextStroke: `2px ${INK}`, paintOrder: "stroke fill", textShadow: `3px 3px 0 ${INK}` }}
    >
      {children}
    </span>
  );
}

// The top bar every mind game shares.
export function GameTopBar({ title, right }: { title: string; right?: ReactNode }) {
  return (
    <div className="flex w-full items-center justify-between">
      <Link
        href="/games"
        aria-label="Leave game"
        className="flex size-11 items-center justify-center rounded-full border border-line bg-surface text-text hover:bg-raised hover:text-text"
      >
        <Close size={18} strokeWidth={2.2} />
      </Link>
      <div className="font-display text-[17px] font-black">{title}</div>
      <div className="flex min-w-11 justify-end">{right}</div>
    </div>
  );
}

// Blends one hex colour towards another (t from 0 to 1).
export function mix(a: string, b: string, t: number) {
  const p = (h: string) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16));
  const [x, y] = [p(a), p(b)];
  return `#${x.map((v, i) => Math.round(v + (y[i] - v) * t).toString(16).padStart(2, "0")).join("")}`;
}

// Soft 3D clay: lighter on top, a shade pooling at the bottom, a thick
// rounded underside and a soft shadow. Add className "clay clay-gloss" for
// the glossy strip and "clay-press" for buttons that squash.
export const clay = (color: string, depth = 6) => ({
  background: `linear-gradient(180deg, ${mix(color, "#ffffff", 0.3)} 0%, ${color} 55%, ${mix(color, "#000000", 0.1)} 100%)`,
  boxShadow: [
    "inset 0 1.5px 0 rgb(255 255 255 / 0.55)",
    "inset 0 -6px 10px rgb(0 0 0 / 0.22)",
    `0 ${depth}px 0 ${mix(color, "#000000", 0.4)}`,
    `0 ${depth + 6}px 18px rgb(0 0 0 / 0.4)`,
  ].join(", "),
});

// A glossy clay sphere.
export function ClayBall({ color, size = 48, floor = true, children }: { color: string; size?: number; floor?: boolean; children?: ReactNode }) {
  return (
    <span className="relative inline-grid shrink-0 place-items-center" style={{ width: size, height: size }}>
      {floor && <span className="absolute rounded-[50%]" style={{ width: size * 0.8, height: size * 0.22, bottom: -size * 0.12, background: "rgb(0 0 0 / 0.45)", filter: `blur(${size * 0.06}px)` }} />}
      <span
        className="absolute inset-0 rounded-full"
        style={{
          background: `radial-gradient(circle at 34% 28%, ${mix(color, "#ffffff", 0.5)} 0%, ${color} 45%, ${mix(color, "#000000", 0.42)} 100%)`,
          boxShadow: `inset 0 -${size * 0.06}px ${size * 0.1}px ${mix(color, "#000000", 0.5)}66`,
        }}
      />
      <span className="absolute rounded-[50%]" style={{ width: size * 0.3, height: size * 0.17, left: size * 0.19, top: size * 0.17, background: "rgb(255 255 255 / 0.75)", transform: "rotate(-28deg)", filter: `blur(${size * 0.02}px)` }} />
      <span className="relative">{children}</span>
    </span>
  );
}

// Best scores on this device. Higher wins unless lowerWins.
export const records = {
  best(key: string): number | null {
    try {
      const v = Number(localStorage.getItem(`games.best.${key}`));
      return v > 0 ? v : null;
    } catch {
      return null;
    }
  },
  submit(key: string, value: number, lowerWins = false): boolean {
    const old = records.best(key);
    const better = old === null || (lowerWins ? value < old : value > old);
    try {
      if (better) localStorage.setItem(`games.best.${key}`, String(value));
    } catch {}
    return better;
  },
  count(key: string): number {
    try {
      return Number(localStorage.getItem(`games.count.${key}`)) || 0;
    } catch {
      return 0;
    }
  },
  bump(key: string) {
    try {
      localStorage.setItem(`games.count.${key}`, String(records.count(key) + 1));
    } catch {}
  },
};
