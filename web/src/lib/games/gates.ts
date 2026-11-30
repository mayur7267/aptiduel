// Light It Up: a small circuit of switches (1 or 0), empty gate boxes and
// round sockets on the wires, ending in a bulb. The tray holds the exact
// gates to use. AND and OR go in the boxes, NOT goes on a wire socket and
// flips it; an empty socket lets the signal straight through. Use every
// gate and light the bulb. Same rules as the iOS app
// (GamesFeature/Logic/GatePuzzle.swift).
//
// Circuits grow with `level`: more boxes, more sockets, a second NOT. Each
// one is picked so only one way of placing the tray lights the bulb.

export type Piece = "AND" | "OR" | "NOT";
export type GNode = { kind: "in"; v: boolean } | { kind: "box"; l: number; r: number };

export type GatePuzzle = {
  nodes: GNode[]; // nodes[0] is the box that feeds the bulb
  boxes: number[]; // slot i (< boxes.length) is the box at node boxes[i]
  sockets: number[]; // slot boxes.length + j sits on the wire leaving node sockets[j]
  pieces: Piece[]; // the tray
  solution: (Piece | null)[]; // per slot: boxes, then sockets (null = plain wire)
};

const STEPS = [
  { boxes: 2, sockets: 0, nots: 0 },
  { boxes: 2, sockets: 2, nots: 1 },
  { boxes: 3, sockets: 2, nots: 1 },
  { boxes: 3, sockets: 3, nots: 1 },
  { boxes: 4, sockets: 3, nots: 2 },
  { boxes: 4, sockets: 4, nots: 2 },
  { boxes: 5, sockets: 4, nots: 2 },
];
export const step = (level: number) => STEPS[Math.min(level, STEPS.length - 1)];

const pick = <T,>(xs: T[]) => xs[Math.floor(Math.random() * xs.length)];

// Each node's output after its socket (null while a box above it is empty).
// The bulb is lit when wire[0] is true.
export function wires(p: GatePuzzle, place: (Piece | null)[]): (boolean | null)[] {
  const box = new Map(p.boxes.map((node, i) => [node, i]));
  const sock = new Map(p.sockets.map((node, j) => [node, p.boxes.length + j]));
  const out: (boolean | null)[] = Array(p.nodes.length).fill(null);
  const visit = (i: number): boolean | null => {
    const n = p.nodes[i];
    let v: boolean | null;
    if (n.kind === "in") v = n.v;
    else {
      const a = visit(n.l), b = visit(n.r), g = place[box.get(i)!];
      v = a === null || b === null || !g ? null : g === "AND" ? a && b : a || b;
    }
    const s = sock.get(i);
    if (v !== null && s !== undefined && place[s] === "NOT") v = !v;
    out[i] = v;
    return v;
  };
  visit(0);
  return out;
}

export const lit = (p: GatePuzzle, place: (Piece | null)[]) => wires(p, place)[0] === true;

// Where each node sits: x from 0 to 1, row 0 is the switches at the top,
// the last row is the box feeding the bulb.
export function layout(p: GatePuzzle) {
  const depth: number[] = Array(p.nodes.length).fill(0);
  const order: number[] = [];
  const walk = (i: number, d: number) => {
    depth[i] = d;
    const n = p.nodes[i];
    if (n.kind === "in") order.push(i);
    else { walk(n.l, d + 1); walk(n.r, d + 1); }
  };
  walk(0, 0);
  const deepest = Math.max(...p.boxes.map((b) => depth[b]));
  const x: number[] = Array(p.nodes.length).fill(0);
  order.forEach((leaf, k) => (x[leaf] = (k + 0.5) / order.length));
  const fill = (i: number): number => {
    const n = p.nodes[i];
    if (n.kind === "box") x[i] = (fill(n.l) + fill(n.r)) / 2;
    return x[i];
  };
  fill(0);
  const row = p.nodes.map((n, i) => (n.kind === "in" ? 0 : deepest - depth[i] + 1));
  const parent: number[] = Array(p.nodes.length).fill(-1);
  const side: number[] = Array(p.nodes.length).fill(0);
  p.nodes.forEach((n, i) => {
    if (n.kind === "box") { parent[n.l] = i; side[n.l] = -1; parent[n.r] = i; side[n.r] = 1; }
  });
  return { x, row, rows: deepest + 2, parent, side };
}

