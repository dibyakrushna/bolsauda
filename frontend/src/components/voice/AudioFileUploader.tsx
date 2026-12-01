import { useCallback, useEffect, useId, useRef, useState, type ChangeEvent } from "react";
import { ErrorMessage } from "../ErrorMessage";
import {
  AUDIO_FILE_ACCEPT,
  formatAudioFileSize,
  resolveMaxAudioFileSizeMb,
  validateAudioFile,
  type UploadedAudioFile,
} from "../../utils/audioUpload";

interface AudioFileUploaderProps {
  onFileChange?: (uploaded: UploadedAudioFile | null) => void;
}

export function AudioFileUploader({ onFileChange }: AudioFileUploaderProps) {
  const inputId = useId();
  const maxSizeMb = resolveMaxAudioFileSizeMb();

  const [selectedFile, setSelectedFile] = useState<UploadedAudioFile | null>(null);
  const [error, setError] = useState<string | null>(null);

  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const objectUrlRef = useRef<string | null>(null);
  const onFileChangeRef = useRef(onFileChange);
  onFileChangeRef.current = onFileChange;

  const revokeCurrentUrl = useCallback(() => {
    if (objectUrlRef.current) {
      URL.revokeObjectURL(objectUrlRef.current);
      objectUrlRef.current = null;
    }
  }, []);

  useEffect(() => {
    return () => {
      revokeCurrentUrl();
    };
  }, [revokeCurrentUrl]);

  const handleRemoveFile = useCallback(() => {
    revokeCurrentUrl();
    setSelectedFile(null);
    setError(null);
    if (fileInputRef.current) {
      fileInputRef.current.value = "";
    }
    onFileChangeRef.current?.(null);
  }, [revokeCurrentUrl]);

  const handleFileSelected = (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) {
      return;
    }

    const validation = validateAudioFile(file);
    if (!validation.valid) {
      revokeCurrentUrl();
      setSelectedFile(null);
      setError(validation.error);
      onFileChangeRef.current?.(null);
      return;
    }

    revokeCurrentUrl();
    const url = URL.createObjectURL(file);
    objectUrlRef.current = url;
    const nextFile: UploadedAudioFile = {
      file,
      url,
      mimeType: validation.mimeType,
    };
    setSelectedFile(nextFile);
    setError(null);
    onFileChangeRef.current?.(nextFile);
  };

  const triggerFilePicker = () => {
    fileInputRef.current?.click();
  };

  return (
    <div className="audio-uploader-box" role="region" aria-label="Audio file upload">
      <input
        ref={fileInputRef}
        id={inputId}
        type="file"
        accept={AUDIO_FILE_ACCEPT}
        className="sr-only-input"
        onChange={handleFileSelected}
      />

      <div className="audio-uploader-header">
        <div>
          <span className="badge badge-loading">
            {selectedFile ? "Audio File Ready" : "No File Selected"}
          </span>
          <p className="audio-uploader-hint">
            Supported: MP3, WAV, M4A, MP4, WebM, OGG, FLAC (max {maxSizeMb} MB)
          </p>
        </div>

        <div className="voice-recorder-controls">
          <button type="button" className="btn btn-primary" onClick={triggerFilePicker}>
            {selectedFile ? "Replace Audio File" : "Choose Audio File"}
          </button>
          {selectedFile && (
            <button type="button" className="btn btn-secondary" onClick={handleRemoveFile}>
              Remove File
            </button>
          )}
        </div>
      </div>

      {selectedFile && (
        <div className="voice-playback-panel">
          <div className="voice-playback-meta">
            <span>
              File: <strong>{selectedFile.file.name}</strong>
            </span>
            <span>
              Size: <strong>{formatAudioFileSize(selectedFile.file.size)}</strong>
            </span>
            <span>
              Format: <code>{selectedFile.mimeType}</code>
            </span>
          </div>
          <audio controls src={selectedFile.url} className="voice-audio-player">
            Your browser does not support audio playback.
          </audio>
        </div>
      )}

      {error && (
        <div style={{ marginTop: "0.75rem" }}>
          <ErrorMessage title="Invalid audio file" message={error} />
        </div>
      )}
    </div>
  );
}
