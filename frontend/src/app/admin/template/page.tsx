"use client";

import React, { useEffect, useState } from "react";
import { CheckCircle2, Image as ImageIcon, Trash2, Upload } from "lucide-react";
import { AppShell } from "@/components/AppShell";
import { apiFetch, fetchProtectedImageUrl, TemplateInfo } from "@/lib/api";

export default function AdminTemplatePage() {
  const [templates, setTemplates] = useState<TemplateInfo[]>([]);
  const [previewUrls, setPreviewUrls] = useState<Record<string, string>>({});
  const [name, setName] = useState("");
  const [file, setFile] = useState<File | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function loadTemplates() {
    try {
      const list = await apiFetch<TemplateInfo[]>("/admin/templates");
      setTemplates(list);
      const urls: Record<string, string> = {};
      await Promise.all(
        list.map(async (t) => {
          try {
            urls[t.id] = await fetchProtectedImageUrl(`/admin/templates/${t.id}/image`);
          } catch {
            // ignore
          }
        })
      );
      setPreviewUrls(urls);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao carregar molduras.");
    }
  }

  useEffect(() => {
    loadTemplates();
  }, []);

  async function handleUpload(e: React.FormEvent) {
    e.preventDefault();
    if (!file) {
      setError("Selecione um arquivo PNG com transparência.");
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const fd = new FormData();
      fd.append("name", name.trim());
      fd.append("file", file);
      await apiFetch<TemplateInfo>("/admin/templates", {
        method: "POST",
        body: fd,
      });
      setName("");
      setFile(null);
      await loadTemplates();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao enviar moldura.");
    } finally {
      setLoading(false);
    }
  }

  async function handleActivate(id: string) {
    setError(null);
    try {
      await apiFetch<TemplateInfo>(`/admin/templates/${id}/activate`, {
        method: "PUT",
      });
      await loadTemplates();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao ativar moldura.");
    }
  }

  async function handleDelete(id: string, templateName: string) {
    if (!confirm(`Deseja realmente excluir a moldura "${templateName}"?`)) {
      return;
    }
    setError(null);
    try {
      await apiFetch<void>(`/admin/templates/${id}`, {
        method: "DELETE",
      });
      await loadTemplates();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao excluir moldura.");
    }
  }

  return (
    <AppShell requireAdmin>
      <div className="space-y-6">
        <div>
          <h1 className="text-xl font-bold text-slate-900">
            Gerenciar Moldura PNG do Evento
          </h1>
          <p className="text-sm text-slate-500">
            Envie uma imagem PNG com fundo transparente na área da foto. A moldura ativa é aplicada automaticamente em todas as fotos tiradas.
          </p>
        </div>

        {error && (
          <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-red-700 text-sm">
            {error}
          </div>
        )}

        <form
          onSubmit={handleUpload}
          className="bg-white rounded-2xl border border-slate-200 shadow-sm p-6 space-y-4"
        >
          <h2 className="font-semibold text-slate-900 flex items-center gap-2">
            <Upload className="w-4 h-4 text-rose-700" />
            Enviar Nova Moldura PNG
          </h2>
          <div className="grid sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-medium text-slate-700 mb-1">
                Nome da Moldura *
              </label>
              <input
                type="text"
                required
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="Ex: Natal Encantado 2026"
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700 mb-1">
                Arquivo PNG (com transparência) *
              </label>
              <input
                type="file"
                accept="image/png"
                required
                onChange={(e) => setFile(e.target.files?.[0] || null)}
                className="w-full text-sm text-slate-600 file:mr-3 file:py-2 file:px-4 file:rounded-xl file:border-0 file:bg-rose-50 file:text-rose-800 file:font-semibold hover:file:bg-rose-100"
              />
            </div>
          </div>
          <button
            type="submit"
            disabled={loading}
            className="px-5 py-2.5 rounded-xl bg-rose-800 hover:bg-rose-900 disabled:opacity-60 text-white text-sm font-semibold cursor-pointer"
          >
            {loading ? "Enviando..." : "Salvar e Ativar Moldura"}
          </button>
        </form>

        <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {templates.map((t) => (
            <div
              key={t.id}
              className={`bg-white rounded-2xl border p-4 space-y-3 ${
                t.active ? "border-rose-600 ring-2 ring-rose-100" : "border-slate-200"
              }`}
            >
              <div
                style={{ aspectRatio: `${t.width} / ${t.height}` }}
                className="max-h-96 mx-auto rounded-xl overflow-hidden bg-slate-100 flex items-center justify-center border border-slate-200"
              >
                {previewUrls[t.id] ? (
                  <img
                    src={previewUrls[t.id]}
                    alt={t.name}
                    className="w-full h-full object-contain"
                  />
                ) : (
                  <ImageIcon className="w-8 h-8 text-slate-400" />
                )}
              </div>
              <div>
                <div className="font-semibold text-slate-900 text-sm">{t.name}</div>
                <div className="text-xs text-slate-500">
                  {t.width} x {t.height}px
                </div>
              </div>
              {t.active ? (
                <div className="inline-flex items-center gap-1.5 text-xs font-semibold text-emerald-700 bg-emerald-50 px-3 py-1.5 rounded-lg">
                  <CheckCircle2 className="w-4 h-4" />
                  Moldura Ativa
                </div>
              ) : (
                <div className="flex gap-2">
                  <button
                    onClick={() => handleActivate(t.id)}
                    className="flex-1 py-2 rounded-xl border border-slate-300 hover:bg-slate-50 text-xs font-semibold text-slate-700 cursor-pointer"
                  >
                    Ativar esta Moldura
                  </button>
                  <button
                    onClick={() => handleDelete(t.id, t.name)}
                    title="Excluir moldura"
                    className="px-3 py-2 rounded-xl border border-red-200 bg-red-50 hover:bg-red-100 text-xs font-semibold text-red-700 flex items-center gap-1 cursor-pointer"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                    Excluir
                  </button>
                </div>
              )}
            </div>
          ))}
        </div>
      </div>
    </AppShell>
  );
}
