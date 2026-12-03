const INR_FORMATTER = new Intl.NumberFormat("en-IN", {
  style: "currency",
  currency: "INR",
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

const INR_WHOLE_FORMATTER = new Intl.NumberFormat("en-IN", {
  style: "currency",
  currency: "INR",
  maximumFractionDigits: 0,
});

export function formatInr(value: number | string | null | undefined, unknownLabel = "Unknown"): string {
  if (value === null || value === undefined || value === "") {
    return unknownLabel;
  }
  const numeric = typeof value === "number" ? value : Number(value);
  if (!Number.isFinite(numeric)) {
    return String(value);
  }
  return INR_FORMATTER.format(numeric);
}

/**
 * Formats an INR value using Indian numbering without decimal places (e.g. chart bar labels).
 */
export function formatInrWhole(value: number | string | null | undefined, unknownLabel = "Unknown"): string {
  if (value === null || value === undefined || value === "") {
    return unknownLabel;
  }
  const numeric = typeof value === "number" ? value : Number(value);
  if (!Number.isFinite(numeric)) {
    return String(value);
  }
  return INR_WHOLE_FORMATTER.format(numeric);
}
