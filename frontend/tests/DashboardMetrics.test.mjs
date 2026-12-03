import assert from "node:assert/strict";
import path from "node:path";
import { after, before, describe, it } from "node:test";
import { pathToFileURL } from "node:url";

const frontendDir = path.resolve("C:/Users/dibya/bolsauda/frontend");
const { createServer } = await import(
  pathToFileURL(path.join(frontendDir, "node_modules", "vite", "dist", "node", "index.js")).href
);

let server;
let dashboardMetrics;
let formatters;
let healthApi;

describe("Dashboard procurement metrics, analytics, alerts & health", () => {
  before(async () => {
    server = await createServer({
      root: frontendDir,
      server: { middlewareMode: true },
      appType: "custom",
      optimizeDeps: { noDiscovery: true },
    });
    dashboardMetrics = await server.ssrLoadModule("/src/utils/dashboardMetrics.ts");
    formatters = await server.ssrLoadModule("/src/utils/formatters.ts");
    healthApi = await server.ssrLoadModule("/src/api/healthApi.ts");
  });

  after(async () => {
    await server?.close();
  });

  it("computes real KPI counts, categories, incomplete quotations, and excludes cancelled purchases", () => {
    const metrics = dashboardMetrics.computeDashboardMetrics({
      quotations: [
        {
          id: "q1",
          status: "DRAFT",
          quotationNumber: "Q-1",
          quotationDate: "2026-12-01",
          expectedDeliveryDate: "2026-12-05",
          totalAmount: 1000,
          totalAmountComplete: true,
        },
        {
          id: "q2",
          status: "CONFIRMED",
          quotationNumber: null,
          quotationDate: "2026-12-02",
          expectedDeliveryDate: null,
          totalAmount: null,
          totalAmountComplete: false,
        },
        {
          id: "q3",
          status: "REJECTED",
          quotationNumber: "Q-3",
          quotationDate: "2026-11-28",
          expectedDeliveryDate: "2026-12-01",
          totalAmount: 5000,
          totalAmountComplete: true,
        },
      ],
      suppliers: [
        { id: "s1", active: true },
        { id: "s2", active: false },
        { id: "s3", active: true },
      ],
      products: [
        { id: "p1", active: true, category: "Cement" },
        { id: "p2", active: true, category: "Steel" },
        { id: "p3", active: false, category: "cement" },
      ],
      purchases: [
        { id: "po1", status: "PENDING", totalAmount: 42000 },
        { id: "po2", status: "PARTIALLY_DELIVERED", totalAmount: 18500.5 },
        { id: "po3", status: "DELIVERED", totalAmount: 15000 },
        { id: "po4", status: "CANCELLED", totalAmount: 99999 },
      ],
    });

    assert.equal(metrics.totalQuotations, 3);
    assert.equal(metrics.pendingQuotations, 1);
    assert.equal(metrics.confirmedQuotations, 1);
    assert.equal(metrics.rejectedOrExpiredQuotations, 1);
    assert.equal(metrics.incompleteQuotations, 1);
    assert.equal(metrics.totalSuppliers, 3);
    assert.equal(metrics.activeSuppliers, 2);
    assert.equal(metrics.inactiveSuppliers, 1);
    assert.equal(metrics.totalProducts, 3);
    assert.equal(metrics.activeProducts, 2);
    assert.equal(metrics.inactiveProducts, 1);
    assert.equal(metrics.distinctProductCategories, 2);
    assert.equal(metrics.totalPurchases, 4);
    assert.equal(metrics.pendingDeliveries, 2);
    assert.equal(metrics.deliveredPurchases, 1);
    assert.equal(metrics.cancelledPurchases, 1);
    assert.equal(metrics.totalPurchaseValue, 75500.5);
  });

  it("returns null totalPurchaseValue when empty or when active purchases lack amounts", () => {
    const empty = dashboardMetrics.computeDashboardMetrics({
      quotations: [],
      suppliers: [],
      products: [],
      purchases: [],
    });
    assert.equal(empty.totalPurchaseValue, null);
    assert.equal(empty.totalQuotations, 0);

    const unknownSpend = dashboardMetrics.computeDashboardMetrics({
      quotations: [],
      suppliers: [],
      products: [],
      purchases: [
        { id: "po1", status: "CONFIRMED", totalAmount: null },
        { id: "po2", status: "CANCELLED", totalAmount: 5000 },
      ],
    });
    assert.equal(unknownSpend.totalPurchaseValue, null);
    assert.equal(unknownSpend.pendingDeliveries, 1);
  });

  it("computes monthly procurement analytics strictly from real quotation and purchase dates", () => {
    const analytics = dashboardMetrics.computeMonthlyAnalytics({
      quotations: [
        { id: "q1", quotationDate: "2026-10-12" },
        { id: "q2", quotationDate: "2026-12-01" },
        { id: "q3", quotationDate: "2026-12-03" },
      ],
      purchases: [
        { id: "po1", status: "DELIVERED", purchaseDate: "2026-10-20", totalAmount: 25000 },
        { id: "po2", status: "CONFIRMED", purchaseDate: "2026-12-02", totalAmount: 60000 },
        { id: "po3", status: "CANCELLED", purchaseDate: "2026-11-15", totalAmount: 90000 },
      ],
    });

    assert.equal(analytics.points.length, 2);
    assert.equal(analytics.points[0].monthKey, "2026-10");
    assert.equal(analytics.points[0].purchaseValue, 25000);
    assert.equal(analytics.points[0].quotationCount, 1);
    assert.equal(analytics.points[1].monthKey, "2026-12");
    assert.equal(analytics.points[1].purchaseValue, 60000);
    assert.equal(analytics.points[1].quotationCount, 2);
    assert.equal(analytics.totalPurchaseValue, 85000);
    assert.equal(analytics.totalQuotations, 3);

    const emptyAnalytics = dashboardMetrics.computeMonthlyAnalytics({
      quotations: [],
      purchases: [],
    });
    assert.equal(emptyAnalytics.points.length, 0);
  });

  it("computes Attention Required alerts for draft quotes, overdue deliveries, and incomplete quotes", () => {
    const attention = dashboardMetrics.computeAttentionRequired(
      {
        quotations: [
          {
            id: "q1",
            status: "DRAFT",
            supplierName: "Ramesh Traders",
            quotationNumber: null,
            quotationDate: "2026-12-01",
            expectedDeliveryDate: null,
            totalAmount: null,
            totalAmountComplete: false,
            createdAt: "2026-12-01T10:00:00Z",
          },
          {
            id: "q2",
            status: "CONFIRMED",
            supplierName: "Balaji Steel",
            quotationNumber: "QT-22",
            quotationDate: "2026-12-02",
            expectedDeliveryDate: "2026-12-06",
            totalAmount: 58000,
            totalAmountComplete: true,
            createdAt: "2026-12-02T10:00:00Z",
          },
        ],
        purchases: [
          {
            id: "po1",
            status: "PENDING",
            supplierName: "Ramesh Traders",
            purchaseDate: "2026-11-25",
            expectedDeliveryDate: "2026-11-30",
          },
          {
            id: "po2",
            status: "CONFIRMED",
            supplierName: "Balaji Steel",
            purchaseDate: "2026-12-02",
            expectedDeliveryDate: "2026-12-10",
          },
        ],
      },
      new Date(2026, 11, 3, 12, 0),
    );

    assert.equal(attention.draftQuotations.length, 1);
    assert.equal(attention.pendingDeliveries.length, 2);
    assert.equal(attention.overdueDeliveriesCount, 1);
    assert.equal(attention.pendingDeliveries[1].isOverdue, true);
    assert.equal(attention.incompleteQuotations.length, 1);
    assert.deepEqual(attention.incompleteQuotations[0].missingFields, [
      "Incomplete charges",
      "Quote #",
      "Delivery date",
    ]);
  });

  it("sorts recent quotations and purchases descending by date and formats greetings/dates", () => {
    const quotations = [
      { id: "q-old", quotationDate: "2026-11-10", createdAt: "2026-11-10T08:00:00Z" },
      { id: "q-new", quotationDate: "2026-12-01", createdAt: "2026-12-01T10:00:00Z" },
      { id: "q-mid", quotationDate: "2026-11-22", createdAt: "2026-11-22T09:00:00Z" },
    ];
    assert.deepEqual(
      dashboardMetrics.getRecentQuotations(quotations, 2).map((q) => q.id),
      ["q-new", "q-mid"],
    );

    const purchases = [
      { id: "po-1", purchaseDate: "2026-11-05" },
      { id: "po-2", purchaseDate: "2026-12-02" },
    ];
    assert.deepEqual(
      dashboardMetrics.getRecentPurchases(purchases, 5).map((p) => p.id),
      ["po-2", "po-1"],
    );

    assert.equal(
      dashboardMetrics.getGreeting("Dibya Kumar", new Date(2026, 11, 3, 9, 30)),
      "Good morning, Dibya Kumar",
    );
    assert.match(dashboardMetrics.formatShortDate("2026-12-01"), /01\s+Dec\s+2026/);
  });

  it("filters quotations by supplier, number, item name, and status and formats INR with Indian grouping", () => {
    const quotes = [
      {
        id: "q1",
        supplierName: "Ramesh Traders",
        quotationNumber: "RT-101",
        status: "DRAFT",
        quotationDate: "2026-12-01",
        createdAt: "2026-12-01T10:00:00Z",
        items: [{ productName: "UltraTech Cement" }],
      },
      {
        id: "q2",
        supplierName: "Balaji Steel",
        quotationNumber: "BS-202",
        status: "CONFIRMED",
        quotationDate: "2026-12-02",
        createdAt: "2026-12-02T10:00:00Z",
        items: [{ productName: "TMT Steel 12mm" }],
      },
    ];

    const byItem = dashboardMetrics.filterQuotations(quotes, { query: "cement", status: "ALL" });
    assert.equal(byItem.totalMatches, 1);
    assert.equal(byItem.matches[0].id, "q1");

    const byStatus = dashboardMetrics.filterQuotations(quotes, { query: "", status: "CONFIRMED" });
    assert.equal(byStatus.totalMatches, 1);
    assert.equal(byStatus.matches[0].id, "q2");

    assert.equal(formatters.formatInr(125000), "₹1,25,000.00");
    assert.equal(formatters.formatInrWhole(125000), "₹1,25,000");
  });

  it("unwraps root HealthStatusResponse and reports accurate Frontend, Backend, DB, and AI statuses", async () => {
    const okFrontendFetch = async () =>
      new Response(JSON.stringify({ status: "UP", service: "frontend" }), {
        status: 200,
        headers: { "content-type": "application/json" },
      });

    const allUp = await healthApi.fetchSystemHealth({
      fetchFrontend: okFrontendFetch,
      getBackendHealth: async () => ({
        status: "UP",
        service: "backend",
        timestamp: "2026-12-03T10:00:00Z",
        dependencies: {
          database: { status: "UP", detail: "PostgreSQL reachable" },
          aiService: { status: "UP", detail: "FastAPI ai-service reachable" },
        },
      }),
    });

    assert.equal(allUp.overallStatus, "UP");
    assert.equal(allUp.frontend.status, "UP");
    assert.equal(allUp.backend.status, "UP");
    assert.equal(allUp.database.status, "UP");
    assert.equal(allUp.aiService.status, "UP");

    const aiDownDegraded = await healthApi.fetchSystemHealth({
      fetchFrontend: okFrontendFetch,
      getBackendHealth: async () => {
        const err = new Error("503 Service Unavailable");
        err.isAxiosError = true;
        err.response = {
          status: 503,
          data: {
            status: "DEGRADED",
            service: "backend",
            timestamp: "2026-12-03T10:00:00Z",
            dependencies: {
              database: { status: "UP", detail: "PostgreSQL reachable" },
              aiService: { status: "DOWN", detail: "Connection refused" },
            },
          },
        };
        throw err;
      },
    });

    assert.equal(aiDownDegraded.overallStatus, "DEGRADED");
    assert.equal(aiDownDegraded.backend.status, "UP");
    assert.equal(aiDownDegraded.database.status, "UP");
    assert.equal(aiDownDegraded.aiService.status, "DOWN");

    const backendOffline = await healthApi.fetchSystemHealth({
      fetchFrontend: okFrontendFetch,
      getBackendHealth: async () => {
        throw new Error("Network Error");
      },
    });

    assert.equal(backendOffline.overallStatus, "DOWN");
    assert.equal(backendOffline.frontend.status, "UP");
    assert.equal(backendOffline.backend.status, "DOWN");
    assert.equal(backendOffline.database.status, "UNKNOWN");
    assert.equal(backendOffline.aiService.status, "UNKNOWN");
  });
});
