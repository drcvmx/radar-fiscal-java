export interface AuditItem {
  id: string;
  jobId: string;
  cfdiUuid: string;
  rfcEmisor: string;
  rfcReceptor: string;
  total: number | string;
  metodoPago: string;
  hasPaymentComplement: boolean | null;
  paymentComplementMissing: boolean | null;
  codigoEstatus: string | null;
  estado: string | null;
  esCancelable: string | null;
  estatusCancelacion: string | null;
  errorMessage: string | null;
  checkedAt: string | null;
  createdAt: string;
}

export interface AuditJob {
  id: string;
  status: string;
  requestedAt: string;
  completedAt: string | null;
  invoiceCount: number;
  successfulCount: number;
  failedCount: number;
}

export interface AuditResult {
  job: AuditJob;
  items: AuditItem[];
}

export interface EfosRecord {
  id: string;
  rfc: string;
  nombre: string | null;
  situacion: string | null;
  fechaPublicacion: string | null;
  fuente: string | null;
}

export interface WatchlistRecord {
  id: string;
  rfc: string;
  activo: boolean;
  motivo: string | null;
  createdAt: string;
}

export interface ApiEnvelope<T> {
  status: string;
  message: string;
  data: T;
}

export interface EfosImportStatus {
  available: boolean;
  lastAttemptAt: string | null;
  nextAllowedAt: string | null;
}