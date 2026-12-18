import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "Radar Fiscal | Auditoría CFDI y EFOS",
  description: "Auditoría de comprobantes fiscales y consulta de listas 69-B.",
  icons: {
    icon: "/radar-fiscal-logo.svg",
    shortcut: "/radar-fiscal-logo.svg",
    apple: "/radar-fiscal-logo.svg",
  },
};

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="es-MX">
      <body>{children}</body>
    </html>
  );
}