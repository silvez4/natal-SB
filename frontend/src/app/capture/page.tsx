"use client";

import React, { useEffect, useRef, useState } from "react";
import {
  Camera,
  CheckCircle2,
  RefreshCw,
  Send,
  SwitchCamera,
  Upload,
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

  const [cameraActive, setCameraActive] = useState(false);
  const [facingMode, setFacingMode] = useState<"environment" | "user">("environment");
  const [capturedBlob, setCapturedBlob] = useState<Blob | null>(null);
  const [capturedPreviewUrl, setCapturedPreviewUrl] = useState<string | null>(null);

  const [submitting, setSubmitting] = useState(false);
  const [createdRecord, setCreatedRecord] = useState<PhotoRecord | null>(null);
  const [finalImageUrl, setFinalImageUrl] = useState<string | null>(null);
  const [sendingWhatsapp, setSendingWhatsapp] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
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
      stopCamera();
    };
  }, []);

  async function startCamera(mode: "environment" | "user" = facingMode) {
    setError(null);
    stopCamera();
    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: mode, width: { ideal: 1280 }, height: { ideal: 1280 } },
        audio: false,
      });
      streamRef.current = stream;
      if (videoRef.current) {
        videoRef.current.srcObject = stream;
      }
      setCameraActive(true);
    } catch {
      setError(
        "Não foi possível abrir a câmera diretamente. Use o botão 'Tirar / Enviar Foto' abaixo."
      );
    }
  }

  function stopCamera() {
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
    setCameraActive(false);
  }

  function toggleFacingMode() {
    const next = facingMode === "environment" ? "user" : "environment";
    setFacingMode(next);
    if (cameraActive) {
      startCamera(next);
    }
  }

  function takeSnapshot() {
    const video = videoRef.current;
    if (!video) return;
    const canvas = document.createElement("canvas");
    canvas.width = video.videoWidth || 1080;
    canvas.height = video.videoHeight || 1080;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;
    ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
    canvas.toBlob(
      (blob) => {
        if (blob) {
          setCapturedBlob(blob);
          setCapturedPreviewUrl(URL.createObjectURL(blob));
          stopCamera();
        }
      },
      "image/jpeg",
      0.92
    );
  }

  function handleFileSelected(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    setCapturedBlob(file);
    setCapturedPreviewUrl(URL.createObjectURL(file));
    stopCamera();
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
                  onClick={handleSendWhatsapp}
                  disabled={sendingWhatsapp}
                  className="w-full py-3 px-4 rounded-xl bg-emerald-600 hover:bg-emerald-700 disabled:opacity-60 text-white font-semibold text-sm flex items-center justify-center gap-2 transition cursor-pointer"
                >
                  <Send className="w-4 h-4" />
                  {sendingWhatsapp
                    ? "Enviando..."
                    : "Enviar Foto no WhatsApp (Cidadão + Prefeitura)"}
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
                    onClick={() => startCamera()}
                    className="px-3 py-1.5 rounded-lg bg-rose-50 text-rose-800 hover:bg-rose-100 text-xs font-semibold flex items-center gap-1.5 cursor-pointer"
                  >
                    <Camera className="w-4 h-4" />
                    Abrir Câmera
                  </button>

                  {cameraActive && (
                    <button
                      type="button"
                      onClick={toggleFacingMode}
                      className="px-3 py-1.5 rounded-lg bg-slate-100 text-slate-700 hover:bg-slate-200 text-xs font-semibold flex items-center gap-1.5 cursor-pointer"
                    >
                      <SwitchCamera className="w-4 h-4" />
                      Inverter
                    </button>
                  )}

                  <button
                    type="button"
                    onClick={() => fileInputRef.current?.click()}
                    className="px-3 py-1.5 rounded-lg bg-slate-100 text-slate-700 hover:bg-slate-200 text-xs font-semibold flex items-center gap-1.5 cursor-pointer"
                  >
                    <Upload className="w-4 h-4" />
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

              {/* Camera / Preview frame container */}
              <div className="relative w-full max-w-sm mx-auto aspect-[4/5] rounded-2xl overflow-hidden bg-slate-900 border border-slate-300 flex items-center justify-center">
                {cameraActive ? (
                  <video
                    ref={videoRef}
                    autoPlay
                    playsInline
                    muted
                    className="w-full h-full object-cover"
                  />
                ) : capturedPreviewUrl ? (
                  <img
                    src={capturedPreviewUrl}
                    alt="Prévia da foto"
                    className="w-full h-full object-cover"
                  />
                ) : (
                  <div className="text-center text-slate-400 px-6 text-sm">
                    Clique em &ldquo;Abrir Câmera&rdquo; ou &ldquo;Tirar / Enviar Foto&rdquo; para fotografar o cidadão.
                  </div>
                )}

                {templateUrl && (
                  <img
                    src={templateUrl}
                    alt="Moldura ativa"
                    className="absolute inset-0 w-full h-full object-fill pointer-events-none"
                  />
                )}
              </div>

              {cameraActive && (
                <div className="flex justify-center">
                  <button
                    type="button"
                    onClick={takeSnapshot}
                    className="px-6 py-3 rounded-full bg-rose-700 hover:bg-rose-800 text-white font-semibold text-sm shadow-lg flex items-center gap-2 cursor-pointer"
                  >
                    <Camera className="w-5 h-5" />
                    Capturar Foto Agora
                  </button>
                </div>
              )}

              {capturedPreviewUrl && !cameraActive && (
                <div className="flex justify-center">
                  <button
                    type="button"
                    onClick={() => {
                      setCapturedBlob(null);
                      setCapturedPreviewUrl(null);
                      startCamera();
                    }}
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
