// Chrome fires `beforeinstallprompt` once, early, often before React has
// hydrated. This tiny script (inlined by the layout) keeps the event, and
// lib/install.ts picks it up. See InstallCard.
export const EARLY_CAPTURE = "window.addEventListener('beforeinstallprompt',function(e){e.preventDefault();window.__installPrompt=e;});";

// The home page's first screen comes as plain HTML, before any JavaScript.
// It holds both the newcomer screen and a "Loading" for players who've
// been here before; this marks which one to show before the first paint
// (see .newcomer-only in globals.css). The key is lib/supabase.ts's
// STORAGE_KEY.
export const RETURNING_FLAG =
  "try{if(localStorage.getItem('aptiduel-auth')!==null)document.documentElement.dataset.returning='1'}catch(e){}";
