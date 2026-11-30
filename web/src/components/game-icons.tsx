import { mix } from "@/components/game-fx";

// Soft 3D toy icons for the games, drawn as SVG so they stay sharp at any
// size: a dartboard, a round table with friends, a light bulb, a padlock,
// a treasure chest and a sliced word tile. Shading is radial gradients plus a white highlight, like clay.
// Same drawings as the iOS app (GamesFeature/Shared/ClayIcons.swift).

const LIME = "#c8f135", VIOLET = "#a594ff", ORANGE = "#ff8a4c", CYAN = "#5ce1e6";

function Sphere({ id, color }: { id: string; color: string }) {
  return (
    <radialGradient id={id} cx="35%" cy="28%" r="75%">
      <stop offset="0" stopColor={mix(color, "#ffffff", 0.5)} />
      <stop offset="0.5" stopColor={color} />
      <stop offset="1" stopColor={mix(color, "#000000", 0.38)} />
    </radialGradient>
  );
}

const Shine = ({ x, y, r = 1 }: { x: number; y: number; r?: number }) => (
  <ellipse cx={x} cy={y} rx={14 * r} ry={7.5 * r} fill="#fff" opacity="0.7" transform={`rotate(-28 ${x} ${y})`} filter="url(#gi-soft)" />
);

const Defs = () => (
  <filter id="gi-soft" x="-50%" y="-50%" width="200%" height="200%">
    <feGaussianBlur stdDeviation="1.2" />
  </filter>
);

export function ClayDartboard({ size = 76 }: { size?: number }) {
  const rings: [number, string][] = [[42, "#ff5a6e"], [31, "#fff1dc"], [21, "#ff5a6e"], [10, "#ffd66b"]];
  return (
    <svg viewBox="0 0 100 100" width={size} height={size} aria-hidden="true">
      <defs>
        <Defs />
        {rings.map(([, c], i) => <Sphere key={i} id={`gi-dart-${i}`} color={c} />)}
        <linearGradient id="gi-shaft" x1="0" x2="1"><stop offset="0" stopColor="#f4f6fb" /><stop offset="1" stopColor="#8a93a8" /></linearGradient>
        <linearGradient id="gi-fin" x1="0" x2="1"><stop offset="0" stopColor={mix(LIME, "#ffffff", 0.35)} /><stop offset="1" stopColor="#5f7710" /></linearGradient>
      </defs>
      <ellipse cx="50" cy="93" rx="34" ry="6" fill="#000" opacity="0.4" filter="url(#gi-soft)" />
      <circle cx="50" cy="55" r="42" fill="#9e2a3a" />
      {rings.map(([r], i) => <circle key={i} cx="50" cy="50" r={r} fill={`url(#gi-dart-${i})`} />)}
      <Shine x={33} y={27} />
      <g transform="rotate(40 50 50)">
        <rect x="47" y="12" width="6" height="38" rx="3" fill="url(#gi-shaft)" />
        <path d="M39 6 L61 6 L50 20 Z" fill="url(#gi-fin)" />
      </g>
    </svg>
  );
}

export function ClayTable({ size = 76 }: { size?: number }) {
  const wood = "#c98a55";
  return (
    <svg viewBox="0 0 100 100" width={size} height={size} aria-hidden="true">
      <defs>
        <Defs />
        {[LIME, VIOLET, ORANGE, CYAN].map((c, i) => <Sphere key={i} id={`gi-seat-${i}`} color={c} />)}
        <linearGradient id="gi-wood" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor={mix(wood, "#ffffff", 0.35)} /><stop offset="1" stopColor={wood} /></linearGradient>
      </defs>
      <ellipse cx="50" cy="86" rx="43" ry="8" fill="#000" opacity="0.4" filter="url(#gi-soft)" />
      <circle cx="30" cy="30" r="13" fill="url(#gi-seat-1)" />
      <circle cx="70" cy="30" r="13" fill="url(#gi-seat-3)" />
      <ellipse cx="50" cy="57" rx="39" ry="21" fill={mix(wood, "#000000", 0.4)} />
      <ellipse cx="50" cy="50" rx="39" ry="20" fill="url(#gi-wood)" />
      <ellipse cx="50" cy="50" rx="33" ry="15" fill="none" stroke="#fff" strokeOpacity="0.4" strokeWidth="1.5" />
      <text x="50" y="55" textAnchor="middle" fontSize="15">☕️</text>
      <circle cx="20" cy="66" r="15" fill="url(#gi-seat-0)" />
      <circle cx="80" cy="66" r="15" fill="url(#gi-seat-2)" />
      <Shine x={15} y={59} r={0.4} />
      <Shine x={75} y={59} r={0.4} />
    </svg>
  );
}

