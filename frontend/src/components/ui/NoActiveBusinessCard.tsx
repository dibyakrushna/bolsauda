import { Link } from "react-router-dom";
import { EmptyState } from "./EmptyState";

interface NoActiveBusinessCardProps {
  moduleDescription: string;
}

/**
 * Shared guard card displayed when no active business workspace is selected.
 */
export function NoActiveBusinessCard({ moduleDescription }: NoActiveBusinessCardProps) {
  return (
    <div className="page-container">
      <EmptyState
        title="No active business selected"
        description={moduleDescription}
        action={
          <Link to="/businesses" className="btn btn-primary">
            Go to Businesses
          </Link>
        }
      />
    </div>
  );
}
