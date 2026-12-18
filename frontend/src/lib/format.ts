export function formatDate(value: string | null | undefined): string {
  if (!value) return "Sin fecha";
  if (/^\d{4}-\d{2}-\d{2}$/.test(value)) {
    return new Intl.DateTimeFormat("es-MX", { dateStyle: "medium", timeZone: "UTC" })
      .format(new Date(`${value}T00:00:00Z`));
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return new Intl.DateTimeFormat("es-MX", { dateStyle: "medium", timeStyle: "short" }).format(date);
}

export function formatMoney(value: number | string): string {
  const amount = typeof value === "number" ? value.toFixed(6) : value;
  return amount;
}

export function normalizeRfc(value: string): string {
  return value.trim().toUpperCase().replace(/[^A-Z0-9Ñ&]/g, "");
}