export function ClayBulb({ size = 76, lit = true }: { size?: number; lit?: boolean }) {
  const glass = lit ? "#ffd84a" : "#4a5266";
  return (
    <svg viewBox="0 0 100 100" width={size} height={size} aria-hidden="true" className="overflow-visible">
      <defs>
        <Defs />
        <Sphere id={`gi-glass-${lit ? 1 : 0}`} color={glass} />
        <radialGradient id="gi-halo"><stop offset="0" stopColor="#ffe680" stopOpacity="0.75" /><stop offset="1" stopColor="#ffe680" stopOpacity="0" /></radialGradient>
        <linearGradient id="gi-screw" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#e6eaf2" /><stop offset="1" stopColor="#8d96aa" /></linearGradient>
      </defs>
      {lit && (
        <>
          <circle cx="50" cy="40" r="62" fill="url(#gi-halo)" />
          {Array.from({ length: 8 }, (_, i) => (
            <rect key={i} x="48" y="-12" width="4" height="10" rx="2" fill="#ffe680" transform={`rotate(${i * 45} 50 40)`} />
          ))}
        </>
      )}
      {[0, 1, 2].map((i) => <rect key={i} x={35 + i} y={72 + i * 8.7} width={30 - i * 2} height="7.5" rx="3.75" fill="url(#gi-screw)" />)}
      <rect x="44" y="97" width="12" height="6" rx="3" fill="#3a4256" />
      <circle cx="50" cy="40" r="33" fill={`url(#gi-glass-${lit ? 1 : 0})`} />
      <path d="M40 54 V42 L42.5 36 L45 42 L47.5 36 L50 42 L52.5 36 L55 42 L57.5 36 L60 42 V54" fill="none" stroke={lit ? "#ff8a1f" : "#2a3040"} strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" />
      <Shine x={37} y={22} r={0.9} />
    </svg>
  );
}

export function ClayLock({ size = 76, open = false }: { size?: number; open?: boolean }) {
  const gold = "#ffc23d";
  return (
    <svg viewBox="0 0 100 100" width={size} height={size} aria-hidden="true" className="overflow-visible">
      <defs>
        <Defs />
        <linearGradient id="gi-steel" x1="0" x2="1"><stop offset="0" stopColor="#f4f6fb" /><stop offset="0.5" stopColor="#b3bccd" /><stop offset="1" stopColor="#8a93a8" /></linearGradient>
        <linearGradient id="gi-gold" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stopColor={mix(gold, "#ffffff", 0.4)} /><stop offset="0.6" stopColor={gold} /><stop offset="1" stopColor={mix(gold, "#000000", 0.15)} /></linearGradient>
      </defs>
      <ellipse cx="50" cy="94" rx="34" ry="6" fill="#000" opacity="0.4" filter="url(#gi-soft)" />
      <g style={{ transition: "transform 0.4s cubic-bezier(0.34,1.56,0.64,1)" }} transform={open ? "translate(0 -12) rotate(-14 72 52)" : undefined}>
        <path d="M28 52 V30 A22 22 0 0 1 72 30 V52" fill="none" stroke="#5d6578" strokeWidth="10" strokeLinecap="round" transform="translate(0 2)" />
        <path d="M28 52 V30 A22 22 0 0 1 72 30 V52" fill="none" stroke="url(#gi-steel)" strokeWidth="10" strokeLinecap="round" />
        <path d="M26 44 V30 A24 24 0 0 1 40 10" fill="none" stroke="#fff" strokeOpacity="0.55" strokeWidth="2.5" strokeLinecap="round" />
      </g>
      <rect x="15" y="44" width="70" height="50" rx="16" fill={mix(gold, "#000000", 0.4)} />
      <rect x="15" y="39" width="70" height="50" rx="16" fill="url(#gi-gold)" />
      <rect x="28" y="43" width="44" height="7" rx="3.5" fill="#fff" opacity="0.45" />
      <circle cx="50" cy="62" r="6.5" fill="#5a3a10" />
      <path d="M45.5 64 L54.5 64 L52 78 L48 78 Z" fill="#5a3a10" />
    </svg>
  );
}

