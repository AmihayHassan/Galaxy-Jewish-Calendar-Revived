package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TierTest {
    @Test public void boundariesWithoutHistory() {
        assertEquals(Tier.A, Tier.of(65f, -1));
        assertEquals(Tier.B, Tier.of(64.9f, -1));
        assertEquals(Tier.B, Tier.of(56f, -1));
        assertEquals(Tier.C, Tier.of(55.9f, -1));
        assertEquals(Tier.C, Tier.of(48f, -1));
        assertEquals(Tier.D, Tier.of(47.9f, -1));
    }

    @Test public void largeTextCountsAsASmallCellSoNamesBecomeDots() {
        assertEquals(Tier.A, Tier.forFont(Tier.A, 1.15f)); // still fits
        assertEquals(Tier.C, Tier.forFont(Tier.A, 1.3f));
        assertEquals(Tier.C, Tier.forFont(Tier.B, 2f));
        assertEquals(Tier.D, Tier.forFont(Tier.D, 2f)); // never bigger than it was
        assertEquals(Tier.B, Tier.forFont(Tier.B, 1f));
    }

    @Test public void hysteresisKeepsThePreviousTierNearAnEdge() {
        assertEquals(Tier.A, Tier.of(63.5f, Tier.A)); // was A, 1.5 dp under the edge: stay
        assertEquals(Tier.B, Tier.of(62.9f, Tier.A)); // more than 2 dp under: change
        assertEquals(Tier.B, Tier.of(66.5f, Tier.B)); // was B, 1.5 dp over the edge: stay
        assertEquals(Tier.A, Tier.of(67.1f, Tier.B));
    }

    @Test public void thePhoneUsesTierAOrB() {
        // tall phone: about 880 dp area -> (880 - 453) / 6 = 71 dp per cell
        assertEquals(Tier.A, Tier.of(Tier.cellHeightDp(880f), -1));
    }
}
