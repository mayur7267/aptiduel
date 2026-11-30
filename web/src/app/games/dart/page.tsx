import type { Metadata } from "next";
import { DartRange } from "./dart-range";

export const metadata: Metadata = { title: "Dart Range", robots: { index: false } };

export default function DartRangePage() {
  return <DartRange />;
}
