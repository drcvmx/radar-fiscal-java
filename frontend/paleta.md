Paleta recomendada (estilo auditoría / contador moderno)Rol en la UIColor (Hex)Uso concreto en Radar FiscalFondo principal#F8FAFCSuperficie limpia de trabajo (menos fatiga que blanco puro).Tarjetas / Tablas#FFFFFF con borde #E2E8F0Contenedores de jobs, XMLs y detalle de RFC.Texto principal#0F172A / #475569Alta legibilidad en RFCs, UUIDs y montos (tabular-nums).Acento primario (marca)#0F766E (teal sobrio)Botones principales, carga XML y navegación activa (evoca confianza contable sin ser clónico del SAT).Vigente / OK#15803D (fondo #DCFCE7)S - Comprobante obtenido satisfactoriamente. / Vigente / sin coincidencia EFOS.Informativo / PPD#1D4ED8 (fondo #DBEAFE)PPD pendiente o null (indeterminado en carga individual).Advertencia#B45309 (fondo #FEF3C7)Fechas normalizadas, discrepancias de formato o revisión manual.Crítico / EFOS#B91C1C (fondo #FEE2E2)N - 601, Cancelado, No Encontrado o RFC en lista 69-B.Detalles de UI que "motivan" facturación sin caer en adornosTipografía monoespaciada + tabular-nums en UUID, RFC, Total (149932.540000) y columnas de auditoría: evita que los decimales bailen y facilita detectar errores como 1 vs. I en el receptor.Semáforo compuesto por fila: Combina Estado SAT (Vigente / Cancelado) + Semáforo EFOS (Limpio / 69-B) + Complemento PPD (Aplica / Indeterminado), en vez de pintar toda la pantalla de colores.Modo de alto contraste para tablas: Mantén el 90% en neutros (slate) y reserva el color exclusivamente para estados y acciones clave.Variables CSS listas para tu frontend/ en React/TailwindCSS:root {
  --bg-app: #f8fafc;
  --bg-surface: #ffffff;
  --border-subtle: #e2e8f0;
  --text-primary: #0f172a;
  --text-muted: #475569;
  --accent-primary: #0f766e;
  --status-ok: #15803d;
  --status-info: #1d4ed8;
  --status-warn: #b45309;
  --status-danger: #b91c1c;
}