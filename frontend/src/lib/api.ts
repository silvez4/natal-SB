export const API_URL =
  process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080/api";

export type UserRole = "ADMIN" | "STAFF";

export interface AuthUser {
  id: string;
  name: string;
  email: string;
  role: UserRole;
}

export interface PhotoRecord {
  id: string;
  citizenName: string;
  citizenWhatsapp: string;
  templateName: string;
  createdByName: string;
  createdById: string;
  citizenWhatsappStatus: string;
  prefeituraWhatsappStatus: string;
  whatsappErrorMessage: string | null;
  whatsappSentAt: string | null;
  createdAt: string;
}

export interface TemplateInfo {
  id: string;
  name: string;
  width: number;
  height: number;
  active: boolean;
  createdAt: string;
}

export interface AdminUser {
  id: string;
  name: string;
  email: string;
  role: UserRole;
  active: boolean;
  createdAt: string;
}

export interface StaffBreakdown {
  userId: string;
  userName: string;
  userEmail: string;
  totalPhotos: number;
  whatsappSentCount: number;
}

export interface ReportSummary {
  totalPhotos: number;
  totalCitizens: number;
  whatsappSentCount: number;
  byStaff: StaffBreakdown[];
}

export function getToken(): string | null {
  if (typeof window === "undefined") return null;
  return localStorage.getItem("evento_token");
}

export function getStoredUser(): AuthUser | null {
  if (typeof window === "undefined") return null;
  const raw = localStorage.getItem("evento_user");
  if (!raw) return null;
  try {
    return JSON.parse(raw) as AuthUser;
  } catch {
    return null;
  }
}

export function saveAuth(token: string, user: AuthUser): void {
  localStorage.setItem("evento_token", token);
  localStorage.setItem("evento_user", JSON.stringify(user));
}

export function clearAuth(): void {
  localStorage.removeItem("evento_token");
  localStorage.removeItem("evento_user");
}

export async function apiFetch<T>(
  path: string,
  options: RequestInit = {}
): Promise<T> {
  const token = getToken();
  const headers = new Headers(options.headers || {});
  if (token) {
    headers.set("Authorization", `Bearer ${token}`);
  }
  if (!(options.body instanceof FormData) && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }

  const res = await fetch(`${API_URL}${path}`, {
    ...options,
    headers,
  });

  if (res.status === 401) {
    clearAuth();
    if (typeof window !== "undefined") {
      window.location.href = "/login";
    }
    throw new Error("Sessão expirada. Faça login novamente.");
  }

  if (!res.ok) {
    let message = "Erro ao comunicar com o servidor.";
    try {
      const err = await res.json();
      if (err?.message) message = err.message;
    } catch {
      // ignore json parse error
    }
    throw new Error(message);
  }

  if (res.status === 204) {
    return undefined as T;
  }

  return res.json() as Promise<T>;
}

export async function fetchProtectedImageUrl(path: string): Promise<string> {
  const token = getToken();
  const res = await fetch(`${API_URL}${path}`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  });
  if (!res.ok) {
    throw new Error("Não foi possível carregar a imagem.");
  }
  const blob = await res.blob();
  return URL.createObjectURL(blob);
}

export function formatBrazilPhoneMask(value: string): string {
  const digits = value.replace(/\D/g, "").slice(0, 11);
  if (digits.length <= 2) return digits;
  if (digits.length <= 7) return `(${digits.slice(0, 2)}) ${digits.slice(2)}`;
  return `(${digits.slice(0, 2)}) ${digits.slice(2, 7)}-${digits.slice(7)}`;
}

export function formatDisplayPhone(digits: string): string {
  const clean = digits.replace(/\D/g, "");
  const local = clean.startsWith("55") && clean.length >= 12 ? clean.slice(2) : clean;
  if (local.length === 11) {
    return `(${local.slice(0, 2)}) ${local.slice(2, 7)}-${local.slice(7)}`;
  }
  if (local.length === 10) {
    return `(${local.slice(0, 2)}) ${local.slice(2, 6)}-${local.slice(6)}`;
  }
  return digits;
}
