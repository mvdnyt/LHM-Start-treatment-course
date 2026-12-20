package lhm.model;

import java.util.List;

/**
 * A practitioner (UML: Practitioner, abstract). Inheritance: Surgeon and Consultant extend it.
 * Dependency: Practitioner creates CostEstimate (stereotype create).
 */
public abstract class Practitioner extends Person {

    private final String specialty;
    private boolean available;

    protected Practitioner(String personId, String name, String email, String phone, String specialty, boolean available) {
        super(personId, name, email, phone);
        this.specialty = specialty;
        this.available = available;
    }

    public String getSpecialty() { return specialty; }
    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }

    /** Polymorphic operation: each concrete practitioner names its own role. */
    public abstract String getRole();

    /** UML operation estimateCost(items): an estimate with no insurance surcharge. */
    public CostEstimate estimateCost(List<TreatmentItem> items) {
        return estimateCost(items, null);
    }

    /**
     * Added overload: the estimate for the items, with the surcharge of the patient's valid policy
     * when one is supplied (null means no policy). itemTotal = sum of calculateCost(),
     * fee = sum of providerCharge, surcharge = sum of policy.calculateSurcharge(item).
     */
    public CostEstimate estimateCost(List<TreatmentItem> items, InsurancePolicy policy) {
        if (items == null) {
            throw new IllegalArgumentException("items are required");
        }
        double itemTotal = 0;
        double fee = 0;
        double surcharge = 0;
        for (TreatmentItem item : items) {
            itemTotal += item.calculateCost();
            fee += item.getProviderCharge();
            if (policy != null) {
                surcharge += policy.calculateSurcharge(item);
            }
        }
        CostEstimate estimate = new CostEstimate(itemTotal, fee, surcharge);
        estimate.calculateTotal();
        return estimate;
    }
}
