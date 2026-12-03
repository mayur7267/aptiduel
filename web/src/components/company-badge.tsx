"use client";

import { useState } from "react";
import { companyLogo, type Company } from "@/lib/companies";

// A company's logo on a white tile (the logos are made for light
// backgrounds). If the file is missing, its initials on its colour.
export function CompanyBadge({ c, size = 36 }: { c: Pick<Company, "slug" | "mark" | "color">; size?: number }) {
  const [failed, setFailed] = useState(false);
  if (!failed) {
    return (
      <span
        aria-hidden="true"
        className="flex shrink-0 items-center justify-center overflow-hidden rounded-xl bg-white shadow-sm"
        // Wider than tall: most logos are wordmarks.
        style={{ width: size * 1.75, height: size, padding: `${size * 0.16}px ${size * 0.14}px` }}
      >
        {/* eslint-disable-next-line @next/next/no-img-element -- small static SVG logos */}
        <img src={companyLogo(c.slug)} alt="" className="max-h-full max-w-full object-contain" onError={() => setFailed(true)} />
      </span>
    );
  }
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
      }}
    >
      {c.mark}
    </span>
  );
}
