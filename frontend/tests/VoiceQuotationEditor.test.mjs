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

const SUPPLIERS = [
  { id: "sup-1", supplierName: "Shree Ganesh Traders", active: true },
  { id: "sup-2", supplierName: "Rama Hardware", active: true },
  { id: "sup-3", supplierName: "Rama Hardware", active: true },
];

const PRODUCTS = [
  { id: "prod-1", productName: "OPC 53 Cement", unit: "BAG", active: true },
  { id: "prod-2", productName: "TMT Bar 12mm", unit: "KG", active: true },
];

describe("Voice quotation draft editing and validation", () => {
  before(async () => {
    server = await createServer({
      root: frontendDir,
      server: { middlewareMode: true },
      appType: "custom",
      optimizeDeps: { noDiscovery: true },
    });
    draftUtils = await server.ssrLoadModule("/src/utils/voiceQuotationDraft.ts");
  });

  after(async () => {
    await server?.close();
  });

  it("pre-selects only unique exact matches and keeps ambiguous or missing selections blank", () => {
    const extraction = {
      supplierName: "  shree ganesh   traders ",
      quotationNumber: "Q-77",
      quotationDate: "2026-12-01",
      expectedDeliveryDate: null,
      transportCharge: null,
      otherCharges: 0,
      discountAmount: null,
      notes: null,
      items: [
        { productName: "OPC 53 Cement", quantity: 50, unit: "BAG", unitPrice: 395 },
        { productName: "Unknown Sand", quantity: 2, unit: "LOAD", unitPrice: 4500 },
      ],
      warnings: [],
    };

    const draft = draftUtils.buildDraftFromExtraction(extraction, SUPPLIERS, PRODUCTS);

    assert.equal(draft.supplierId, "sup-1");
    assert.equal(draft.quotationNumber, "Q-77");
    assert.equal(draft.quotationDate, "2026-12-01");
    assert.equal(draft.expectedDeliveryDate, "");
    assert.equal(draft.transportCharge, "");
    assert.equal(draft.otherCharges, "0");
    assert.equal(draft.discountAmount, "");
    assert.equal(draft.items.length, 2);
    assert.equal(draft.items[0].productId, "prod-1");
    assert.equal(draft.items[1].productId, "");
    assert.equal(draft.items[1].extractedProductName, "Unknown Sand");

    // Ambiguous duplicate name should NOT auto-pick
    assert.equal(
      draftUtils.findExactUniqueMatchId(
        "Rama Hardware",
        SUPPLIERS,
        (s) => s.id,
        (s) => s.supplierName,
      ),
      "",
    );
  });

  it("preserves null for unknown charges and validates multi-item edits", () => {
    const draft = {
      extractedSupplierName: "Shree Ganesh Traders",
      supplierId: "sup-1",
      quotationNumber: "Q-88",
      quotationDate: "2026-12-01",
      expectedDeliveryDate: "2026-12-04",
      transportCharge: "",
      otherCharges: "",
      discountAmount: "25.50",
      notes: "Delivered to site",
      items: [
        {
          extractedProductName: "Cement",
          productId: "prod-1",
          quantity: "50",
          unit: "BAG",
          unitPrice: "395.00",
          notes: "",
        },
        {
          extractedProductName: "Steel",
          productId: "prod-2",
          quantity: "100.5",
          unit: "KG",
          unitPrice: "65.25",
          notes: "12mm rod",
        },
      ],
    };

    const result = draftUtils.validateVoiceQuotationDraft("biz-1", draft);
    assert.equal(result.valid, true);
    assert.equal(result.payload.businessId, "biz-1");
    assert.equal(result.payload.supplierId, "sup-1");
    assert.equal(result.payload.transportCharge, null);
    assert.equal(result.payload.otherCharges, null);
    assert.equal(result.payload.discountAmount, 25.5);
    assert.equal(result.payload.items.length, 2);
    assert.equal(result.payload.items[1].quantity, 100.5);
  });

  it("validates required fields, dates, duplicate products, quantities, and prices", () => {
    const baseDraft = {
      extractedSupplierName: null,
      supplierId: "sup-1",
      quotationNumber: "",
      quotationDate: "2026-12-05",
      expectedDeliveryDate: "2026-12-01",
      transportCharge: "",
      otherCharges: "",
      discountAmount: "",
      notes: "",
      items: [
        {
          extractedProductName: null,
          productId: "prod-1",
          quantity: "10",
          unit: "BAG",
          unitPrice: "400",
          notes: "",
        },
      ],
    };

    assert.equal(draftUtils.validateVoiceQuotationDraft(undefined, baseDraft).valid, false);
    assert.equal(
      draftUtils.validateVoiceQuotationDraft("biz-1", { ...baseDraft, supplierId: "" }).valid,
      false,
    );

    const blankDateResult = draftUtils.validateVoiceQuotationDraft("biz-1", {
      ...baseDraft,
      quotationDate: "",
      expectedDeliveryDate: "",
    });
    assert.equal(blankDateResult.valid, true);
    assert.equal(blankDateResult.payload.quotationDate, draftUtils.getTodayIsoDate());

    assert.match(
      draftUtils.validateVoiceQuotationDraft("biz-1", baseDraft).error,
      /cannot be before quotation date/i,
    );
    assert.equal(
      draftUtils.validateVoiceQuotationDraft("biz-1", {
        ...baseDraft,
        expectedDeliveryDate: "",
        items: [],
      }).valid,
      false,
    );
    assert.match(
      draftUtils.validateVoiceQuotationDraft("biz-1", {
        ...baseDraft,
        expectedDeliveryDate: "",
        items: [baseDraft.items[0], { ...baseDraft.items[0] }],
      }).error,
      /Duplicate products/i,
    );
    assert.equal(
      draftUtils.validateVoiceQuotationDraft("biz-1", {
        ...baseDraft,
        expectedDeliveryDate: "",
        items: [{ ...baseDraft.items[0], quantity: "0" }],
      }).valid,
      false,
    );
    assert.equal(
      draftUtils.validateVoiceQuotationDraft("biz-1", {
        ...baseDraft,
        expectedDeliveryDate: "",
        transportCharge: "-10",
      }).valid,
      false,
    );
    assert.equal(
      draftUtils.validateVoiceQuotationDraft("biz-1", {
        ...baseDraft,
        expectedDeliveryDate: "",
        loadingUnloadingCharge: "-5",
      }).valid,
      false,
    );
    assert.equal(
      draftUtils.validateVoiceQuotationDraft("biz-1", {
        ...baseDraft,
        expectedDeliveryDate: "",
        taxAmount: "-1",
      }).valid,
      false,
    );
  });

  it("supports extended preview fields and maps loading/unloading charges cleanly", () => {
    const emptyDraft = draftUtils.createEmptyDraft();
    assert.equal(emptyDraft.supplierName, "");
    assert.equal(emptyDraft.proprietorName, "");
    assert.equal(emptyDraft.enterpriseName, "");
    assert.equal(emptyDraft.loadingUnloadingCharge, "");
    assert.equal(emptyDraft.taxAmount, "");
    assert.equal(emptyDraft.paymentTerms, "");
    assert.equal(emptyDraft.items.length, 1);
    assert.equal(emptyDraft.items[0].brand, "");
    assert.equal(emptyDraft.items[0].qualitySpecification, "");

    const payloadResult = draftUtils.validateVoiceQuotationDraft("biz-1", {
      ...emptyDraft,
      supplierId: "sup-1",
      quotationDate: "2026-12-01",
      loadingUnloadingCharge: "350",
      items: [
        {
          ...emptyDraft.items[0],
          productId: "prod-1",
          productName: "OPC 53 Cement",
          brand: "UltraTech",
          qualitySpecification: "Grade 53",
          quantity: "25",
          unit: "BAG",
          unitPrice: "410",
        },
      ],
    });
    assert.equal(payloadResult.valid, true);
    assert.equal(payloadResult.payload.otherCharges, 350);

    const combinedCharges = draftUtils.validateVoiceQuotationDraft("biz-1", {
      ...emptyDraft,
      supplierId: "sup-1",
      otherCharges: "500",
      loadingUnloadingCharge: "250",
      items: [
        {
          ...emptyDraft.items[0],
          productId: "prod-1",
          quantity: "10",
          unit: "BAG",
          unitPrice: "380",
        },
      ],
    });
    assert.equal(combinedCharges.valid, true);
    assert.equal(combinedCharges.payload.otherCharges, 750);
  });

  it("matches catalog items with embedded grade specs, prevents duplicates, and preserves edits across business switch", () => {
    const hardwareProducts = [
      { id: "p-cem", productName: "UltraTech Cement", unit: "BAG", sku: "CEM-53", active: true },
      { id: "p-steel", productName: "TMT Steel 12mm", unit: "TON", sku: "TMT-12", active: true },
      { id: "p-sand", productName: "River Sand", unit: "CUBIC_FEET", sku: null, active: true },
    ];
    const suppliers = [
      { id: "s-1", supplierName: "Ramesh Traders", phoneNumber: "9876543210", active: true },
      { id: "s-dup-1", supplierName: "Rama Hardware", phoneNumber: "9999900001", active: true },
      { id: "s-dup-2", supplierName: "Rama Hardware", phoneNumber: "9999900002", active: true },
    ];

    const matchedDraft = draftUtils.buildDraftFromExtraction(
      {
        supplierName: "Ramesh Traders",
        quotationNumber: null,
        quotationDate: null,
        expectedDeliveryDate: "2026-12-05",
        transportCharge: 2500,
        otherCharges: null,
        discountAmount: null,
        notes: null,
        items: [
          { productName: "Cement UltraTech (OPC 53 grade)", quantity: 100, unit: "BAG", unitPrice: 380 },
          { productName: "TMT steel 12 mm (Fe 500D quality)", quantity: 2, unit: "TON", unitPrice: 58000 },
          { productName: "Sand (river sand first quality)", quantity: 500, unit: "CUBIC_FEET", unitPrice: 55 },
        ],
        warnings: [],
      },
      suppliers,
      hardwareProducts,
    );

    assert.equal(matchedDraft.supplierId, "s-1");
    assert.equal(matchedDraft.items[0].productId, "p-cem");
    assert.equal(matchedDraft.items[1].productId, "p-steel");
    assert.equal(matchedDraft.items[2].productId, "p-sand");
    assert.equal(
      draftUtils.findBestUniqueMatchId("Rama Hardware", suppliers, (s) => s.id, (s) => s.supplierName),
      "",
    );

    // Duplicate prevention checks
    assert.equal(draftUtils.findDuplicateSupplier("  ramesh   traders ", "0000000000", suppliers)?.id, "s-1");
    assert.equal(draftUtils.findDuplicateSupplier("Other Name", "+91 98765-43210", suppliers)?.id, "s-1");
    assert.equal(draftUtils.findDuplicateProduct("ultratech cement", "", hardwareProducts)?.id, "p-cem");
    assert.equal(draftUtils.findDuplicateProduct("Any Name", "cem-53", hardwareProducts)?.id, "p-cem");

    // Switching business preserves edited prices while re-matching IDs
    matchedDraft.items[0].unitPrice = "392";
    const rematched = draftUtils.rematchDraftToCatalog(matchedDraft, [], [hardwareProducts[0]]);
    assert.equal(rematched.supplierId, "");
    assert.equal(rematched.items[0].productId, "p-cem");
    assert.equal(rematched.items[0].unitPrice, "392");
    assert.equal(rematched.items[1].productId, "");
  });

  it("validates approval workflow without inventing phone numbers or confusing enterprise names", () => {
    const draft = draftUtils.createEmptyDraft("BAG");
    draft.supplierName = "Ramesh Traders";
    draft.enterpriseName = "Ramesh Building Materials";
    draft.proprietorName = "Ramesh Kumar";
    draft.items[0].productName = "UltraTech Cement";
    draft.items[0].qualitySpecification = "OPC 53 Grade";
    draft.items[0].quantity = "100";
    draft.items[0].unitPrice = "380";

    // Missing phone number when creating new supplier must fail validation
    const missingPhone = draftUtils.validateApprovalDraft("biz-1", draft, null);
    assert.equal(missingPhone.valid, false);
    assert.match(missingPhone.error, /phone number/i);

    // Buyer business name matching supplier enterprise name must be blocked
    draft.buyerBusinessMode = "create";
    draft.buyerBusinessName = "Ramesh Building Materials";
    draft.buyerBusinessType = "Hardware";
    draft.buyerBusinessConfirmedCreate = true;
    draft.supplierPhone = "9876543210";
    const enterpriseConfused = draftUtils.validateApprovalDraft(undefined, draft, null);
    assert.equal(enterpriseConfused.valid, false);
    assert.match(enterpriseConfused.error, /enterprise name/i);

    // Possible duplicate check result blocks approval until resolved or overridden
    draft.buyerBusinessMode = "existing";
    const dupCheckResult = {
      businessCheck: { status: "EXISTING", matchedId: "biz-1", matchedName: "Sai Hardware", reason: "OK", missingFields: [], candidates: [] },
      supplierCheck: { status: "POSSIBLE_DUPLICATE", matchedId: null, matchedName: null, reason: "Dup", missingFields: [], candidates: [{ id: "s-1", name: "Ramesh Traders", score: 0.9 }] },
      items: [{ index: 0, productCheck: { status: "NEW", matchedId: null, matchedName: "UltraTech Cement", reason: "New", missingFields: [], candidates: [] } }],
      canApproveAndCreate: false,
      warnings: [],
    };
    assert.equal(draftUtils.validateApprovalDraft("biz-1", draft, dupCheckResult).valid, false);

    // Valid new supplier + new product preserves qualitySpecification and null unknown charges
    dupCheckResult.supplierCheck.status = "NEW";
    const ok = draftUtils.validateApprovalDraft("biz-1", draft, dupCheckResult);
    assert.equal(ok.valid, true);
    assert.equal(ok.request.approved, true);
    assert.equal(ok.request.supplier.action, "CREATE");
    assert.equal(ok.request.items[0].action, "CREATE");
    assert.equal(ok.request.items[0].qualitySpecification, "OPC 53 Grade");
    assert.equal(ok.request.transportCharge, null);
    assert.equal(ok.request.otherCharges, null);
    assert.equal(ok.request.discountAmount, null);
  });

  it("maps full Hinglish extraction with separate supplier/proprietor/enterprise, phone, brands, specs, GST%, loading/unloading, and validity", () => {
    const draft = draftUtils.buildDraftFromExtraction(
      {
        supplierName: "Ramesh Traders",
        proprietorName: "Ramesh Kumar",
        enterpriseName: "Ramesh Building Material",
        supplierPhone: "9876543210",
        quotationNumber: "RT-2026105",
        quotationDate: "2026-12-01",
        expectedDeliveryDate: "2026-12-05",
        transportCharge: 2500,
        loadingCharge: 500,
        unloadingCharge: 300,
        otherCharges: null,
        discountAmount: 1000,
        gstPercent: "0.18",
        taxAmount: null,
        paymentTerms: "Full payment after delivery",
        validityDays: 7,
        validityText: "7 days",
        notes: null,
        items: [
          {
            productName: "UltraTech Cement",
            category: "Cement",
            brand: "UltraTech",
            qualitySpecification: "OPC 53 Grade",
            quantity: 100,
            unit: "BAG",
            unitPrice: 380,
          },
          {
            productName: "TMT Steel 12mm",
            category: "Steel",
            brand: "Tata Tiscon",
            qualitySpecification: "Fe 500D",
            quantity: 2,
            unit: "TON",
            unitPrice: 58000,
          },
          {
            productName: "River Sand",
            category: "Sand",
            brand: null,
            qualitySpecification: "First Quality",
            quantity: 500,
            unit: "CUBIC_FEET",
            unitPrice: 55,
          },
        ],
        warnings: [],
      },
      [],
      [],
    );

    assert.equal(draft.supplierName, "Ramesh Traders");
    assert.equal(draft.proprietorName, "Ramesh Kumar");
    assert.equal(draft.enterpriseName, "Ramesh Building Material");
    assert.equal(draft.supplierPhone, "9876543210");
    assert.equal(draft.quotationNumber, "RT-2026105");
    assert.equal(draft.quotationDate, "2026-12-01");
    assert.equal(draft.expectedDeliveryDate, "2026-12-05");
    assert.equal(draft.transportCharge, "2500");
    assert.equal(draft.loadingCharge, "500");
    assert.equal(draft.unloadingCharge, "300");
    assert.equal(draft.otherCharges, "");
    assert.equal(draft.discountAmount, "1000");
    assert.equal(draft.gstPercent, "18");
    assert.equal(draft.taxAmount, "");
    assert.equal(draft.paymentTerms, "Full payment after delivery");
    assert.equal(draft.validityText, "7 days");

    assert.equal(draft.items[0].productName, "UltraTech Cement");
    assert.equal(draft.items[0].category, "Cement");
    assert.equal(draft.items[0].brand, "UltraTech");
    assert.equal(draft.items[0].qualitySpecification, "OPC 53 Grade");
    assert.equal(draft.items[1].brand, "Tata Tiscon");
    assert.equal(draft.items[1].qualitySpecification, "Fe 500D");
    assert.equal(draft.items[2].brand, "");
    assert.equal(draft.items[2].qualitySpecification, "First Quality");

    // Reject invalid >100 GST% like 1800
    assert.equal(
      draftUtils.validateApprovalDraft("biz-1", { ...draft, gstPercent: "1800" }, null).valid,
      false,
    );

    const validated = draftUtils.validateApprovalDraft("biz-1", draft, null);
    assert.equal(validated.valid, true);
    assert.equal(validated.request.loadingCharge, "500");
    assert.equal(validated.request.unloadingCharge, "300");
    assert.equal(validated.request.gstPercent, "18");
    assert.equal(validated.request.validityText, "7 days");
  });
});
