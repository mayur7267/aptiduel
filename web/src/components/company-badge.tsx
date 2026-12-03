import type { Company } from "@/lib/companies";

// A company's badge: its initials on its colour, like a monogram. Not the
// real logo (a trademark; using it would suggest the company endorses us).
export function CompanyBadge({ c, size = 36 }: { c: Pick<Company, "mark" | "color">; size?: number }) {
  const len = c.mark.length;
  return (
    <span
      aria-hidden="true"
      className="flex shrink-0 items-center justify-center rounded-xl font-display font-black tracking-tight text-white shadow-sm"
      style={{
        width: size,
        height: size,
        fontSize: size * (len >= 3 ? 0.3 : len === 2 ? 0.38 : 0.46),
        background: `linear-gradient(150deg, ${c.color} 0%, color-mix(in srgb, ${c.color} 70%, #000) 100%)`,
        boxShadow: `inset 0 1px 0 rgb(255 255 255 / 0.25), 0 2px 0 color-mix(in srgb, ${c.color} 50%, #000)`,
      }}
    >
      {c.mark}
    </span>
  );
}
