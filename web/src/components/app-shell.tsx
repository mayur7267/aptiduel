"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { APP_STORE_URL } from "@/lib/app-store";
import { openFeedback } from "@/lib/feedback";
import { Bars, Calendar, Gamepad, Home, Message, Phone, User } from "./icons";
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
          <a href={APP_STORE_URL} target="_blank" rel="noopener noreferrer" className={SIDE_LINK}>
            <Phone size={20} />
            Get the iPhone app
          </a>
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
