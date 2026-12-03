import type { Metadata } from "next";
import { SprintClient } from "./sprint-client";

export const metadata: Metadata = { title: "Sprint", robots: { index: false } };

export default function SprintPage() {
  return (
    <div className="flex min-h-dvh flex-col">
      <SprintClient />
    </div>
  );
}
