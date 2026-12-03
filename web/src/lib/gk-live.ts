"use client";

import { useEffect, useState } from "react";
import { api } from "./api";
import { setGkLive } from "./subjects";

// Whether the server has GK yet (0032_daily_subjects): my_subjects then
// has a "gk" entry. Asked once per page load and shared; until it
// answers, GK stays hidden or "coming soon", so nothing calls the server
// for a subject it doesn't know.
let known: boolean | null = null;
let asking: Promise<boolean> | null = null;

export function gkLive(): Promise<boolean> {
  if (known !== null) return Promise.resolve(known);
  asking ??= api.mySubjects().then(
    (s) => {
      known = !!s && s.gk !== undefined;
      setGkLive(known);
      return known;
    },
    () => false,
  );
  return asking;
}

// Remember an answer already in hand (Home loads my_subjects itself).
export function noteSubjects(s: { gk?: unknown } | null) {
  known = !!s && s.gk !== undefined;
  setGkLive(known);
}

export function useGkLive(): boolean {
  const [live, setLive] = useState(known ?? false);
  useEffect(() => {
    let active = true;
    gkLive().then((v) => active && setLive(v));
    return () => {
      active = false;
    };
  }, []);
  return live;
}
