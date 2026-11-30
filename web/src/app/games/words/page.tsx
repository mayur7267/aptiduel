import type { Metadata } from "next";
import { WordSlice } from "./word-slice";

export const metadata: Metadata = { title: "Word Slice", robots: { index: false } };

export default function WordSlicePage() {
  return <WordSlice />;
}
