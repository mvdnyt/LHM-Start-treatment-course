package lhm.model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.stream.Stream;
import lhm.app.SeedData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Cost rules and categories of the five treatment item types (polymorphism). */
class TreatmentItemTest {

    static Stream<Arguments> items() {
        return Stream.of(
                Arguments.of("Procedure = baseCost", SeedData.kneeArthroscopy(), 1500.0, TreatmentItem.CAT_OPERATIONS),
                Arguments.of("Vaccination = baseCost", SeedData.fluVaccination(), 40.0, TreatmentItem.CAT_OPERATIONS),
                Arguments.of("Consultation = base + 30 min x 2.0", SeedData.orthopaedicConsultation(), 180.0, TreatmentItem.CAT_CONSULTATIONS),
                Arguments.of("Consultation = base + 15 min x 2.0", SeedData.postOperativeCheckUp(), 90.0, TreatmentItem.CAT_CONSULTATIONS),
                Arguments.of("Medicine = base x quantity (2)", SeedData.ibuprofen(), 9.0, TreatmentItem.CAT_MEDICINE),
                Arguments.of("ClinicalReport = baseCost", SeedData.dischargeReport(), 25.0, TreatmentItem.CAT_REPORTS),
                Arguments.of("Prescription with repeat = base + 5", SeedData.repeatPrescription(), 17.0, TreatmentItem.CAT_PRESCRIPTIONS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("items")
    @DisplayName("Each item type applies its own cost rule and reports its category")
    void costAndCategory(String rule, TreatmentItem item, double expectedCost, String expectedCategory) {
        assertAll(
                () -> assertEquals(expectedCost, item.calculateCost(), 0.0001),
                () -> assertEquals(expectedCategory, item.getCategory()));
    }

    @Test
    @DisplayName("A prescription without repeats costs only its base cost")
    void prescriptionWithoutRepeat() {
        Prescription p = new Prescription("RX-1", "Single prescription", 12.0, 0, false);
        assertEquals(12.0, p.calculateCost(), 0.0001);
    }

    @Test
    @DisplayName("The provider charge is kept apart from calculateCost()")
    void providerChargeIsSeparate() {
        TreatmentItem item = SeedData.kneeArthroscopy();
        assertEquals(100.0, item.getProviderCharge(), 0.0001);
        assertEquals(1500.0, item.calculateCost(), 0.0001);
    }

    @Test
    @DisplayName("A negative cost is rejected")
    void negativeCostRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Procedure("P", "x", -1.0, 0, "t"));
        assertThrows(IllegalArgumentException.class, () -> new Procedure("P", "x", 1.0, -1.0, "t"));
    }

    @Test
    @DisplayName("A blank description or id is rejected")
    void blankDescriptionRejected() {
        assertThrows(IllegalArgumentException.class, () -> new ClinicalReport("R", " ", 1.0, 0, "d"));
        assertThrows(IllegalArgumentException.class, () -> new ClinicalReport("", "x", 1.0, 0, "d"));
    }

    @Test
    @DisplayName("A medicine needs a quantity of at least 1")
    void medicineQuantityRejected() {
        Exception e = assertThrows(IllegalArgumentException.class, () -> new Medicine("M", "x", 1.0, 0, "d", 0));
        assertEquals("quantity must be at least 1", e.getMessage());
    }
}