// Every way to place the tray (ANDs and ORs over the boxes, NOTs over the
// sockets), counting the ones that light the bulb. Stops at 3.
function solutions(p: GatePuzzle, ands: number, nots: number) {
  const B = p.boxes.length, S = p.sockets.length;
  let found = 0;
  for (let bm = 0; bm < 1 << B; bm++) {
    if (popcount(bm) !== ands) continue;
    for (let sm = 0; sm < 1 << S; sm++) {
      if (popcount(sm) !== nots) continue;
      const place: (Piece | null)[] = [
        ...Array.from({ length: B }, (_, i): Piece => (bm >> i) & 1 ? "AND" : "OR"),
        ...Array.from({ length: S }, (_, j): Piece | null => ((sm >> j) & 1 ? "NOT" : null)),
      ];
      if (lit(p, place) && ++found >= 3) return found;
    }
  }
  return found;
}
const popcount = (x: number) => { let c = 0; while (x) { c += x & 1; x >>= 1; } return c; };

export function makeGates(level: number): GatePuzzle {
  const { boxes: B, sockets: S, nots: N } = step(level);
  for (let attempt = 0; ; attempt++) {
    // Grow a tree of boxes, splitting a shallow loose end each time.
    type Raw = { kind: "in" | "box"; l: number; r: number; depth: number };
    const raw: Raw[] = [{ kind: "box", l: -1, r: -1, depth: 0 }];
    const open: { parent: number; side: "l" | "r"; depth: number }[] = [
      { parent: 0, side: "l", depth: 1 },
      { parent: 0, side: "r", depth: 1 },
    ];
    for (let k = 1; k < B; k++) {
      const shallow = Math.min(...open.map((o) => o.depth));
      const choices = open.filter((o) => o.depth <= 2 && (o.depth === shallow || Math.random() < 0.35));
      const o = pick(choices.length ? choices : open.filter((x) => x.depth <= 2));
      open.splice(open.indexOf(o), 1);
      raw.push({ kind: "box", l: -1, r: -1, depth: o.depth });
      raw[o.parent][o.side] = raw.length - 1;
      open.push({ parent: raw.length - 1, side: "l", depth: o.depth + 1 }, { parent: raw.length - 1, side: "r", depth: o.depth + 1 });
    }
    for (const o of open) {
      raw.push({ kind: "in", l: -1, r: -1, depth: o.depth });
      raw[o.parent][o.side] = raw.length - 1;
    }
    const nodes: GNode[] = raw.map((r) => (r.kind === "in" ? { kind: "in", v: Math.random() < 0.5 } : { kind: "box", l: r.l, r: r.r }));
    const ins = nodes.filter((n) => n.kind === "in") as { kind: "in"; v: boolean }[];
    if (ins.every((n) => n.v === ins[0].v)) continue; // all 1s or all 0s is no puzzle
    const boxes = raw.map((r, i) => (r.kind === "box" ? i : -1)).filter((i) => i >= 0);
    // Sockets on random wires, any wire including the one into the bulb.
    const wiresAll = shuffle([...nodes.keys()]);
    const sockets = wiresAll.slice(0, S).sort((a, b) => a - b);
    // A random answer: each box AND or OR (both used), NOT on some sockets.
    const boxGates: Piece[] = boxes.map((_, i) => (B === 2 ? (i === 0 ? "AND" : "OR") : pick<Piece>(["AND", "OR"])));
    if (B === 2 && Math.random() < 0.5) boxGates.reverse();
    if (!boxGates.includes("AND") || !boxGates.includes("OR")) continue;
    const notAt = new Set(shuffle([...Array(S).keys()]).slice(0, N));
    const solution: (Piece | null)[] = [...boxGates, ...sockets.map((_, j) => (notAt.has(j) ? "NOT" : null))];
    const p: GatePuzzle = { nodes, boxes, sockets, pieces: [], solution };
    if (!lit(p, solution)) continue;
    const ands = boxGates.filter((g) => g === "AND").length;
    const count = solutions(p, ands, N);
    // Lit must mean every gate is in: no way to light it with a NOT left over.
    const fewer = Array.from({ length: N }, (_, k) => solutions(p, ands, k)).some((c) => c > 0);
    if (!fewer && (count === 1 || (attempt > 400 && count <= 2))) {
      p.pieces = shuffle(solution.filter((g): g is Piece => g !== null));
      return p;
    }
  }
}

function shuffle<T>(xs: T[]) {
  const a = [...xs];
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
}
