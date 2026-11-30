import type { Metadata } from "next";
import { CrackLock } from "./crack-lock";

export const metadata: Metadata = { title: "Crack the Lock", robots: { index: false } };

export default function CrackLockPage() {
  return <CrackLock />;
}