// A treasure chest; `open` lifts the lid and lets the gold glow out.
export function ClayChest({ size = 76, open = false }: { size?: number; open?: boolean }) {
  const wood = "#b8703a", gold = "#ffc23d";
  return (
    <svg viewBox="0 0 100 100" width={size} height={size} aria-hidden="true" className="overflow-visible">
      <defs>
        <Defs />
        <linearGradient id="gi-wood2" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor={mix(wood, "#ffffff", 0.3)} /><stop offset="1" stopColor={mix(wood, "#000000", 0.15)} /></linearGradient>
        <linearGradient id="gi-band" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stopColor={mix(gold, "#ffffff", 0.45)} /><stop offset="1" stopColor={mix(gold, "#000000", 0.15)} /></linearGradient>
        <radialGradient id="gi-treasure"><stop offset="0" stopColor="#fff3a0" /><stop offset="1" stopColor="#ffd84a" stopOpacity="0" /></radialGradient>
      </defs>
      <ellipse cx="50" cy="94" rx="38" ry="6" fill="#000" opacity="0.4" filter="url(#gi-soft)" />
      {open && <circle cx="50" cy="44" r="40" fill="url(#gi-treasure)" />}
      {/* Box */}
      <rect x="12" y="48" width="76" height="44" rx="10" fill={mix(wood, "#000000", 0.4)} />
      <rect x="12" y="44" width="76" height="44" rx="10" fill="url(#gi-wood2)" />
      <rect x="44" y="44" width="12" height="44" fill="url(#gi-band)" />
      {open && [30, 44, 58, 70].map((x, i) => <circle key={x} cx={x} cy={42 - (i % 2) * 5} r="7" fill="url(#gi-band)" />)}
      {/* Lid */}
      <g style={{ transition: "transform 0.4s cubic-bezier(0.34,1.56,0.64,1)", transformOrigin: "12px 44px" }} transform={open ? "rotate(-24 12 44)" : undefined}>
        <path d="M12 46 V34 Q12 16 50 16 Q88 16 88 34 V46 Z" fill={mix(wood, "#000000", 0.4)} transform="translate(0 3)" />
        <path d="M12 46 V34 Q12 16 50 16 Q88 16 88 34 V46 Z" fill="url(#gi-wood2)" />
        <path d="M44 16.5 H56 V46 H44 Z" fill="url(#gi-band)" />
        <rect x="24" y="21" width="52" height="5" rx="2.5" fill="#fff" opacity="0.35" />
      </g>
      {/* Lock plate */}
      <rect x="41" y="40" width="18" height="16" rx="4" fill="url(#gi-band)" />
      <circle cx="50" cy="47" r="2.6" fill="#5a3a10" />
      <rect x="49" y="47" width="2" height="5" fill="#5a3a10" />
    </svg>
  );
}

// A word tile sliced in two by a blade.
export function ClaySlice({ size = 76 }: { size?: number }) {
  const pink = "#ff8ad1";
  return (
    <svg viewBox="0 0 100 100" width={size} height={size} aria-hidden="true" className="overflow-visible">
      <defs>
        <Defs />
        <linearGradient id="gi-tile" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor={mix(pink, "#ffffff", 0.35)} /><stop offset="1" stopColor={mix(pink, "#000000", 0.08)} /></linearGradient>
        <clipPath id="gi-left"><path d="M0 0 H62 L38 100 H0 Z" /></clipPath>
        <clipPath id="gi-right"><path d="M62 0 H100 V100 H38 Z" /></clipPath>
        <linearGradient id="gi-blade" x1="0" y1="1" x2="1" y2="0"><stop offset="0" stopColor="#fff" stopOpacity="0" /><stop offset="0.6" stopColor="#fff" /><stop offset="1" stopColor="#fff" /></linearGradient>
      </defs>
      <ellipse cx="50" cy="92" rx="36" ry="6" fill="#000" opacity="0.4" filter="url(#gi-soft)" />
      {[["gi-left", "translate(-5 4) rotate(-6 30 60)"], ["gi-right", "translate(6 -3) rotate(7 70 40)"]].map(([clip, t]) => (
        <g key={clip} clipPath={`url(#${clip})`} transform={t}>
          <rect x="10" y="32" width="80" height="42" rx="13" fill={mix(pink, "#000000", 0.4)} transform="translate(0 5)" />
          <rect x="10" y="32" width="80" height="42" rx="13" fill="url(#gi-tile)" />
          <rect x="22" y="36" width="56" height="6" rx="3" fill="#fff" opacity="0.45" />
          <text x="50" y="63" textAnchor="middle" fontSize="24" fontWeight="900" fill="#0b0e17" fontFamily="system-ui, sans-serif">Aa</text>
        </g>
      ))}
      <path d="M22 96 L86 4 L90 8 L28 98 Z" fill="url(#gi-blade)" opacity="0.9" />
    </svg>
  );
}

export type GameId = "dart" | "seat" | "code" | "word" | "lock";

// The icon for each game, on a soft clay tile.
export function GameIcon({ game, size = 76, color, tilt = 0 }: { game: GameId; size?: number; color: string; tilt?: number }) {
  const inner = size * 0.84;
  return (
    <span
      className="clay clay-gloss relative grid shrink-0 place-items-center"
      style={{
        width: size, height: size, borderRadius: size * 0.29, transform: `rotate(${tilt}deg)`,
        background: `linear-gradient(180deg, ${mix(color, "#ffffff", 0.3)} 0%, ${color} 55%, ${mix(color, "#000000", 0.1)} 100%)`,
        boxShadow: `inset 0 1.5px 0 rgb(255 255 255 / 0.55), inset 0 -6px 10px rgb(0 0 0 / 0.22), 0 ${size * 0.07}px 0 ${mix(color, "#000000", 0.4)}, 0 ${size * 0.07 + 6}px 18px rgb(0 0 0 / 0.4)`,
      }}
    >
      {game === "dart" ? <ClayDartboard size={inner} /> : game === "seat" ? <ClayTable size={inner} /> : game === "code" ? <ClayChest size={inner} /> : game === "word" ? <ClaySlice size={inner} /> : <ClayLock size={inner} />}
    </span>
  );
}
