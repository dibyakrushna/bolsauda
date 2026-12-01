interface LoadingSpinnerProps {
  label?: string;
  inline?: boolean;
}

export function LoadingSpinner({ label = "Loading...", inline = false }: LoadingSpinnerProps) {
  return (
    <div
      className={inline ? "loading-state loading-state-inline" : "loading-state"}
      role="status"
      aria-live="polite"
    >
      <span className="spinner" aria-hidden="true" />
      <span className="loading-label">{label}</span>
    </div>
  );
}
