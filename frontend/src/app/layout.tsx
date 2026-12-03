import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "Evento Prefeitura Senhor do Bonfim",
  description: "Cadastro de cidadãos, captura com moldura e envio via WhatsApp",
};

export default function RootLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <html lang="pt-BR">
      <body className="min-h-screen antialiased">{children}</body>
    </html>
  );
}
