import type {
  AiApproveCreateRequest,
  AiApproveCreateResponse,
  AiExtractedQuotationResponse,
  AiRecordCheckRequest,
  AiRecordCheckResponse,
  AiVoiceQuotationExtractionResponse,
} from "../types/ai";
import type { ApiResponse } from "../types/api";
import apiClient from "./client";

const MIME_TO_EXTENSION: Record<string, string> = {
  "audio/mpeg": "mp3",
  "audio/mp3": "mp3",
  "audio/wav": "wav",
  "audio/x-wav": "wav",
  "audio/wave": "wav",
  "audio/webm": "webm",
  "audio/ogg": "ogg",
  "audio/mp4": "m4a",
  "audio/m4a": "m4a",
  "audio/x-m4a": "m4a",
  "audio/flac": "flac",
};

export function resolveAudioFilename(audio: Blob, preferredFilename?: string): string {
  if (preferredFilename && preferredFilename.trim()) {
    return preferredFilename.trim();
  }
  if (typeof File !== "undefined" && audio instanceof File && audio.name) {
    return audio.name;
  }
  const baseMime = (audio.type || "").split(";")[0].trim().toLowerCase();
  const ext = MIME_TO_EXTENSION[baseMime] ?? "webm";
  return `recorded-quotation.${ext}`;
}

export function buildVoiceExtractionFormData(
  audio: Blob,
  options?: { filename?: string; languageHint?: string },
): FormData {
  const formData = new FormData();
  const filename = resolveAudioFilename(audio, options?.filename);
  formData.append("file", audio, filename);

  const hint = options?.languageHint?.trim();
  if (hint) {
    formData.append("languageHint", hint);
  }
  return formData;
}

export async function extractQuotationFromVoiceApi(
  audio: Blob,
  options?: { filename?: string; languageHint?: string },
): Promise<AiVoiceQuotationExtractionResponse> {
  const formData = buildVoiceExtractionFormData(audio, options);
  const response = await apiClient.post<ApiResponse<AiVoiceQuotationExtractionResponse>>(
    "/ai/quotations/extract-voice",
    formData,
  );
  return response.data.data;
}

export async function extractQuotationFromTextApi(
  quotationText: string,
): Promise<AiExtractedQuotationResponse> {
  const response = await apiClient.post<ApiResponse<AiExtractedQuotationResponse>>(
    "/ai/quotations/extract-text",
    { quotationText },
  );
  return response.data.data;
}

export async function checkQuotationRecordsApi(
  payload: AiRecordCheckRequest,
): Promise<AiRecordCheckResponse> {
  const response = await apiClient.post<ApiResponse<AiRecordCheckResponse>>(
    "/ai/quotations/check-records",
    payload,
  );
  return response.data.data;
}

export async function approveAndCreateQuotationApi(
  payload: AiApproveCreateRequest,
): Promise<AiApproveCreateResponse> {
  const response = await apiClient.post<ApiResponse<AiApproveCreateResponse>>(
    "/ai/quotations/approve-create",
    payload,
  );
  return response.data.data;
}
