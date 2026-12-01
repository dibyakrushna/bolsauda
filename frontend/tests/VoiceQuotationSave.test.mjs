import assert from "node:assert/strict";
import path from "node:path";
import { after, before, describe, it } from "node:test";
import { pathToFileURL } from "node:url";

const frontendDir = path.resolve("C:/Users/dibya/bolsauda/frontend");
const { createServer } = await import(
  pathToFileURL(path.join(frontendDir, "node_modules", "vite", "dist", "node", "index.js")).href
);

let server;
let draftUtils;
let quotationApi;
let apiClient;

const storageMap = new Map([["bolsauda_access_token", "jwt-save-test-token"]]);
globalThis.localStorage = {
  getItem: (key) => storageMap.get(key) ?? null,
  setItem: (key, value) => storageMap.set(key, String(value)),
  removeItem: (key) => storageMap.delete(key),
};
if (!globalThis.window) {
  globalThis.window = { dispatchEvent: () => true };
}

describe("Voice quotation confirmation and saving", () => {
  before(async () => {
    server = await createServer({
      root: frontendDir,
      server: { middlewareMode: true },
      appType: "custom",
      optimizeDeps: { noDiscovery: true },
    });
    draftUtils = await server.ssrLoadModule("/src/utils/voiceQuotationDraft.ts");
    quotationApi = await server.ssrLoadModule("/src/api/quotationApi.ts");
    apiClient = (await server.ssrLoadModule("/src/api/client.ts")).default;
  });

  after(async () => {
    await server?.close();
  });

  it("builds Spring Boot QuotationCreatePayload without AI totals and preserves null unknown charges", () => {
    const draft = {
      extractedSupplierName: "Shree Ganesh Traders",
      supplierId: "sup-1",
      quotationNumber: "Q-2026-11",
      quotationDate: "2026-12-01",
      expectedDeliveryDate: "2026-12-05",
      transportCharge: "",
      otherCharges: "120.50",
      discountAmount: "",
      notes: "Confirmed over call",
      items: [
        {
          extractedProductName: "Cement",
          productId: "prod-1",
          quantity: "50",
          unit: "BAG",
          unitPrice: "395.00",
          notes: "OPC 53",
        },
      ],
    };

    const payload = draftUtils.buildQuotationCreatePayload("biz-1", draft);

    assert.equal(payload.businessId, "biz-1");
    assert.equal(payload.supplierId, "sup-1");
    assert.equal(payload.quotationNumber, "Q-2026-11");
    assert.equal(payload.quotationDate, "2026-12-01");
    assert.equal(payload.expectedDeliveryDate, "2026-12-05");
    assert.equal(payload.transportCharge, null);
    assert.equal(payload.otherCharges, "120.50");
    assert.equal(payload.discountAmount, null);
    assert.equal("subtotal" in payload, false);
    assert.equal("totalAmount" in payload, false);
    assert.deepEqual(payload.items, [
      {
        productId: "prod-1",
        quantity: "50",
        unit: "BAG",
        unitPrice: "395.00",
        notes: "OPC 53",
      },
    ]);
  });

  it("submits QuotationCreatePayload to Spring Boot /quotations with JWT and returns authoritative totals", async () => {
    let capturedConfig = null;

    apiClient.defaults.adapter = async (config) => {
      capturedConfig = config;
      return {
        status: 201,
        statusText: "Created",
        headers: {},
        config,
        data: {
          success: true,
          message: "Quotation created successfully",
          data: {
            id: "quot-123",
            businessId: "biz-1",
            businessName: "Ramesh Hardware",
            supplierId: "sup-1",
            supplierName: "Shree Ganesh Traders",
            quotationNumber: "Q-2026-11",
            quotationDate: "2026-12-01",
            expectedDeliveryDate: null,
            transportCharge: null,
            otherCharges: "120.50",
            discountAmount: null,
            subtotal: "19750.00",
            totalAmount: null,
            totalAmountComplete: false,
            notes: null,
            status: "DRAFT",
            items: [
              {
                id: "item-1",
                productId: "prod-1",
                productName: "OPC 53 Cement",
                quantity: "50",
                unit: "BAG",
                unitPrice: "395.00",
                lineTotal: "19750.00",
                notes: null,
              },
            ],
            createdAt: "2026-12-01T11:30:00",
            updatedAt: "2026-12-01T11:30:00",
          },
        },
      };
    };

    const payload = draftUtils.buildQuotationCreatePayload("biz-1", {
      extractedSupplierName: "Shree Ganesh Traders",
      supplierId: "sup-1",
      quotationNumber: "Q-2026-11",
      quotationDate: "2026-12-01",
      expectedDeliveryDate: "",
      transportCharge: "",
      otherCharges: "120.50",
      discountAmount: "",
      notes: "",
      items: [
        {
          extractedProductName: "Cement",
          productId: "prod-1",
          quantity: "50",
          unit: "BAG",
          unitPrice: "395.00",
          notes: "",
        },
      ],
    });

    const saved = await quotationApi.createQuotationApi(payload);

    assert.equal(capturedConfig.method, "post");
    assert.equal(capturedConfig.url, "/quotations");
    assert.equal(capturedConfig.baseURL, "/api");
    assert.equal(capturedConfig.headers.Authorization, "Bearer jwt-save-test-token");
    assert.equal(saved.id, "quot-123");
    assert.equal(saved.subtotal, "19750.00");
    assert.equal(saved.totalAmount, null);
    assert.equal(saved.totalAmountComplete, false);
  });
});
