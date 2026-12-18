package lhm.model;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Written BEFORE the production code, from the cost rules in the design decisions. */
class CostRulesTddTest {

    @Test
    @DisplayName("Procedure costs its base cost")
    void procedureCost() {
        assertEquals(1500.0, new Procedure("P", "Knee arthroscopy", 1500.0, 100.0, "Surgery").calculateCost(), 0.0001);
    }

    @Test
    @DisplayName("Consultation costs base + durationMinutes x 2.0")
    void consultationCost() {
        assertEquals(180.0, new Consultation("C", "Orthopaedic consultation", 120.0, 0, 30).calculateCost(), 0.0001);
    }

    @Test
    @DisplayName("Medicine costs base x quantity")
    void medicineCost() {
        assertEquals(9.0, new Medicine("M", "Ibuprofen", 4.5, 0, "400 mg", 2).calculateCost(), 0.0001);
    }

    @Test
    @DisplayName("A repeat prescription costs base + 5.0")
    void prescriptionCost() {
        assertEquals(17.0, new Prescription("RX", "Repeat ibuprofen", 12.0, 0, true).calculateCost(), 0.0001);
    }
}
