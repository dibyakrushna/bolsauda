import { type ChangeEvent, useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { extractQuotationFromTextApi, extractQuotationFromVoiceApi } from "../api/aiApi";
import { parseApiError } from "../api/authApi";
import { ErrorMessage } from "../components/ErrorMessage";
import { LoadingSpinner } from "../components/LoadingSpinner";
import { AudioFileUploader } from "../components/voice/AudioFileUploader";
import { VoiceQuotationEditor } from "../components/voice/VoiceQuotationEditor";
import { VoiceRecorder } from "../components/voice/VoiceRecorder";
import type { AiExtractedQuotationResponse, AiVoiceQuotationExtractionResponse } from "../types/ai";
import { formatAudioFileSize, type UploadedAudioFile } from "../utils/audioUpload";
import { formatRecordingDuration, type RecordedAudio } from "../utils/voiceRecorder";

type InputMode = "voice" | "text" | "upload";

const LANGUAGE_HINTS = [
  { value: "", label: "Auto-detect (English, Hindi, Odia)" },
  { value: "en", label: "English" },
  { value: "hi", label: "Hindi" },
  { value: "or", label: "Odia" },
];

export function VoiceQuotationPage() {
  const [searchParams] = useSearchParams();
  const initialMode: InputMode = searchParams.get("mode") === "upload" ? "upload" : "voice";

  const [activeMode, setActiveMode] = useState<InputMode>(initialMode);
  const [recording, setRecording] = useState<RecordedAudio | null>(null);
  const [uploadedAudio, setUploadedAudio] = useState<UploadedAudioFile | null>(null);
  const [languageHint, setLanguageHint] = useState("");

  const [transcriptText, setTranscriptText] = useState("");
  const [detectedLanguage, setDetectedLanguage] = useState<string | null>(null);
  const [textInput, setTextInput] = useState("");

  const [extracting, setExtracting] = useState(false);
  const [apiError, setApiError] = useState<string | null>(null);
  const [warnings, setWarnings] = useState<string[]>([]);
  const [extractedQuotation, setExtractedQuotation] = useState<AiExtractedQuotationResponse | null>(
    null,
  );
  const [lastProcessedLabel, setLastProcessedLabel] = useState<string | null>(null);

  useEffect(() => {
    const modeParam = searchParams.get("mode");
    if (modeParam === "upload") {
      setActiveMode("upload");
    } else if (modeParam === "text") {
      setActiveMode("text");
    }
  }, [searchParams]);

  function handleModeSwitch(mode: InputMode) {
    setActiveMode(mode);
    setApiError(null);
  }

  function handleRecordingChange(nextRecording: RecordedAudio | null) {
    setRecording(nextRecording);
    setApiError(null);
  }

  function handleFileChange(nextFile: UploadedAudioFile | null) {
    setUploadedAudio(nextFile);
    setApiError(null);
  }

  function applyVoiceResponse(result: AiVoiceQuotationExtractionResponse, sourceLabel: string) {
    setTranscriptText(result.transcription?.text ?? "");
    setDetectedLanguage(result.transcription?.detectedLanguage ?? null);
    setExtractedQuotation(result.quotation ?? null);
    setWarnings(result.warnings ?? result.quotation?.warnings ?? []);
    setLastProcessedLabel(sourceLabel);
  }

  function applyTextResponse(result: AiExtractedQuotationResponse, sourceLabel: string) {
    setExtractedQuotation(result);
    setWarnings(result.warnings ?? []);
    setLastProcessedLabel(sourceLabel);
  }

  async function handleProcessVoiceRecording() {
    if (!recording || extracting) {
      return;
    }

    setExtracting(true);
    setApiError(null);

    try {
      const extension = recording.mimeType.includes("ogg")
        ? "ogg"
        : recording.mimeType.includes("mp4") || recording.mimeType.includes("m4a")
          ? "m4a"
          : recording.mimeType.includes("mpeg") || recording.mimeType.includes("mp3")
            ? "mp3"
            : "webm";

      const result = await extractQuotationFromVoiceApi(recording.blob, {
        filename: `voice-recording.${extension}`,
        languageHint: languageHint || undefined,
      });

      applyVoiceResponse(
        result,
        `Recorded audio (${formatRecordingDuration(recording.durationSeconds)})`,
      );
    } catch (error) {
      setApiError(
        parseApiError(
          error,
          "Could not process the voice recording. Your audio is preserved so you can retry.",
        ).message,
      );
    } finally {
      setExtracting(false);
    }
  }

  async function handleProcessUploadedAudio() {
    if (!uploadedAudio || extracting) {
      return;
    }

    setExtracting(true);
    setApiError(null);

    try {
      const result = await extractQuotationFromVoiceApi(uploadedAudio.file, {
        filename: uploadedAudio.file.name,
        languageHint: languageHint || undefined,
      });

      applyVoiceResponse(
        result,
        `${uploadedAudio.file.name} (${formatAudioFileSize(uploadedAudio.file.size)})`,
      );
    } catch (error) {
      setApiError(
        parseApiError(
          error,
          "Could not process the uploaded audio file. Your file remains selected so you can retry.",
        ).message,
      );
    } finally {
      setExtracting(false);
    }
  }

  async function handleExtractFromText(rawText: string, sourceLabel: string) {
    const trimmed = rawText.trim();
    if (!trimmed || extracting) {
      if (!trimmed) {
        setApiError("Please enter or paste supplier quotation text before extracting.");
      }
      return;
    }

    setExtracting(true);
    setApiError(null);

    try {
      const result = await extractQuotationFromTextApi(trimmed);
      applyTextResponse(result, sourceLabel);
    } catch (error) {
      setApiError(
        parseApiError(
          error,
          "Could not extract quotation details from the text. Please check your connection and retry.",
        ).message,
      );
    } finally {
      setExtracting(false);
    }
  }

  return (
    <div className="stack-lg">
      <div className="page-header">
        <div>
          <span className="wispr-eyebrow">Voice-First Quotation Studio</span>
          <h1>Voice Quotation Assistant</h1>
          <p className="muted">
            Capture a supplier quote by voice, pasted text, or audio file — then verify every
            extracted field before saving.
          </p>
        </div>
        <div className="inline-actions">
          <Link to="/quotations" className="btn btn-secondary">
            View Quotations
          </Link>
        </div>
      </div>

      <section className="card wispr-studio-card" aria-label="Quotation Input Studio">
        <div className="wispr-studio-top">
          <div className="wispr-tabs" role="tablist" aria-label="Quotation Input Mode">
            <button
              type="button"
              role="tab"
              aria-selected={activeMode === "voice"}
              className={`wispr-tab ${activeMode === "voice" ? "active" : ""}`}
              onClick={() => handleModeSwitch("voice")}
              disabled={extracting}
            >
              Live Voice
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeMode === "text"}
              className={`wispr-tab ${activeMode === "text" ? "active" : ""}`}
              onClick={() => handleModeSwitch("text")}
              disabled={extracting}
            >
              Type Text
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeMode === "upload"}
              className={`wispr-tab ${activeMode === "upload" ? "active" : ""}`}
              onClick={() => handleModeSwitch("upload")}
              disabled={extracting}
            >
              Upload Audio
            </button>
          </div>

          {activeMode !== "text" && (
            <label className="wispr-lang-select">
              <span className="field-hint">Language hint</span>
              <select
                aria-label="Language hint"
                value={languageHint}
                onChange={(e: ChangeEvent<HTMLSelectElement>) => setLanguageHint(e.target.value)}
                disabled={extracting}
              >
                {LANGUAGE_HINTS.map((option) => (
                  <option key={option.value} value={option.value}>
                    {option.label}
                  </option>
                ))}
              </select>
            </label>
          )}
        </div>

        {activeMode === "voice" && (
          <div className="wispr-mode-panel" role="tabpanel" aria-label="Live Voice Input">
            <VoiceRecorder onRecordingChange={handleRecordingChange} processing={extracting} />

            <div className="wispr-action-bar">
              <button
                type="button"
                className="btn btn-primary wispr-process-btn"
                onClick={() => void handleProcessVoiceRecording()}
                disabled={!recording || extracting}
              >
                {extracting ? "Processing Audio..." : "Transcribe & Extract Quotation"}
              </button>
              {!recording && !extracting && (
                <span className="field-hint">
                  Record a supplier quote above and stop recording to extract structured details.
                </span>
              )}
            </div>
          </div>
        )}

        {activeMode === "text" && (
          <div className="wispr-mode-panel wispr-text-stage" role="tabpanel" aria-label="Type Text Input">
            <label htmlFor="typed-quotation-input" className="wispr-field-label">
              Supplier quotation message or notes
            </label>
            <textarea
              id="typed-quotation-input"
              className="wispr-textarea"
              rows={7}
              value={textInput}
              onChange={(e) => setTextInput(e.target.value)}
              placeholder="Enter or paste supplier quotation here..."
              disabled={extracting}
            />
            <div className="wispr-action-bar">
              <button
                type="button"
                className="btn btn-primary wispr-process-btn"
                onClick={() => void handleExtractFromText(textInput, "Typed quotation text")}
                disabled={extracting || !textInput.trim()}
              >
                {extracting ? "Extracting Details..." : "Extract Quotation Details"}
              </button>
              <button
                type="button"
                className="btn btn-secondary"
                onClick={() => setTextInput("")}
                disabled={extracting || !textInput}
              >
                Clear Text
              </button>
            </div>
          </div>
        )}

        {activeMode === "upload" && (
          <div
            className="wispr-mode-panel wispr-upload-stage"
            role="tabpanel"
            aria-label="Upload Audio Input"
          >
            <AudioFileUploader onFileChange={handleFileChange} />
            <div className="wispr-action-bar">
              <button
                type="button"
                className="btn btn-primary wispr-process-btn"
                onClick={() => void handleProcessUploadedAudio()}
                disabled={!uploadedAudio || extracting}
              >
                {extracting ? "Processing Audio..." : "Process Audio & Extract Quotation"}
              </button>
              {!uploadedAudio && !extracting && (
                <span className="field-hint">
                  Select an audio file first, then click Process Audio to transcribe and extract.
                </span>
              )}
            </div>
          </div>
        )}

        {extracting && (
          <div className="wispr-loading-banner" role="status" aria-live="polite">
            <LoadingSpinner
              label={
                activeMode === "text"
                  ? "Extracting structured quotation fields via Spring Boot & AI service..."
                  : "Transcribing audio and extracting quotation details via Spring Boot..."
              }
            />
          </div>
        )}

        {apiError && (
          <div className="wispr-error-banner">
            <ErrorMessage message={apiError} />
          </div>
        )}

        {(activeMode !== "text" || transcriptText) && (
          <div className="wispr-transcript-card">
            <div className="wispr-transcript-header">
              <div>
                <h3>Transcription Area</h3>
                <p className="field-hint">
                  {transcriptText
                    ? "Review or correct the recognized speech below, then re-extract if needed."
                    : "Recognized text will appear here after you process your recording or audio file (real-time streaming STT is not enabled)."}
                </p>
              </div>
              <div className="wispr-transcript-meta">
                {detectedLanguage && (
                  <span className="badge badge-up">Language: {detectedLanguage}</span>
                )}
                {lastProcessedLabel && (
                  <span className="badge">{lastProcessedLabel}</span>
                )}
              </div>
            </div>

            <textarea
              aria-label="Editable transcription"
              className="wispr-textarea wispr-transcript-textarea"
              rows={4}
              value={transcriptText}
              onChange={(e) => setTranscriptText(e.target.value)}
              placeholder="Transcribed supplier speech appears here after processing..."
              disabled={extracting}
            />

            {transcriptText.trim() && (
              <div className="wispr-action-bar">
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() =>
                    void handleExtractFromText(transcriptText, "Edited voice transcript")
                  }
                  disabled={extracting}
                >
                  {extracting ? "Re-extracting..." : "Re-Extract from Edited Transcript"}
                </button>
              </div>
            )}
          </div>
        )}

        {warnings.length > 0 && (
          <div className="wispr-warning-list" role="alert">
            <strong>Extraction Warnings ({warnings.length})</strong>
            <ul>
              {warnings.map((warning, index) => (
                <li key={`${warning}-${index}`}>{warning}</li>
              ))}
            </ul>
          </div>
        )}
      </section>

      <VoiceQuotationEditor extraction={extractedQuotation} extracting={extracting} />
    </div>
  );
}
