import type { AiVoiceQuotationExtractionResponse } from "../../types/ai";
import { PRODUCT_UNIT_LABELS } from "../../types/product";
import { formatInr } from "../../utils/formatters";

interface VoiceExtractionResultProps {
  result: AiVoiceQuotationExtractionResponse;
}

const NOT_PROVIDED = "Not provided";

function formatProvidedText(value: string | number | null | undefined): string {
  if (value === null || value === undefined || value === "") {
    return NOT_PROVIDED;
  }
  return String(value);
}

function collectWarnings(result: AiVoiceQuotationExtractionResponse): string[] {
  const seen = new Set<string>();
  const combined: string[] = [];
  for (const warning of [...(result.warnings ?? []), ...(result.quotation.warnings ?? [])]) {
    const trimmed = warning.trim();
    if (trimmed && !seen.has(trimmed)) {
      seen.add(trimmed);
      combined.push(trimmed);
    }
  }
  return combined;
}

export function VoiceExtractionResult({ result }: VoiceExtractionResultProps) {
  const { transcription, quotation } = result;
  const warnings = collectWarnings(result);
  const items = quotation.items ?? [];

  return (
    <section className="card section-gap" aria-label="Extracted quotation preview">
      <div className="card-header">
        <div>
          <p className="eyebrow">Extracted Quotation</p>
          <h3 style={{ marginTop: "0.25rem" }}>Transcription &amp; Quotation Details</h3>
        </div>
        {transcription.detectedLanguage && (
          <span className="badge badge-loading">
            Detected Language: {transcription.detectedLanguage}
          </span>
        )}
      </div>

      <div className="voice-transcript-box">
        <strong>Transcribed Text</strong>
        <p>{formatProvidedText(transcription.text)}</p>
      </div>

      {warnings.length > 0 && (
        <div className="voice-warnings-box" role="status" aria-label="Extraction warnings">
          <strong>Extraction Warnings</strong>
          <ul>
            {warnings.map((warning, index) => (
              <li key={index}>{warning}</li>
            ))}
          </ul>
        </div>
      )}

      <dl className="details-grid" style={{ marginTop: "1rem" }}>
        <div>
          <dt>Supplier Name</dt>
          <dd>{formatProvidedText(quotation.supplierName)}</dd>
        </div>
        <div>
          <dt>Quotation Number</dt>
          <dd>{formatProvidedText(quotation.quotationNumber)}</dd>
        </div>
        <div>
          <dt>Quotation Date</dt>
          <dd>{formatProvidedText(quotation.quotationDate)}</dd>
        </div>
        <div>
          <dt>Expected Delivery Date</dt>
          <dd>{formatProvidedText(quotation.expectedDeliveryDate)}</dd>
        </div>
        <div>
          <dt>Transport Charge</dt>
          <dd>{formatInr(quotation.transportCharge, NOT_PROVIDED)}</dd>
        </div>
        <div>
          <dt>Other Charges</dt>
          <dd>{formatInr(quotation.otherCharges, NOT_PROVIDED)}</dd>
        </div>
        <div>
          <dt>Discount</dt>
          <dd>{formatInr(quotation.discountAmount, NOT_PROVIDED)}</dd>
        </div>
        <div>
          <dt>Notes</dt>
          <dd>{formatProvidedText(quotation.notes)}</dd>
        </div>
      </dl>

      <div style={{ marginTop: "1.25rem" }}>
        <h4 style={{ margin: "0 0 0.6rem" }}>Quotation Items ({items.length})</h4>
        {items.length === 0 ? (
          <p className="page-subheading">{NOT_PROVIDED}</p>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Product</th>
                  <th>Quantity</th>
                  <th>Unit</th>
                  <th>Unit Price</th>
                </tr>
              </thead>
              <tbody>
                {items.map((item, index) => (
                  <tr key={index}>
                    <td>{formatProvidedText(item.productName)}</td>
                    <td>{formatProvidedText(item.quantity)}</td>
                    <td>
                      {item.unit
                        ? `${PRODUCT_UNIT_LABELS[item.unit] ?? item.unit} (${item.unit})`
                        : NOT_PROVIDED}
                    </td>
                    <td>{formatInr(item.unitPrice, NOT_PROVIDED)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <p className="hint" style={{ marginBottom: 0 }}>
        Preview only — this quotation has not been saved yet.
      </p>
    </section>
  );
}
