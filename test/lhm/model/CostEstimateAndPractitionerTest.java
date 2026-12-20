package lhm.model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import lhm.app.SeedData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** CostEstimate and the Practitioner who creates it, plus the polymorphic getRole(). */
class CostEstimateAndPractitionerTest {

    private SeedData seed;

    @BeforeEach
    void setUp() {
        seed = SeedData.create();
    }

    @Test
    @DisplayName("calculateTotal() adds item total, fee and surcharge")
    void calculateTotal() {
        CostEstimate e = new CostEstimate("E1", 100.0, 20.0, 5.0);
        assertEquals(125.0, e.calculateTotal(), 0.0001);
        assertEquals(125.0, e.getTotalAmount(), 0.0001);
    }

    @Test
    @DisplayName("The total stays 0 until calculateTotal() is called")
    void totalIsZeroBeforeCalculation() {
        assertEquals(0.0, new CostEstimate("E1", 100.0, 20.0, 5.0).getTotalAmount(), 0.0001);
    }

    @Test
    @DisplayName("An estimate can be agreed once only")
    void markAgreedOnce() {
        CostEstimate e = new CostEstimate("E1", 1, 0, 0);
        assertFalse(e.isAgreed());
        e.markAgreed();
        assertTrue(e.isAgreed());
        assertThrows(IllegalStateException.class, e::markAgreed);
    }

    @Test
    @DisplayName("Practitioner.estimateCost(items) sums costs and provider charges, with no surcharge")
    void estimateWithoutPolicy() {
        List<TreatmentItem> items = Arrays.asList(SeedData.kneeArthroscopy(), SeedData.orthopaedicConsultation());
        CostEstimate e = seed.drHale.estimateCost(items);
        assertAll(
                () -> assertEquals(1680.0, e.getItemTotal(), 0.0001),
                () -> assertEquals(100.0, e.getFee(), 0.0001),
                () -> assertEquals(0.0, e.getSurcharge(), 0.0001),
                () -> assertEquals(1780.0, e.getTotalAmount(), 0.0001),
                () -> assertFalse(e.isAgreed()));
    }

    @Test
    @DisplayName("A valid policy adds a surcharge by category (BR5): 10% operations, 5% medicine")
    void estimateWithPolicy() {
        List<TreatmentItem> items = Arrays.asList(SeedData.kneeArthroscopy(), SeedData.ibuprofen());
        CostEstimate e = seed.drHale.estimateCost(items, seed.pol1001);
        assertEquals(150.45, e.getSurcharge(), 0.0001);
        assertEquals(1509.0 + 100.0 + 150.45, e.getTotalAmount(), 0.0001);
    }

    @Test
    @DisplayName("estimateCost rejects a null list of items")
    void estimateNullItems() {
        assertThrows(IllegalArgumentException.class, () -> seed.drHale.estimateCost(null));
    }

    @Test
    @DisplayName("Polymorphism: Surgeon and Consultant override getRole()")
    void getRoleIsPolymorphic() {
        List<Practitioner> people = Arrays.asList(seed.drHale, seed.drKhan);
        assertEquals("Surgeon", people.get(0).getRole());
        assertEquals("Consultant", people.get(1).getRole());
    }
}
