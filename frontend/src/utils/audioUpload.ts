export const SUPPORTED_AUDIO_EXTENSIONS = [
  ".mp3",
  ".wav",
  ".m4a",
  ".mp4",
  ".webm",
  ".ogg",
  ".flac",
] as const;

export const SUPPORTED_AUDIO_MIME_TYPES: Record<string, string> = {
  "audio/mpeg": "audio/mpeg",
  "audio/mp3": "audio/mpeg",
  "audio/wav": "audio/wav",
  "audio/x-wav": "audio/wav",
  "audio/wave": "audio/wav",
  "audio/webm": "audio/webm",
  "audio/ogg": "audio/ogg",
  "audio/mp4": "audio/mp4",
  "audio/m4a": "audio/mp4",
  "audio/x-m4a": "audio/mp4",
  "audio/flac": "audio/flac",
};

export const EXTENSION_TO_AUDIO_MIME_TYPE: Record<string, string> = {
  ".mp3": "audio/mpeg",
  ".wav": "audio/wav",
  ".webm": "audio/webm",
  ".ogg": "audio/ogg",
  ".m4a": "audio/mp4",
  ".mp4": "audio/mp4",
  ".flac": "audio/flac",
};

export const AUDIO_FILE_ACCEPT =
  ".mp3,.wav,.m4a,.mp4,.webm,.ogg,.flac,audio/mpeg,audio/wav,audio/webm,audio/ogg,audio/mp4,audio/flac";

export const DEFAULT_MAX_AUDIO_FILE_SIZE_MB = 10;

export function resolveMaxAudioFileSizeMb(
  rawValue = import.meta.env?.VITE_MAX_AUDIO_FILE_SIZE_MB,
): number {
  const parsed = typeof rawValue === "string" ? Number(rawValue) : Number.NaN;
  return Number.isFinite(parsed) && parsed > 0 ? parsed : DEFAULT_MAX_AUDIO_FILE_SIZE_MB;
}

export function resolveMaxAudioFileSizeBytes(maxMb = resolveMaxAudioFileSizeMb()): number {
  return maxMb * 1024 * 1024;
}

export function formatAudioFileSize(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes < 0) {
    return "0 B";
  }
  if (bytes < 1024) {
    return `${bytes} B`;
  }
  const kb = bytes / 1024;
  if (kb < 1024) {
    return `${kb.toFixed(1)} KB`;
  }
  return `${(kb / 1024).toFixed(2)} MB`;
}

export interface UploadedAudioFile {
  file: File;
  url: string;
  mimeType: string;
}

export type AudioValidationResult =
  | { valid: true; mimeType: string }
  | { valid: false; error: string };

function getLowercaseExtension(filename: string): string {
  const lastDot = filename.lastIndexOf(".");
  return lastDot >= 0 ? filename.slice(lastDot).toLowerCase() : "";
}

export function validateAudioFile(
  file: File,
  maxBytes = resolveMaxAudioFileSizeBytes(),
): AudioValidationResult {
  if (file.size <= 0) {
    return {
      valid: false,
      error: "The selected audio file is empty. Please choose a valid recording.",
    };
  }

  if (file.size > maxBytes) {
    const maxMb = (maxBytes / (1024 * 1024)).toFixed(maxBytes % (1024 * 1024) === 0 ? 0 : 1);
    return {
      valid: false,
      error: `Audio file exceeds the ${maxMb} MB maximum allowed size (selected: ${formatAudioFileSize(file.size)}).`,
    };
  }

  const normalizedMime = (file.type || "").split(";")[0].trim().toLowerCase();
  if (normalizedMime in SUPPORTED_AUDIO_MIME_TYPES) {
    return { valid: true, mimeType: SUPPORTED_AUDIO_MIME_TYPES[normalizedMime] };
  }

  const extension = getLowercaseExtension(file.name || "");
  if (
    extension in EXTENSION_TO_AUDIO_MIME_TYPE &&
    (normalizedMime === "" || normalizedMime === "application/octet-stream")
  ) {
    return { valid: true, mimeType: EXTENSION_TO_AUDIO_MIME_TYPE[extension] };
  }

  return {
    valid: false,
    error: "Unsupported audio format. Supported formats: mp3, wav, m4a, mp4, webm, ogg, flac.",
  };
}
