interface StatusBadgeProps {
  status: string;
}

export function StatusBadge({ status }: StatusBadgeProps) {
  const normalized = status.toUpperCase();
  const className =
    normalized === "UP"
      ? "badge badge-up"
      : normalized === "LOADING" || normalized === "DEGRADED" || normalized === "UNKNOWN"
        ? "badge badge-loading"
        : "badge badge-down";
  return <span className={className}>{normalized}</span>;
}
