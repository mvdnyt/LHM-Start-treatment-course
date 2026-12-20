package lhm.model;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/** An insurance policy held by a patient and issued by an Insurer. */
public class InsurancePolicy {

    private final Insurer insurer;
    private final String policyNumber;
    private final double coverageLimit;
    private final LocalDate validUntil;
    /** Surcharge rate (0 to 1) per treatment category (business rule BR5). */
    private final Map<String, Double> surchargeRates = new HashMap<>();

    /** Package-private: policies are created by Insurer.issuePolicy(). */
    InsurancePolicy(Insurer insurer, String policyNumber, double coverageLimit, LocalDate validUntil) {
        this.insurer = insurer;
        this.policyNumber = policyNumber;
        this.coverageLimit = coverageLimit;
        this.validUntil = validUntil;
    }

    public Insurer getInsurer() { return insurer; }
    public String getPolicyNumber() { return policyNumber; }
    public double getCoverageLimit() { return coverageLimit; }
    public LocalDate getValidUntil() { return validUntil; }

    public void setSurchargeRate(String category, double rate) {
        if (rate < 0 || rate > 1) {
            throw new IllegalArgumentException("rate must be between 0 and 1");
        }
        surchargeRates.put(category, rate);
    }

    /** Added query: the surcharge rate for a category, 0 when the policy has none. */
    public double rateFor(String category) {
        return surchargeRates.getOrDefault(category, 0.0);
    }

    /** UML operation isValid(): the policy has not expired today. */
    public boolean isValid() { return isValidOn(LocalDate.now()); }

    /** Added so that validity can be tested for a fixed date. */
    public boolean isValidOn(LocalDate date) { return !validUntil.isBefore(date); }

    /** UML operation calculateSurcharge(item) = item.calculateCost() x rate of the item's category. */
    public double calculateSurcharge(TreatmentItem item) {
        if (item == null) {
            throw new IllegalArgumentException("item is required");
        }
        return item.calculateCost() * rateFor(item.getCategory());
    }
}
