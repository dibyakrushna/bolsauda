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
let VoiceExtractionResult;

describe("VoiceExtractionResult display", () => {
  before(async () => {
    server = await createServer({
      root: frontendDir,
      server: { middlewareMode: true },
      appType: "custom",
      optimizeDeps: { noDiscovery: true },
    });
    ({ VoiceExtractionResult } = await server.ssrLoadModule(
      "/src/components/voice/VoiceExtractionResult.tsx",
    ));
  });

  after(async () => {
    await server?.close();
  });

  it("displays transcription, detected language, header fields, multiple items, charges, and warnings", () => {
    const result = {
      transcription: {
        text: "Shree Ganesh Traders: 50 bag cement @ 395, 100 kg TMT bar @ 65, transport 500",
        detectedLanguage: "hi",
        provider: "gemini",
      },
      quotation: {
        supplierName: "Shree Ganesh Traders",
        quotationNumber: "Q-2026-09",
        quotationDate: "2026-12-01",
        expectedDeliveryDate: "2026-12-05",
        transportCharge: "500.00",
        otherCharges: "150.00",
        discountAmount: "50.00",
        notes: "Rates valid for 5 days",
        items: [
          { productName: "OPC 53 Cement", quantity: 50, unit: "BAG", unitPrice: "395.00" },
          { productName: "TMT Bar", quantity: 100, unit: "KG", unitPrice: "65.00" },
        ],
        warnings: ["Confirm GST inclusion"],
      },
      warnings: ["Verify delivery window"],
    };

    const html = ReactDOMServer.renderToStaticMarkup(
      React.createElement(VoiceExtractionResult, { result }),
    );

    assert.match(html, /Shree Ganesh Traders/);
    assert.match(html, /Detected Language:\s*hi/);
    assert.match(html, /Q-2026-09/);
    assert.match(html, /2026-12-01/);
    assert.match(html, /2026-12-05/);
    assert.match(html, /500\.00/);
    assert.match(html, /150\.00/);
    assert.match(html, /50\.00/);
    assert.match(html, /Rates valid for 5 days/);
    assert.match(html, /Quotation Items \(2\)/);
    assert.match(html, /OPC 53 Cement/);
    assert.match(html, /TMT Bar/);
    assert.match(html, /Bag \(BAG\)/);
    assert.match(html, /Kilogram \(kg\) \(KG\)/);
    assert.match(html, /Verify delivery window/);
    assert.match(html, /Confirm GST inclusion/);
    assert.doesNotMatch(html, /Subtotal/i);
    assert.doesNotMatch(html, /Total Amount/i);
  });

  it("displays null values and unknown charges as Not provided and never as zero", () => {
    const result = {
      transcription: {
        text: "50 bag cement",
        detectedLanguage: null,
        provider: "gemini",
      },
      quotation: {
        supplierName: null,
        quotationNumber: null,
        quotationDate: null,
        expectedDeliveryDate: null,
        transportCharge: null,
        otherCharges: null,
        discountAmount: null,
        notes: null,
        items: [{ productName: "Cement", quantity: 50, unit: "BAG", unitPrice: null }],
        warnings: ["Supplier name missing", "Unit price not stated"],
      },
      warnings: [],
    };

    const html = ReactDOMServer.renderToStaticMarkup(
      React.createElement(VoiceExtractionResult, { result }),
    );

    assert.doesNotMatch(html, /Detected Language/);
    assert.doesNotMatch(html, /₹0\.00/);
    const notProvidedCount = html.match(/Not provided/g)?.length ?? 0;
    assert.equal(notProvidedCount, 9);
    assert.match(html, /Supplier name missing/);
    assert.match(html, /Unit price not stated/);
  });
});
