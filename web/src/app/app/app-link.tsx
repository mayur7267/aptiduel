"use client";

import Link from "next/link";
import { useEffect, useSyncExternalStore } from "react";
import { APP_STORE_URL, isAndroid, isAppleMobile } from "@/lib/app-store";
import { Tiko } from "@/components/tiko";
import { Logo } from "@/components/ui";

const noChanges = () => () => {};
type Device = "iphone" | "android" | "other";
const device = (): Device => (isAppleMobile() ? "iphone" : isAndroid() ? "android" : "other");

export function AppLink() {
  const d = useSyncExternalStore(noChanges, device, () => "other" as Device);
  // An iPhone goes straight to the App Store.
  useEffect(() => {
    if (d === "iphone") window.location.replace(APP_STORE_URL);
  }, [d]);

  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-md flex-col items-center justify-center gap-5 px-6 py-10 text-center">
      <Logo />
      <Tiko mood={d === "android" ? "think" : "wave"} size={96} />
      {d === "iphone" ? (
        <>
          <h1 className="font-display text-2xl font-bold">Opening the App Store…</h1>
          <a href={APP_STORE_URL} className="pressable flex h-12 items-center rounded-2xl bg-lime px-6 font-bold text-ink [--pop:#5f7710]">
            Open the App Store
          </a>
        </>
      ) : d === "android" ? (
        <>
          <h1 className="font-display text-2xl font-bold">The Android app is coming soon</h1>
          <p className="text-[15px] text-muted">
            It&apos;s nearly ready. Until then, everything works right here in your browser: duels, the Daily set, games and Sprint.
          </p>
          <Link href="/" className="pressable flex h-12 items-center rounded-2xl bg-lime px-6 font-bold text-ink [--pop:#5f7710] hover:text-ink">
            Play on the web now
          </Link>
          <p className="text-[13px] text-faint">Tip: add it to your home screen from the browser menu, and it opens like an app.</p>
        </>
      ) : (
        <>
          <h1 className="font-display text-2xl font-bold">Get Apticks on your phone</h1>
          <p className="text-[15px] text-muted">Open this page on your phone, or get the iPhone app from the App Store. Android is coming soon.</p>
          <div className="flex flex-wrap justify-center gap-2.5">
            <a href={APP_STORE_URL} className="pressable flex h-12 items-center rounded-2xl bg-text px-5 font-bold text-ink [--pop:#3a4256]">
              App Store
            </a>
            <Link href="/" className="pressable flex h-12 items-center rounded-2xl border-2 border-line bg-surface px-5 font-bold text-text [--pop:#0b0e17] hover:text-text">
              Play on the web
            </Link>
          </div>
        </>
      )}
    </main>
  );
}
