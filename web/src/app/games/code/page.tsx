import type { Metadata } from "next";
import { CodeRunner } from "./code-runner";

export const metadata: Metadata = { title: "Code Runner", robots: { index: false } };

export default function CodeRunnerPage() {
  return <CodeRunner />;
}
