. Arquitectura recomendada (App Router)Usa una estructura modular por dominio (cfdi, efos, shared) con componentes presentacionales reutilizables y hooks/cliente API aislados:frontend/
├── src/
│   ├── app/
│   │   ├── layout.tsx              # Shell global, paleta slate/teal, nav
│   │   ├── page.tsx                # Redirige o muestra resumen rápido -> /cfdi
│   │   ├── cfdi/
│   │   │   └── page.tsx            # Pantalla 1: Dropzone XML + resultado + cruce EFOS + jobId
│   │   └── efos/
│   │       └── page.tsx            # Pantalla 2: Buscador RFC 69-B + historial + watchlist
│   ├── components/
│   │   ├── ui/                     # Reusables agnósticos al dominio
│   │   │   ├── StatusBadge.tsx     # Semáforo (Vigente, Cancelado, 69-B, PPD null)
│   │   │   ├── DataTable.tsx       # Tabla genérica con tabular-nums y vacío
│   │   │   ├── ErrorAlert.tsx      # Error HTTP/red controlado (sin colgar UI)
│   │   │   └── EmptyState.tsx
│   │   ├── cfdi/
│   │   │   ├── XmlDropzone.tsx     # Validación .xml + 5 MB antes de FormData
│   │   │   ├── CfdiAuditResult.tsx # Detalle UUID, RFCs, Total, MetodoPago, SAT
│   │   │   └── JobLookupForm.tsx   # Consulta GET /api/v1/cfdi/audits/{jobId}
│   │   └── efos/
│   │       ├── RfcSearchBar.tsx
│   │       ├── EfosHistoryTable.tsx
│   │       └── WatchlistToggle.tsx # POST / DELETE /api/v1/watchlist
│   ├── lib/
│   │   ├── api/
│   │   │   ├── client.ts           # baseUrl, AbortController timeout, errores
│   │   │   ├── cfdi.ts             # auditXml(), getAuditJob()
│   │   │   ├── efos.ts             # getEfosByRfc(), addWatchlist(), removeWatchlist()
│   │   │   └── types.ts            # DTOs (incl. paymentComplementMissing: boolean | null)
│   │   └── format.ts               # MXN/BigDecimal string, fechas ISO, RFC
│   └── hooks/
│       ├── useCfdiAuditWithEfos.ts # Orquesta XML audit + cruce automático rfcEmisor
│       └── useEfosLookup.ts
└── .env.local                      # NEXT_PUBLIC_API_URL=http://localhost:8080