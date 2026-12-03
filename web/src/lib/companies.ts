// Company practice: duels built only from topics on that company's
// aptitude test. Names match the company_tags set by supabase/seed.sql.
// comingSoon = true means questions aren't tagged yet; shown but disabled.
export const COMPANIES = [
  { slug: "tcs-nqt",       name: "TCS NQT",       blurb: "Numerical, reasoning and verbal",     emoji: "🔵", mark: "TCS", color: "#1565c0" },
  { slug: "infosys",       name: "Infosys",        blurb: "Puzzles, reasoning and maths",        emoji: "🟣", mark: "In", color: "#4527a0" },
  { slug: "accenture",     name: "Accenture",      blurb: "Abstract and critical reasoning",     emoji: "🟣", mark: "Ac", color: "#6a0dad" },
  { slug: "wipro",         name: "Wipro",          blurb: "Quant, analytical and verbal",        emoji: "🟢", mark: "W", color: "#1b5e20" },
  { slug: "cognizant",     name: "Cognizant",      blurb: "Quant, logical and English",          emoji: "🔵", mark: "Co", color: "#0277bd" },
  { slug: "capgemini",     name: "Capgemini",      blurb: "Logic games, English and maths",      emoji: "🔵", mark: "Cg", color: "#01579b" },
  { slug: "hcl",           name: "HCL Tech",       blurb: "Analytical, reasoning and verbal",    emoji: "🟢", mark: "HCL", color: "#2e7d32" },
  { slug: "tech-mahindra", name: "Tech Mahindra",  blurb: "Quant, reasoning and verbal",         emoji: "🔴", mark: "TM", color: "#b71c1c" },
  { slug: "hexaware",      name: "Hexaware",       blurb: "Numerical, verbal and reasoning",     emoji: "🟠", mark: "Hx", color: "#e65100" },
  { slug: "mphasis",       name: "Mphasis",        blurb: "Quant, logical and verbal",           emoji: "🟣", mark: "Mp", color: "#4a148c" },
  { slug: "deloitte",      name: "Deloitte",       blurb: "Numerical, logical and verbal",       emoji: "🟢", mark: "D", color: "#006064" },
  { slug: "ltimindtree",   name: "LTIMindtree",    blurb: "Quant, logical and verbal",           emoji: "🔵", mark: "LTI", color: "#0b3b8c" },
  { slug: "ibm",           name: "IBM",            blurb: "Cognitive and abstract reasoning",    emoji: "🔵", mark: "IBM", color: "#1f70c1" },
  { slug: "zoho",          name: "Zoho",           blurb: "Puzzles, reasoning and maths",        emoji: "🔴", mark: "Z", color: "#e42527" },
  { slug: "virtusa",       name: "Virtusa",        blurb: "Quant, analytical and verbal",        emoji: "🟢", mark: "V", color: "#5a2d82" },
  { slug: "persistent",    name: "Persistent",     blurb: "Numerical, reasoning and verbal",     emoji: "🟠", mark: "P", color: "#fd5f07" },
] as const;

export type Company = (typeof COMPANIES)[number];

// Each company's logo, in /public/logos (from Wikimedia Commons), shown on
// the website only. The iOS app keeps letter badges (App Review 5.2.1).
export const companyLogo = (slug: string) => `/logos/${slug}.svg`;

export const companyBySlug = (slug: string): Company | null => COMPANIES.find((c) => c.slug === slug) ?? null;
