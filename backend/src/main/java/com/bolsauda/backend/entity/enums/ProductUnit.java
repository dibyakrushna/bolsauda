package com.bolsauda.backend.entity.enums;

/**
 * Units of measurement for products quoted in BolSauda.
 * Stored as a string column so schema migrations are not required when new units
 * are added, and so the value is human-readable in the database.
 */
public enum ProductUnit {
    BAG,
    KG,
    GRAM,
    TON,
    QUINTAL,
    PIECE,
    BOX,
    PACKET,
    LITRE,
    METER,
    CUBIC_FEET,
    LOAD
}
