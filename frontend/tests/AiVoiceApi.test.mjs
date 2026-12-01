import assert from "node:assert/strict";
import path from "node:path";
import { after, before, describe, it } from "node:test";
import { pathToFileURL } from "node:url";

const frontendDir = path.resolve("C:/Users/dibya/bolsauda/frontend");
const { createServer } = await import(
  pathToFileURL(path.join(frontendDir, "node_modules", "vite", "dist", "node", "index.js")).href
);

let server;
let apiClient;
let aiApi;
let authApi;

const storageMap = new Map([["bolsauda_access_token", "jwt-voice-test-token"]]);
globalThis.localStorage = {
  getItem: (key) => storageMap.get(key) ?? null,
  setItem: (key, value) => storageMap.set(key, String(value)),
  removeItem: (key) => storageMap.delete(key),
};
if (!globalThis.window) {
  globalThis.window = { dispatchEvent: () => true };
}

describe("AI voice extraction API integration", () => {
  before(async () => {
    server = await createServer({
      root: frontendDir,
      server: { middlewareMode: true },
      appType: "custom",
      optimizeDeps: { noDiscovery: true },
    });
    apiClient = (await server.ssrLoadModule("/src/api/client.ts")).default;
    aiApi = await server.ssrLoadModule("/src/api/aiApi.ts");
    authApi = await server.ssrLoadModule("/src/api/authApi.ts");
  });

  after(async () => {
    await server?.close();
  });

  it("derives appropriate filenames for recorded Blobs and uploaded Files", () => {
    const webmBlob = new Blob(["audio"], { type: "audio/webm;codecs=opus" });
    assert.equal(aiApi.resolveAudioFilename(webmBlob), "recorded-quotation.webm");

    const mp4Blob = new Blob(["audio"], { type: "audio/mp4" });
    assert.equal(aiApi.resolveAudioFilename(mp4Blob), "recorded-quotation.m4a");

    assert.equal(
      aiApi.resolveAudioFilename(webmBlob, "supplier-quote.wav"),
      "supplier-quote.wav",
    );
  });

  it("posts multipart FormData with JWT to Spring Boot /ai/quotations/extract-voice", async () => {
    let capturedConfig = null;

    apiClient.defaults.adapter = async (config) => {
      capturedConfig = config;
      return {
        status: 200,
        statusText: "OK",
        headers: {},
        config,
        data: {
          success: true,
          message: "Quotation extracted from voice successfully",
          data: {
            transcription: {
              text: "50 bag cement 390 rupees",
              detectedLanguage: "en",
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
              items: [
                {
                  productName: "Cement",
                  quantity: 50,
                  unit: "BAG",
                  unitPrice: 390,
                },
              ],
              warnings: ["Supplier name not mentioned"],
            },
            warnings: ["Supplier name not mentioned"],
          },
        },
      };
    };

    const audioBlob = new Blob(["fake-webm-bytes"], { type: "audio/webm;codecs=opus" });
    const result = await aiApi.extractQuotationFromVoiceApi(audioBlob, {
      languageHint: "hi",
    });

    assert.ok(capturedConfig);
    assert.equal(capturedConfig.method, "post");
    assert.equal(capturedConfig.url, "/ai/quotations/extract-voice");
    assert.equal(capturedConfig.baseURL, "/api");
    assert.equal(capturedConfig.headers.Authorization, "Bearer jwt-voice-test-token");
    assert.equal(capturedConfig.headers["Content-Type"], "multipart/form-data");
    assert.ok(capturedConfig.data instanceof FormData);

    const fileEntry = capturedConfig.data.get("file");
    assert.ok(fileEntry instanceof Blob);
    assert.equal(fileEntry.name, "recorded-quotation.webm");
    assert.equal(capturedConfig.data.get("languageHint"), "hi");

    assert.equal(result.transcription.text, "50 bag cement 390 rupees");
    assert.equal(result.quotation.items.length, 1);
    assert.equal(result.quotation.supplierName, null);
    assert.equal(result.warnings[0], "Supplier name not mentioned");
  });

  it("propagates backend HTTP errors cleanly via parseApiError", async () => {
    apiClient.defaults.adapter = async (config) => {
      const error = new Error("Request failed with status code 504");
      error.isAxiosError = true;
      error.config = config;
      error.response = {
        status: 504,
        statusText: "Gateway Timeout",
        headers: {},
        config,
        data: {
          success: false,
          message: "AI service request timed out while attempting to extract quotation from voice",
        },
      };
      throw error;
    };

    const audioBlob = new Blob(["fake-wav-bytes"], { type: "audio/wav" });
    await assert.rejects(
      () => aiApi.extractQuotationFromVoiceApi(audioBlob),
      (err) => {
        const parsed = authApi.parseApiError(err, "Fallback error");
        assert.match(parsed.message, /timed out/i);
        return true;
      },
    );
  });

  it("posts typed quotation text with JWT to Spring Boot /ai/quotations/extract-text", async () => {
    let capturedConfig = null;

    apiClient.defaults.adapter = async (config) => {
      capturedConfig = config;
      return {
        status: 200,
        statusText: "OK",
        headers: {},
        config,
        data: {
          success: true,
          message: "Quotation extracted from text successfully",
          data: {
            supplierName: "Shree Ganesh Traders",
            quotationNumber: null,
            quotationDate: "2026-12-01",
            expectedDeliveryDate: null,
            transportCharge: 500,
            otherCharges: null,
            discountAmount: null,
            notes: null,
            items: [
              {
                productName: "OPC 53 Cement",
                quantity: 50,
                unit: "BAG",
                unitPrice: 395,
              },
            ],
            warnings: ["Expected delivery date not mentioned"],
          },
        },
      };
    };

    const result = await aiApi.extractQuotationFromTextApi(
      "Shree Ganesh Traders quoted 50 bag OPC 53 Cement at 395, transport 500",
    );

    assert.ok(capturedConfig);
    assert.equal(capturedConfig.method, "post");
    assert.equal(capturedConfig.url, "/ai/quotations/extract-text");
    assert.equal(capturedConfig.baseURL, "/api");
    assert.equal(capturedConfig.headers.Authorization, "Bearer jwt-voice-test-token");
    assert.equal(
      JSON.parse(capturedConfig.data).quotationText,
      "Shree Ganesh Traders quoted 50 bag OPC 53 Cement at 395, transport 500",
    );
    assert.equal(result.supplierName, "Shree Ganesh Traders");
    assert.equal(result.items[0].quantity, 50);
  });

  it("posts record-check and approve-create requests with JWT", async () => {
    const calls = [];
    apiClient.defaults.adapter = async (config) => {
      calls.push(config);
      if (config.url === "/ai/quotations/check-records") {
        return {
          status: 200,
          statusText: "OK",
          headers: {},
          config,
          data: {
            success: true,
            message: "Checked",
            data: {
              businessCheck: { status: "EXISTING", matchedId: "biz-1", matchedName: "Sai Hardware", reason: "OK", missingFields: [], candidates: [] },
              supplierCheck: { status: "NEW", matchedId: null, matchedName: "Ramesh Traders", reason: "New", missingFields: [], candidates: [] },
              items: [{ index: 0, productCheck: { status: "NEW", matchedId: null, matchedName: "Cement", reason: "New", missingFields: [], candidates: [] } }],
              canApproveAndCreate: true,
              warnings: [],
            },
          },
        };
      }
      return {
        status: 201,
        statusText: "Created",
        headers: {},
        config,
        data: {
          success: true,
          message: "Created",
          data: {
            quotation: { id: "q-new", supplierName: "Ramesh Traders" },
            businessId: "biz-1",
            businessName: "Sai Hardware",
            businessCreated: false,
            supplierId: "sup-new",
            supplierName: "Ramesh Traders",
            supplierCreated: true,
            createdProductIds: ["prod-new"],
            reusedProductIds: [],
          },
        },
      };
    };

    const checkRes = await aiApi.checkQuotationRecordsApi({
      businessId: "biz-1",
      supplierName: "Ramesh Traders",
      supplierPhone: "9876543210",
      items: [{ productName: "Cement", unit: "BAG", quantity: "100", unitPrice: "380" }],
    });
    assert.equal(checkRes.canApproveAndCreate, true);

    const approveRes = await aiApi.approveAndCreateQuotationApi({
      approved: true,
      business: { action: "REUSE", existingBusinessId: "biz-1" },
      supplier: { action: "CREATE", supplierName: "Ramesh Traders", phoneNumber: "9876543210" },
      transportCharge: null,
      loadingUnloadingCharge: null,
      otherCharges: null,
      discountAmount: null,
      taxAmount: null,
      items: [
        {
          action: "CREATE",
          productName: "Cement",
          qualitySpecification: "OPC 53 Grade",
          quantity: "100",
          unit: "BAG",
          unitPrice: "380",
        },
      ],
    });

    assert.equal(approveRes.supplierCreated, true);
    assert.equal(approveRes.quotation.id, "q-new");
    assert.equal(calls[0].headers.Authorization, "Bearer jwt-voice-test-token");
    assert.equal(calls[1].url, "/ai/quotations/approve-create");
  });
});
