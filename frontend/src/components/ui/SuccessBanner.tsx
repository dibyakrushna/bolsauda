interface SuccessBannerProps {
  message: string | null;
  onDismiss: () => void;
}

/**
 * Standardized dismissible success notification banner.
 */
export function SuccessBanner({ message, onDismiss }: SuccessBannerProps) {
  if (!message) {
    return null;
  }

  return (
    <div className="success-banner" role="status">
      <span>{message}</span>
      <button
        type="button"
        className="banner-dismiss"
        onClick={onDismiss}
        aria-label="Dismiss message"
      >
        ✕
      </button>
    </div>
  );
}
