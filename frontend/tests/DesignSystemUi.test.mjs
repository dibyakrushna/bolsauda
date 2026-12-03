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
let PageHeader;
let EmptyState;
let SuccessBanner;
let StatusBadge;

describe("Shared BolSauda design system UI components", () => {
  before(async () => {
    server = await createServer({
      root: frontendDir,
      server: { middlewareMode: true },
      appType: "custom",
      optimizeDeps: { noDiscovery: true },
    });
    ({ PageHeader } = await server.ssrLoadModule("/src/components/ui/PageHeader.tsx"));
    ({ EmptyState } = await server.ssrLoadModule("/src/components/ui/EmptyState.tsx"));
    ({ SuccessBanner } = await server.ssrLoadModule("/src/components/ui/SuccessBanner.tsx"));
    ({ StatusBadge } = await server.ssrLoadModule("/src/components/StatusBadge.tsx"));
  });

  after(async () => {
    await server?.close();
  });

  it("renders PageHeader with eyebrow, title, subtitle, and action slot", () => {
    const html = ReactDOMServer.renderToStaticMarkup(
      React.createElement(PageHeader, {
        eyebrow: "Voice Studio",
        title: "Suppliers",
        subtitle: "Manage dealer contacts",
        actions: React.createElement("button", { type: "button" }, "+ Add Supplier"),
      }),
    );

    assert.match(html, /class="page-header-row"/);
    assert.match(html, /class="eyebrow"[^>]*>Voice Studio</);
    assert.match(html, /class="page-heading"[^>]*>Suppliers</);
    assert.match(html, /class="page-subheading"[^>]*>Manage dealer contacts</);
    assert.match(html, /\+ Add Supplier/);
  });

  it("renders EmptyState with title, description, and action link", () => {
    const html = ReactDOMServer.renderToStaticMarkup(
      React.createElement(EmptyState, {
        title: "No products yet",
        description: "Add your first product.",
        action: React.createElement("a", { href: "/businesses", className: "btn btn-primary" }, "Go to Businesses"),
      }),
    );
    assert.match(html, /class="card empty-state"/);
    assert.match(html, /No products yet/);
    assert.match(html, /Add your first product\./);
    assert.match(html, /Go to Businesses/);
  });

  it("renders SuccessBanner only when message is non-null and applies semantic StatusBadge classes", () => {
    const hiddenHtml = ReactDOMServer.renderToStaticMarkup(
      React.createElement(SuccessBanner, { message: null, onDismiss: () => {} }),
    );
    assert.equal(hiddenHtml, "");

    const visibleHtml = ReactDOMServer.renderToStaticMarkup(
      React.createElement(SuccessBanner, { message: "Saved!", onDismiss: () => {} }),
    );
    assert.match(visibleHtml, /class="success-banner"/);
    assert.match(visibleHtml, /Saved!/);

    const activeBadge = ReactDOMServer.renderToStaticMarkup(
      React.createElement(StatusBadge, { status: "CONFIRMED" }),
    );
    assert.match(activeBadge, /badge-success/);
    assert.match(activeBadge, /CONFIRMED/);

    const draftBadge = ReactDOMServer.renderToStaticMarkup(
      React.createElement(StatusBadge, { status: "DRAFT" }),
    );
    assert.match(draftBadge, /badge-warning/);

    const cancelledBadge = ReactDOMServer.renderToStaticMarkup(
      React.createElement(StatusBadge, { status: "CANCELLED" }),
    );
    assert.match(cancelledBadge, /badge-danger/);
  });
});
