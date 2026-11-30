import type { Metadata, Viewport } from "next";
import { Caveat, Inter, JetBrains_Mono, Unbounded } from "next/font/google";
import { Suspense } from "react";
import { Companion } from "@/components/companion";
import { FeedbackDialog } from "@/components/feedback-dialog";
import { APP_STORE_ID } from "@/lib/app-store";
import { EARLY_CAPTURE, RETURNING_FLAG } from "@/lib/install-early";
import "./globals.css";

const inter = Inter({ variable: "--font-inter", subsets: ["latin"] });
const unbounded = Unbounded({
  variable: "--font-unbounded",
  subsets: ["latin"],
  weight: ["500", "700"],
});
// Scoreboard numbers: timers, scores and ratings.
// Not preloaded: the first screen doesn't need them, so they don't hold it up.
const jetbrains = JetBrains_Mono({ variable: "--font-jetbrains", subsets: ["latin"], weight: ["500", "700"], preload: false });
// Handwriting, for the red-pen notes on the profile page.
const caveat = Caveat({ variable: "--font-caveat", subsets: ["latin"], weight: ["600", "700"], preload: false });

export const metadata: Metadata = {
  metadataBase: new URL(process.env.NEXT_PUBLIC_SITE_URL ?? "http://localhost:3000"),
  title: { default: "Apticks: brain & quiz duels", template: "%s · Apticks" },
  description:
    "1v1 aptitude, coding and English duels. 5 quick questions, a live rating and college leaderboards. Play for fun or for placement prep.",
  // Safari on iPhone shows Apple's banner offering the app.
  itunes: { appId: APP_STORE_ID },
};

export const viewport: Viewport = {
  themeColor: "#0b0e17",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="en" suppressHydrationWarning className={`${inter.variable} ${unbounded.variable} ${jetbrains.variable} ${caveat.variable} h-full antialiased`}>
      <head>
        {/* Catches Chrome's one-time install prompt before React hydrates (see lib/install.ts). */}
        <script dangerouslySetInnerHTML={{ __html: EARLY_CAPTURE }} />
        {/* Picks the home page's first screen before it paints (lib/install-early.ts). */}
        <script dangerouslySetInnerHTML={{ __html: RETURNING_FLAG }} />
      </head>
      <body className="min-h-full flex flex-col font-sans">
        {children}
        {/* Tiko stays with the player across pages (it reads the URL, hence Suspense). */}
        <Suspense fallback={null}>
          <Companion />
        </Suspense>
        <FeedbackDialog />
      </body>
    </html>
  );
}
