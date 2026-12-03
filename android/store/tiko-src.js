// Ported from web/src/components/tiko.tsx. Options animate it: blink (0..1),
// wave (degrees on the raised arm), squash (-1..1, from the feet), antenna
// (degrees), size in px.
const TK_ARMS = {
  downL: "M30 80 Q19 86 20 97", downR: "M90 80 Q101 86 100 97",
  upL: "M30 74 Q16 62 15 46", upR: "M90 74 Q104 62 105 46",
  pointR: "M90 77 Q104 74 114 70", chinR: "M90 82 Q86 96 72 96",
};
function tkArm(d, rot = 0, cx = 90, cy = 76) {
  const [x, y] = d.trim().split(/\s+/).slice(-2).map(Number);
  return `<g transform="rotate(${rot} ${cx} ${cy})"><path d="${d}" fill="none" stroke="${C.ink}" stroke-width="10" stroke-linecap="round"/><path d="${d}" fill="none" stroke="${C.lime}" stroke-width="4.5" stroke-linecap="round"/><circle cx="${x}" cy="${y}" r="5.5" fill="${C.lime}" stroke="${C.ink}" stroke-width="3"/></g>`;
}
function tiko(mood = "happy", o = {}) {
  const { size = 200, blink = 0, wave = 0, squash = 0, antenna = 0 } = o;
  const line = `fill="none" stroke="${C.ink}" stroke-width="3.5" stroke-linecap="round"`;
  const arms =
    mood === "cheer" || mood === "giggle" ? [tkArm(TK_ARMS.upL, -wave * 0.5, 30, 76), tkArm(TK_ARMS.upR, wave * 0.5)]
    : mood === "wave" ? [tkArm(TK_ARMS.downL), tkArm(TK_ARMS.upR, wave)]
    : mood === "point" ? [tkArm(TK_ARMS.downL), tkArm(TK_ARMS.pointR, wave * 0.3)]
    : mood === "think" ? [tkArm(TK_ARMS.downL), tkArm(TK_ARMS.chinR)]
    : [tkArm(TK_ARMS.downL), tkArm(TK_ARMS.downR)];
  const mouth = {
    cheer: `<path d="M48 83 Q60 101 72 83 Z" fill="${C.ink}" stroke="${C.ink}" stroke-width="3" stroke-linejoin="round"/><path d="M53 92 Q60 97 67 92 Q60 89 53 92 Z" fill="${C.orange}"/>`,
    sad: `<path d="M51 91 Q60 84 69 91" ${line}/>`,
    think: `<path d="M54 89 Q60 87 66 89" ${line}/>`,
    confused: `<path d="M49 89 q5.5 -5 11 0 t11 0" ${line}/>`,
    sleep: `<ellipse cx="60" cy="88" rx="3.5" ry="4" fill="${C.ink}"/>`,
  }[mood === "giggle" ? "cheer" : mood] ?? `<path d="M49 84 Q60 95 71 84" ${line}/>`;
  let eyes;
  if (mood === "sleep") eyes = `<path d="M39 68 Q47 74 55 68" ${line}/><path d="M65 68 Q73 74 81 68" ${line}/>`;
  else if (mood === "giggle") eyes = `<path d="M39 70 Q47 58 55 70" ${line}/><path d="M65 70 Q73 58 81 70" ${line}/>`;
  else {
    const look = o.look ?? (mood === "think" ? [3, -3] : mood === "sad" ? [0, 3] : mood === "point" ? [3, 0] : [1, 1]);
    const k = 1 - clamp(blink) * 0.92;
    eyes = `<g transform="translate(0 66) scale(1 ${k}) translate(0 -66)">${[47, 73].map((cx) => `<ellipse cx="${cx}" cy="66" rx="9.5" ry="11.5" fill="#fff" stroke="${C.ink}" stroke-width="3"/><circle cx="${cx + look[0]}" cy="${66 + look[1]}" r="5" fill="${C.ink}"/><circle cx="${cx + look[0] + 1.8}" cy="${66 + look[1] - 2}" r="1.6" fill="#fff"/>`).join("")}</g>`;
  }
  const brows = mood === "sad" ? `<path d="M39 52 L52 49" ${line}/><path d="M68 49 L81 52" ${line}/>`
    : mood === "think" || mood === "confused" ? `<path d="M66 50 Q73 45 81 49" ${line}/>` : "";
  const sx = 1 + squash * 0.1, sy = 1 - squash * 0.1;
  const extra = mood === "confused" ? `<text x="96" y="30" font-size="26" font-weight="800" fill="${C.violet}" font-family="Inter">?</text>`
    : mood === "sleep" ? `<text x="90" y="${30 - (o.zz ?? 0) * 6}" font-size="16" font-weight="800" fill="${C.violet}" opacity="${1 - (o.zz ?? 0) * 0.6}" font-family="Inter">z z</text>` : "";
  return `<svg viewBox="0 0 120 124" width="${size}" height="${(size * 124) / 120}" style="overflow:visible;display:block">
    <g transform="translate(60 115) scale(${sx} ${sy}) translate(-60 -115)">
      <g transform="rotate(${antenna} 60 36)"><path d="M60 36 Q57 22 64 12" ${line}/><circle cx="64" cy="11" r="6.5" fill="${C.orange}" stroke="${C.ink}" stroke-width="3"/></g>
      <ellipse cx="46" cy="109" rx="10" ry="6.5" fill="${C.lime}" stroke="${C.ink}" stroke-width="3"/><ellipse cx="74" cy="109" rx="10" ry="6.5" fill="${C.lime}" stroke="${C.ink}" stroke-width="3"/>
      ${mood !== "think" ? arms.join("") : ""}
      <ellipse cx="60" cy="71" rx="36" ry="35" fill="${C.lime}" stroke="${C.ink}" stroke-width="3.5"/>
      <ellipse cx="45" cy="50" rx="11" ry="6" fill="#fff" opacity="0.35" transform="rotate(-25 45 50)"/>
      <ellipse cx="34" cy="81" rx="5.5" ry="3.2" fill="${C.orange}" opacity="${mood === "giggle" ? 0.9 : 0.55}"/><ellipse cx="86" cy="81" rx="5.5" ry="3.2" fill="${C.orange}" opacity="${mood === "giggle" ? 0.9 : 0.55}"/>
      ${eyes}${brows}${mouth}
      ${mood === "think" ? arms.join("") : ""}
    </g>${extra}</svg>`;
}
// Tiko's idle life at time t: blinks every few seconds, breathes, and the
