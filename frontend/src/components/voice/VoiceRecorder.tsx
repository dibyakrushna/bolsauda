import { useCallback, useEffect, useRef, useState } from "react";
import { ErrorMessage } from "../ErrorMessage";
import {
  formatRecordingDuration,
  isMediaRecorderSupported,
  mapMicrophoneError,
  startAudioRecordingSession,
  type AudioRecordingSession,
  type RecordedAudio,
} from "../../utils/voiceRecorder";

type RecorderStatus = "idle" | "requesting" | "recording" | "paused" | "recorded";

interface VoiceRecorderProps {
  onRecordingChange?: (recording: RecordedAudio | null) => void;
  processing?: boolean;
}

export function VoiceRecorder({ onRecordingChange, processing = false }: VoiceRecorderProps) {
  const supported = isMediaRecorderSupported();
  const [status, setStatus] = useState<RecorderStatus>("idle");
  const [durationSeconds, setDurationSeconds] = useState(0);
  const [recording, setRecording] = useState<RecordedAudio | null>(null);
  const [error, setError] = useState<string | null>(null);

  const sessionRef = useRef<AudioRecordingSession | null>(null);
  const timerRef = useRef<number | null>(null);
  const activeStartMsRef = useRef<number>(0);
  const accumulatedMsRef = useRef<number>(0);
  const recordingUrlRef = useRef<string | null>(null);
  const onRecordingChangeRef = useRef(onRecordingChange);
  onRecordingChangeRef.current = onRecordingChange;

  const stopTimer = useCallback(() => {
    if (timerRef.current !== null) {
      window.clearInterval(timerRef.current);
      timerRef.current = null;
    }
  }, []);

  const startTimer = useCallback(() => {
    stopTimer();
    activeStartMsRef.current = Date.now();
    timerRef.current = window.setInterval(() => {
      const elapsedMs = accumulatedMsRef.current + (Date.now() - activeStartMsRef.current);
      setDurationSeconds(Math.floor(elapsedMs / 1000));
    }, 250);
  }, [stopTimer]);

  const revokeCurrentRecording = useCallback(() => {
    if (recordingUrlRef.current) {
      URL.revokeObjectURL(recordingUrlRef.current);
      recordingUrlRef.current = null;
    }
  }, []);

  useEffect(() => {
    return () => {
      stopTimer();
      sessionRef.current?.cancel();
      sessionRef.current = null;
      revokeCurrentRecording();
    };
  }, [revokeCurrentRecording, stopTimer]);

  const clearRecording = useCallback(() => {
    revokeCurrentRecording();
    accumulatedMsRef.current = 0;
    setRecording(null);
    setDurationSeconds(0);
    setStatus("idle");
    setError(null);
    onRecordingChangeRef.current?.(null);
  }, [revokeCurrentRecording]);

  const handleStartRecording = async () => {
    if (!supported) {
      setError("This browser does not support in-browser microphone recording.");
      return;
    }

    setError(null);
    revokeCurrentRecording();
    accumulatedMsRef.current = 0;
    setRecording(null);
    onRecordingChangeRef.current?.(null);
    setDurationSeconds(0);
    setStatus("requesting");

    try {
      const session = await startAudioRecordingSession({
        onStateChange: (nextState) => {
          if (nextState === "paused") {
            accumulatedMsRef.current += Date.now() - activeStartMsRef.current;
            stopTimer();
            setDurationSeconds(Math.floor(accumulatedMsRef.current / 1000));
            setStatus("paused");
          } else {
            setStatus("recording");
            startTimer();
          }
        },
        onComplete: (blob, mimeType) => {
          stopTimer();
          const finalElapsedMs =
            status === "paused"
              ? accumulatedMsRef.current
              : accumulatedMsRef.current + (Date.now() - activeStartMsRef.current);
          sessionRef.current = null;
          const finalDuration = Math.max(1, Math.round(finalElapsedMs / 1000));
          const url = URL.createObjectURL(blob);
          recordingUrlRef.current = url;
          const nextRecording: RecordedAudio = {
            blob,
            url,
            mimeType,
            durationSeconds: finalDuration,
          };
          setRecording(nextRecording);
          setDurationSeconds(finalDuration);
          setStatus("recorded");
          onRecordingChangeRef.current?.(nextRecording);
        },
        onCancel: () => {
          stopTimer();
          accumulatedMsRef.current = 0;
          sessionRef.current = null;
          setDurationSeconds(0);
          setStatus("idle");
          onRecordingChangeRef.current?.(null);
        },
        onError: (message) => {
          stopTimer();
          accumulatedMsRef.current = 0;
          sessionRef.current = null;
          setDurationSeconds(0);
          setStatus("idle");
          setError(message);
          onRecordingChangeRef.current?.(null);
        },
      });

      sessionRef.current = session;
      setStatus("recording");
      startTimer();
    } catch (err) {
      stopTimer();
      accumulatedMsRef.current = 0;
      sessionRef.current = null;
      setStatus("idle");
      setError(mapMicrophoneError(err));
    }
  };

  const handlePauseRecording = () => {
    if (status !== "recording") return;
    accumulatedMsRef.current += Date.now() - activeStartMsRef.current;
    stopTimer();
    setDurationSeconds(Math.floor(accumulatedMsRef.current / 1000));
    setStatus("paused");
    sessionRef.current?.pause();
  };

  const handleResumeRecording = () => {
    if (status !== "paused") return;
    setStatus("recording");
    startTimer();
    sessionRef.current?.resume();
  };

  const handleStopRecording = () => {
    sessionRef.current?.stop();
  };

  const handleCancelRecording = () => {
    sessionRef.current?.cancel();
  };

  const handlePrimaryMicClick = () => {
    if (processing || status === "requesting") {
      return;
    }
    if (status === "recording") {
      handlePauseRecording();
    } else if (status === "paused") {
      handleResumeRecording();
    } else {
      void handleStartRecording();
    }
  };

  const statusLabel = processing
    ? "Processing"
    : status === "recording"
      ? "Listening"
      : status === "paused"
        ? "Paused"
        : status === "requesting"
          ? "Requesting Mic"
          : "Ready";

  const statusBadgeClass = processing
    ? "voice-status-pill is-processing"
    : status === "recording"
      ? "voice-status-pill is-listening"
      : status === "paused"
        ? "voice-status-pill is-paused"
        : "voice-status-pill is-ready";

  if (!supported) {
    return (
      <div className="wispr-recorder-stage" role="region" aria-label="Voice recorder">
        <ErrorMessage
          title="Microphone recording unavailable"
          message="Your current browser does not support the MediaRecorder API. Switch to Type Text or Upload Audio above."
        />
      </div>
    );
  }

  return (
    <div className="wispr-recorder-stage" role="region" aria-label="Voice recorder">
      <div className="wispr-status-bar">
        <span className={statusBadgeClass} aria-live="polite">
          {status === "recording" && <span className="recording-dot" aria-hidden="true" />}
          {statusLabel}
        </span>

        <div className="voice-recording-timer" aria-label="Recording duration">
          {formatRecordingDuration(durationSeconds)}
        </div>
      </div>

      <div className="wispr-mic-orb-wrap">
        <button
          type="button"
          className={`wispr-mic-orb ${status === "recording" ? "is-listening" : ""} ${
            status === "paused" ? "is-paused" : ""
          } ${processing ? "is-processing" : ""}`}
          onClick={handlePrimaryMicClick}
          disabled={processing || status === "requesting"}
          aria-label={
            status === "recording"
              ? "Pause Listening"
              : status === "paused"
                ? "Resume Listening"
                : status === "recorded"
                  ? "Listen Again"
                  : "Start Listening"
          }
        >
          <svg
            className="wispr-mic-svg"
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
        </button>

        <div
          className={`wispr-waveform ${status === "recording" ? "is-active" : ""} ${
            status === "paused" ? "is-paused" : ""
          }`}
          aria-hidden="true"
        >
          {Array.from({ length: 12 }).map((_, index) => (
            <span
              key={index}
              className="wispr-wave-bar"
              style={{ animationDelay: `${(index % 6) * 0.11}s` }}
            />
          ))}
        </div>

        <p className="wispr-mic-caption">
          {processing
            ? "Processing your recording with AI..."
            : status === "requesting"
              ? "Waiting for microphone permission..."
              : status === "recording"
                ? "Listening — speak supplier name, items, quantities, units, prices, and charges"
                : status === "paused"
                  ? "Recording paused — resume to continue or stop to review"
                  : status === "recorded"
                    ? "Audio captured — play back below or tap mic to listen again"
                    : "Tap the microphone or Start Listening to speak in English, Hindi or Odia"}
        </p>
      </div>

      <div className="wispr-controls-row">
        {(status === "idle" || status === "recorded") && (
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => void handleStartRecording()}
            disabled={processing}
          >
            {status === "recorded" ? "Listen Again" : "Start Listening"}
          </button>
        )}

        {status === "recording" && (
          <>
            <button type="button" className="btn btn-secondary" onClick={handlePauseRecording}>
              Pause
            </button>
            <button type="button" className="btn btn-danger" onClick={handleStopRecording}>
              Stop
            </button>
            <button type="button" className="btn btn-secondary" onClick={handleCancelRecording}>
              Cancel
            </button>
          </>
        )}

        {status === "paused" && (
          <>
            <button type="button" className="btn btn-primary" onClick={handleResumeRecording}>
              Resume
            </button>
            <button type="button" className="btn btn-danger" onClick={handleStopRecording}>
              Stop
            </button>
            <button type="button" className="btn btn-secondary" onClick={handleCancelRecording}>
              Cancel
            </button>
          </>
        )}

        {status === "recorded" && recording && (
          <button
            type="button"
            className="btn btn-secondary"
            onClick={clearRecording}
            disabled={processing}
          >
            Discard Recording
          </button>
        )}
      </div>

      {status === "recorded" && recording && (
        <div className="voice-playback-panel">
          <div className="voice-playback-meta">
            <span>
              Duration: <strong>{formatRecordingDuration(recording.durationSeconds)}</strong>
            </span>
            <span>
              Size: <strong>{(recording.blob.size / 1024).toFixed(1)} KB</strong>
            </span>
            <span>
              Format: <code>{recording.mimeType}</code>
            </span>
          </div>
          <audio controls src={recording.url} className="voice-audio-player">
            Your browser does not support audio playback.
          </audio>
        </div>
      )}

      {error && (
        <div style={{ marginTop: "0.85rem" }}>
          <ErrorMessage title="Recording error" message={error} />
        </div>
      )}
    </div>
  );
}
