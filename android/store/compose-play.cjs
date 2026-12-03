// Google Play store images from real Android screens.
//
//   node compose-play.cjs <raw screens dir> <output dir>
//
// Phone screenshots: 1080 x 1920 layout rendered at 2x (2160 x 3840, 9:16, within
// Play's 3840 px and 2:1 limits). Also the 512 x 512 icon and the 1024 x 500
// feature graphic. Raw screens are 1080 x 2400 emulator captures (adb screencap)
// with the demo-mode status bar (9:41).
//
// Company names must not appear (store review risk), so the "pattern" chips in
// duel screens are painted over with a neutral chip, and real players' names
// are replaced. Needs Playwright (PW env var points at its node_modules).

const fs = require("fs"), path = require("path");
const { chromium } = require(process.env.PW || "playwright");
const [rawDir, outDir] = process.argv.slice(2).map((p) => path.resolve(p));
fs.mkdirSync(outDir, { recursive: true });
const FONTS = path.resolve(__dirname, "../app/src/main/res/font");
const C = { ink: "#0b0e17", lime: "#c8f135", orange: "#ff8a4c", violet: "#a594ff" }; // used by tiko-src.js
const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
eval(fs.readFileSync(path.join(__dirname, "tiko-src.js"), "utf8") + "\nglobalThis.tiko = tiko;");

const INK = "#0b0e17", LIME = "#c8f135", ORANGE = "#ff8a4c", VIOLET = "#a594ff";
const THEMES = {
  ink: { bg: INK, grid: "rgba(255,255,255,.05)", l1: "#fff", l2: LIME, sub: "rgba(255,255,255,.72)" },
  lime: { bg: LIME, grid: "rgba(11,14,23,.07)", l1: INK, l2: "#fff", sub: "rgba(11,14,23,.78)", shadow: true },
  violet: { bg: VIOLET, grid: "rgba(11,14,23,.08)", l1: INK, l2: "#fff", sub: "rgba(11,14,23,.78)", shadow: true },
  orange: { bg: ORANGE, grid: "rgba(11,14,23,.08)", l1: INK, l2: "#fff", sub: "rgba(11,14,23,.8)", shadow: true },
};

// Masks, in raw-screen pixels. chip: [x0, y0, x1, y1] of the company chip;
// name: [x0, y0, x1, y1] of the opponent's name (right aligned).
const CHIP_Y = [808, 872];
const NAME = [840, 345, 1010, 410];
const SHOTS = [
  { id: "01-three-subjects", raw: "home-coding", theme: "lime", crop: 0.755,
    l1: "APTITUDE, CODING", l2: "& ENGLISH DUELS", sub: "Quick 1v1 brain duels. Free, no ads.",
    chips: [{ t: "NO SIGN-UP TO START", tone: "ink", x: 60, y: 1700, rot: -4 }], tiko: { mood: "wave", x: 840, y: 1640, size: 230, rot: 6 } },
  { id: "02-live-duels", raw: "duel-apt-ans", theme: "ink", mask: { chip: 496 },
    l1: "LIVE 1V1", l2: "BRAIN DUELS", sub: "5 questions. Fastest right answer wins.",
    chips: [{ t: "SPEED BONUS +50", tone: "orange", x: 640, y: 560, rot: 5 }] },
  { id: "03-coding-duels", raw: "coding1", theme: "violet", mask: { name: "Riya" }, crop: 0.72,
    l1: "WHAT DOES", l2: "THIS CODE PRINT?", sub: "C, C++, Java, Python or pseudocode.",
    chips: [{ t: "READ · THINK · TAP", tone: "lime", x: 600, y: 1720, rot: -4 }] },
  { id: "04-english-duels", raw: "english2", theme: "orange", mask: { chip: 659, name: "Riya" },
    l1: "ENGLISH THAT", l2: "SOUNDS SHARP", sub: "Grammar, voice, idioms and vocabulary.",
    chips: [{ t: "ACTIVE ↔ PASSIVE", tone: "ink", x: 610, y: 560, rot: 5 }] },
  { id: "05-picture-puzzles", raw: "q2", theme: "ink", mask: { chip: 573 },
    l1: "REAL PUZZLES,", l2: "NOT JUST MCQS", sub: "Quant, reasoning, verbal and picture puzzles.",
    chips: [{ t: "PICTURE PUZZLES", tone: "violet", x: 560, y: 1730, rot: -5 }] },
  { id: "06-win-rank-up", raw: "result", theme: "lime", crop: 0.79,
    l1: "WIN. RANK UP.", l2: "REPEAT.", sub: "Your rating rises when you beat stronger players.",
    chips: [{ t: "+19 RATING", tone: "ink", x: 690, y: 560, rot: 5 }] },
  { id: "07-daily-streak", raw: "streak", theme: "violet",
    l1: "BUILD A DAILY", l2: "STREAK", sub: "A Daily Challenge, the same 5 for everyone.",
    chips: [{ t: "🔥 4 DAYS IN A ROW", tone: "ink", x: 590, y: 560, rot: 5 }] },
  { id: "08-rating-every-subject", raw: "profile", theme: "ink", crop: 0.72,
    l1: "A RATING FOR", l2: "EVERY SUBJECT", sub: "Climb from Trainee to the top of your college.",
    chips: [{ t: "COLLEGE LEADERBOARDS", tone: "lime", x: 60, y: 1720, rot: -4 }] },
  { id: "09-brain-games", raw: "games-hub", theme: "violet", crop: 0.85,
    l1: "5 BRAIN GAMES,", l2: "ONE APP", sub: "Dart Range, Code Runner, Word Slice, Seat Them, Crack the Lock.",
    chips: [{ t: "NEW", tone: "ink", x: 60, y: 1700, rot: -4 }] },
];

