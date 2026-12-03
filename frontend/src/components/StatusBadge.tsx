export type BadgeVariant = "success" | "warning" | "danger" | "info" | "neutral";

interface StatusBadgeProps {
  status: string;
  label?: string;
  variant?: BadgeVariant;
}

const VARIANT_CLASSES: Record<BadgeVariant, string> = {
  success: "badge badge-up badge-success",
  warning: "badge badge-loading badge-warning",
  danger: "badge badge-down badge-danger",
  info: "badge badge-info",
  neutral: "badge badge-loading badge-neutral",
};

function inferVariant(normalizedStatus: string): BadgeVariant {
  if (
    normalizedStatus === "UP" ||
    normalizedStatus === "ACTIVE" ||
    normalizedStatus === "CONFIRMED" ||
    normalizedStatus === "DELIVERED"
  ) {
    return "success";
  }
  if (
    normalizedStatus === "DOWN" ||
    normalizedStatus === "INACTIVE" ||
    normalizedStatus === "REJECTED" ||
    normalizedStatus === "EXPIRED" ||
    normalizedStatus === "CANCELLED"
  ) {
    return "danger";
  }
  if (
    normalizedStatus === "DRAFT" ||
    normalizedStatus === "PENDING" ||
    normalizedStatus === "PARTIALLY_DELIVERED" ||
    normalizedStatus === "DEGRADED"
  ) {
    return "warning";
  }
  return "neutral";
}

/**
 * Unified status badge using BolSauda design-system colors while preserving legacy badge classes.
 */
export function StatusBadge({ status, label, variant }: StatusBadgeProps) {
  const normalized = status.toUpperCase();
  const resolvedVariant = variant ?? inferVariant(normalized);
  return <span className={VARIANT_CLASSES[resolvedVariant]}>{label ?? normalized}</span>;
}
