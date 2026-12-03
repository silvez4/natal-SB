"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import {
  Camera,
  BarChart3,
  Image as ImageIcon,
  Users,
  LogOut,
  ShieldCheck,
} from "lucide-react";
import { AuthUser, clearAuth, getStoredUser, getToken } from "@/lib/api";

export function AppShell({
  children,
  requireAdmin = false,
}: {
  children: React.ReactNode;
  requireAdmin?: boolean;
}) {
  const router = useRouter();
  const pathname = usePathname();
  const [user, setUser] = useState<AuthUser | null>(null);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    const token = getToken();
    const stored = getStoredUser();
    if (!token || !stored) {
      router.replace("/login");
      return;
    }
    if (requireAdmin && stored.role !== "ADMIN") {
      router.replace("/capture");
      return;
    }
    setUser(stored);
    setReady(true);
  }, [requireAdmin, router]);

  function handleLogout() {
    clearAuth();
    router.replace("/login");
  }

  if (!ready || !user) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-slate-50 text-slate-600">
        Carregando...
      </div>
    );
  }

  const navItems = [
    { href: "/capture", label: "Capturar Foto", icon: Camera, adminOnly: false },
    { href: "/admin/reports", label: "Relatórios", icon: BarChart3, adminOnly: true },
    { href: "/admin/template", label: "Moldura PNG", icon: ImageIcon, adminOnly: true },
    { href: "/admin/users", label: "Funcionários", icon: Users, adminOnly: true },
  ].filter((item) => !item.adminOnly || user.role === "ADMIN");

  return (
    <div className="min-h-screen flex flex-col bg-slate-50">
      <header className="bg-white border-b border-slate-200 sticky top-0 z-30">
        <div className="max-w-6xl mx-auto px-4 h-16 flex items-center justify-between gap-4">
          <div className="flex items-center gap-2.5">
            <div className="w-9 h-9 rounded-lg bg-rose-800 text-white flex items-center justify-center font-bold">
              SB
            </div>
            <div>
              <div className="font-semibold text-slate-900 leading-tight">
                Evento Prefeitura Senhor do Bonfim
              </div>
              <div className="text-xs text-slate-500 flex items-center gap-1">
                {user.name}
                {user.role === "ADMIN" && (
                  <span className="inline-flex items-center gap-0.5 px-1.5 py-0.5 rounded bg-amber-100 text-amber-800 font-medium text-[10px]">
                    <ShieldCheck className="w-3 h-3" /> ADMIN
                  </span>
                )}
              </div>
            </div>
          </div>

          <nav className="hidden md:flex items-center gap-1">
            {navItems.map((item) => {
              const Icon = item.icon;
              const active = pathname === item.href;
              return (
                <Link
                  key={item.href}
                  href={item.href}
                  className={`flex items-center gap-1.5 px-3 py-2 rounded-lg text-sm font-medium transition ${
                    active
                      ? "bg-rose-50 text-rose-800"
                      : "text-slate-600 hover:bg-slate-100"
                  }`}
                >
                  <Icon className="w-4 h-4" />
                  {item.label}
                </Link>
              );
            })}
          </nav>

          <button
            onClick={handleLogout}
            className="flex items-center gap-1.5 px-3 py-2 rounded-lg text-sm font-medium text-slate-600 hover:bg-slate-100 hover:text-rose-700 transition cursor-pointer"
          >
            <LogOut className="w-4 h-4" />
            <span className="hidden sm:inline">Sair</span>
          </button>
        </div>

        {/* Mobile bottom-style nav inside header for quick thumb access */}
        <div className="md:hidden border-t border-slate-100 flex overflow-x-auto px-2 py-1.5 gap-1">
          {navItems.map((item) => {
            const Icon = item.icon;
            const active = pathname === item.href;
            return (
              <Link
                key={item.href}
                href={item.href}
                className={`flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium whitespace-nowrap ${
                  active
                    ? "bg-rose-50 text-rose-800"
                    : "text-slate-600 hover:bg-slate-100"
                }`}
              >
                <Icon className="w-3.5 h-3.5" />
                {item.label}
              </Link>
            );
          })}
        </div>
      </header>

      <main className="flex-1 max-w-6xl w-full mx-auto px-4 py-6">{children}</main>
    </div>
  );
}
