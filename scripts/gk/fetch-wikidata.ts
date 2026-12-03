// Fetches the GK facts that come from Wikidata (CC0, free to use) and saves
// them to wikidata.json, so generate-gk.ts runs offline and gives the same
// questions every time. Run from the repo root:
//   node scripts/gk/fetch-wikidata.ts
import { writeFileSync } from 'node:fs';

const UA = 'QuizBankBuilder/1.0 (educational quiz generator)';
async function sparql(query: string, tries = 4): Promise<Record<string, string>[]> {
  try { return await once(query); } catch (e) {
    if (tries <= 1) throw e;
    await new Promise((r) => setTimeout(r, 4000));
    return sparql(query, tries - 1);
  }
}
async function once(query: string): Promise<Record<string, string>[]> {
  const url = 'https://query.wikidata.org/sparql?query=' + encodeURIComponent(query);
  const res = await fetch(url, { headers: { Accept: 'application/sparql-results+json', 'User-Agent': UA } });
  if (!res.ok) throw new Error(`${res.status} ${await res.text()}`);
  const json = (await res.json()) as { results: { bindings: Record<string, { value: string }>[] } };
  return json.results.bindings.map((b) => Object.fromEntries(Object.entries(b).map(([k, v]) => [k, v.value])));
}
const LABEL = 'SERVICE wikibase:label { bd:serviceParam wikibase:language "en". }';

// Sovereign states still in existence and their current capitals.
const capitals = await sparql(`
SELECT ?c ?cLabel ?capLabel ?links WHERE {
  ?c wdt:P31 wd:Q3624078; wikibase:sitelinks ?links.
  FILTER NOT EXISTS { ?c wdt:P576 ?gone }
  ?c p:P36 ?st. ?st ps:P36 ?cap; wikibase:rank ?rank.
  FILTER(?rank != wikibase:DeprecatedRank)
  FILTER NOT EXISTS { ?st pq:P582 ?end }
  ${LABEL}
}`);

// Each country's continent, so wrong capitals come from the same region.
const continents = (await sparql(`
SELECT ?cLabel ?contLabel WHERE {
  ?c wdt:P31 wd:Q3624078; wdt:P30 ?cont. FILTER NOT EXISTS { ?c wdt:P576 ?gone }
  ${LABEL}
}`)).map((r) => ({ c: r.cLabel, cont: r.contLabel }));

// Chemical elements: symbol and atomic number.
const elements = await sparql(`
SELECT ?eLabel ?sym ?num WHERE {
  ?e wdt:P31 wd:Q11344; wdt:P246 ?sym; wdt:P1086 ?num.
  FILTER(?num <= 92)
  ${LABEL}
}`);

// Indian states and union territories, then places "located in" one of
// them up to three levels down (a park is often in a district first).
const states = await sparql(`
SELECT ?s ?sLabel WHERE { { ?s wdt:P31 wd:Q12443800 } UNION { ?s wdt:P31 wd:Q467745 } ${LABEL} }`);
const stateName = new Map(states.map((r) => [r.s, r.sLabel]));
const located = (cls: string) => `
SELECT ?p ?pLabel ?a ?b ?c ?links WHERE {
  ${cls} ?p wdt:P17 wd:Q668; wikibase:sitelinks ?links; wdt:P131 ?a.
  OPTIONAL { ?a wdt:P131 ?b. OPTIONAL { ?b wdt:P131 ?c. } }
  ${LABEL}
}`;
const inState = (rows: Record<string, string>[]) =>
  rows.map((r) => ({ p: r.pLabel, links: r.links, s: [r.a, r.b, r.c].map((x) => stateName.get(x)).find(Boolean) }))
      .filter((r) => r.s);
const parks = inState(await sparql(located('?p wdt:P31 wd:Q46169.')));
const heritage = inState(await sparql(located('?p wdt:P1435 wd:Q9259.')));

writeFileSync(new URL('./wikidata.json', import.meta.url), JSON.stringify({ fetched: new Date().toISOString().slice(0, 10), capitals, continents, elements, parks, heritage }, null, 1));
console.log({ capitals: capitals.length, elements: elements.length, parks: parks.length, heritage: heritage.length });
