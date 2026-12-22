import type { ApiEnvelope, AuditResult, EfosImportStatus, EfosRecord, WatchlistRecord } from "@/lib/types";

const API_ROOT = "/backend/api/v1";

export class ApiError extends Error {
  constructor(message: string, public readonly status: number, public readonly body: unknown = null) {
    super(message);
    this.name = "ApiError";
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(`${API_ROOT}${path}`, {
    ...init,
    headers: { Accept: "application/json", ...init?.headers },
  });
  if (!response.ok) {
    const body = await response.json().catch(() => null) as { detail?: string; message?: string; nextAllowedAt?: string; lastAttemptAt?: string } | null;
    throw new ApiError(body?.detail ?? body?.message ?? `Error HTTP ${response.status}`, response.status, body);
  }
  return response.json() as Promise<T>;
}

export function auditXml(file: File): Promise<AuditResult> {
  const body = new FormData();
  body.append("file", file);
  return request("/cfdi/audits/xml", { method: "POST", body });
}

export function getAudit(jobId: string): Promise<AuditResult> {
  return request(`/cfdi/audits/${encodeURIComponent(jobId)}`);
}

export async function searchEfos(rfc: string): Promise<EfosRecord[]> {
  const response = await request<ApiEnvelope<EfosRecord[]>>(`/efos/rfc/${encodeURIComponent(rfc)}`);
  return response.data;
}

export async function getWatchlist(): Promise<WatchlistRecord[]> {
  const response = await request<ApiEnvelope<WatchlistRecord[]>>("/watchlist");
  return response.data;
}

export async function addWatchlist(rfc: string, motivo: string): Promise<void> {
  await request("/watchlist", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ rfc, motivo }),
  });
}

export async function removeWatchlist(rfc: string): Promise<void> {
  await request(`/watchlist/${encodeURIComponent(rfc)}`, { method: "DELETE" });
}

export async function importEfos(): Promise<string> {
  const response = await request<ApiEnvelope<{ inserted: number; totalRows?: number }>>("/efos/imports/69b", { method: "POST" });
  return response.message;
}

export async function checkBackend(): Promise<boolean> {
  try {
    const response = await fetch("/backend/actuator/health", { cache: "no-store" });
    return response.ok;
  } catch {
    return false;
  }
}

export async function getImportStatus(): Promise<EfosImportStatus> {
  return request("/efos/imports/status");
}

export async function getLastImport(): Promise<string> {
  const response = await request<ApiEnvelope<{ id: string }>>("/efos/imports/last");
  return response.data.id;
}

export async function getEfosImportStatus(): Promise<EfosImportStatus> {
  return request<EfosImportStatus>("/efos/imports/69b/status");
}