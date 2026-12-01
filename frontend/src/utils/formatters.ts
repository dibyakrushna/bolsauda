const INR_FORMATTER = new Intl.NumberFormat("en-IN", {
  style: "currency",
  currency: "INR",
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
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
