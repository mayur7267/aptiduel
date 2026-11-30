import { createClient } from "@supabase/supabase-js";

const url = process.env.NEXT_PUBLIC_SUPABASE_URL!;
const key = process.env.NEXT_PUBLIC_SUPABASE_PUBLISHABLE_KEY!;

// Server-side client for public reads (challenge pages, share images).
// It never carries a user session.
export function publicSupabase() {
  return createClient(url, key, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
}
