import type { ReactNode } from "react";

interface EmptyStateProps {
  title: string;
  description: string;
  action?: ReactNode;
  className?: string;
}

/**
 * Standardized empty state card with centered hierarchy and action slot.
 */
export function EmptyState({
  title,
  description,
  action,
  className = "card empty-state",
}: EmptyStateProps) {
  return (
    <div className={className}>
      <h3>{title}</h3>
      <p>{description}</p>
      {action && <div className="empty-state-actions">{action}</div>}
    </div>
  );
}
