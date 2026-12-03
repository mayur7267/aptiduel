"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { APP_STORE_URL } from "@/lib/app-store";
import { openFeedback } from "@/lib/feedback";
import { Bars, Calendar, Gamepad, Home, Message, User } from "./icons";
import { Logo } from "./ui";

const NAV = [
  { href: "/", label: "Home", short: "Home", icon: Home },
  { href: "/daily", label: "Daily challenge", short: "Daily", icon: Calendar },
  { href: "/games", label: "Games", short: "Games", icon: Gamepad },
  { href: "/leaderboard", label: "Leaderboard", short: "Ranks", icon: Bars },
  { href: "/profile", label: "Profile", short: "Profile", icon: User },
];

const SIDE_LINK =
  "flex h-11 items-center gap-3 rounded-xl border border-transparent px-3 text-[15px] font-semibold text-muted transition hover:bg-surface/60 hover:text-text";

// Sidebar on laptops, bottom tab bar on phones.
export function AppShell({ children }: { children: ReactNode }) {
  const path = usePathname();
  const isActive = (href: string) => (href === "/" ? path === "/" : path.startsWith(href));

  return (
    <div className="flex min-h-full flex-1">
      <aside className="sticky top-0 hidden h-dvh w-[240px] shrink-0 flex-col gap-7 border-r border-[#1c2232] bg-bar px-4 py-6 lg:flex">
        <div className="px-2">
          <Logo />
        </div>
        <nav aria-label="Main" className="flex flex-col gap-1">
          {NAV.map(({ href, label, icon: Icon }) => {
            const active = isActive(href);
            return (
              <Link
                key={href}
                data-tour={href === "/profile" ? "profile" : undefined}
                href={href}
                aria-current={active ? "page" : undefined}
                className={`flex h-11 items-center gap-3 rounded-xl px-3 text-[15px] font-semibold transition ${
                  active ? "sticker border border-line bg-surface text-lime [--pop:#1d2333]" : "border border-transparent text-muted hover:bg-surface/60 hover:text-text"
                }`}
              >
                <Icon size={20} />
                {label}
              </Link>
            );
          })}
        </nav>
        <div className="mt-auto flex flex-col gap-1">
          <AppCard />
          <button onClick={() => openFeedback("idea", { from: "sidebar" })} className={SIDE_LINK}>
            <Message size={20} />
            Send feedback
          </button>
        </div>
        <div className="flex gap-4 px-3 text-[13px] text-faint">
          <Link href="/privacy" className="underline hover:text-text">Privacy</Link>
          <Link href="/support" className="underline hover:text-text">Help</Link>
        </div>
      </aside>

      <div className="flex min-w-0 flex-1 flex-col pb-24 lg:pb-0">{children}</div>

      <nav
        aria-label="Main"
        className="fixed inset-x-0 bottom-0 z-20 grid grid-cols-5 border-t border-line bg-bar/95 px-2 pt-2 pb-[max(env(safe-area-inset-bottom),12px)] backdrop-blur lg:hidden"
      >
        {NAV.map(({ href, short, icon: Icon }) => {
          const active = isActive(href);
          return (
            <Link
              key={href}
              data-tour={href === "/profile" ? "profile" : undefined}
              href={href}
              aria-current={active ? "page" : undefined}
              className={`flex min-h-12 flex-col items-center justify-center gap-1 text-[11px] font-semibold ${
                active ? "text-lime" : "text-faint"
              }`}
            >
              <Icon size={22} />
              {short}
            </Link>
          );
        })}
      </nav>
    </div>
  );
}

// "Get the Apticks app": scan the QR code with your phone (it opens
// /app, which sends an iPhone to the App Store), or tap a store.
function AppCard() {
  const tile =
    "relative grid size-10 place-items-center rounded-xl border border-white/10 bg-white/[0.06] transition hover:border-white/25 hover:bg-white/10";
  return (
    <div className="mb-2 rounded-[20px] border border-line bg-[linear-gradient(150deg,#232a3b_0%,#161b27_100%)] p-4">
      <p className="font-display text-[16px] leading-tight font-bold">Get the Apticks app</p>
      <p className="mt-1 text-[12px] leading-snug text-muted">Scan with your phone camera.</p>
      <div className="mt-3 flex items-center gap-3">
        {/* eslint-disable-next-line @next/next/no-img-element -- a fixed 76px QR, no need for next/image */}
        <img src="/app-qr.png" alt="QR code to get the Apticks app" width={76} height={76} className="rounded-lg bg-white p-1.5" />
        <div className="flex flex-col gap-2">
          <a href={APP_STORE_URL} target="_blank" rel="noopener noreferrer" aria-label="Get Apticks on the App Store" className={tile}>
            <svg viewBox="0 0 24 24" width="20" height="20" fill="currentColor" aria-hidden="true" className="text-text">
              <path d="M16.37 12.62c-.02-2.2 1.8-3.26 1.88-3.31-1.03-1.5-2.62-1.7-3.18-1.73-1.35-.14-2.64.8-3.33.8-.69 0-1.74-.78-2.87-.76-1.47.02-2.83.86-3.59 2.18-1.53 2.66-.39 6.6 1.1 8.76.73 1.06 1.6 2.24 2.73 2.2 1.1-.04 1.51-.71 2.84-.71 1.32 0 1.7.71 2.86.69 1.18-.02 1.93-1.07 2.65-2.14.84-1.23 1.18-2.42 1.2-2.48-.03-.01-2.3-.88-2.32-3.5zM14.18 6.15c.6-.73 1.01-1.75.9-2.76-.87.04-1.92.58-2.54 1.31-.56.65-1.05 1.68-.92 2.68.97.07 1.96-.49 2.56-1.23z" />
            </svg>
          </a>
          <span aria-label="Google Play, coming soon" className={`${tile} cursor-default hover:border-white/10 hover:bg-white/[0.06]`}>
            <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true" className="opacity-60">
              <path d="M4.3 2.6 13.6 12l-9.3 9.4c-.4-.2-.6-.6-.6-1.1V3.7c0-.5.2-.9.6-1.1z" fill="#00d7fe" />
              <path d="m16.7 8.9-3.1 3.1-9.3-9.4c.2-.1.5-.2.8-.1.2 0 .4.1.6.2z" fill="#00f076" />
              <path d="M16.7 15.1 5 21.4c-.2.1-.4.2-.6.2-.3 0-.6 0-.8-.2l9.3-9.4z" fill="#ff3a44" />
              <path d="M20.2 13.1 16.7 15.1 13.6 12l3.1-3.1 3.5 2c.5.3.8.7.8 1.1 0 .5-.3.9-.8 1.1z" fill="#ffd400" />
            </svg>
            <span className="absolute -top-2 -right-3 rotate-6 rounded-md bg-lime px-1 py-px font-mono text-[8px] font-black tracking-wider text-ink">
              SOON
            </span>
          </span>
        </div>
      </div>
    </div>
  );
}
