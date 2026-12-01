import assert from "node:assert/strict";
import path from "node:path";
import { after, before, describe, it } from "node:test";
import { pathToFileURL } from "node:url";

const frontendDir = path.resolve("C:/Users/dibya/bolsauda/frontend");
const { createServer } = await import(
  pathToFileURL(path.join(frontendDir, "node_modules", "vite", "dist", "node", "index.js")).href
);
const React = await import(
  pathToFileURL(path.join(frontendDir, "node_modules", "react", "index.js")).href
);
const ReactDOMServer = await import(
  pathToFileURL(path.join(frontendDir, "node_modules", "react-dom", "server.js")).href
);

let server;
let uploadUtils;
let AudioFileUploader;

function makeFakeFile({ name, type, size }) {
  return { name, type, size };
}

describe("AudioFileUploader and audio file validation", () => {
  before(async () => {
    server = await createServer({
      root: frontendDir,
      server: { middlewareMode: true },
      appType: "custom",
      optimizeDeps: { noDiscovery: true },
    });
    uploadUtils = await server.ssrLoadModule("/src/utils/audioUpload.ts");
    ({ AudioFileUploader } = await server.ssrLoadModule("/src/components/voice/AudioFileUploader.tsx"));
  });

  after(async () => {
    await server?.close();
  });

  it("formats file sizes cleanly", () => {
    assert.equal(uploadUtils.formatAudioFileSize(512), "512 B");
    assert.equal(uploadUtils.formatAudioFileSize(2048), "2.0 KB");
    assert.equal(uploadUtils.formatAudioFileSize(5 * 1024 * 1024), "5.00 MB");
  });

  it("accepts all Python AI service supported MIME types and extensions", () => {
    const validCases = [
      { name: "quote.mp3", type: "audio/mpeg", size: 1024, expected: "audio/mpeg" },
      { name: "quote.wav", type: "audio/x-wav", size: 2048, expected: "audio/wav" },
      { name: "quote.m4a", type: "audio/x-m4a", size: 4096, expected: "audio/mp4" },
      { name: "quote.webm", type: "audio/webm;codecs=opus", size: 4096, expected: "audio/webm" },
      { name: "quote.ogg", type: "audio/ogg", size: 4096, expected: "audio/ogg" },
      { name: "quote.flac", type: "application/octet-stream", size: 4096, expected: "audio/flac" },
      { name: "note.m4a", type: "", size: 4096, expected: "audio/mp4" },
    ];

    for (const testCase of validCases) {
      const result = uploadUtils.validateAudioFile(makeFakeFile(testCase));
      assert.equal(result.valid, true, `Expected ${testCase.name} to be valid`);
      assert.equal(result.mimeType, testCase.expected);
    }
  });

  it("rejects empty files with useful error", () => {
    const result = uploadUtils.validateAudioFile(
      makeFakeFile({ name: "empty.wav", type: "audio/wav", size: 0 }),
    );
    assert.equal(result.valid, false);
    assert.match(result.error, /empty/i);
  });

  it("rejects unsupported file formats with useful error", () => {
    const result = uploadUtils.validateAudioFile(
      makeFakeFile({ name: "notes.pdf", type: "application/pdf", size: 1024 }),
    );
    assert.equal(result.valid, false);
    assert.match(result.error, /Unsupported audio format/i);
    assert.match(result.error, /mp3, wav, m4a, mp4, webm, ogg, flac/i);
  });

  it("rejects files exceeding maximum allowed audio size", () => {
    const maxBytes = 10 * 1024 * 1024;
    const result = uploadUtils.validateAudioFile(
      makeFakeFile({ name: "large.mp3", type: "audio/mpeg", size: maxBytes + 1 }),
      maxBytes,
    );
    assert.equal(result.valid, false);
    assert.match(result.error, /exceeds the 10 MB maximum/i);
  });

  it("renders AudioFileUploader initial controls and supported formats hint", () => {
    const html = ReactDOMServer.renderToStaticMarkup(
      React.createElement(AudioFileUploader),
    );
    assert.match(html, /Choose Audio File/);
    assert.match(html, /MP3, WAV, M4A, MP4, WebM, OGG, FLAC/);
    assert.match(html, /max 10 MB/);
  });
});
