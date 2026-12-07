"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import {
  Download,
  Radio,
  RefreshCw,
  Search,
  Users,
  Camera,
  Send,
} from "lucide-react";
import { AppShell } from "@/components/AppShell";
import {
  AdminUser,
  API_URL,
  apiFetch,
  fetchProtectedImageUrl,
  formatDisplayPhone,
  getToken,
  PhotoRecord,
  ReportSummary,
} from "@/lib/api";

interface PagedRecords {
  items: PhotoRecord[];
  totalElements: number;
  totalPages: number;
  page: number;
}

export default function AdminReportsPage() {
  const [users, setUsers] = useState<AdminUser[]>([]);
  const [userId, setUserId] = useState("");
  const [startDate, setStartDate] = useState("");
  const [endDate, setEndDate] = useState("");
  const [search, setSearch] = useState("");
  const [liveMode, setLiveMode] = useState(false);

  const [summary, setSummary] = useState<ReportSummary | null>(null);
  const [records, setRecords] = useState<PhotoRecord[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [thumbUrls, setThumbUrls] = useState<Record<string, string>>({});
  const loadedThumbIdsRef = useRef<Set<string>>(new Set());
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiFetch<AdminUser[]>("/admin/users").then(setUsers).catch(() => {});
  }, []);

  const loadReport = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams();
      if (userId) params.set("userId", userId);
      if (startDate) params.set("startDate", startDate);
      if (endDate) params.set("endDate", endDate);

      const recParams = new URLSearchParams(params);
      if (search.trim()) recParams.set("search", search.trim());
      recParams.set("size", "24");

      const [sumData, recData] = await Promise.all([
        apiFetch<ReportSummary>(`/admin/reports/summary?${params.toString()}`),
        apiFetch<PagedRecords>(`/admin/reports/records?${recParams.toString()}`),
      ]);

      setSummary(sumData);
      setRecords(recData.items);
      setTotalElements(recData.totalElements);

      const missingItems = recData.items.filter(
        (item) => !loadedThumbIdsRef.current.has(item.id)
      );
      if (missingItems.length > 0) {
        const newUrls: Record<string, string> = {};
        await Promise.all(
          missingItems.map(async (item) => {
            try {
              newUrls[item.id] = await fetchProtectedImageUrl(`/records/${item.id}/image`);
              loadedThumbIdsRef.current.add(item.id);
            } catch {
              // ignore
            }
          })
        );
        setThumbUrls((prev) => ({ ...prev, ...newUrls }));
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao carregar relatório.");
    } finally {
      setLoading(false);
    }
  }, [userId, startDate, endDate, search]);

  useEffect(() => {
    loadReport();
  }, [loadReport]);

  useEffect(() => {
    if (!liveMode) return;
    const id = setInterval(() => {
      loadReport();
    }, 15000);
    return () => clearInterval(id);
  }, [liveMode, loadReport]);

  async function handleExportCsv() {
    const params = new URLSearchParams();
    if (userId) params.set("userId", userId);
    if (startDate) params.set("startDate", startDate);
    if (endDate) params.set("endDate", endDate);

    const token = getToken();
    const res = await fetch(`${API_URL}/admin/reports/export.csv?${params.toString()}`, {
      headers: token ? { Authorization: `Bearer ${token}` } : {},
    });
    if (!res.ok) return;
    const blob = await res.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "relatorio-evento.csv";
    a.click();
    URL.revokeObjectURL(url);
  }

  return (
    <AppShell requireAdmin>
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-bold text-slate-900">
              Relatório do Evento (Ao Vivo &amp; Pós-Evento)
            </h1>
            <p className="text-sm text-slate-500">
              Acompanhe em tempo real ou filtre após o evento por funcionário da prefeitura e período.
            </p>
          </div>

          <div className="flex items-center gap-2">
            <button
              onClick={() => setLiveMode((v) => !v)}
              className={`px-3 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5 border cursor-pointer ${
                liveMode
                  ? "bg-emerald-50 border-emerald-300 text-emerald-800"
                  : "bg-white border-slate-300 text-slate-700"
              }`}
            >
              <Radio className={`w-3.5 h-3.5 ${liveMode ? "animate-pulse" : ""}`} />
              {liveMode ? "Ao Vivo (15s)" : "Ao Vivo Desligado"}
            </button>

            <button
              onClick={loadReport}
              disabled={loading}
              className="px-3 py-2 rounded-xl bg-white border border-slate-300 hover:bg-slate-50 text-xs font-semibold text-slate-700 flex items-center gap-1.5 cursor-pointer"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${loading ? "animate-spin" : ""}`} />
              Atualizar
            </button>

            <button
              onClick={handleExportCsv}
              className="px-3 py-2 rounded-xl bg-rose-800 hover:bg-rose-900 text-white text-xs font-semibold flex items-center gap-1.5 cursor-pointer"
            >
              <Download className="w-3.5 h-3.5" />
              Exportar CSV
            </button>
          </div>
        </div>

        {/* Filters */}
        {error && (
          <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-red-700 text-sm">
            {error}
          </div>
        )}

        <div className="bg-white rounded-2xl border border-slate-200 p-4 grid sm:grid-cols-4 gap-3">
          <div>
            <label className="block text-xs font-medium text-slate-600 mb-1">
              Funcionário da Prefeitura
            </label>
            <select
              value={userId}
              onChange={(e) => setUserId(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm bg-white"
            >
              <option value="">Todos os funcionários</option>
              {users.map((u) => (
                <option key={u.id} value={u.id}>
                  {u.name}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-600 mb-1">
              Data inicial
            </label>
            <input
              type="date"
              value={startDate}
              onChange={(e) => setStartDate(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-600 mb-1">
              Data final
            </label>
            <input
              type="date"
              value={endDate}
              onChange={(e) => setEndDate(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-600 mb-1">
              Buscar cidadão / WhatsApp
            </label>
            <div className="relative">
              <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Nome ou telefone..."
                className="w-full pl-9 pr-3 py-2 rounded-xl border border-slate-300 text-sm"
              />
            </div>
          </div>
        </div>

        {/* KPI Cards */}
        <div className="grid sm:grid-cols-3 gap-4">
          <div className="bg-white rounded-2xl border border-slate-200 p-5 flex items-center gap-4">
            <div className="w-11 h-11 rounded-xl bg-rose-50 text-rose-800 flex items-center justify-center">
              <Camera className="w-5 h-5" />
            </div>
            <div>
              <div className="text-xs text-slate-500">Fotos Tiradas</div>
              <div className="text-2xl font-bold text-slate-900">
                {summary?.totalPhotos ?? 0}
              </div>
            </div>
          </div>

          <div className="bg-white rounded-2xl border border-slate-200 p-5 flex items-center gap-4">
            <div className="w-11 h-11 rounded-xl bg-sky-50 text-sky-700 flex items-center justify-center">
              <Users className="w-5 h-5" />
            </div>
            <div>
              <div className="text-xs text-slate-500">Cidadãos Cadastrados</div>
              <div className="text-2xl font-bold text-slate-900">
                {summary?.totalCitizens ?? 0}
              </div>
            </div>
          </div>

          <div className="bg-white rounded-2xl border border-slate-200 p-5 flex items-center gap-4">
            <div className="w-11 h-11 rounded-xl bg-emerald-50 text-emerald-700 flex items-center justify-center">
              <Send className="w-5 h-5" />
            </div>
            <div>
              <div className="text-xs text-slate-500">Envios WhatsApp</div>
              <div className="text-2xl font-bold text-slate-900">
                {summary?.whatsappSentCount ?? 0}
              </div>
            </div>
          </div>
        </div>

        {/* Breakdown by Staff */}
        <div className="bg-white rounded-2xl border border-slate-200 overflow-hidden">
          <div className="px-5 py-3.5 border-b border-slate-200 font-semibold text-sm text-slate-900">
            Produtividade por Funcionário da Prefeitura
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-sm text-left">
              <thead className="bg-slate-50 text-slate-600 text-xs uppercase">
                <tr>
                  <th className="px-5 py-3">Funcionário</th>
                  <th className="px-5 py-3">E-mail</th>
                  <th className="px-5 py-3 text-right">Fotos / Cadastros</th>
                  <th className="px-5 py-3 text-right">Enviadas WhatsApp</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {summary?.byStaff.length ? (
                  summary.byStaff.map((row) => (
                    <tr key={row.userId} className="hover:bg-slate-50">
                      <td className="px-5 py-3 font-medium text-slate-900">
                        {row.userName}
                      </td>
                      <td className="px-5 py-3 text-slate-500">{row.userEmail}</td>
                      <td className="px-5 py-3 text-right font-semibold">
                        {row.totalPhotos}
                      </td>
                      <td className="px-5 py-3 text-right text-emerald-700 font-semibold">
                        {row.whatsappSentCount}
                      </td>
                    </tr>
                  ))
                ) : (
                  <tr>
                    <td colSpan={4} className="px-5 py-6 text-center text-slate-400">
                      Nenhum registro encontrado para os filtros selecionados.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>

        {/* Recent Records Gallery */}
        <div className="space-y-3">
          <div className="text-sm font-semibold text-slate-900">
            Registros ({totalElements})
          </div>
          <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-4">
            {records.map((rec) => (
              <div
                key={rec.id}
                className="bg-white rounded-2xl border border-slate-200 overflow-hidden flex flex-col"
              >
                <div className="aspect-[4/5] bg-slate-100">
                  {thumbUrls[rec.id] ? (
                    <img
                      src={thumbUrls[rec.id]}
                      alt={rec.citizenName}
                      className="w-full h-full object-cover"
                    />
                  ) : (
                    <div className="w-full h-full flex items-center justify-center text-xs text-slate-400">
                      Carregando...
                    </div>
                  )}
                </div>
                <div className="p-3.5 space-y-1 text-xs">
                  <div className="font-semibold text-slate-900 text-sm truncate">
                    {rec.citizenName}
                  </div>
                  <div className="text-slate-600">
                    {formatDisplayPhone(rec.citizenWhatsapp)}
                  </div>
                  <div className="text-slate-500">Por: {rec.createdByName}</div>
                  <div className="pt-1 flex items-center justify-between">
                    <span className="px-2 py-0.5 rounded bg-slate-100 text-slate-700 font-medium">
                      WA: {rec.citizenWhatsappStatus}
                    </span>
                    <span className="text-slate-400">
                      {new Date(rec.createdAt).toLocaleTimeString("pt-BR", {
                        hour: "2-digit",
                        minute: "2-digit",
                      })}
                    </span>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>
    </AppShell>
  );
}
