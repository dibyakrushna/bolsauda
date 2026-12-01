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
let recorderUtils;
let VoiceRecorder;

const originalNavigatorDescriptor = Object.getOwnPropertyDescriptor(globalThis, "navigator");
const originalMediaRecorder = globalThis.MediaRecorder;

function setMockBrowserGlobals({ navigatorValue, mediaRecorderValue }) {
  Object.defineProperty(globalThis, "navigator", {
    configurable: true,
    writable: true,
    value: navigatorValue,
  });
  globalThis.MediaRecorder = mediaRecorderValue;
}

describe("VoiceRecorder and MediaRecorder helpers", () => {
  before(async () => {
    server = await createServer({
      root: frontendDir,
      server: { middlewareMode: true },
      appType: "custom",
      optimizeDeps: { noDiscovery: true },
    });
    recorderUtils = await server.ssrLoadModule("/src/utils/voiceRecorder.ts");
    ({ VoiceRecorder } = await server.ssrLoadModule("/src/components/voice/VoiceRecorder.tsx"));
  });

  after(async () => {
    if (originalNavigatorDescriptor) {
      Object.defineProperty(globalThis, "navigator", originalNavigatorDescriptor);
    }
    globalThis.MediaRecorder = originalMediaRecorder;
    await server?.close();
  });

  it("formats recording duration as MM:SS", () => {
    assert.equal(recorderUtils.formatRecordingDuration(0), "00:00");
    assert.equal(recorderUtils.formatRecordingDuration(7), "00:07");
    assert.equal(recorderUtils.formatRecordingDuration(65), "01:05");
    assert.equal(recorderUtils.formatRecordingDuration(-3), "00:00");
  });

  it("maps microphone permission and device errors cleanly", () => {
    assert.match(
      recorderUtils.mapMicrophoneError({ name: "NotAllowedError" }),
      /permission was denied/i,
    );
    assert.match(
      recorderUtils.mapMicrophoneError({ name: "NotFoundError" }),
      /No microphone was found/i,
    );
    assert.match(
      recorderUtils.mapMicrophoneError({ name: "NotReadableError" }),
      /currently in use/i,
    );
  });

  it("detects unsupported browsers and renders fallback message", () => {
    setMockBrowserGlobals({ navigatorValue: {}, mediaRecorderValue: undefined });
    assert.equal(recorderUtils.isMediaRecorderSupported(), false);

    const html = ReactDOMServer.renderToStaticMarkup(
      React.createElement(VoiceRecorder),
    );
    assert.match(html, /Microphone recording unavailable/);
    assert.match(html, /does not support the MediaRecorder API/);
  });

  it("renders Start Recording and duration when MediaRecorder is supported", () => {
    setMockBrowserGlobals({
      navigatorValue: { mediaDevices: { getUserMedia: async () => ({ getTracks: () => [] }) } },
      mediaRecorderValue: class {},
    });
    assert.equal(recorderUtils.isMediaRecorderSupported(), true);

    const html = ReactDOMServer.renderToStaticMarkup(
      React.createElement(VoiceRecorder),
    );
    assert.match(html, /Start Listening/);
    assert.match(html, /wispr-waveform/);
    assert.match(html, /00:00/);
    assert.match(html, />Ready</);
  });

  it("requests mic access, records chunks, produces Blob on stop, and stops tracks", async () => {
    let tracksStopped = 0;
    let recorderInstance = null;

    class MockMediaRecorder {
      static isTypeSupported(type) {
        return type === "audio/webm";
      }
      constructor(stream, options) {
        this.stream = stream;
        this.mimeType = options?.mimeType ?? "audio/webm";
        this.state = "inactive";
        recorderInstance = this;
      }
      start() {
        this.state = "recording";
      }
      stop() {
        this.state = "inactive";
        this.ondataavailable?.({ data: new Blob(["hello-audio"], { type: this.mimeType }) });
        this.onstop?.();
      }
    }

    setMockBrowserGlobals({
      navigatorValue: {
        mediaDevices: {
          getUserMedia: async () => ({
            getTracks: () => [{ stop: () => { tracksStopped += 1; } }],
          }),
        },
      },
      mediaRecorderValue: MockMediaRecorder,
    });

    let completedBlob = null;
    let completedMime = null;
    const session = await recorderUtils.startAudioRecordingSession({
      onComplete: (blob, mimeType) => {
        completedBlob = blob;
        completedMime = mimeType;
      },
      onCancel: () => assert.fail("Unexpected cancel"),
      onError: (msg) => assert.fail(`Unexpected error: ${msg}`),
    });

    assert.equal(recorderInstance.state, "recording");
    session.stop();

    assert.ok(completedBlob instanceof Blob);
    assert.equal(completedMime, "audio/webm");
    assert.equal(await completedBlob.text(), "hello-audio");
    assert.equal(tracksStopped, 1);
  });

  it("discards audio and stops tracks on cancel", async () => {
    let tracksStopped = 0;
    let cancelledCalled = false;

    class MockMediaRecorder {
      static isTypeSupported() {
        return true;
      }
      constructor() {
        this.state = "inactive";
        this.mimeType = "audio/webm";
      }
      start() {
        this.state = "recording";
      }
      stop() {
        this.state = "inactive";
        this.ondataavailable?.({ data: new Blob(["discard-me"], { type: "audio/webm" }) });
        this.onstop?.();
      }
    }

    setMockBrowserGlobals({
      navigatorValue: {
        mediaDevices: {
          getUserMedia: async () => ({
            getTracks: () => [{ stop: () => { tracksStopped += 1; } }],
          }),
        },
      },
      mediaRecorderValue: MockMediaRecorder,
    });

    const session = await recorderUtils.startAudioRecordingSession({
      onComplete: () => assert.fail("Cancelled session should not emit a Blob"),
      onCancel: () => {
        cancelledCalled = true;
      },
      onError: (msg) => assert.fail(`Unexpected error: ${msg}`),
    });

    session.cancel();

    assert.equal(cancelledCalled, true);
    assert.equal(tracksStopped, 1);
  });

  it("rejects when microphone permission is denied", async () => {
    setMockBrowserGlobals({
      navigatorValue: {
        mediaDevices: {
          getUserMedia: async () => {
            const err = new Error("Permission denied");
            err.name = "NotAllowedError";
            throw err;
          },
        },
      },
      mediaRecorderValue: class {},
    });

    await assert.rejects(
      () =>
        recorderUtils.startAudioRecordingSession({
          onComplete: () => assert.fail("Should not complete"),
          onCancel: () => assert.fail("Should not cancel"),
          onError: () => assert.fail("Should reject promise on getUserMedia failure"),
        }),
      (err) => {
        assert.match(recorderUtils.mapMicrophoneError(err), /permission was denied/i);
        return true;
      },
    );
  });

  it("reports an error and stops tracks when an empty recording is captured", async () => {
    let tracksStopped = 0;
    let errorMessage = null;

    class MockEmptyMediaRecorder {
      static isTypeSupported() {
        return true;
      }
      constructor() {
        this.state = "inactive";
        this.mimeType = "audio/webm";
      }
      start() {
        this.state = "recording";
      }
      stop() {
        this.state = "inactive";
        this.ondataavailable?.({ data: new Blob([], { type: "audio/webm" }) });
        this.onstop?.();
      }
    }

    setMockBrowserGlobals({
      navigatorValue: {
        mediaDevices: {
          getUserMedia: async () => ({
            getTracks: () => [{ stop: () => { tracksStopped += 1; } }],
          }),
        },
      },
      mediaRecorderValue: MockEmptyMediaRecorder,
    });

    const session = await recorderUtils.startAudioRecordingSession({
      onComplete: () => assert.fail("Empty recording must not emit a Blob"),
      onCancel: () => assert.fail("Unexpected cancel"),
      onError: (msg) => {
        errorMessage = msg;
      },
    });

    session.stop();

    assert.match(errorMessage, /No audio was captured/i);
    assert.equal(tracksStopped, 1);
  });

  it("supports pausing and resuming an active recording session", async () => {
    const stateChanges = [];

    class MockPauseMediaRecorder {
      static isTypeSupported() {
        return true;
      }
      constructor() {
        this.state = "inactive";
        this.mimeType = "audio/webm";
      }
      start() {
        this.state = "recording";
      }
      pause() {
        this.state = "paused";
        this.onpause?.();
      }
      resume() {
        this.state = "recording";
        this.onresume?.();
      }
      stop() {
        this.state = "inactive";
        this.ondataavailable?.({ data: new Blob(["paused-resumed"], { type: "audio/webm" }) });
        this.onstop?.();
      }
    }

    setMockBrowserGlobals({
      navigatorValue: {
        mediaDevices: {
          getUserMedia: async () => ({
            getTracks: () => [{ stop: () => {} }],
          }),
        },
      },
      mediaRecorderValue: MockPauseMediaRecorder,
    });

    let finished = false;
    const session = await recorderUtils.startAudioRecordingSession({
      onComplete: () => {
        finished = true;
      },
      onCancel: () => assert.fail("Unexpected cancel"),
      onError: (msg) => assert.fail(`Unexpected error: ${msg}`),
      onStateChange: (state) => stateChanges.push(state),
    });

    session.pause();
    session.resume();
    session.stop();

    assert.deepEqual(stateChanges, ["paused", "recording"]);
    assert.equal(finished, true);
  });
});
