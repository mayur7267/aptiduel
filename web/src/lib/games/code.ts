// Code Runner: Tiko runs a short C snippet line by line and stops at the
// print. Pick the gem with the value it prints. Some games slip in one or
// two gate puzzles (AND / OR / NOT, lib/games/gates.ts) as surprise
// rounds. Same questions as the iOS app (GamesFeature/Logic/CodeQuestions.swift).

import { makeGates, type GatePuzzle } from "@/lib/games/gates";

export type CodeQuestion = {
  lines: string[];
  ask: number; // the line Tiko stops at
  label: string; // what's asked, shown in Tiko's bubble ("sum = ?")
  answer: number;
  options: number[]; // four gems, the answer among them
  tip: string;
};
export type CodeStep = { kind: "code"; q: CodeQuestion } | { kind: "gates"; p: GatePuzzle };

const int = (lo: number, hi: number) => lo + Math.floor(Math.random() * (hi - lo + 1));
const pick = <T,>(xs: T[]) => xs[Math.floor(Math.random() * xs.length)];
const shuffle = <T,>(xs: T[]) => {
  const a = [...xs];
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
};

type Raw = Omit<CodeQuestion, "options"> & { traps: number[] };

// Each template makes a fresh snippet, its answer, the usual mistakes
// (traps) and a one-line explanation.
const TEMPLATES: (() => Raw)[] = [
  // Sum of odd numbers, times k.
  () => {
    const n = int(4, 7), k = int(2, 3);
    const odds = Array.from({ length: n }, (_, i) => i + 1).filter((i) => i % 2 === 1);
    const s = odds.reduce((a, b) => a + b, 0) * k;
    const all = (n * (n + 1)) / 2 * k;
    return {
      lines: ["int sum = 0;", `for (int i = 1; i <= ${n}; i++) {`, "  if (i % 2 == 1)", `    sum += i * ${k};`, "}", 'printf("%d", sum);'],
      ask: 5, label: "sum = ?", answer: s, traps: [all, all - s, s - (n % 2 ? n * k : 0), odds.reduce((a, b) => a + b, 0)],
      tip: `Odd i: ${odds.join(", ")}. (${odds.join(" + ")}) × ${k} = ${s}.`,
    };
  },
  // Doubling until a limit.
  () => {
    const a = int(2, 5), limit = int(30, 120);
    let x = a, steps = 0;
    const path = [a];
    while (x < limit) { x *= 2; steps++; path.push(x); }
    const askX = Math.random() < 0.4;
    return {
      lines: [`int x = ${a};`, "int steps = 0;", `while (x < ${limit}) {`, "  x = x * 2;", "  steps++;", "}", `printf("%d", ${askX ? "x" : "steps"});`],
      ask: 6, label: askX ? "x = ?" : "steps = ?", answer: askX ? x : steps,
      traps: askX ? [x / 2, x * 2, limit] : [steps + 1, steps - 1, x],
      tip: `x goes ${path.join(" → ")}. It stops at ${x}, after ${steps} doubling${steps === 1 ? "" : "s"}.`,
    };
  },
  // Swap without a temp.
  () => {
    const p = int(3, 19);
    let q = int(3, 19);
    if (q === p) q += 4;
    return {
      lines: [`int a = ${p}, b = ${q};`, "a = a + b;", "b = a - b;", "a = a - b;", 'printf("%d", a);'],
      ask: 4, label: "a = ?", answer: q, traps: [p, p + q, Math.abs(q - p)],
      tip: `a = ${p + q}, then b = ${p + q} − ${q} = ${p}, then a = ${p + q} − ${p} = ${q}. They swapped.`,
    };
  },
  // Digit sum.
  () => {
    const n = int(123, 987);
    const d = String(n).split("").map(Number);
    const s = d[0] + d[1] + d[2];
    return {
      lines: [`int n = ${n}, s = 0;`, "while (n > 0) {", "  s += n % 10;", "  n = n / 10;", "}", 'printf("%d", s);'],
      ask: 5, label: "s = ?", answer: s, traps: [s + 1, d[2], Number(String(n).split("").reverse().join("")) % 100, s - d[0]],
      tip: `n % 10 takes the last digit: ${d[2]} + ${d[1]} + ${d[0]} = ${s}.`,
    };
  },
  // Integer division and remainder.
  () => {
    const b = int(3, 6), a = int(13, 29);
    const x = Math.floor(a / b) * b, y = a % b;
    return {
      lines: [`int x = ${a} / ${b} * ${b};`, `int y = ${a} % ${b};`, 'printf("%d", x + y * 2);'],
      ask: 2, label: "x + y × 2 = ?", answer: x + y * 2, traps: [a + y * 2, x + y, (x + y) * 2, a],
      tip: `${a} / ${b} is ${Math.floor(a / b)} (whole numbers only), so x = ${x}. y = ${y}. ${x} + ${y * 2} = ${x + y * 2}.`,
    };
  },
  // Smallest or largest in an array.
  () => {
    const arr = shuffle([int(1, 9), int(10, 19), int(20, 29), int(30, 39)]);
    const min = Math.random() < 0.5;
    const best = min ? Math.min(...arr) : Math.max(...arr);
    return {
      lines: [`int arr[] = {${arr.join(", ")}};`, "int best = arr[0];", "for (int i = 1; i < 4; i++)", `  if (arr[i] ${min ? "<" : ">"} best) best = arr[i];`, 'printf("%d", best);'],
      ask: 4, label: "best = ?", answer: best, traps: [min ? Math.max(...arr) : Math.min(...arr), arr[0], arr[3]],
      tip: `best keeps the ${min ? "smaller" : "bigger"} value each time, so it ends as the ${min ? "smallest" : "largest"}: ${best}.`,
    };
  },
  // Post- and pre-increment.
  () => {
    const a = int(2, 9);
    return {
      lines: [`int x = ${a};`, "int y = x++ * 2;", "int z = ++x + y;", 'printf("%d", z);'],
      ask: 3, label: "z = ?", answer: 3 * a + 2, traps: [3 * a, 3 * a + 1, 3 * a + 4],
      tip: `x++ uses ${a} first, so y = ${2 * a} and x becomes ${a + 1}. ++x adds first: ${a + 2} + ${2 * a} = ${3 * a + 2}.`,
    };
  },
  // Triangle loop count.
  () => {
    const a = int(3, 6);
    return {
      lines: ["int count = 0;", `for (int i = 0; i < ${a}; i++)`, `  for (int j = i; j < ${a}; j++)`, "    count++;", 'printf("%d", count);'],
      ask: 4, label: "count = ?", answer: (a * (a + 1)) / 2, traps: [a * a, (a * (a - 1)) / 2, a],
      tip: `The inner loop runs ${a}, ${a - 1}, … 1 times: ${Array.from({ length: a }, (_, i) => a - i).join(" + ")} = ${(a * (a + 1)) / 2}.`,
    };
  },
  // Recursion: factorial or Fibonacci.
  () => {
    if (Math.random() < 0.5) {
      const n = int(3, 5);
      const f = (k: number): number => (k <= 1 ? 1 : k * f(k - 1));
      return {
        lines: ["int f(int n) {", "  if (n <= 1) return 1;", "  return n * f(n - 1);", "}", `printf("%d", f(${n}));`],
        ask: 4, label: `f(${n}) = ?`, answer: f(n), traps: [f(n - 1), (n * (n + 1)) / 2, f(n) * (n + 1)],
        tip: `f(${n}) = ${Array.from({ length: n }, (_, i) => n - i).join(" × ")} = ${f(n)}.`,
      };
    }
    const n = int(5, 8);
    const fib = [0, 1];
    for (let i = 2; i <= n + 1; i++) fib.push(fib[i - 1] + fib[i - 2]);
    return {
      lines: ["int f(int n) {", "  if (n < 2) return n;", "  return f(n - 1) + f(n - 2);", "}", `printf("%d", f(${n}));`],
      ask: 4, label: `f(${n}) = ?`, answer: fib[n], traps: [fib[n - 1], fib[n + 1], fib[n] + 1],
      tip: `It's Fibonacci: ${fib.slice(0, n + 1).join(", ")}. f(${n}) = ${fib[n]}.`,
    };
  },
  // continue and break.
  () => {
    const k = int(5, 8);
    const kept = Array.from({ length: k }, (_, i) => i + 1).filter((i) => i % 3 !== 0);
    const s = kept.reduce((a, b) => a + b, 0);
    const all = (k * (k + 1)) / 2;
    const next = kept.length && k + 1 <= 10 ? (k + 1) % 3 === 0 ? k + 2 : k + 1 : 0;
    return {
      lines: ["int s = 0;", "for (int i = 1; i <= 10; i++) {", "  if (i % 3 == 0) continue;", `  if (i > ${k}) break;`, "  s += i;", "}", 'printf("%d", s);'],
      ask: 6, label: "s = ?", answer: s, traps: [all, s + next, all - s],
      tip: `continue skips ${[3, 6].filter((m) => m <= k).join(" and ")}; break stops after ${k}. ${kept.join(" + ")} = ${s}.`,
    };
  },
  // Ternary.
  () => {
    const a = int(4, 30), b = int(4, 30) + (Math.random() < 0.5 ? 0 : 1);
    const d = Math.abs(a - b) || 3;
    const A = a, B = a === b ? b + 3 : b;
    const m = d % 3 === 0 ? d / 3 : d * 2;
    return {
      lines: [`int a = ${A}, b = ${B};`, "int m = (a > b) ? a - b : b - a;", "m = (m % 3 == 0) ? m / 3 : m * 2;", 'printf("%d", m);'],
      ask: 3, label: "m = ?", answer: m, traps: [d, d % 3 === 0 ? d * 2 : d / 3, A - B, d + 3].filter(Number.isInteger),
      tip: `m = ${d} (the gap). ${d} ${d % 3 === 0 ? `is a multiple of 3, so ÷ 3 = ${m}` : `isn't a multiple of 3, so × 2 = ${m}`}.`,
    };
  },
  // Bitwise AND, OR, XOR.
  () => {
    const a = int(5, 15);
    let b = int(3, 15);
    if (b === a) b = a - 2;
    const ops: [string, number, string][] = [["&", a & b, "& keeps the bits on in both"], ["|", a | b, "| keeps the bits on in either"], ["^", a ^ b, "^ keeps the bits on in just one"]];
    const [op, v, why] = pick(ops);
    const bin = (x: number) => x.toString(2).padStart(4, "0");
    return {
      lines: [`int a = ${a}, b = ${b};`, `int c = a ${op} b;`, 'printf("%d", c);'],
      ask: 2, label: "c = ?", answer: v, traps: [...ops.map((o) => o[1]), a + b],
      tip: `a = ${bin(a)}, b = ${bin(b)}. ${why}: ${bin(v)} = ${v}.`,
    };
  },
  // Shifts.
  () => {
    const x = int(3, 12), s = int(1, 3);
    const v = (x << s) >> 1;
    return {
      lines: [`int x = ${x};`, `x = x << ${s};`, "x = x >> 1;", 'printf("%d", x);'],
      ask: 3, label: "x = ?", answer: v, traps: [x << s, x * s, Math.floor((x * s) / 2), v + 1],
      tip: `<< ${s} multiplies by ${1 << s}: ${x << s}. >> 1 halves it: ${v}.`,
    };
  },
  // String length.
  () => {
    const w = pick(["TIKO", "CODE", "DUEL", "HOSTEL", "PLACEMENT", "CAMPUS", "APTITUDE", "RESUME"]);
    return {
      lines: [`char s[] = "${w}";`, "int n = 0;", "while (s[n] != '\\0')", "  n++;", 'printf("%d", n);'],
      ask: 4, label: "n = ?", answer: w.length, traps: [w.length + 1, w.length - 1, w.length * 2],
      tip: `n counts letters until the hidden '\\0' at the end: ${w.length}.`,
    };
  },
  // Count one letter in a word.
  () => {
    const w = pick(["EXCELLENT", "PEPPER", "BANANA", "COMMITTEE", "ASSESS", "PARALLEL", "SUCCESS", "TOMORROW"]);
    const counts = new Map<string, number>();
    for (const c of w) counts.set(c, (counts.get(c) ?? 0) + 1);
    const ch = pick([...counts].filter(([, n]) => n >= 2).map(([c]) => c));
    const n = counts.get(ch)!;
    return {
      lines: [`char s[] = "${w}";`, "int c = 0;", "for (int i = 0; s[i]; i++)", `  if (s[i] == '${ch}') c++;`, 'printf("%d", c);'],
      ask: 4, label: "c = ?", answer: n, traps: [n + 1, n - 1, w.length],
      tip: `'${ch}' appears ${n} times in ${w}.`,
    };
  },
  // Every second element.
  () => {
    const a = Array.from({ length: 6 }, () => int(1, 9));
    const even = [a[0], a[2], a[4]], odd = [a[1], a[3], a[5]];
    const sum = (xs: number[]) => xs.reduce((p, q) => p + q, 0);
    const s = sum(even);
    return {
      lines: [`int a[] = {${a.join(", ")}};`, "int s = 0;", "for (int i = 0; i < 6; i += 2)", "  s += a[i];", 'printf("%d", s);'],
      ask: 4, label: "s = ?", answer: s, traps: [sum(odd), sum(a), s + a[1]],
      tip: `i = 0, 2, 4, so s = a[0] + a[2] + a[4] = ${even.join(" + ")} = ${s}.`,
    };
  },
  // Arrays start at 0.
  () => {
    const a = shuffle(Array.from({ length: 18 }, (_, k) => k + 2)).slice(0, 5);
    const i = int(1, 2);
    const v = a[i] + a[i + 1];
    return {
      lines: [`int a[] = {${a.join(", ")}};`, `int i = ${i};`, 'printf("%d", a[i] + a[i+1]);'],
      ask: 2, label: "sum = ?", answer: v, traps: [a[i - 1] + a[i], a[i + 1] + a[i + 2], a[i] + 1],
      tip: `Arrays start at 0, so a[${i}] = ${a[i]} and a[${i + 1}] = ${a[i + 1]}. ${a[i]} + ${a[i + 1]} = ${v}.`,
    };
  },
  // Counting down in steps.
  () => {
    const n = int(20, 50), k = int(3, 7);
    let x = n, c = 0;
    while (x > 0) { x -= k; c++; }
    return {
      lines: [`int n = ${n}, c = 0;`, "while (n > 0) {", `  n -= ${k};`, "  c++;", "}", 'printf("%d", c);'],
      ask: 5, label: "c = ?", answer: c, traps: [Math.floor(n / k), c + 1, c - 1],
      tip: `${n} ÷ ${k} is ${Math.floor(n / k)} remainder ${n % k}, so n reaches 0 or below after ${c} steps.`,
    };
  },
  // else-if order.
  () => {
    if (Math.random() < 0.5) {
      const m = int(40, 99);
      const b = m >= 90 ? 3 : m >= 75 ? 2 : m >= 50 ? 1 : 0;
      const cut = b === 3 ? 90 : b === 2 ? 75 : 50;
      return {
        lines: [`int m = ${m}, b = 0;`, "if (m >= 90) b = 3;", "else if (m >= 75) b = 2;", "else if (m >= 50) b = 1;", 'printf("%d", b);'],
        ask: 4, label: "b = ?", answer: b, traps: [0, 1, 2, 3],
        tip: b === 0 ? `${m} passes none of the checks, so b stays 0.` : `The first check ${m} passes is m >= ${cut}, so b = ${b}. else-if stops there.`,
      };
    }
    const m = int(75, 99);
    return {
      lines: [`int m = ${m}, b = 0;`, "if (m >= 50) b = 1;", "else if (m >= 75) b = 2;", "else if (m >= 90) b = 3;", 'printf("%d", b);'],
      ask: 4, label: "b = ?", answer: 1, traps: [m >= 90 ? 3 : 2, 0, 3],
      tip: "m >= 50 is checked first and it's true, so b = 1. The other checks never run.",
    };
  },
  // switch without break.
  () => {
    const k = int(1, 4);
    const answers = [3, 2, 13, 10], plain = [1, 2, 3, 10];
    const tips = ["No break after case 1, so it falls into case 2: 1 + 2 = 3.", "case 2 adds 2, then break stops it: 2.",
      "No break after case 3, so it falls into default: 3 + 10 = 13.", "4 matches no case, so default runs: 10."];
    return {
      lines: [`int x = 0, k = ${k};`, "switch (k) {", "  case 1: x += 1;", "  case 2: x += 2; break;", "  case 3: x += 3;", "  default: x += 10; }", 'printf("%d", x);'],
      ask: 6, label: "x = ?", answer: answers[k - 1], traps: [...plain, 13, 3],
      tip: tips[k - 1],
    };
  },
  // do-while runs at least once.
  () => {
    const s = Math.random() < 0.5 ? int(10, 20) : int(2, 9);
    let i = s;
    const path = [s];
    do { i += 5; path.push(i); } while (i < 10);
    return {
      lines: [`int i = ${s};`, "do {", "  i += 5;", "} while (i < 10);", 'printf("%d", i);'],
      ask: 4, label: "i = ?", answer: i, traps: [s, i + 5, i - 5],
      tip: s >= 10 ? `do-while runs once before it checks: ${s} + 5 = ${i}. Then i < 10 is false.` : `It adds 5 while i < 10: ${path.join(" → ")}.`,
    };
  },
  // A pointer changes the variable.
  () => {
    const a = int(3, 20), k = int(2, 9);
    return {
      lines: [`int a = ${a};`, "int *p = &a;", `*p = *p + ${k};`, 'printf("%d", a);'],
      ask: 3, label: "a = ?", answer: a + k, traps: [a, k, a * k],
      tip: `p points to a, so *p = *p + ${k} changes a itself: ${a + k}.`,
    };
  },
  // Pointer steps through an array.
  () => {
    const a = shuffle(Array.from({ length: 29 }, (_, k) => k + 2)).slice(0, 5);
    const off = int(1, 2), add = int(1, 2);
    const v = a[off + add];
    return {
      lines: [`int a[] = {${a.join(", ")}};`, `int *p = a + ${off};`, `printf("%d", *(p + ${add}));`],
      ask: 2, label: "value = ?", answer: v, traps: [a[add], a[off], a[off] + add, a[off + add - 1]],
      tip: `p starts at a[${off}], so p + ${add} is a[${off + add}] = ${v}.`,
    };
  },
  // C passes a copy.
  () => {
    const a = int(3, 25), k = int(5, 20);
    return {
      lines: ["void add(int x) {", `  x = x + ${k};`, "}", `int a = ${a};`, "add(a);", 'printf("%d", a);'],
      ask: 5, label: "a = ?", answer: a, traps: [a + k, k, a * 2],
      tip: `C passes a copy. add() changes its own x, so a stays ${a}.`,
    };
  },
  // static keeps its value.
  () => {
    const calls = int(2, 4), k = int(2, 5);
    return {
      lines: ["int f() {", "  static int c = 0;", `  c += ${k};`, "  return c;", "}", Array(calls - 1).fill("f();").join(" "), 'printf("%d", f());'],
      ask: 6, label: "f() = ?", answer: calls * k, traps: [k, (calls - 1) * k, (calls + 1) * k],
      tip: `static keeps c between calls, so it grows by ${k} each time. Call ${calls} returns ${calls * k}.`,
    };
  },
  // Clock arithmetic.
  () => {
    const h = int(1, 11), k = int(5, 30);
    const v = (h + k) % 12;
    return {
      lines: [`int h = ${h};`, `h = (h + ${k}) % 12;`, 'printf("%d", h);'],
      ask: 2, label: "h = ?", answer: v, traps: [h + k, (h + k) % 24, v + 1, k % 12],
      tip: `${h} + ${k} = ${h + k}. % 12 keeps the remainder: ${v}.`,
    };
  },
  // Reverse a number.
  () => {
    let n = int(123, 987);
    while (n % 10 === 0) n = int(123, 987);
    const d = String(n).split("").map(Number);
    const rev = d[2] * 100 + d[1] * 10 + d[0];
    return {
      lines: [`int n = ${n}, r = 0;`, "while (n > 0) {", "  r = r * 10 + n % 10;", "  n = n / 10;", "}", 'printf("%d", r);'],
      ask: 5, label: "r = ?", answer: rev, traps: [n, d[0] + d[1] + d[2], Math.floor(rev / 10), rev % 100],
      tip: `Each turn moves n's last digit onto r: ${d[2]} → ${d[2]}${d[1]} → ${rev}.`,
    };
  },
  // Euclid's GCD.
  () => {
    const g = int(2, 9);
    let [x, y] = pick([[2, 3], [3, 4], [3, 5], [4, 5], [2, 5], [5, 7], [3, 7], [4, 7], [5, 6]]);
    if (Math.random() < 0.5) [x, y] = [y, x];
    const a = g * x, b = g * y;
    return {
      lines: [`int a = ${a}, b = ${b};`, "while (b != 0) {", "  int t = a % b;", "  a = b;", "  b = t;", "}", 'printf("%d", a);'],
      ask: 6, label: "a = ?", answer: g, traps: [Math.min(a, b), Math.abs(a - b), g * 2, b],
      tip: `This is Euclid's method. It ends with the biggest number that divides both ${a} and ${b}: ${g}.`,
    };
  },
  // Count divisors.
  () => {
    const n = pick([12, 16, 18, 20, 24, 28, 30, 36]);
    const divs = Array.from({ length: n }, (_, k) => k + 1).filter((k) => n % k === 0);
    return {
      lines: [`int n = ${n}, c = 0;`, "for (int i = 1; i <= n; i++)", "  if (n % i == 0)", "    c++;", 'printf("%d", c);'],
      ask: 4, label: "c = ?", answer: divs.length, traps: [divs.length - 2, divs.length + 1, n / 2],
      tip: `c counts the numbers that divide ${n}: ${divs.join(", ")}. That's ${divs.length}.`,
    };
  },
  // Power by repeated multiplying.
  () => {
    const b = int(2, 3), e = int(3, b === 2 ? 6 : 4);
    const pw = (k: number) => b ** k;
    return {
      lines: ["int p = 1;", `for (int i = 0; i < ${e}; i++)`, `  p = p * ${b};`, 'printf("%d", p);'],
      ask: 3, label: "p = ?", answer: pw(e), traps: [b * e, pw(e - 1), pw(e + 1)],
      tip: `${b} multiplied ${e} times: ${Array(e).fill(b).join(" × ")} = ${pw(e)}.`,
    };
  },
  // Short-circuit && and ||.
  () => {
    const b = int(3, 9);
    if (Math.random() < 0.5) {
      return {
        lines: [`int a = 0, b = ${b};`, "if (a > 0 && ++b > 5)", "  a = 1;", 'printf("%d", a + b);'],
        ask: 3, label: "a + b = ?", answer: b, traps: [b + 1, b + 2, 1],
        tip: `a > 0 is false, so && stops right there. ++b never runs and a stays 0: ${b}.`,
      };
    }
    return {
      lines: [`int a = 0, b = ${b};`, "if (a == 0 || ++b > 5)", "  a = 1;", 'printf("%d", a + b);'],
      ask: 3, label: "a + b = ?", answer: b + 1, traps: [b + 2, b, 1],
      tip: `a == 0 is true, so || skips ++b. a becomes 1: 1 + ${b} = ${b + 1}.`,
    };
  },
  // Integer division before double.
  () => {
    const b = int(2, 4);
    let a = int(7, 23);
    if (a % b === 0) a += 1;
    const v = Math.floor(a / b) * 2;
    return {
      lines: [`double d = ${a} / ${b};`, "int x = d * 2;", 'printf("%d", x);'],
      ask: 2, label: "x = ?", answer: v, traps: [Math.floor((2 * a) / b), Math.round((2 * a) / b), v + 2],
      tip: `${a} / ${b} uses whole numbers first: ${Math.floor(a / b)}. Only then it becomes ${Math.floor(a / b)}.0, so x = ${v}.`,
    };
  },
  // A 2D array.
  () => {
    const v = shuffle([1, 2, 3, 4, 5, 6, 7, 8, 9]).slice(0, 6);
    const m = [v.slice(0, 3), v.slice(3, 6)];
    const c1 = int(0, 2), c0 = int(0, 2);
    const ans = m[1][c1] + m[0][c0];
    return {
      lines: [`int m[2][3] = {{${m[0].join(",")}},{${m[1].join(",")}}};`, `int x = m[1][${c1}];`, `int y = m[0][${c0}];`, 'printf("%d", x + y);'],
      ask: 3, label: "x + y = ?", answer: ans, traps: [m[0][c1] + m[1][c0], m[1][c0] + m[0][c1], m[0][c1] + m[0][c0]],
      tip: `Row 1 is {${m[1].join(",")}}, so x = ${m[1][c1]}. Row 0 is {${m[0].join(",")}}, so y = ${m[0][c0]}. ${m[1][c1]} + ${m[0][c0]} = ${ans}.`,
    };
  },
];

