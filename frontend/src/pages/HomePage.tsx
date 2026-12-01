import axios from "axios";
import { useCallback, useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import apiClient from "../api/client";
import { ErrorMessage } from "../components/ErrorMessage";
import { LoadingSpinner } from "../components/LoadingSpinner";
import { StatusBadge } from "../components/StatusBadge";
import type { HealthResponse } from "../types/api";

export function HomePage() {
  const navigate = useNavigate();
  const [health, setHealth] = useState<HealthResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState<boolean>(true);

  const checkHealth = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await apiClient.get<HealthResponse>("/health");
      setHealth(response.data);
    } catch (err) {
      if (axios.isAxiosError(err)) {
        const data = err.response?.data as HealthResponse | undefined;
        if (data?.status) {
          setHealth(data);
        } else {
          setHealth(null);
          setError(err.response ? `HTTP ${err.response.status}` : err.message);
        }
      } else {
        setHealth(null);
        setError(err instanceof Error ? err.message : "Failed to reach backend");
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void checkHealth();
  }, [checkHealth]);

  const backendStatus = loading ? "LOADING" : error ? "DOWN" : health?.status ?? "DOWN";
  const dbHealth = health?.dependencies?.database;
  const aiHealth = health?.dependencies?.aiService;

  return (
    <div className="page-container">
      <section className="hero-card">
        <p className="eyebrow">BolSauda</p>
        <h2 className="hero-title">
          Supplier purchasing intelligence, built for the conversations that matter.
        </h2>
        <p className="copy">
          The frontend foundation is ready. Suppliers, products, quotations, and purchases will
          connect here next.
        </p>
      </section>

      <section className="voice-assistant-card section-gap" aria-label="Voice Quotation Assistant">
        <div className="voice-assistant-content">
          <p className="eyebrow">Voice Quotation Assistant</p>
          <h2 className="voice-assistant-title">Capture Supplier Quotes Hands-Free</h2>
          <p className="copy">Speak your supplier quotation in English, Hindi or Odia.</p>
        </div>

        <div className="voice-assistant-controls">
          <button
            type="button"
            className="btn btn-primary voice-mic-btn"
            onClick={() => navigate("/quotations/voice")}
          >
            <svg
              className="voice-mic-icon"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <path d="M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3Z" />
              <path d="M19 10v2a7 7 0 0 1-14 0v-2" />
              <line x1="12" x2="12" y1="19" y2="22" />
            </svg>
            <span>Create Quotation Using Voice</span>
          </button>

          <div className="voice-assistant-actions">
            <Link to="/quotations/voice?mode=upload" className="btn btn-secondary">
              Upload Audio
            </Link>
            <Link to="/quotations" className="btn btn-secondary">
              Enter Quotation Manually
            </Link>
          </div>
        </div>
      </section>

      <section className="health-panel" aria-label="Service health">
        <div className="health-header">
          <h2>System Health</h2>
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => void checkHealth()}
            disabled={loading}
          >
            {loading ? "Checking..." : "Refresh"}
          </button>
        </div>

        {loading && !health ? (
          <LoadingSpinner label="Checking backend services..." />
        ) : (
          <ul className="health-list">
            <li>
              <span>Frontend (React)</span>
              <StatusBadge status="UP" />
            </li>
            <li>
              <span>Backend (Spring Boot)</span>
              <StatusBadge status={backendStatus} />
            </li>
            <li>
              <span>Database (PostgreSQL)</span>
              <StatusBadge status={loading ? "LOADING" : dbHealth?.status ?? "DOWN"} />
            </li>
            <li>
              <span>AI Service (FastAPI)</span>
              <StatusBadge status={loading ? "LOADING" : aiHealth?.status ?? "DOWN"} />
            </li>
          </ul>
        )}

        {error && (
          <div style={{ marginTop: "1rem" }}>
            <ErrorMessage
              title="Backend health check failed"
              message={error}
              onRetry={() => void checkHealth()}
            />
          </div>
        )}
      </section>

      <p className="hint">
        Aggregated health endpoint: <code>GET /api/health</code>
      </p>
    </div>
  );
}
