"use client";

import { useEffect, useRef, useState } from "react";
import { ClayBall, CYAN, PINK, SUN, buzz, clay } from "@/components/game-fx";
import { ClayBulb } from "@/components/game-icons";
import { layout, wires, type GatePuzzle, type Piece } from "@/lib/games/gates";

// A gate circuit to solve: switches (1 or 0) at the top, empty boxes for
// AND / OR, round wire sockets for NOT, and a bulb. Drag gates from the
// tray (or tap a gate, then a spot). Wires glow live as 1s flow through.
// The parent owns `place` (slot -> tray piece) and decides what lit or
// all-placed-but-dark means. Same board as the iOS app (GateBoard.swift).

export const POWER = "#ffd84a";
const GATE_COLOR: Record<Piece, string> = { AND: CYAN, OR: "#ff8a4c", NOT: PINK };
const BOX_W = 66, BOX_H = 42, SOCKET = 32, BULB = 84, TRAY_H = 90, TOP = 22;

export const gatesOf = (p: GatePuzzle, place: (number | null)[]) => place.map((k) => (k === null ? null : p.pieces[k]));

export function GateBoard({
  puzzle, place, onPlace, active, maxGap = 100, shake = 0,
}: { puzzle: GatePuzzle; place: (number | null)[]; onPlace: (next: (number | null)[]) => void; active: boolean; maxGap?: number; shake?: number }) {
  const [selected, setSelected] = useState<number | null>(null);
  const [drag, setDrag] = useState<{ piece: number; x: number; y: number } | null>(null);
  const [hover, setHover] = useState<number | null>(null);
  const [nudge, setNudge] = useState<string | null>(null);
  const [width, setWidth] = useState(360);
  const ref = useRef<HTMLDivElement>(null);
  const press = useRef<{ piece: number; x: number; y: number; moved: boolean } | null>(null);

  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    const ro = new ResizeObserver(() => setWidth(el.clientWidth));
    ro.observe(el);
    return () => ro.disconnect();
  }, []);

  const B = puzzle.boxes.length;
  const slots = B + puzzle.sockets.length;
  const gates = gatesOf(puzzle, place);
  const vals = wires(puzzle, gates);
  const lit = vals[0] === true;
  const allPlaced = puzzle.pieces.every((_, k) => place.includes(k));
  const isBox = (s: number) => s < B;
  const slotOf = (k: number) => {
    const s = place.indexOf(k);
    return s >= 0 ? s : null;
  };

  // Geometry.
  const lay = layout(puzzle);
  const gap = Math.min(maxGap, lay.rows <= 3 ? 112 : 100);
  const H = TOP + (lay.rows - 1) * gap + BOX_H / 2 + 56 + BULB * 0.75 + TRAY_H;
  const trayTop = H - TRAY_H;
  const X = (f: number) => 28 + f * (width - 56);
  const Y = (row: number) => TOP + row * gap;
  const center = (i: number) => ({ x: X(lay.x[i]), y: Y(lay.row[i]) });
  const bottom = (i: number) => center(i).y + (puzzle.nodes[i].kind === "in" ? 17 : BOX_H / 2);
  const bulbC = { x: X(lay.x[0]), y: Y(lay.rows - 1) + BOX_H / 2 + 56 + BULB * 0.3 };
  const bulbTop = bulbC.y - BULB * 0.36;
  const elbow = (c: number) => Y(lay.row[lay.parent[c]]) - BOX_H / 2 - 14;
  const pinX = (c: number) => center(lay.parent[c]).x + lay.side[c] * BOX_W * 0.26;
  const socketPt = (node: number) => {
    const end = node === 0 ? bulbTop : elbow(node);
    return { x: center(node).x, y: (bottom(node) + end) / 2 };
  };
  const slotPt = (s: number) => (isBox(s) ? center(puzzle.boxes[s]) : socketPt(puzzle.sockets[s - B]));
  const chipW = Math.min(66, (width - 48) / puzzle.pieces.length - 8);
  const trayPt = (k: number) => ({ x: 24 + ((width - 48) / puzzle.pieces.length) * (k + 0.5), y: trayTop + TRAY_H / 2 });
  const sockAt = new Map(puzzle.sockets.map((n, j) => [n, B + j]));

  function say(text: string) {
    setNudge(text);
    setTimeout(() => setNudge((n) => (n === text ? null : n)), 1600);
  }

  function put(k: number, s: number) {
    const gate = puzzle.pieces[k];
    setSelected(null);
    if ((gate === "NOT") === isBox(s)) {
      say(gate === "NOT" ? "NOT goes on a round socket ⚪️" : `${gate} goes in a box 🔲`);
      buzz([15, 40, 15]);
      return;
    }
    const next = [...place];
    const from = next.indexOf(k);
    if (from >= 0) next[from] = next[s]; // swap with whatever was there
    next[s] = k;
    buzz(18);
    onPlace(next);
  }

  function unplace(k: number) {
    const s = slotOf(k);
    if (s === null) return;
    const next = [...place];
    next[s] = null;
    setSelected(null);
    buzz(8);
    onPlace(next);
  }

  // Pointer handling: a short press is a tap, a move is a drag.
  const local = (e: React.PointerEvent) => {
    const r = ref.current!.getBoundingClientRect();
    return { x: e.clientX - r.left, y: e.clientY - r.top };
  };
  const nearest = (pt: { x: number; y: number }) => {
    let bs = -1, bd = 1e9;
    for (let s = 0; s < slots; s++) {
      const q = slotPt(s), d = Math.hypot(q.x - pt.x, q.y - pt.y);
      if (d < bd) { bd = d; bs = s; }
    }
    return bd < 46 ? bs : null;
  };
  function onDown(e: React.PointerEvent, k: number) {
    if (!active) return;
    (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
    const p = local(e);
    press.current = { piece: k, x: p.x, y: p.y, moved: false };
  }
  function onMove(e: React.PointerEvent) {
    const pr = press.current;
    if (!pr) return;
    const p = local(e);
    if (!pr.moved && Math.hypot(p.x - pr.x, p.y - pr.y) < 6) return;
    if (!pr.moved) { pr.moved = true; setSelected(null); buzz(10); }
    setDrag({ piece: pr.piece, x: p.x, y: p.y - 16 });
    const h = nearest(p);
    if (h !== hover) { setHover(h); if (h !== null) buzz(5); }
  }
  function onUp(e: React.PointerEvent) {
    const pr = press.current;
    press.current = null;
    setDrag(null);
    setHover(null);
    if (!pr || !active) return;
    if (!pr.moved) {
      const k = pr.piece;
      if (selected !== null && selected !== k && slotOf(k) !== null) put(selected, slotOf(k)!);
      else if (slotOf(k) !== null && selected === null) unplace(k);
      else { setSelected(selected === k ? null : k); buzz(8); }
      return;
    }
    const p = local(e);
    const h = nearest(p);
    if (h !== null) put(pr.piece, h);
    else if (p.y > trayTop - 10 && slotOf(pr.piece) !== null) unplace(pr.piece);
  }

  const wanted = drag ? puzzle.pieces[drag.piece] : selected !== null ? puzzle.pieces[selected] : null;

  // Wires: one path per node, split at its socket if it has one.
  const paths: { d: string; v: boolean | null; key: string }[] = [];
  puzzle.nodes.forEach((_, i) => {
    const post = vals[i];
    const s = sockAt.get(i);
    const raw = s !== undefined && gates[s] === "NOT" && post !== null ? !post : post;
    const x0 = center(i).x, b = bottom(i);
    const tail = i === 0 ? `L${x0},${bulbTop}` : `L${x0},${elbow(i)} L${pinX(i)},${elbow(i)} L${pinX(i)},${elbow(i) + 14}`;
    if (s !== undefined) {
      const sy = socketPt(i).y;
      paths.push({ d: `M${x0},${b} L${x0},${sy}`, v: raw, key: `${i}a` });
      paths.push({ d: `M${x0},${sy} ${tail}`, v: post, key: `${i}b` });
    } else paths.push({ d: `M${x0},${b} ${tail}`, v: post, key: `${i}` });
  });

  return (
    <div ref={ref} className="relative w-full touch-none select-none" style={{ height: H }}>
      <svg className="pointer-events-none absolute inset-0 overflow-visible" width={width} height={H} aria-hidden="true">
        <defs>
          <filter id="wire-glow" x="-20%" y="-20%" width="140%" height="140%"><feGaussianBlur stdDeviation="4" /></filter>
        </defs>
        {paths.map((w) => (
          <g key={w.key} fill="none" strokeLinecap="round" strokeLinejoin="round">
            <path d={w.d} stroke="rgb(0 0 0 / 0.45)" strokeWidth="10" />
            {w.v === true ? (
              <>
                <path d={w.d} stroke={POWER} strokeOpacity="0.7" strokeWidth="9" filter="url(#wire-glow)" />
                <path d={w.d} stroke={POWER} strokeWidth="5.5" />
                <path d={w.d} stroke="#fff" strokeOpacity="0.85" strokeWidth="2.5" strokeDasharray="3 14" className="game-flow" />
              </>
            ) : w.v === false ? (
              <path d={w.d} stroke="#4a5266" strokeWidth="5.5" />
            ) : (
              <path d={w.d} stroke="#3a4256" strokeWidth="4" strokeDasharray="6 7" />
            )}
          </g>
        ))}
      </svg>

      {puzzle.nodes.map((n, i) =>
        n.kind === "in" ? (
          <div
            key={i}
            aria-label={`Switch ${n.v ? "on, 1" : "off, 0"}`}
            className="clay clay-gloss absolute grid place-items-center rounded-[11px] font-mono text-[17px] font-black"
            style={{ ...clay(n.v ? POWER : "#1d2333", 4), left: center(i).x - 21, top: center(i).y - 17, width: 42, height: 34, color: n.v ? "#0b0e17" : "#a6aec0", filter: n.v ? `drop-shadow(0 0 8px ${POWER}88)` : undefined }}
          >
            {n.v ? 1 : 0}
          </div>
        ) : null,
      )}

      {[...Array(slots).keys()].map((s) => {
        const p = slotPt(s);
        const fits = wanted !== null && (wanted === "NOT") !== isBox(s);
        const glow = hover === s || (fits && place[s] === null);
        const box = isBox(s);
        const w = box ? BOX_W : SOCKET, h = box ? BOX_H : SOCKET;
        return (
          <button
            key={s}
            aria-label={box ? "Gate box" : "Wire socket"}
            onClick={() => selected !== null && active && put(selected, s)}
            className={`absolute grid place-items-center font-display text-lg font-black transition-transform ${hover === s ? "scale-110" : ""}`}
            style={{
              left: p.x - w / 2, top: p.y - h / 2, width: w, height: h,
              borderRadius: box ? 13 : "50%",
              background: "radial-gradient(circle at 50% 30%, #0b0e17, #151a26)",
              border: `${glow ? 2.5 : 1.5}px dashed ${glow ? (box ? "#c8f135" : PINK) : "#3a4256"}`,
              color: glow ? "#c8f135" : "#8089a0",
            }}
          >
            {box ? "?" : ""}
          </button>
        );
      })}

      <div
        key={`bulb${shake}`}
        className={`absolute transition-transform duration-300 ${shake ? "game-shake" : ""}`}
        style={{ left: bulbC.x - BULB / 2, top: bulbC.y - BULB / 2, transform: lit ? "scale(1.12)" : undefined }}
        aria-label={lit ? "Bulb lit" : "Bulb dark"}
      >
        <ClayBulb size={BULB} lit={lit} />
      </div>

      {nudge ? (
        <div className="game-pop-in absolute left-1/2 z-20 -translate-x-1/2 rounded-xl px-3 py-1.5 text-[13px] font-bold whitespace-nowrap text-ink" style={{ ...clay(SUN, 3), top: trayTop - 30 }}>{nudge}</div>
      ) : allPlaced && !lit && active ? (
        <div className="absolute right-0 left-0 text-center text-[13px] font-semibold text-muted" style={{ top: trayTop - 24 }}>Still dark. Swap some gates.</div>
      ) : null}

      <div
        className="absolute rounded-[22px] bg-surface"
        style={{ left: 16, right: 16, top: trayTop + 7, height: TRAY_H - 14, boxShadow: "inset 0 4px 12px rgb(0 0 0 / 0.45)" }}
        onClick={() => selected !== null && slotOf(selected) !== null && unplace(selected)}
      />
      {puzzle.pieces.map((g, k) => {
        const dragging = drag?.piece === k;
        const s = slotOf(k);
        const onSocket = s !== null && !isBox(s);
        const pos = dragging ? { x: drag.x, y: drag.y } : s !== null ? slotPt(s) : trayPt(k);
        const w = g === "NOT" ? (onSocket ? SOCKET + 6 : 48) : chipW;
        const h = g === "NOT" ? w : BOX_H;
        const scale = dragging ? 1.15 : selected === k ? 1.08 : 1;
        return (
          <div
            key={k}
            role="button"
            aria-label={`${g} gate`}
            onPointerDown={(e) => onDown(e, k)}
            onPointerMove={onMove}
            onPointerUp={onUp}
            onPointerCancel={() => { press.current = null; setDrag(null); setHover(null); }}
            className="absolute grid cursor-grab place-items-center active:cursor-grabbing"
            style={{
              left: pos.x - w / 2, top: pos.y - h / 2, width: w, height: h,
              transform: `scale(${scale})`,
              transition: dragging ? "transform 0.15s" : "left 0.36s cubic-bezier(0.34,1.3,0.64,1), top 0.36s cubic-bezier(0.34,1.3,0.64,1), transform 0.2s",
              zIndex: dragging ? 10 : 2,
              outline: selected === k ? "3px solid #f2f4f8" : undefined,
              outlineOffset: 4,
              borderRadius: g === "NOT" ? "50%" : 14,
            }}
          >
            {g === "NOT" ? (
              <ClayBall color={PINK} size={w} floor={!onSocket}>
                <span className="font-mono font-black text-ink/85" style={{ fontSize: onSocket ? 9.5 : 11 }}>NOT</span>
              </ClayBall>
            ) : (
              <span className="clay clay-gloss relative grid h-full w-full place-items-center rounded-[13px] font-display font-black text-ink" style={{ ...clay(GATE_COLOR[g], 5), fontSize: chipW < 56 ? 13 : 16 }}>
                {g}
              </span>
            )}
          </div>
        );
      })}
    </div>
  );
}