const font = `@font-face{font-family:Unbounded;src:url(file://${FONTS}/unbounded.ttf);font-weight:100 900}
@font-face{font-family:Inter;src:url(file://${FONTS}/inter.ttf);font-weight:100 900}
@font-face{font-family:Mono;src:url(file://${FONTS}/jetbrains_mono.ttf);font-weight:100 900}`;
const tone = { ink: [INK, "#fff"], lime: [LIME, INK], orange: [ORANGE, INK], violet: [VIOLET, INK] };
const chipHtml = (c) => `<div class="chip" style="left:${c.x}px;top:${c.y}px;transform:rotate(${c.rot}deg);background:${tone[c.tone][0]};color:${tone[c.tone][1]}">${c.t}</div>`;

function shotHtml(s) {
  const t = THEMES[s.theme];
  const img = "data:image/png;base64," + fs.readFileSync(path.join(rawDir, s.raw + ".png")).toString("base64");
  const PW = 700, BZ = 14, R = 74; // phone width, bezel, corner radius
  const sw = PW - BZ * 2, sh = Math.round((sw * 2400) / 1080 * (s.crop ?? 1));
  const fadeCss = s.crop ? `-webkit-mask-image:linear-gradient(#000 82%,transparent);` : "";
  return `<!doctype html><html><head><meta charset="utf-8"><style>${font}
*{box-sizing:border-box;margin:0}body{width:1080px;height:1920px;overflow:hidden;position:relative;background:${t.bg};
background-image:linear-gradient(${t.grid} 2px,transparent 2px),linear-gradient(90deg,${t.grid} 2px,transparent 2px);background-size:72px 72px}
.h{position:absolute;left:0;right:0;top:96px;text-align:center;font:800 80px/1.06 Unbounded;letter-spacing:-.02em;color:${t.l1}}
.h b{display:block;color:${t.l2};${t.shadow ? `text-shadow:5px 5px 0 ${INK};` : ""}}
.sub{position:absolute;left:80px;right:80px;top:316px;text-align:center;font:600 34px/1.35 Inter;color:${t.sub}}
.phone{position:absolute;left:${(1080 - PW) / 2}px;top:430px;width:${PW}px;padding:${BZ}px;border-radius:${R}px;
background:linear-gradient(150deg,#4a5267,#161b28 40%,#0a0d14);box-shadow:0 0 0 3px rgba(255,255,255,.08),24px 30px 0 rgba(0,0,0,.28);${fadeCss}}
.screen{position:relative;width:${sw}px;height:${sh}px;border-radius:${R - BZ}px;overflow:hidden;background:#000}
.screen canvas{width:${sw}px;display:block}
.cam{position:absolute;top:18px;left:50%;width:30px;height:30px;margin-left:-15px;border-radius:50%;background:#05070b;box-shadow:0 0 0 3px #1b2030}
.chip{position:absolute;z-index:5;padding:22px 34px;border-radius:30px;font:800 34px Unbounded;letter-spacing:.01em;white-space:nowrap;
box-shadow:0 0 0 4px ${INK},10px 12px 0 ${INK}}
.tiko{position:absolute;z-index:6}
</style></head><body>
<div class="h">${s.l1}<b>${s.l2}</b></div><div class="sub">${s.sub}</div>
<div class="phone"><div class="screen"><canvas id="c" width="1080" height="2400"></canvas><div class="cam"></div></div></div>
${(s.chips || []).map(chipHtml).join("")}
${s.tiko ? `<div class="tiko" style="left:${s.tiko.x}px;top:${s.tiko.y}px;transform:rotate(${s.tiko.rot}deg)">${tiko(s.tiko.mood, { size: s.tiko.size })}</div>` : ""}
<script>
const M = ${JSON.stringify(s.mask || {})}, CHIP_Y = ${JSON.stringify(CHIP_Y)}, NAME = ${JSON.stringify(NAME)};
const im = new Image(); im.onload = async () => {
  await document.fonts.ready;
  const c = document.getElementById("c"), g = c.getContext("2d"); g.drawImage(im, 0, 0);
  const px = (x, y) => { const d = g.getImageData(x, y, 1, 1).data; return \`rgb(\${d[0]},\${d[1]},\${d[2]})\`; };
  const rr = (x0, y0, x1, y1, r) => { g.beginPath(); g.roundRect(x0, y0, x1 - x0, y1 - y0, r); g.fill(); };
  if (M.chip) { // repaint the company chip as a neutral one
    const [y0, y1] = CHIP_Y, fill = px(M.chip + 30, y0 + 6), bg = px(1060, y0 - 20);
    g.fillStyle = bg; g.fillRect(M.chip - 4, y0 - 4, 1080 - M.chip + 4, y1 - y0 + 8);
    g.fillStyle = fill; g.font = "600 33px Inter"; const label = "Placement pattern", w = g.measureText(label).width + 52;
    rr(M.chip, y0, M.chip + w, y1, 32); g.fillStyle = "#a594ff"; g.textBaseline = "middle"; g.fillText(label, M.chip + 26, (y0 + y1) / 2 + 1);
  }
  if (M.name) { // replace a real player's name with a sample one
    const [x0, y0, x1, y1] = NAME; g.fillStyle = px(x0 - 6, (y0 + y1) / 2); g.fillRect(x0, y0, x1 - x0, y1 - y0);
    g.fillStyle = "#f4f6fb"; g.font = "700 40px Inter"; g.textAlign = "right"; g.textBaseline = "middle"; g.fillText(M.name, x1 - 10, (y0 + y1) / 2 + 2);
  }
  document.body.dataset.ready = "1";
}; im.src = ${JSON.stringify(img)};
</script></body></html>`;
}

