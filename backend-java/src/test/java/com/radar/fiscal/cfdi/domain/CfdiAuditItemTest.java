package com.radar.fiscal.cfdi.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CfdiAuditItemTest {
    @Test
    void flagsPpdWithoutPaymentComplementWithoutDeclaringItOverdue() {
        CfdiAuditItem item = new CfdiAuditItem(UUID.randomUUID(), UUID.randomUUID(), "AAA010101AAA",
            "XAXX010101000", new BigDecimal("100.00"), "PPD", false);

        assertTrue(item.isPaymentComplementMissing());
        assertFalse(item.isHasPaymentComplement());
    }

    @Test
    void doesNotFlagPueAsMissingPaymentComplement() {
        CfdiAuditItem item = new CfdiAuditItem(UUID.randomUUID(), UUID.randomUUID(), "AAA010101AAA",
            "XAXX010101000", new BigDecimal("100.00"), "PUE", false);

        assertFalse(item.isPaymentComplementMissing());
    }

    @Test
    void leavesPpdComplementFindingUndeterminedWhenPresenceIsUnknown() {
        CfdiAuditItem item = new CfdiAuditItem(UUID.randomUUID(), UUID.randomUUID(), "AAA010101AAA",
            "XAXX010101000", new BigDecimal("100.00"), "PPD", null);

        assertNull(item.isHasPaymentComplement());
        assertNull(item.isPaymentComplementMissing());
    }
}