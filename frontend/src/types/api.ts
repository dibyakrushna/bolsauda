export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
}

export interface ErrorResponse {
  success: boolean;
  message: string;
  errors?: Record<string, string>;
  timestamp?: string;
}

export interface ComponentHealth {
  status: string;
  detail: string;
}

export interface HealthResponse {
  status: string;
  service: string;
  timestamp: string;
  dependencies: {
    database?: ComponentHealth;
    aiService?: ComponentHealth;
  };
}
