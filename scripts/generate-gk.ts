// Builds the GK (general knowledge) questions and writes
// supabase/seed-gk-N.sql (section 'gk').
//
// Sources, all free to use:
//   - scripts/gk/wikidata.json: country capitals, chemical elements, India's
//     national parks and World Heritage Sites, from Wikidata (CC0), fetched
//     by scripts/gk/fetch-wikidata.ts.
//   - scripts/gk/pairs.ts and qa.ts: well-known, stable facts written for
//     Apticks (nothing copied from question sites). No office holders,
//     records or anything else that changes.
//
// Wrong options come from the same list's other answers and are never also
// right for the question (a "reverse" question is only asked when its
// answer is unique). Run from the repo root:
//   node scripts/generate-gk.ts [--sample]

import { createHash } from 'node:crypto';
import { readFileSync, writeFileSync } from 'node:fs';
import { PAIRS } from './gk/pairs.ts';
import { QAS } from './gk/qa.ts';

type Q = { topic: string; difficulty: number; body: string; options: string[]; correct: number; explanation: string; time: number; template: string };

function rng(seed: string) {
  let h = createHash('md5').update(seed).digest().readUInt32LE(0);
  return () => {
    h = (h + 0x6d2b79f5) | 0;
    let t = Math.imul(h ^ (h >>> 15), 1 | h);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
function shuffle<T>(xs: T[], r: () => number): T[] {
  const a = [...xs];
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(r() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
}
const cap = (s: string) => s.charAt(0).toUpperCase() + s.slice(1);
const slug = (s: string) => s.toLowerCase().replace(/[^a-z0-9]+/g, '_').replace(/^_|_$/g, '');
const fill = (t: string, x: string, y: string) => t.replace('{x}', x).replace('{y}', y);
const timeFor = (body: string) => (body.length > 95 ? 25 : 20);

const out: Q[] = [];
const problems: string[] = [];
function add(topic: string, difficulty: number, body: string, right: string, wrong: string[], explanation: string, template: string) {
  const options = shuffle([right, ...wrong], rng('opts|' + body));
  // No semicolons in the text: some SQL editors split a pasted script on them.
  const q: Q = { topic, difficulty, body, options, correct: options.indexOf(right), explanation: cap(explanation).replace(/;/g, ','), time: timeFor(body), template };
  const seen = new Set(options.map((o) => o.toLowerCase().trim()));
  if (options.length !== 4 || seen.size !== 4) problems.push(`options: ${body} → ${options.join(' | ')}`);
  if (![1, 2, 3].includes(difficulty)) problems.push(`difficulty: ${body}`);
  out.push(q);
}
// Three distinct wrong answers from a pool, none equal to the right ones.
function three(pool: string[], right: string[], seed: string): string[] {
  const bad = new Set(right.map((x) => x.toLowerCase()));
  const picked: string[] = [];
  for (const p of shuffle([...new Set(pool)], rng(seed))) {
    if (picked.length === 3) break;
    if (!bad.has(p.toLowerCase()) && !picked.some((x) => x.toLowerCase() === p.toLowerCase())) picked.push(p);
  }
  return picked;
}

// Pairs ----------------------------------------------------------------------
for (const list of PAIRS) {
  const tpl = 'gk_' + slug(list.topic + ' ' + list.ask.split(' ').slice(0, 3).join(' '));
  const answers = list.items.map(([, y]) => y);
  for (const [x, y, d = 2] of list.items) {
    // Every answer this thing has in the list (a thing appears once, but be safe).
    const mine = list.items.filter(([x2]) => x2 === x).map(([, y2]) => y2);
    add(list.topic, d, cap(fill(list.ask, x, y)), cap(y), three(answers, mine, `w|${x}`).map(cap), fill(list.why, x, y), tpl);
    if (list.reverse && answers.filter((a) => a === y).length === 1) {
      add(list.topic, Math.min(3, d + (d === 1 ? 0 : 1)), cap(fill(list.reverse, x, y)), cap(x),
        three(list.items.map(([x2]) => x2), [x], `r|${y}`).map(cap), fill(list.why, x, y), tpl + '_rev');
    }
  }
}

// Written questions -------------------------------------------------------------
for (const set of QAS) {
  for (const [body, right, wrong, why, d] of set.items) add(set.topic, d, body, right, wrong, why, 'gk_' + slug(set.topic));
}

// Wikidata -------------------------------------------------------------------------
type Row = Record<string, string>;
const wd = JSON.parse(readFileSync(new URL('./gk/wikidata.json', import.meta.url), 'utf8')) as {
  capitals: Row[]; continents: { c: string; cont: string }[]; elements: Row[]; parks: { p: string; s: string; links: string }[]; heritage: { p: string; s: string; links: string }[];
};

// Countries with one current capital, by how well known they are.
const RENAME: Record<string, string> = { "People's Republic of China": 'China', 'Kingdom of Denmark': 'Denmark', 'United States': 'the United States', 'United Kingdom': 'the United Kingdom', 'Czech Republic': 'the Czech Republic', 'Philippines': 'the Philippines' };
const SKIP_COUNTRY = new Set(['Kingdom of the Netherlands', 'Israel', 'State of Palestine', 'Palestine', 'Taiwan', 'Kosovo']);
const caps = new Map<string, Set<string>>();
const links = new Map<string, number>();
for (const r of wd.capitals) {
  if (/^Q\d+$/.test(r.capLabel) || /^Q\d+$/.test(r.cLabel)) continue;
  if (!caps.has(r.cLabel)) caps.set(r.cLabel, new Set());
  caps.get(r.cLabel)!.add(r.capLabel);
  links.set(r.cLabel, Number(r.links));
}
const countries = [...caps]
  .filter(([c, s]) => s.size === 1 && !SKIP_COUNTRY.has(c))
  .map(([c, s]) => ({ country: RENAME[c] ?? c, capital: [...s][0], links: links.get(c)!,
                     cont: new Set(wd.continents.filter((x) => x.c === c).map((x) => x.cont)) }))
  .filter((c) => !c.capital.toLowerCase().startsWith(c.country.replace(/^the /, '').toLowerCase()))
  .filter((c) => c.links >= 240)
  .sort((a, b) => b.links - a.links);
countries.forEach((c, i) => {
  const d = i < 50 ? 1 : i < 110 ? 2 : 3;
  // Wrong answers from the same continent first, so the region doesn't give it away.
  const near = countries.filter((x) => x !== c && [...x.cont].some((k) => c.cont.has(k)));
  const pool = (xs: typeof countries) => (xs.length >= 3 ? xs : countries.filter((x) => x !== c));
  add('World capitals', d, `What is the capital of ${c.country}?`, c.capital, three(pool(near).map((x) => x.capital), [c.capital], `cap|${c.country}`),
    `${c.capital} is the capital of ${c.country}.`, 'gk_world_capitals');
  if (i < 120) {
    add('World capitals', Math.min(3, d + 1), `${c.capital} is the capital of which country?`, cap(c.country),
      three(pool(near).map((x) => cap(x.country)), [cap(c.country)], `capr|${c.capital}`), `${c.capital} is the capital of ${c.country}.`, 'gk_world_capitals_rev');
  }
});

// Elements: symbols (the ones that don't follow the English name are harder)
// and the first twenty atomic numbers.
const FAMOUS = new Set(['Hydrogen', 'Helium', 'Lithium', 'Carbon', 'Nitrogen', 'Oxygen', 'Fluorine', 'Neon', 'Sodium', 'Magnesium', 'Aluminium',
  'Silicon', 'Phosphorus', 'Sulfur', 'Chlorine', 'Argon', 'Potassium', 'Calcium', 'Iron', 'Copper', 'Zinc', 'Silver', 'Tin', 'Iodine',
  'Tungsten', 'Platinum', 'Gold', 'Mercury', 'Lead', 'Uranium', 'Nickel', 'Cobalt', 'Manganese', 'Chromium', 'Barium', 'Radium', 'Antimony', 'Arsenic', 'Bromine', 'Titanium']);
const NAME_FIX: Record<string, string> = { aluminium: 'Aluminium', aluminum: 'Aluminium', sulfur: 'Sulphur', sulphur: 'Sulphur' };
const els = wd.elements
  .map((r) => ({ name: NAME_FIX[r.eLabel.toLowerCase()] ?? cap(r.eLabel), sym: r.sym, z: Number(r.num) }))
  .filter((e) => FAMOUS.has(e.name) || FAMOUS.has(e.name.replace('Sulphur', 'Sulfur')));
const allSyms = wd.elements.map((r) => r.sym);
for (const e of els) {
  const odd = !e.sym.toLowerCase().startsWith(e.name.slice(0, 1).toLowerCase()) || ['Fe', 'Na', 'K', 'Cu', 'Ag', 'Au', 'Hg', 'Pb', 'Sn', 'W', 'Sb'].includes(e.sym);
  const d = odd ? 2 : e.z <= 20 ? 1 : 2;
  // Wrong symbols that look plausible: same first letter as the name first.
  const near = allSyms.filter((s) => s !== e.sym && s[0].toLowerCase() === e.name[0].toLowerCase());
  const wrong = three([...near, ...shuffle(allSyms, rng('sym|' + e.name)).slice(0, 6)], [e.sym], `sym|${e.name}`);
  add('Science', d, `What is the chemical symbol for ${e.name.toLowerCase()}?`, e.sym, wrong, `${e.name}'s symbol is ${e.sym}.`, 'gk_element_symbol');
  if (odd) {
    add('Science', 2, `Which element has the symbol ${e.sym}?`, e.name,
      three(els.map((x) => x.name), [e.name], `el|${e.sym}`), `${e.sym} is the symbol for ${e.name.toLowerCase()}.`, 'gk_element_from_symbol');
  }
  if (e.z <= 20) {
    const near2 = [e.z - 2, e.z - 1, e.z + 1, e.z + 2, e.z + 3].filter((n) => n > 0 && n !== e.z).map(String);
    add('Science', 2, `What is the atomic number of ${e.name.toLowerCase()}?`, String(e.z), three(near2, [String(e.z)], `z|${e.name}`),
      `${e.name} has atomic number ${e.z}.`, 'gk_atomic_number');
  }
}

// India's national parks and World Heritage Sites, by state.
const STATE_FIX: Record<string, string> = { 'National Capital Territory of Delhi': 'Delhi' };
const PARK_FIX: Record<string, string> = { 'Kevladev National Park': 'Keoladeo National Park', 'Jim Corbett National Park': 'Jim Corbett National Park' };
const PARK_SKIP = new Set(['Pench National Park', 'Nanda Devi and Valley of Flowers National Parks']);
function byPlace(rows: { p: string; s: string; links: string }[]) {
  const m = new Map<string, { states: Set<string>; links: number }>();
  for (const r of rows) {
    if (!m.has(r.p)) m.set(r.p, { states: new Set(), links: Number(r.links) });
    m.get(r.p)!.states.add(STATE_FIX[r.s] ?? r.s);
  }
  return [...m].filter(([, v]) => v.states.size === 1).map(([p, v]) => ({ place: p, state: [...v.states][0], links: v.links }));
}
const states = [...new Set([...byPlace(wd.parks), ...byPlace(wd.heritage)].map((x) => x.state))];
const parks = byPlace(wd.parks).filter((x) => x.links >= 15 && !PARK_SKIP.has(x.place));
for (const p of parks) {
  const name = PARK_FIX[p.place] ?? p.place;
  const d = p.links >= 40 ? 1 : p.links >= 22 ? 2 : 3;
  add('Wildlife & heritage', d, `In which state or union territory is ${name}?`, p.state, three(states, [p.state], `park|${name}`),
    `${name} is in ${p.state}.`, 'gk_national_park');
}
const HERITAGE: Record<string, string> = {
  'Taj Mahal': 'the Taj Mahal', 'Fatehpur Sikri': 'Fatehpur Sikri', 'Ajanta Caves': 'the Ajanta Caves', 'Ellora Caves': 'the Ellora Caves',
  'Qutb Minar': 'the Qutub Minar', 'Hampi': 'Hampi', 'Bhimbetka rock shelters': 'the Bhimbetka rock shelters', 'Elephanta Caves': 'the Elephanta Caves',
  'Konark Sun Temple': 'the Konark Sun Temple', 'Chhatrapati Shivaji Maharaj Terminus': 'Chhatrapati Shivaji Maharaj Terminus',
  'Sanchi': 'the Buddhist monuments at Sanchi', 'Pattadakal Group of Monuments': 'the Pattadakal group of monuments', 'Dholavira': 'Dholavira',
  'Great Living Chola Temples': 'the Great Living Chola Temples', 'Rani ki vav': 'Rani ki Vav', 'Champaner-Pavagadh Archaeological Park': 'the Champaner-Pavagadh Archaeological Park',
  'Ramappa Temple': 'the Ramappa Temple', 'Churches and Convents of Goa': 'the Churches and Convents of Goa', 'Historic City of Ahmadabad': 'the Historic City of Ahmedabad',
  'Hill Forts of Rajasthan': 'the Hill Forts of Rajasthan', 'Maidam': 'the Moidams (Ahom burial mounds)',
};
for (const h of byPlace(wd.heritage)) {
  const name = HERITAGE[h.place];
  if (!name) continue;
  const d = h.links >= 70 ? 1 : h.links >= 45 ? 2 : 3;
  add('Wildlife & heritage', d, `In which state is the World Heritage Site ${name}?`, h.state, three(states, [h.state], `wh|${name}`),
    `${cap(name)} is in ${h.state}.`, 'gk_world_heritage');
}

// Check, report, write ---------------------------------------------------------------
const bodies = new Map<string, number>();
for (const q of out) bodies.set(q.body, (bodies.get(q.body) ?? 0) + 1);
for (const [b, n] of bodies) if (n > 1) problems.push(`duplicate: ${b}`);
if (problems.length) {
  console.error(problems.join('\n'));
  process.exit(1);
}
const byTopic = new Map<string, number[]>();
for (const q of out) {
  const t = byTopic.get(q.topic) ?? [0, 0, 0];
  t[q.difficulty - 1]++;
  byTopic.set(q.topic, t);
}
console.log([...byTopic].map(([t, n]) => `${t}: ${n.join('/')}`).join('\n'));
console.log(`total: ${out.length}`);
if (process.argv.includes('--sample')) {
  const r = rng('sample');
  for (const topic of byTopic.keys()) {
    for (const q of shuffle(out.filter((x) => x.topic === topic), r).slice(0, 3)) {
      console.log(`\n[${q.topic} · ${q.difficulty}] ${q.body}`);
      q.options.forEach((o, i) => console.log(`  ${i === q.correct ? '✓' : ' '} ${o}`));
      console.log(`  → ${q.explanation}`);
    }
  }
}

const sq = (s: string) => `'${s.replace(/'/g, "''")}'`;
const sqArr = (xs: string[]) => `array[${xs.map(sq).join(', ')}]`;
const row = (q: Q) => `  ('gk', ${sq(q.topic)}, ${q.difficulty}, ${sq(q.body)}, ${sqArr(q.options)}, ${q.correct}, ${sq(q.explanation)}, ${q.time}, ${sq(q.template)})`;
const ordered = shuffle(out, rng('order'));
const per = 1000;
const files = Math.ceil(ordered.length / per);
for (let i = 0; i < files; i++) {
  const chunk = ordered.slice(i * per, (i + 1) * per);
  writeFileSync(new URL(`../supabase/seed-gk-${i + 1}.sql`, import.meta.url), `-- Generated by scripts/generate-gk.ts. Do not edit by hand.
-- Part ${i + 1} of ${files}. Run after 0032_daily_subjects. Safe to run again.

insert into public.questions
  (section, topic, difficulty, body, options, correct_idx, explanation, time_limit_s, template)
values
${chunk.map(row).join(',\n')}
on conflict (body, (coalesce(variant, ''))) do nothing;
`);
}
console.log(`wrote ${files} files`);
