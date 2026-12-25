package com.clinicpro.domain;

/**
 * Condition of a single tooth on the dental chart (Phase 2, Item D1,
 * spec §2 Dental module). Bilingual labels live in the UI i18n maps
 * (condHealthy, condCaries, ...); this enum is the stored value only.
 */
public enum ToothCondition {
    HEALTHY,
    CARIES,
    FILLED,
    CROWN,
    ROOT_CANAL,
    IMPLANT,
    BRIDGE,
    MISSING,
    EXTRACTED,
    FRACTURE,
    OTHER
}
