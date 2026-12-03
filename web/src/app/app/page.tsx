import type { Metadata } from "next";
import { AppLink } from "./app-link";

export const metadata: Metadata = {
  title: "Get the Apticks app",
  description: "Apticks for iPhone, and Android soon. Quick 1v1 aptitude, coding, English and GK duels.",
};

// The app's one link (and QR code): iPhones go to the App Store, Android
// phones and computers see what's available.
export default function AppPage() {
  return <AppLink />;
}
