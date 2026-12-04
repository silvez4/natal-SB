"use client";

import React, { useEffect, useRef, useState } from "react";
import {
  Camera,
  CheckCircle2,
  Download,
  ExternalLink,
  RefreshCw,
  Send,
  Share2,
  UserPlus,
} from "lucide-react";
import { AppShell } from "@/components/AppShell";
import {
  apiFetch,
  fetchProtectedImageUrl,
  formatBrazilPhoneMask,
  formatDisplayPhone,
  PhotoRecord,
  TemplateInfo,
} from "@/lib/api";

export default function CapturePage() {
  const [citizenName, setCitizenName] = useState("");
  const [citizenWhatsapp, setCitizenWhatsapp] = useState("");
  const [templateInfo, setTemplateInfo] = useState<TemplateInfo | null>(null);
  const [templateUrl, setTemplateUrl] = useState<string | null>(null);

  const [capturedBlob, setCapturedBlob] = useState<Blob | null>(null);
  const [capturedPreviewUrl, setCapturedPreviewUrl] = useState<string | null>(null);

  const [submitting, setSubmitting] = useState(false);
  const [createdRecord, setCreatedRecord] = useState<PhotoRecord | null>(null);
  const [finalImageUrl, setFinalImageUrl] = useState<string | null>(null);
  const [sendingWhatsapp, setSendingWhatsapp] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const fileInputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    let mounted = true;
    async function loadTemplate() {
      try {
        const info = await apiFetch<TemplateInfo>("/templates/active");
        const imgUrl = await fetchProtectedImageUrl("/templates/active/image");
        if (mounted) {
          setTemplateInfo(info);
          setTemplateUrl(imgUrl);
        }
      } catch (err) {
        if (mounted) {
          setError(err instanceof Error ? err.message : "Erro ao carregar moldura.");
        }
      }
    }
    loadTemplate();
    return () => {
      mounted = false;
    };
  }, []);

  async function normalizePhotoOrientation(file: File): Promise<Blob> {
    const maxDim = 1800;
    try {
      const bitmap = await createImageBitmap(file);
      const scale = Math.min(1, maxDim / Math.max(bitmap.width, bitmap.height));
      const w = Math.round(bitmap.width * scale);
      const h = Math.round(bitmap.height * scale);
      const canvas = document.createElement("canvas");
      canvas.width = w;
      canvas.height = h;
      const ctx = canvas.getContext("2d");
      if (!ctx) {
        bitmap.close();
        return file;
      }
      ctx.drawImage(bitmap, 0, 0, w, h);
      bitmap.close();
      return await new Promise<Blob>((resolve) => {
        canvas.toBlob((b) => resolve(b || file), "image/jpeg", 0.92);
      });
    } catch {
      return file;
    }
  }

  async function handleFileSelected(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    const normalized = await normalizePhotoOrientation(file);
    setCapturedBlob(normalized);
    setCapturedPreviewUrl(URL.createObjectURL(normalized));
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!capturedBlob) {
      setError("Tire ou selecione uma foto do cidadão antes de salvar.");
      return;
    }
    setError(null);
    setSubmitting(true);
    try {
      const fd = new FormData();
      fd.append("citizenName", citizenName.trim());
      fd.append("citizenWhatsapp", citizenWhatsapp);
      fd.append("photo", capturedBlob, "foto-cidadao.jpg");

      const rec = await apiFetch<PhotoRecord>("/records", {
        method: "POST",
        body: fd,
      });
      const finalUrl = await fetchProtectedImageUrl(`/records/${rec.id}/image`);
      setCreatedRecord(rec);
      setFinalImageUrl(finalUrl);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao salvar registro.");
    } finally {
      setSubmitting(false);
    }
  }

  async function handleSendWhatsapp() {
    if (!createdRecord) return;
    setSendingWhatsapp(true);
    setError(null);
    try {
      const updated = await apiFetch<PhotoRecord>(
        `/records/${createdRecord.id}/send-whatsapp`,
        { method: "POST" }
      );
      setCreatedRecord(updated);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao enviar WhatsApp.");
    } finally {
      setSendingWhatsapp(false);
    }
  }

  const PREFEITURA_WAME_NUMBER = "557499162415";
  const WHATSAPP_TEXT = "@prefbonfim - https://www.instagram.com/prefbonfim";

  function buildWaMeUrl(phoneDigits: string) {
    const clean = phoneDigits.replace(/\D/g, "");
    const withCountry = clean.startsWith("55") ? clean : `55${clean}`;
    return `https://wa.me/${withCountry}?text=${encodeURIComponent(WHATSAPP_TEXT)}`;
  }

  function downloadFinalPhoto() {
    if (!finalImageUrl || !createdRecord) return;
    const a = document.createElement("a");
    a.href = finalImageUrl;
    a.download = `foto-${createdRecord.citizenName.replace(/\s+/g, "_")}.jpg`;
    a.click();
  }

  async function handleShareOrDownload() {
    if (!finalImageUrl || !createdRecord) return;
    try {
      const res = await fetch(finalImageUrl);
      const blob = await res.blob();
      const file = new File([blob], `recordacao-${createdRecord.id}.jpg`, {
        type: "image/jpeg",
      });
      if (navigator.share && navigator.canShare?.({ files: [file] })) {
        await navigator.share({
          files: [file],
          text: WHATSAPP_TEXT,
        });
        if (!sendingWhatsapp) handleSendWhatsapp();
        return;
      }
    } catch {
      // Fallback to download below
    }
    downloadFinalPhoto();
  }

  function handleReset() {
    setCitizenName("");
    setCitizenWhatsapp("");
    setCapturedBlob(null);
    setCapturedPreviewUrl(null);
    setCreatedRecord(null);
    setFinalImageUrl(null);
    setError(null);
  }

  return (
    <AppShell>
      <div className="max-w-2xl mx-auto space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h1 className="text-xl font-bold text-slate-900">
              Cadastro de Cidadão e Foto do Evento
            </h1>
            <p className="text-sm text-slate-500">
              {templateInfo
                ? `Moldura ativa: ${templateInfo.name}`
                : "Carregando moldura..."}
            </p>
          </div>
        </div>

        {error && (
          <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-red-700 text-sm">
            {error}
          </div>
        )}

        {createdRecord && finalImageUrl ? (
          <div className="bg-white rounded-2xl border border-slate-200 shadow-sm p-6 space-y-5">
            <div className="flex items-center gap-2 text-emerald-700 font-semibold">
              <CheckCircle2 className="w-5 h-5" />
              Foto registrada e moldura aplicada com sucesso!
            </div>

            <div className="grid sm:grid-cols-2 gap-4 items-start">
              <div className="rounded-xl overflow-hidden border border-slate-200 bg-slate-100">
                <img
                  src={finalImageUrl}
                  alt={`Foto de ${createdRecord.citizenName}`}
                  className="w-full h-auto object-contain"
                />
              </div>

              <div className="space-y-4">
                <div className="text-sm space-y-1">
                  <p className="text-slate-500">Cidadão cadastrado</p>
                  <p className="font-semibold text-slate-900">
                    {createdRecord.citizenName}
                  </p>
                  <p className="text-slate-700">
                    WhatsApp: {formatDisplayPhone(createdRecord.citizenWhatsapp)}
                  </p>
                </div>

                <div className="p-3 rounded-xl bg-slate-50 border border-slate-200 text-xs space-y-1">
                  <div>
                    Status Cidadão:{" "}
                    <span className="font-semibold">
                      {createdRecord.citizenWhatsappStatus}
                    </span>
                  </div>
                  <div>
                    Status Prefeitura:{" "}
                    <span className="font-semibold">
                      {createdRecord.prefeituraWhatsappStatus}
                    </span>
                  </div>
                  {createdRecord.whatsappErrorMessage && (
                    <div className="text-amber-700 pt-1">
                      {createdRecord.whatsappErrorMessage}
                    </div>
                  )}
                </div>

                <button
                  type="button"
                  onClick={handleShareOrDownload}
                  className="w-full py-3 px-4 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white font-semibold text-sm flex items-center justify-center gap-2 transition cursor-pointer"
                >
                  <Share2 className="w-4 h-4" />
                  Compartilhar Foto + Texto no WhatsApp
                </button>

                <a
                  href={buildWaMeUrl(createdRecord.citizenWhatsapp)}
                  target="_blank"
                  rel="noopener noreferrer"
                  onClick={() => {
                    downloadFinalPhoto();
                    if (!sendingWhatsapp) handleSendWhatsapp();
                  }}
                  className="w-full py-2.5 px-4 rounded-xl bg-emerald-50 hover:bg-emerald-100 border border-emerald-200 text-emerald-800 font-semibold text-xs flex items-center justify-center gap-2 transition cursor-pointer"
                >
                  <Send className="w-4 h-4" />
                  Enviar Foto WhatsApp (Cidadão)
                </a>

                <a
                  href={buildWaMeUrl(PREFEITURA_WAME_NUMBER)}
                  target="_blank"
                  rel="noopener noreferrer"
                  onClick={downloadFinalPhoto}
                  className="w-full py-2.5 px-4 rounded-xl bg-emerald-50 hover:bg-emerald-100 border border-emerald-200 text-emerald-800 font-semibold text-xs flex items-center justify-center gap-2 transition cursor-pointer"
                >
                  <ExternalLink className="w-4 h-4" />
                  Enviar Cópia (Gabinete)
                </a>

                <button
                  type="button"
                  onClick={downloadFinalPhoto}
                  className="w-full py-2 px-4 rounded-xl bg-slate-100 hover:bg-slate-200 text-slate-700 font-semibold text-xs flex items-center justify-center gap-2 transition cursor-pointer"
                >
                  <Download className="w-4 h-4" />
                  Baixar Foto
                </button>

                <button
                  onClick={handleReset}
                  className="w-full py-2.5 px-4 rounded-xl border border-slate-300 hover:bg-slate-50 text-slate-700 font-medium text-sm flex items-center justify-center gap-2 transition cursor-pointer"
                >
                  <UserPlus className="w-4 h-4" />
                  Cadastrar Próximo Cidadão
                </button>
              </div>
            </div>
          </div>
        ) : (
          <form
            onSubmit={handleSubmit}
            className="bg-white rounded-2xl border border-slate-200 shadow-sm p-6 space-y-5"
          >
            <div className="grid sm:grid-cols-2 gap-4">
              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1">
                  Nome completo do cidadão *
                </label>
                <input
                  type="text"
                  required
                  minLength={3}
                  value={citizenName}
                  onChange={(e) => setCitizenName(e.target.value)}
                  placeholder="Ex: Maria Souza Santos"
                  className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 focus:outline-none focus:ring-2 focus:ring-rose-700 text-sm"
                />
              </div>

              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1">
                  Número do WhatsApp *
                </label>
                <input
                  type="tel"
                  required
                  value={citizenWhatsapp}
                  onChange={(e) =>
                    setCitizenWhatsapp(formatBrazilPhoneMask(e.target.value))
                  }
                  placeholder="(74) 99999-9999"
                  className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 focus:outline-none focus:ring-2 focus:ring-rose-700 text-sm"
                />
              </div>
            </div>

            <div className="space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-sm font-medium text-slate-700">
                  Foto com moldura do evento
                </span>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => fileInputRef.current?.click()}
                    className="px-3.5 py-2 rounded-lg bg-rose-50 text-rose-800 hover:bg-rose-100 text-xs font-semibold flex items-center gap-1.5 cursor-pointer"
                  >
                    <Camera className="w-4 h-4" />
                    Tirar / Enviar Foto
                  </button>
                  <input
                    ref={fileInputRef}
                    type="file"
                    accept="image/*"
                    capture="environment"
                    onChange={handleFileSelected}
                    className="hidden"
                  />
                </div>
              </div>

              {/* Preview frame container - adapts to active template aspect ratio */}
              <div
                style={{
                  aspectRatio: templateInfo
                    ? `${templateInfo.width} / ${templateInfo.height}`
                    : "4 / 5",
                }}
                className="relative w-full max-w-sm mx-auto rounded-2xl overflow-hidden bg-slate-900 border border-slate-300 flex items-center justify-center"
              >
                {capturedPreviewUrl ? (
                  <img
                    src={capturedPreviewUrl}
                    alt="Prévia da foto"
                    className="w-full h-full object-cover"
                  />
                ) : (
                  <div className="text-center text-slate-400 px-6 text-sm">
                    Clique em &ldquo;Tirar / Enviar Foto&rdquo; para fotografar o cidadão.
                  </div>
                )}

                {templateUrl && (
                  <img
                    src={templateUrl}
                    alt="Moldura ativa"
                    className="absolute inset-0 w-full h-full object-contain pointer-events-none"
                  />
                )}
              </div>

              {capturedPreviewUrl && (
                <div className="flex justify-center">
                  <button
                    type="button"
                    onClick={() => fileInputRef.current?.click()}
                    className="text-xs text-slate-600 hover:text-slate-900 flex items-center gap-1 cursor-pointer"
                  >
                    <RefreshCw className="w-3.5 h-3.5" />
                    Tirar outra foto
                  </button>
                </div>
              )}
            </div>

            <button
              type="submit"
              disabled={submitting || !capturedBlob}
              className="w-full py-3.5 rounded-xl bg-rose-800 hover:bg-rose-900 disabled:opacity-50 text-white font-semibold text-sm transition cursor-pointer"
            >
              {submitting
                ? "Aplicando moldura e salvando..."
                : "Salvar Cadastro e Gerar Foto Final"}
            </button>
          </form>
        )}
      </div>
    </AppShell>
  );
}
