"use client";

import { ChangeEvent, DragEvent, FormEvent, useEffect, useMemo, useState } from "react";
import Image from "next/image";
import {
  Activity, AlertCircle, ArrowDownToLine, ArrowRight, BadgeCheck, Ban, Check, CheckCircle2,
  ChevronDown, CircleHelp, Clock3, FileCheck2, FileText, Fingerprint, FolderSearch, Gauge,
  LoaderCircle, Menu, Plus, Search, ShieldAlert, ShieldCheck, ShieldEllipsis, Upload, X,
} from "lucide-react";
import { addWatchlist, ApiError, auditXml, checkBackend, getAudit, getEfosImportStatus, getWatchlist, importEfos,
  removeWatchlist, searchEfos } from "@/lib/api";
import { formatDate, formatMoney, normalizeRfc } from "@/lib/format";
import type { AuditResult, EfosImportStatus, EfosRecord, WatchlistRecord } from "@/lib/types";

type Section = "cfdi" | "efos";

const RFC_PATTERN = /^[A-Z&Ñ]{3,4}[0-9]{6}[A-Z0-9]{3}$/;

export default function Home() {
  const [section, setSection] = useState<Section>("cfdi");
  const [apiOnline, setApiOnline] = useState<boolean | null>(null);
  const [audit, setAudit] = useState<AuditResult | null>(null);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [jobInput, setJobInput] = useState("");
  const [busy, setBusy] = useState(false);
  const [dragging, setDragging] = useState(false);
  const [message, setMessage] = useState<{ kind: "error" | "success"; text: string } | null>(null);
  const [efosMatch, setEfosMatch] = useState<EfosRecord[] | null>(null);
  const [efosCheckBusy, setEfosCheckBusy] = useState(false);
  const [queryRfc, setQueryRfc] = useState("");
  const [searchedRfc, setSearchedRfc] = useState("");
  const [efosHistory, setEfosHistory] = useState<EfosRecord[] | null>(null);
  const [watchlist, setWatchlist] = useState<WatchlistRecord[]>([]);
  const [watchlistLoaded, setWatchlistLoaded] = useState(false);
  const [watchlistActionRfc, setWatchlistActionRfc] = useState<string | null>(null);
  const [importBusy, setImportBusy] = useState(false);
  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const [efosImportStatus, setEfosImportStatus] = useState<EfosImportStatus | null>(null);

  useEffect(() => {
    void checkBackend().then(setApiOnline);
    void getWatchlist().then((items) => {
      setWatchlist(items);
      setWatchlistLoaded(true);
    }).catch((error: unknown) => {
      setWatchlistLoaded(false);
      setMessage({
        kind: "error",
        text: error instanceof Error ? `No se pudo cargar la watchlist: ${error.message}` : "No se pudo cargar la watchlist.",
      });
    });
    void getEfosImportStatus().then(setEfosImportStatus).catch(() => setEfosImportStatus(null));
  }, []);

  useEffect(() => {
    const timer = window.setInterval(() => {
      void getEfosImportStatus().then(setEfosImportStatus).catch(() => undefined);
    }, 30_000);
    return () => window.clearInterval(timer);
  }, []);

  const activeWatchlist = useMemo(() => watchlist.filter((item) => item.activo), [watchlist]);
  const watchedRfcs = useMemo(() => new Set(activeWatchlist.map((item) => normalizeRfc(item.rfc))), [activeWatchlist]);
  const currentIsWatched = searchedRfc ? watchedRfcs.has(searchedRfc) : false;
  const watchlistCount = watchlistLoaded ? activeWatchlist.length.toString().padStart(2, "0") : "—";

  function showError(error: unknown) {
    setMessage({ kind: "error", text: error instanceof Error ? error.message : "Ocurrió un error inesperado." });
  }

  function acceptFile(file?: File) {
    setMessage(null);
    if (!file) return;
    if (!file.name.toLowerCase().endsWith(".xml")) {
      setSelectedFile(null);
      setMessage({ kind: "error", text: "Selecciona un archivo con extensión .xml." });
      return;
    }
    if (file.size > 5 * 1024 * 1024) {
      setSelectedFile(null);
      setMessage({ kind: "error", text: "El XML supera el límite de 5 MB." });
      return;
    }
    setSelectedFile(file);
  }

  function onFileChange(event: ChangeEvent<HTMLInputElement>) {
    acceptFile(event.target.files?.[0]);
  }

  function onDrop(event: DragEvent<HTMLLabelElement>) {
    event.preventDefault();
    setDragging(false);
    acceptFile(event.dataTransfer.files[0]);
  }

  async function auditSelectedFile(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selectedFile) return;
    setBusy(true);
    setMessage(null);
    setEfosMatch(null);
    try {
      const result = await auditXml(selectedFile);
      setAudit(result);
      setJobInput(result.job.id);
      setApiOnline(true);
      const issuerRfc = result.items[0]?.rfcEmisor;
      if (issuerRfc) {
        setEfosCheckBusy(true);
        try {
          setEfosMatch(await searchEfos(issuerRfc));
        } catch {
          setEfosMatch(null);
        } finally {
          setEfosCheckBusy(false);
        }
      }
      setMessage({ kind: "success", text: "Auditoría completada. Resultado SAT guardado." });
    } catch (error) {
      showError(error);
      setApiOnline(false);
    } finally {
      setBusy(false);
    }
  }

  async function lookupJob(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const id = jobInput.trim();
    if (!id) return;
    setBusy(true);
    setMessage(null);
    try {
      setAudit(await getAudit(id));
      setApiOnline(true);
      setEfosMatch(null);
    } catch (error) {
      showError(error);
    } finally {
      setBusy(false);
    }
  }

  async function lookupRfc(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const normalized = normalizeRfc(queryRfc);
    if (!RFC_PATTERN.test(normalized)) {
      setMessage({ kind: "error", text: "Escribe un RFC válido de 12 o 13 caracteres." });
      return;
    }
    setBusy(true);
    setMessage(null);
    setSearchedRfc(normalized);
    try {
      setEfosHistory(await searchEfos(normalized));
      setApiOnline(true);
    } catch (error) {
      showError(error);
      setEfosHistory(null);
    } finally {
      setBusy(false);
    }
  }

  async function syncWatchlist() {
    const items = await getWatchlist();
    setWatchlist(items);
    setWatchlistLoaded(true);
    return items;
  }

  async function toggleWatchlist() {
    const rfc = searchedRfc;
    if (!rfc || watchlistActionRfc) return;
    setWatchlistActionRfc(rfc);
    setMessage(null);
    try {
      if (watchedRfcs.has(rfc)) {
        await removeWatchlist(rfc);
        await syncWatchlist();
        setMessage({ kind: "success", text: `${rfc} se quitó de la watchlist.` });
      } else {
        await addWatchlist(rfc, "Seguimiento desde Radar Fiscal");
        const items = await syncWatchlist();
        if (items.some((item) => normalizeRfc(item.rfc) === rfc && item.activo)) {
          setMessage({ kind: "success", text: `${rfc} está en la watchlist.` });
        } else {
          setMessage({ kind: "error", text: `El backend no confirmó el alta de ${rfc}. Actualiza la lista e inténtalo de nuevo.` });
        }
      }
    } catch (error) {
      if (error instanceof ApiError && error.status === 409) {
        try {
          const items = await syncWatchlist();
          if (items.some((item) => normalizeRfc(item.rfc) === rfc && item.activo)) {
            setMessage({ kind: "success", text: `${rfc} ya estaba en la watchlist; la lista se sincronizó.` });
            return;
          }
        } catch (syncError) {
          showError(syncError);
          return;
        }
      }
      if (error instanceof ApiError && error.status === 404 && watchedRfcs.has(rfc)) {
        try {
          const items = await syncWatchlist();
          if (!items.some((item) => normalizeRfc(item.rfc) === rfc && item.activo)) {
            setMessage({ kind: "success", text: `${rfc} ya no estaba activo; la lista se sincronizó.` });
            return;
          }
        } catch (syncError) {
          showError(syncError);
          return;
        }
      }
      showError(error);
    } finally {
      setWatchlistActionRfc(null);
    }
  }

  async function removeWatchedRfc(rfc: string) {
    if (watchlistActionRfc) return;
    setWatchlistActionRfc(rfc);
    setMessage(null);
    try {
      await removeWatchlist(rfc);
      await syncWatchlist();
      setMessage({ kind: "success", text: `${rfc} se quitó de la watchlist.` });
    } catch (error) {
      if (error instanceof ApiError && error.status === 404) {
        try {
          const items = await syncWatchlist();
          if (!items.some((item) => normalizeRfc(item.rfc) === rfc && item.activo)) {
            setMessage({ kind: "success", text: `${rfc} ya no estaba activo; la lista se sincronizó.` });
            return;
          }
        } catch (syncError) {
          showError(syncError);
          return;
        }
      }
      showError(error);
    } finally {
      setWatchlistActionRfc(null);
    }
  }

  async function refreshEfos() {
    setImportBusy(true);
    setMessage(null);
    try {
      const result = await importEfos();
      setMessage({ kind: "success", text: result });
      setEfosImportStatus(await getEfosImportStatus());
      if (searchedRfc) setEfosHistory(await searchEfos(searchedRfc));
    } catch (error) {
      if (error instanceof ApiError && error.status === 429) {
        try {
          setEfosImportStatus(await getEfosImportStatus());
        } catch {
          // Conserva el mensaje original si el estado no puede consultarse.
        }
      }
      showError(error);
    } finally {
      setImportBusy(false);
    }
  }

  function navigate(next: Section) {
    setSection(next);
    setMessage(null);
    setMobileNavOpen(false);
  }

  const items = audit?.items ?? [];
  const auditedCount = audit?.job.successfulCount ?? 0;
  const activeSectionLabel = section === "cfdi" ? "Auditoría CFDI" : "Consulta EFOS";

  const efosLocked = efosImportStatus?.available === false;
  const efosNextAllowed = efosImportStatus?.nextAllowedAt
    ? new Intl.DateTimeFormat("es-MX", { dateStyle: "medium", timeStyle: "short" }).format(new Date(efosImportStatus.nextAllowedAt))
    : null;

  return (
    <main className="app-shell">
      <aside className={`sidebar ${mobileNavOpen ? "sidebar-open" : ""}`}>
        <div className="brand-lockup">
          <Image className="brand-logo" src="/radar-fiscal-logo.svg" width={38} height={38} alt="Logo Radar Fiscal" />
          <div><strong>radar fiscal</strong><small>CONTROL DOCUMENTAL</small></div>
          <button className="icon-button mobile-close" aria-label="Cerrar navegación" onClick={() => setMobileNavOpen(false)}><X size={18} /></button>
        </div>
        <div className="workspace-switcher">
          <div className="workspace-avatar">OP</div>
          <div><strong>Operación fiscal</strong><small>Espacio de trabajo</small></div>
          <ChevronDown size={15} />
        </div>
        <p className="nav-caption">MÓDULOS</p>
        <nav className="main-nav" aria-label="Módulos">
          <button className={section === "cfdi" ? "nav-item active" : "nav-item"} onClick={() => navigate("cfdi")}>
            <FileCheck2 size={18} /><span>Auditoría CFDI</span><span className="nav-shortcut">01</span>
          </button>
          <button className={section === "efos" ? "nav-item active" : "nav-item"} onClick={() => navigate("efos")}>
            <ShieldEllipsis size={18} /><span>Lista 69-B</span><span className="nav-shortcut">02</span>
          </button>
        </nav>
        <div className="sidebar-bottom">
          <div className="sidebar-note"><Fingerprint size={17} /><span>Datos fiscales protegidos en tu entorno local</span></div>
          <div className="profile-row"><div className="profile-avatar">RF</div><div><strong>Radar Fiscal</strong><small>Administración</small></div><ChevronDown size={15} /></div>
        </div>
      </aside>

      {mobileNavOpen && <button className="nav-backdrop" aria-label="Cerrar menú" onClick={() => setMobileNavOpen(false)} />}

      <section className="main-area">
        <header className="topbar">
          <button className="icon-button mobile-menu" aria-label="Abrir navegación" onClick={() => setMobileNavOpen(true)}><Menu size={20} /></button>
          <div className="breadcrumbs"><span>Radar Fiscal</span><span className="crumb-slash">/</span><strong>{activeSectionLabel}</strong></div>
          <div className="topbar-right">
            <span className={`connection ${apiOnline === false ? "connection-off" : ""}`}><i />{apiOnline === null ? "Conectando" : apiOnline ? "API conectada" : "API sin conexión"}</span>
            <div className="topbar-date">{new Intl.DateTimeFormat("es-MX", { dateStyle: "medium" }).format(new Date())}</div>
          </div>
        </header>

        <div className="page-content">
          <div className="page-heading">
            <div>
              <p className="eyebrow">RADAR FISCAL <span>•</span> {section === "cfdi" ? "VERIFICACIÓN" : "LISTA NEGRA"}</p>
              <h1>{section === "cfdi" ? "Auditoría de comprobantes" : "Consulta de contribuyentes"}</h1>
              <p className="page-subtitle">{section === "cfdi" ? "Valida CFDI ante el SAT y revisa señales de riesgo en una sola vista." : "Consulta el historial 69-B y administra los RFC bajo seguimiento."}</p>
            </div>
            {section === "efos" && <button className="button button-secondary refresh-button" onClick={refreshEfos} disabled={importBusy || efosLocked}>
              {importBusy ? <LoaderCircle className="spin" size={16} /> : <ArrowDownToLine size={16} />}{importBusy ? "Actualizando lista" : efosLocked ? `Disponible ${efosNextAllowed ?? "más tarde"}` : "Actualizar lista 69-B"}
            </button>}
          </div>

          {message && <div className={`notice ${message.kind}`} role="status">
            {message.kind === "error" ? <AlertCircle size={17} /> : <CheckCircle2 size={17} />}
            <span>{message.text}</span><button aria-label="Cerrar aviso" onClick={() => setMessage(null)}><X size={16} /></button>
          </div>}

          {section === "cfdi" ? (
            <>
              <div className="cfdi-grid">
                <section className="panel upload-panel">
                  <div className="panel-heading">
                    <div className="panel-title-wrap"><div className="section-icon teal"><Upload size={17} /></div><div><h2>Cargar comprobante</h2><p>XML individual · CFDI 3.3 y 4.0</p></div></div>
                    <span className="step-mark">01</span>
                  </div>
                  <form onSubmit={auditSelectedFile}>
                    <label className={`dropzone ${dragging ? "dropzone-active" : ""} ${selectedFile ? "dropzone-selected" : ""}`}
                      onDragOver={(event) => { event.preventDefault(); setDragging(true); }}
                      onDragLeave={() => setDragging(false)} onDrop={onDrop}>
                      <input type="file" accept=".xml,application/xml,text/xml" onChange={onFileChange} />
                      <span className="drop-icon">{selectedFile ? <FileCheck2 size={23} /> : <Upload size={23} />}</span>
                      <strong>{selectedFile ? selectedFile.name : "Suelta tu XML aquí"}</strong>
                      <span className="drop-copy">{selectedFile ? `${(selectedFile.size / 1024).toFixed(1)} KB · listo para auditar` : <>o <em>explora tus archivos</em></>}</span>
                      <span className="drop-limit">XML · máximo 5 MB</span>
                    </label>
                    <div className="upload-controls">
                      {selectedFile ? <button type="button" className="text-button" onClick={() => setSelectedFile(null)}>Quitar archivo</button> : <span className="muted-hint"><ShieldCheck size={14} /> Procesamiento local y seguro</span>}
                      <button className="button button-primary" type="submit" disabled={!selectedFile || busy}>
                        {busy ? <LoaderCircle className="spin" size={16} /> : <Search size={16} />}{busy ? "Consultando SAT" : "Auditar CFDI"}<ArrowRight size={15} />
                      </button>
                    </div>
                  </form>
                  <div className="panel-rule" />
                  <form className="job-lookup" onSubmit={lookupJob}>
                    <div className="lookup-label"><Clock3 size={15} /><span>Recuperar auditoría existente</span></div>
                    <div className="input-action"><input aria-label="ID de auditoría" value={jobInput} onChange={(event) => setJobInput(event.target.value)} placeholder="Pega el ID del job" /><button className="button button-quiet" type="submit" disabled={busy || !jobInput.trim()}>Consultar <ArrowRight size={14} /></button></div>
                  </form>
                </section>

                <section className="panel process-panel">
                  <div className="panel-heading">
                    <div className="panel-title-wrap"><div className="section-icon blue"><Gauge size={17} /></div><div><h2>Señales de auditoría</h2><p>Controles aplicados al documento</p></div></div>
                    <CircleHelp size={17} className="help-icon" />
                  </div>
                  <div className="signal-list">
                    <div className="signal-row"><div className="signal-symbol"><BadgeCheck size={17} /></div><div className="signal-copy"><strong>Estado SAT</strong><span>Vigencia y cancelabilidad</span></div><span className="signal-live"><i />EN LÍNEA</span></div>
                    <div className="signal-row"><div className="signal-symbol"><ShieldCheck size={17} /></div><div className="signal-copy"><strong>Lista 69-B</strong><span>Cruce automático del emisor</span></div><span className="signal-live"><i />EN LÍNEA</span></div>
                    <div className="signal-row"><div className="signal-symbol"><Activity size={17} /></div><div className="signal-copy"><strong>Complemento de pago</strong><span>Señal PPD cuando hay evidencia</span></div><span className="signal-live"><i />LOCAL</span></div>
                  </div>
                  <div className="signal-foot"><span className="signal-key"><i className="key-ok" />Sin alerta</span><span className="signal-key"><i className="key-review" />Revisión</span><span className="signal-key"><i className="key-risk" />Riesgo</span></div>
                </section>
              </div>

              <section className="results-section">
                <div className="section-heading-line"><div><p className="eyebrow">RESULTADO</p><h2>Detalle de auditoría</h2></div>
                  {audit && <span className="job-chip"><span>JOB</span><code>{audit.job.id}</code><button title="Copiar ID de auditoría" aria-label="Copiar ID de auditoría" onClick={() => void navigator.clipboard.writeText(audit.job.id)}><FileText size={14} /></button></span>}
                </div>
                {!audit ? <div className="empty-panel"><div className="empty-graphic"><FolderSearch size={24} /></div><div><strong>Sin auditorías en esta vista</strong><p>Carga un XML para consultar el SAT y ver el cruce 69-B.</p></div><span className="empty-index">AUDITORÍA / 001</span></div> : (
                  <>
                    <div className="summary-strip">
                      <div><span className="summary-label">ESTADO DEL JOB</span><strong><span className="status-dot good" />{audit.job.status}</strong></div>
                      <div><span className="summary-label">DOCUMENTOS</span><strong className="mono">{audit.job.invoiceCount.toString().padStart(2, "0")}</strong></div>
                      <div><span className="summary-label">CONSULTAS SAT</span><strong className="mono">{audit.job.successfulCount} / {audit.job.invoiceCount}</strong></div>
                      <div><span className="summary-label">SOLICITADO</span><strong>{formatDate(audit.job.requestedAt)}</strong></div>
                    </div>
                    <div className="table-wrap">
                      <table>
                        <thead><tr><th>COMPROBANTE / UUID</th><th>EMISOR</th><th>TOTAL</th><th>SAT</th><th>69-B</th><th>PPD</th></tr></thead>
                        <tbody>{items.map((item) => <tr key={item.id}>
                          <td><div className="cell-primary">{item.metodoPago} · CFDI</div><code className="cell-mono">{item.cfdiUuid}</code></td>
                          <td><code className="cell-mono strong-mono">{item.rfcEmisor}</code></td>
                          <td><code className="money-value">{formatMoney(item.total)}</code><span className="cell-secondary">MXN</span></td>
                          <td><StatusBadge kind={item.estado === "Vigente" ? "ok" : item.estado === "Cancelado" || item.estado === "No Encontrado" ? "danger" : "neutral"} label={item.estado ?? item.codigoEstatus ?? "Sin respuesta"} /><span className="cell-secondary">{item.esCancelable ?? item.errorMessage ?? ""}</span></td>
                          <td>{efosCheckBusy ? <span className="badge info"><LoaderCircle className="spin" size={12} />Revisando</span> : efosMatch === null ? <span className="badge neutral">Sin revisar</span> : efosMatch.length > 0 ? <StatusBadge kind="danger" label="En lista 69-B" /> : <StatusBadge kind="ok" label="Sin coincidencia" />}</td>
                          <td>{item.metodoPago !== "PPD" ? <StatusBadge kind="neutral" label="No aplica" /> : item.paymentComplementMissing === null ? <StatusBadge kind="info" label="Indeterminado" /> : item.paymentComplementMissing ? <StatusBadge kind="warning" label="Revisar pagos" /> : <StatusBadge kind="ok" label="Acreditado" />}</td>
                        </tr>)}</tbody>
                      </table>
                    </div>
                    {items[0] && <div className="detail-footer"><span><Check size={14} /> Revisión registrada el {formatDate(items[0].checkedAt)}</span><button className="text-button" onClick={() => { setSection("efos"); setQueryRfc(items[0].rfcEmisor); setSearchedRfc(items[0].rfcEmisor); setEfosHistory(efosMatch); }}>Ver ficha EFOS <ArrowRight size={14} /></button></div>}
                  </>
                )}
                {audit && <p className="result-count">{auditedCount} consulta{auditedCount === 1 ? "" : "s"} procesada{auditedCount === 1 ? "" : "s"} · respuesta directa del servicio SAT</p>}
              </section>
              <footer className="page-footer"><span>RADAR FISCAL <b>·</b> HERRAMIENTA DE CONTROL</span><span>Los resultados son informativos y deben contrastarse con el XML fuente.</span></footer>
            </>
          ) : (
            <EfosWorkspace queryRfc={queryRfc} setQueryRfc={setQueryRfc} searchedRfc={searchedRfc} history={efosHistory}
              watchlist={activeWatchlist} watchlistCount={watchlistCount} watchlistLoaded={watchlistLoaded}
              watched={currentIsWatched} busy={busy} watchlistActionRfc={watchlistActionRfc}
              onLookup={lookupRfc} onToggleWatchlist={toggleWatchlist} onRemoveWatchlist={removeWatchedRfc}
              onSelectWatch={(rfc) => { setQueryRfc(rfc); setSearchedRfc(rfc); setBusy(true); void searchEfos(rfc).then(setEfosHistory).catch(showError).finally(() => setBusy(false)); }} />
          )}
        </div>
      </section>
    </main>
  );
}

