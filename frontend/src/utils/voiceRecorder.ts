export interface RecordedAudio {
  blob: Blob;
  url: string;
  mimeType: string;
  durationSeconds: number;
}

const PREFERRED_AUDIO_MIME_TYPES = [
  "audio/webm;codecs=opus",
  "audio/webm",
  "audio/mp4",
  "audio/ogg;codecs=opus",
  "audio/ogg",
] as const;

export function isMediaRecorderSupported(): boolean {
  return (
    typeof navigator !== "undefined" &&
    typeof navigator.mediaDevices !== "undefined" &&
    typeof navigator.mediaDevices.getUserMedia === "function" &&
    typeof MediaRecorder !== "undefined"
  );
}

export function pickSupportedAudioMimeType(): string | undefined {
  if (typeof MediaRecorder === "undefined" || typeof MediaRecorder.isTypeSupported !== "function") {
    return undefined;
  }
  return PREFERRED_AUDIO_MIME_TYPES.find((mimeType) => MediaRecorder.isTypeSupported(mimeType));
}

export function formatRecordingDuration(totalSeconds: number): string {
  const safeSeconds = Math.max(0, Math.floor(totalSeconds));
  const minutes = Math.floor(safeSeconds / 60);
  const seconds = safeSeconds % 60;
  return `${String(minutes).padStart(2, "0")}:${String(seconds).padStart(2, "0")}`;
}

export function mapMicrophoneError(error: unknown): string {
  if (error && typeof error === "object" && "name" in error) {
    const errorName = String((error as { name: unknown }).name);
    if (errorName === "NotAllowedError" || errorName === "PermissionDeniedError") {
      return "Microphone permission was denied. Please allow microphone access in your browser settings and try again.";
    }
    if (errorName === "NotFoundError" || errorName === "DevicesNotFoundError") {
      return "No microphone was found on this device. Connect a microphone or upload an audio file instead.";
    }
    if (errorName === "NotReadableError" || errorName === "TrackStartError") {
      return "Your microphone is currently in use by another application or cannot be accessed.";
    }
    if (errorName === "SecurityError") {
      return "Microphone access requires a secure context (HTTPS or localhost).";
    }
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return "Unable to access microphone. Please check permissions and try again.";
}

export function stopMediaStream(stream: MediaStream | null): void {
  if (!stream) {
    return;
  }
  for (const track of stream.getTracks()) {
    track.stop();
  }
}

export interface AudioRecordingSession {
  pause: () => void;
  resume: () => void;
  stop: () => void;
  cancel: () => void;
}

export interface AudioRecordingSessionCallbacks {
  onComplete: (blob: Blob, mimeType: string) => void;
  onCancel: () => void;
  onError: (message: string) => void;
  onStateChange?: (state: "recording" | "paused") => void;
}

export async function startAudioRecordingSession(
  callbacks: AudioRecordingSessionCallbacks,
): Promise<AudioRecordingSession> {
  if (!isMediaRecorderSupported()) {
    throw new Error("Voice recording is not supported in this browser.");
  }

  const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
  const preferredMimeType = pickSupportedAudioMimeType();

  let recorder: MediaRecorder;
  try {
    recorder = preferredMimeType
      ? new MediaRecorder(stream, { mimeType: preferredMimeType })
      : new MediaRecorder(stream);
  } catch (err) {
    stopMediaStream(stream);
    throw err;
  }

  const chunks: BlobPart[] = [];
  let cancelled = false;
  let finalized = false;

  recorder.ondataavailable = (event: BlobEvent) => {
    if (event.data && event.data.size > 0) {
      chunks.push(event.data);
    }
  };

  recorder.onerror = () => {
    if (finalized) {
      return;
    }
    finalized = true;
    stopMediaStream(stream);
    callbacks.onError("An error occurred while recording audio.");
  };

  recorder.onstop = () => {
    if (finalized) {
      return;
    }
    finalized = true;
    stopMediaStream(stream);

    if (cancelled) {
      callbacks.onCancel();
      return;
    }

    const mimeType = recorder.mimeType || preferredMimeType || "audio/webm";
    const blob = new Blob(chunks, { type: mimeType });
    if (blob.size === 0) {
      callbacks.onError("No audio was captured. Please try recording again.");
      return;
    }
    callbacks.onComplete(blob, mimeType);
  };

  recorder.onpause = () => {
    callbacks.onStateChange?.("paused");
  };

  recorder.onresume = () => {
    callbacks.onStateChange?.("recording");
  };

  recorder.start(250);

  return {
    pause: () => {
      if (recorder.state === "recording" && typeof recorder.pause === "function") {
        recorder.pause();
      }
    },
    resume: () => {
      if (recorder.state === "paused" && typeof recorder.resume === "function") {
        recorder.resume();
      }
    },
    stop: () => {
      if (recorder.state !== "inactive") {
        recorder.stop();
      }
    },
    cancel: () => {
      cancelled = true;
      if (recorder.state !== "inactive") {
        recorder.stop();
      } else {
        finalized = true;
        stopMediaStream(stream);
        callbacks.onCancel();
      }
    },
  };
}