const featureHtml = () => `<!doctype html><html><head><meta charset="utf-8"><style>${font}
*{margin:0;box-sizing:border-box}body{width:1024px;height:500px;overflow:hidden;position:relative;background:${INK};
background-image:linear-gradient(rgba(255,255,255,.05) 2px,transparent 2px),linear-gradient(90deg,rgba(255,255,255,.05) 2px,transparent 2px);background-size:48px 48px;color:#fff}
.logo{position:absolute;left:64px;top:70px;display:flex;align-items:center;gap:18px;font:800 56px Unbounded;letter-spacing:-.02em}
.logo span{color:${LIME}}
.h{position:absolute;left:64px;top:170px;font:800 54px/1.08 Unbounded;letter-spacing:-.02em}
.h b{color:${LIME}}
.s{position:absolute;left:64px;top:330px;display:flex;gap:14px}
.s div{padding:14px 22px;border-radius:18px;font:800 24px Unbounded;color:${INK}}
.t{position:absolute;right:56px;top:46px;transform:rotate(6deg)}
</style></head><body>
<div class="logo">${fs.readFileSync(path.join(process.env.LOGO_DIR || "", "apticks-mark-dark.svg"), "utf8").replace("<svg ", '<svg width="76" height="76" ')}<div>Ap<span>ticks</span></div></div>
<div class="h">Brain &amp; quiz<br><b>duels</b></div>
<div class="s"><div style="background:${LIME}">Σ APTITUDE</div><div style="background:${VIOLET}">&lt;/&gt; CODING</div><div style="background:${ORANGE}">Aa ENGLISH</div></div>
<div class="t">${tiko("cheer", { size: 250, wave: 10 })}</div>
</body></html>`;

const iconHtml = () => `<!doctype html><html><head><style>*{margin:0}body{width:512px;height:512px;background:${INK};display:grid;place-items:center}</style></head><body>
${fs.readFileSync(path.join(process.env.LOGO_DIR || "", "apticks-mark-dark.svg"), "utf8").replace("<svg ", '<svg width="400" height="400" ')}</body></html>`;

(async () => {
  const b = await chromium.launch();
  const render = async (html, w, h, scale, out, wait) => {
    const f = path.join(outDir, ".tmp.html"); fs.writeFileSync(f, html);
    const p = await b.newPage({ viewport: { width: w, height: h }, deviceScaleFactor: scale });
    await p.goto("file://" + f); await p.evaluate(() => document.fonts.ready);
    if (wait) await p.waitForSelector("body[data-ready='1']");
    await p.screenshot({ path: out, omitBackground: false }); await p.close(); fs.unlinkSync(f);
  };
  const only = process.env.ONLY ? process.env.ONLY.split(",") : null;
  for (const s of SHOTS) if (!only || only.includes(s.id)) await render(shotHtml(s), 1080, 1920, 2, path.join(outDir, s.id + ".png"), true);
  if (!only) {
    await render(featureHtml(), 1024, 500, 1, path.join(outDir, "feature-graphic-1024x500.png"));
    await render(iconHtml(), 512, 512, 1, path.join(outDir, "icon-512.png"));
  }
  await b.close(); console.log("done");
})();
