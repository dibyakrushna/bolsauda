import { NavLink } from "react-router-dom";

interface SidebarProps {
  open: boolean;
  onClose: () => void;
}

interface NavItem {
  label: string;
  to: string;
  badge?: string;
}

const NAV_ITEMS: NavItem[] = [
  { label: "Dashboard", to: "/" },
  { label: "Businesses", to: "/businesses" },
  { label: "Suppliers", to: "/suppliers" },
  { label: "Products", to: "/products" },
  { label: "Quotations", to: "/quotations" },
  { label: "Voice Quotation", to: "/quotations/voice", badge: "AI" },
  { label: "Compare Quotes", to: "/comparisons" },
  { label: "Purchases", to: "/purchases" },
];

export function Sidebar({ open, onClose }: SidebarProps) {
  return (
    <>
      {open && (
        <div
          className="sidebar-backdrop"
          aria-hidden="true"
          onClick={onClose}
        />
      )}
      <aside
        className={open ? "sidebar sidebar-open" : "sidebar"}
        aria-label="Primary navigation"
      >
        <div className="sidebar-brand">
          <div>
            <span className="brand-name">BolSauda</span>
            <span className="brand-subtitle">Purchase Intelligence</span>
          </div>
          <button
            type="button"
            className="sidebar-close"
            onClick={onClose}
            aria-label="Close navigation menu"
          >
            ✕
          </button>
        </div>

        <nav className="sidebar-nav">
          <p className="sidebar-section-label">Workspace</p>
          <ul className="sidebar-list">
            {NAV_ITEMS.map((item) => (
              <li key={item.to}>
                <NavLink
                  to={item.to}
                  end
                  onClick={onClose}
                  className={({ isActive }) =>
                    isActive ? "sidebar-link sidebar-link-active" : "sidebar-link"
                  }
                >
                  <span>{item.label}</span>
                  {item.badge && <span className="sidebar-badge">{item.badge}</span>}
                </NavLink>
              </li>
            ))}
          </ul>
        </nav>

        <div className="sidebar-footer">
          <p className="sidebar-footer-text">Hardware &amp; Construction Materials</p>
        </div>
      </aside>
    </>
  );
}
