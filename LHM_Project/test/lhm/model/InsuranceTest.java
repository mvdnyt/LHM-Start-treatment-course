package lhm.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import lhm.app.SeedData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** InsurancePolicy and Insurer. */
class InsuranceTest {

    private SeedData seed;

    @BeforeEach
    void setUp() {
        seed = SeedData.create();
    }

    @Test
    @DisplayName("A policy is valid up to and including its expiry date")
    void validityBoundary() {
        assertTrue(seed.pol1001.isValidOn(LocalDate.of(2099, 12, 31)));
        assertFalse(seed.pol1001.isValidOn(LocalDate.of(2100, 1, 1)));
        assertTrue(seed.pol1001.isValid());
        assertFalse(seed.pol2002.isValid());
    }

    @ParameterizedTest(name = "{0} item with cost {1} gives surcharge {2}")
    @CsvSource({"operations,1500.0,150.0", "medicine,9.0,0.45", "consultation,180.0,0.0", "report,25.0,0.0"})
    @DisplayName("Surcharge = item cost x the rate of the item's category (BR5)")
    void surchargeByCategory(String kind, double cost, double expected) {
        TreatmentItem item;
        switch (kind) {
            case "operations": item = SeedData.kneeArthroscopy(); break;
            case "medicine": item = SeedData.ibuprofen(); break;
            case "consultation": item = SeedData.orthopaedicConsultation(); break;
            default: item = SeedData.dischargeReport(); break;
        }
        assertEquals(cost, item.calculateCost(), 0.0001);
        assertEquals(expected, seed.pol1001.calculateSurcharge(item), 0.0001);
    }

    @Test
    @DisplayName("A surcharge rate outside 0 to 1 is rejected")
    void rateOutOfRange() {
        assertThrows(IllegalArgumentException.class, () -> seed.pol1001.setSurchargeRate("Medicine", 1.5));
        assertThrows(IllegalArgumentException.class, () -> seed.pol1001.setSurchargeRate("Medicine", -0.1));
    }

    @Test
    @DisplayName("calculateSurcharge(null) is rejected")
    void surchargeNull() {
        assertThrows(IllegalArgumentException.class, () -> seed.pol1001.calculateSurcharge(null));
    }

    @Test
    @DisplayName("verifyPolicy: issued and valid is true; expired or unknown is false")
    void verifyPolicy() {
        assertAll(
                () -> assertTrue(seed.insurer.verifyPolicy("POL-1001")),
                () -> assertFalse(seed.insurer.verifyPolicy("POL-2002")),
                () -> assertFalse(seed.insurer.verifyPolicy("POL-9999")));
    }

    @Test
    @DisplayName("A policy number can be issued once only")
    void duplicatePolicy() {
        assertThrows(IllegalArgumentException.class,
                () -> seed.insurer.issuePolicy("POL-1001", 1.0, LocalDate.of(2099, 1, 1)));
    }

    @Test
    @DisplayName("processClaim approves a valid policy when the amount is within the limit")
    void claimApproved() {
        Payment p = new Payment("P1", 9999.0, Payment.PAYER_INSURER, new InsurerSettlement(seed.insurer));
        p.setPolicy(seed.pol1001);
        assertTrue(seed.insurer.processClaim(p));
    }

    @Test
    @DisplayName("processClaim rejects an amount above the coverage limit")
    void claimOverLimit() {
        Payment p = new Payment("P1", 500.01, Payment.PAYER_INSURER, new InsurerSettlement(seed.insurer));
        p.setPolicy(seed.pol3003);
        assertFalse(seed.insurer.processClaim(p));
    }

    @Test
    @DisplayName("processClaim rejects an expired policy, a missing policy and another insurer's policy")
    void claimRejectedCases() {
        Payment expired = new Payment("P1", 10.0, Payment.PAYER_INSURER, new InsurerSettlement(seed.insurer));
        expired.setPolicy(seed.pol2002);
        Payment none = new Payment("P2", 10.0, Payment.PAYER_INSURER, new InsurerSettlement(seed.insurer));
        Insurer other = new Insurer("INS-2", "OtherCover");
        Payment foreign = new Payment("P3", 10.0, Payment.PAYER_INSURER, new InsurerSettlement(seed.insurer));
        foreign.setPolicy(other.issuePolicy("X-1", 1000.0, LocalDate.of(2099, 1, 1)));
        assertAll(
                () -> assertFalse(seed.insurer.processClaim(expired)),
                () -> assertFalse(seed.insurer.processClaim(none)),
                () -> assertFalse(seed.insurer.processClaim(foreign)),
                () -> assertFalse(seed.insurer.processClaim(null)));
    }
}