function StatusBadge({ kind, label }: { kind: "ok" | "info" | "warning" | "danger" | "neutral"; label: string }) {
  const icon = kind === "ok" ? <CheckCircle2 size={13} /> : kind === "danger" ? <Ban size={13} /> : kind === "warning" ? <AlertCircle size={13} /> : kind === "info" ? <Activity size={13} /> : <span className="badge-dot" />;
  return <span className={`badge ${kind}`}>{icon}{label}</span>;
}

function EfosWorkspace({ queryRfc, setQueryRfc, searchedRfc, history, watchlist, watchlistCount, watchlistLoaded, watched, busy, watchlistActionRfc, onLookup, onToggleWatchlist, onRemoveWatchlist, onSelectWatch }: {
  queryRfc: string; setQueryRfc: (value: string) => void; searchedRfc: string; history: EfosRecord[] | null;
  watchlist: WatchlistRecord[]; watchlistCount: string; watchlistLoaded: boolean; watched: boolean; busy: boolean; watchlistActionRfc: string | null;
  onLookup: (event: FormEvent<HTMLFormElement>) => void; onToggleWatchlist: () => void; onRemoveWatchlist: (rfc: string) => void; onSelectWatch: (rfc: string) => void;
}) {
  const isListed = Boolean(history?.length);
  return (
    <>
      <div className="efos-layout">
        <section className="panel efos-search-panel">
          <div className="panel-heading"><div className="panel-title-wrap"><div className="section-icon red"><ShieldAlert size={17} /></div><div><h2>Buscar RFC</h2><p>Historial de publicaciones SAT · 69-B</p></div></div><span className="source-tag">FUENTE OFICIAL</span></div>
          <form onSubmit={onLookup}>
            <label className="field-label" htmlFor="rfc-search">RFC del contribuyente</label>
            <div className="rfc-entry"><Fingerprint size={17} /><input id="rfc-search" value={queryRfc} onChange={(event) => setQueryRfc(event.target.value.toUpperCase())} placeholder="Ej. KME210930DD2" maxLength={13} autoComplete="off" /><span className="char-count">{queryRfc.length}/13</span></div>
            <div className="search-actions"><span>Busca por RFC de 12 o 13 caracteres</span><button className="button button-primary" type="submit" disabled={busy || !queryRfc.trim()}>{busy ? <LoaderCircle className="spin" size={16} /> : <Search size={16} />}Consultar RFC</button></div>
          </form>
          {searchedRfc && <div className="watch-action"><div><strong>{searchedRfc}</strong><span>{watched ? "Este RFC está en tu watchlist" : "Seguimiento personalizado"}</span></div><button className={watched ? "button button-watch active-watch" : "button button-watch"} onClick={onToggleWatchlist} disabled={watchlistActionRfc !== null}>
            {watchlistActionRfc === searchedRfc ? <LoaderCircle className="spin" size={15} /> : watched ? <Check size={15} /> : <Plus size={15} />}{watched ? "En seguimiento" : "Agregar a watchlist"}
          </button></div>}
        </section>

        <section className="panel source-panel">
          <div className="source-top"><div className="source-emblem"><ShieldCheck size={20} /></div><span className="source-verified"><i /> CONEXIÓN ACTIVA</span></div>
          <p className="eyebrow">CONSULTA HISTÓRICA</p><h2>Publicaciones<br />69-B del SAT</h2>
          <p className="source-desc">La revisión muestra coincidencias guardadas en la última importación local.</p>
          <div className="source-divider" />
          <div className="source-stat"><span>RFC en watchlist</span><strong>{watchlistCount}</strong></div>
          <div className="source-stat"><span>RFC consultado</span><strong>{searchedRfc ? "01" : "—"}</strong></div>
        </section>
      </div>

      <section className="results-section efos-results">
        <div className="section-heading-line"><div><p className="eyebrow">EXPEDIENTE 69-B</p><h2>{searchedRfc ? <>Historial de <code>{searchedRfc}</code></> : "Historial de publicaciones"}</h2></div>{searchedRfc && history && <StatusBadge kind={isListed ? "danger" : "ok"} label={isListed ? `${history.length} coincidencia${history.length === 1 ? "" : "s"}` : "Sin coincidencias"} />}</div>
        {!searchedRfc ? <div className="empty-panel"><div className="empty-graphic"><Search size={23} /></div><div><strong>Busca un RFC para abrir su expediente</strong><p>El historial de publicaciones registradas aparecerá aquí.</p></div><span className="empty-index">EFOS / 001</span></div> : busy ? <div className="empty-panel"><LoaderCircle className="spin" size={23} /><div><strong>Consultando expediente</strong><p>Buscando coincidencias en las publicaciones locales.</p></div></div> : !history ? <div className="empty-panel"><div className="empty-graphic"><AlertCircle size={21} /></div><div><strong>No se pudo consultar el expediente</strong><p>Revisa el aviso de error y vuelve a intentar.</p></div></div> : !history.length ? <div className="clean-result"><div className="clean-icon"><CheckCircle2 size={21} /></div><div><strong>No hay coincidencias registradas</strong><p>Este RFC no aparece en el historial 69-B importado actualmente.</p></div><span className="clean-tag">RESULTADO LIMPIO</span></div> : (
          <div className="table-wrap"><table><thead><tr><th>SITUACIÓN</th><th>RFC</th><th>CONTRIBUYENTE</th><th>PUBLICACIÓN</th><th>FUENTE</th></tr></thead><tbody>{history.map((row) => <tr key={row.id}><td><StatusBadge kind="danger" label={row.situacion ?? "Publicado"} /></td><td><code className="cell-mono strong-mono">{row.rfc}</code></td><td><div className="cell-primary">{row.nombre ?? "Sin nombre registrado"}</div></td><td className="date-cell">{formatDate(row.fechaPublicacion)}</td><td><span className="source-inline">{row.fuente ?? "SAT 69-B"}</span></td></tr>)}</tbody></table></div>
        )}
      </section>

      <section className="watchlist-section">
        <div className="section-heading-line"><div><p className="eyebrow">SEGUIMIENTO INTERNO</p><h2>Watchlist de RFC</h2></div><span className="watch-count"><span>{watchlistCount}</span> activos</span></div>
        {!watchlistLoaded ? <div className="watch-empty"><span><AlertCircle size={18} /></span><div><strong>Watchlist no disponible</strong><p>No se pudo sincronizar el estado guardado.</p></div></div> : watchlist.length === 0 ? <div className="watch-empty"><span><ShieldEllipsis size={18} /></span><div><strong>Aún no hay RFC bajo seguimiento</strong><p>Consulta un RFC y agrégalo a tu watchlist para tenerlo a mano.</p></div></div> : <div className="watchlist-table">{watchlist.map((record) => <div className="watch-row" key={record.id}><button className="watch-select" onClick={() => onSelectWatch(record.rfc)}><span className="watch-avatar">{record.rfc.slice(0, 2)}</span><span className="watch-rfc"><strong>{record.rfc}</strong><small>{record.motivo ?? "Seguimiento interno"}</small></span><span className="watch-active"><i />ACTIVO</span><ArrowRight size={15} /></button><button className="watch-remove" title={`Quitar ${record.rfc} de watchlist`} aria-label={`Quitar ${record.rfc} de watchlist`} disabled={watchlistActionRfc !== null} onClick={() => onRemoveWatchlist(record.rfc)}>{watchlistActionRfc === record.rfc ? <LoaderCircle className="spin" size={15} /> : <X size={15} />}</button></div>)}</div>}
      </section>
      <footer className="page-footer"><span>RADAR FISCAL <b>·</b> LISTA 69-B</span><span>Consulta informativa con base en el último lote importado.</span></footer>
    </>
  );
}