function withOptions(r: Raw): CodeQuestion {
  const opts = new Set<number>([r.answer]);
  for (const t of shuffle(r.traps)) if (opts.size < 4 && t !== r.answer && Number.isInteger(t) && t >= 0) opts.add(t);
  while (opts.size < 4) {
    const t = r.answer + pick([-3, -2, -1, 1, 2, 3, 4]);
    if (t >= 0) opts.add(t);
  }
  return { lines: r.lines, ask: r.ask, label: r.label, answer: r.answer, tip: r.tip, options: shuffle([...opts]) };
}

export function makeQuestion(i?: number): CodeQuestion {
  return withOptions(TEMPLATES[i ?? Math.floor(Math.random() * TEMPLATES.length)]());
}

// A whole 5-minute run: plenty of code questions (templates cycle, each
// with fresh numbers), and 0, 1 or 2 gate rounds slipped in early enough
// that you reach them.
export function codeRun(count = 40): CodeStep[] {
  const order: number[] = [];
  while (order.length < count) {
    const next = shuffle([...TEMPLATES.keys()]);
    if (order.length && next[0] === order[order.length - 1]) [next[0], next[next.length - 1]] = [next[next.length - 1], next[0]];
    order.push(...next);
  }
  const steps: CodeStep[] = order.slice(0, count).map((i) => ({ kind: "code", q: makeQuestion(i) }));
  const r = Math.random();
  const gates = r < 0.4 ? 0 : r < 0.8 ? 1 : 2;
  const early = [...Array(Math.max(0, Math.min(10, count) - 2)).keys()].map((k) => k + 2);
  for (const at of shuffle(early).slice(0, gates)) {
    steps[at] = { kind: "gates", p: makeGates(int(0, 2)) };
  }
  return steps;
}
