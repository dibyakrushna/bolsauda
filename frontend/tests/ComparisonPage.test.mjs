import assert from "node:assert/strict";
import path from "node:path";
import { after, before, describe, it } from "node:test";
import { pathToFileURL } from "node:url";

const frontendDir = path.resolve("C:/Users/dibya/bolsauda/frontend");
const { createServer } = await import(
  pathToFileURL(path.join(frontendDir, "node_modules", "vite", "dist", "node", "index.js")).href
);

let server;
let formatters;
let comparisonSummary;

describe("Quotation comparison formatting & summary helpers", () => {
  before(async () => {
    server = await createServer({
      root: frontendDir,
      server: { middlewareMode: true },
      appType: "custom",
      optimizeDeps: { noDiscovery: true },
    });
    formatters = await server.ssrLoadModule("/src/utils/formatters.ts");
    comparisonSummary = await server.ssrLoadModule("/src/utils/comparisonSummary.ts");
  });

  after(async () => {
    await server?.close();
  });

  it("formats Indian currency values cleanly without converting unknown charges to zero", () => {
    assert.equal(formatters.formatInr("366.33"), "₹366.33");
    assert.equal(formatters.formatInr("54950.00"), "₹54,950.00");
    assert.equal(formatters.formatInr("99700.00"), "₹99,700.00");
    assert.equal(comparisonSummary.formatOptionalCharge(null, "Unknown"), "Unknown");
    assert.equal(comparisonSummary.formatOptionalCharge(undefined, "—"), "—");
    assert.equal(comparisonSummary.formatOptionalCharge("500.00", "—"), "₹500.00");
  });

  it("distinguishes Lowest Unit Price from Lowest Landed Cost and blocks landed winner when unfair", () => {
    const response = {
      lowestUnitPriceQuotationId: "q-rate",
      lowestLandedCostQuotationId: "q-landed",
      fairComparisonAvailable: true,
      comparisons: [
        { quotationId: "q-landed", supplierName: "Low Landed", unitPrice: "360.00", effectiveLandedUnitCost: "365.00" },
        { quotationId: "q-rate", supplierName: "Low Rate", unitPrice: "350.00", effectiveLandedUnitCost: "385.00" },
      ],
    };

    const fairCards = comparisonSummary.getComparisonSummaryCards(response);
    assert.equal(fairCards.lowestUnitPriceRow.supplierName, "Low Rate");
    assert.equal(fairCards.lowestLandedCostRow.supplierName, "Low Landed");

    const blockedCards = comparisonSummary.getComparisonSummaryCards({
      ...response,
      fairComparisonAvailable: false,
      lowestLandedCostQuotationId: null,
    });
    assert.equal(blockedCards.lowestUnitPriceRow.supplierName, "Low Rate");
    assert.equal(blockedCards.lowestLandedCostRow, null);
  });
});
