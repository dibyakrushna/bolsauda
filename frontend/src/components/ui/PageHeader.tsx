import type { ReactNode } from "react";

interface PageHeaderProps {
  eyebrow?: string;
  title: string;
  subtitle?: ReactNode;
  actions?: ReactNode;
}

/**
 * Standardized top page header shared across all authenticated BolSauda modules.
 */
export function PageHeader({ eyebrow, title, subtitle, actions }: PageHeaderProps) {
  return (
    <div className="page-header-row">
      <div className="page-header-copy">
        {eyebrow && <p className="eyebrow">{eyebrow}</p>}
        <h2 className="page-heading">{title}</h2>
        {subtitle && <p className="page-subheading">{subtitle}</p>}
      </div>
      {actions && <div className="inline-actions">{actions}</div>}
    </div>
  );
}
