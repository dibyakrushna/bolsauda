import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import { parseApiError } from "../api/authApi";
import { listBusinessesApi } from "../api/businessApi";
import type { Business } from "../types/business";
import { useAuth } from "./AuthContext";

const ACTIVE_BUSINESS_KEY = "bolsauda_active_business_id";

interface BusinessContextValue {
  businesses: Business[];
  activeBusiness: Business | null;
  loading: boolean;
  error: string | null;
  refreshBusinesses: () => Promise<void>;
  selectBusiness: (businessId: string) => void;
}

const BusinessContext = createContext<BusinessContextValue | undefined>(undefined);

export function BusinessProvider({ children }: { children: ReactNode }) {
  const { isAuthenticated } = useAuth();
  const [businesses, setBusinesses] = useState<Business[]>([]);
  const [selectedBusinessId, setSelectedBusinessId] = useState<string | null>(() =>
    localStorage.getItem(ACTIVE_BUSINESS_KEY),
  );
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const refreshBusinesses = useCallback(async () => {
    if (!isAuthenticated) {
      setBusinesses([]);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const list = await listBusinessesApi();
      setBusinesses(list);

      setSelectedBusinessId((currentId) => {
        const currentMatch = list.find((b) => b.id === currentId && b.active);
        if (currentMatch) return currentMatch.id;

        const firstActive = list.find((b) => b.active) ?? list[0] ?? null;
        if (firstActive) {
          localStorage.setItem(ACTIVE_BUSINESS_KEY, firstActive.id);
          return firstActive.id;
        }
        localStorage.removeItem(ACTIVE_BUSINESS_KEY);
        return null;
      });
    } catch (err) {
      setError(parseApiError(err, "Failed to load businesses").message);
    } finally {
      setLoading(false);
    }
  }, [isAuthenticated]);

  useEffect(() => {
    if (isAuthenticated) {
      void refreshBusinesses();
    } else {
      setBusinesses([]);
      setSelectedBusinessId(null);
      localStorage.removeItem(ACTIVE_BUSINESS_KEY);
    }
  }, [isAuthenticated, refreshBusinesses]);

  const selectBusiness = useCallback((businessId: string) => {
    setSelectedBusinessId(businessId);
    localStorage.setItem(ACTIVE_BUSINESS_KEY, businessId);
  }, []);

  const activeBusiness = useMemo(
    () => businesses.find((b) => b.id === selectedBusinessId) ?? null,
    [businesses, selectedBusinessId],
  );

  const value = useMemo<BusinessContextValue>(
    () => ({
      businesses,
      activeBusiness,
      loading,
      error,
      refreshBusinesses,
      selectBusiness,
    }),
    [businesses, activeBusiness, loading, error, refreshBusinesses, selectBusiness],
  );

  return <BusinessContext.Provider value={value}>{children}</BusinessContext.Provider>;
}

export function useBusiness(): BusinessContextValue {
  const context = useContext(BusinessContext);
  if (!context) {
    throw new Error("useBusiness must be used within a BusinessProvider");
  }
  return context;
}
