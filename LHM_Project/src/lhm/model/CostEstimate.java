package lhm.model;

import java.util.concurrent.atomic.AtomicInteger;

/** The cost estimate of a course. Composition: owned by one TreatmentCourse. */
public class CostEstimate {

    /** Tolerance used when comparing money held as double. */
    public static final double TOLERANCE = 0.005;

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    private final String estimateId;
    private final double itemTotal;
    private final double fee;
    private final double surcharge;
    private double totalAmount;
    private boolean agreed;

    public CostEstimate(double itemTotal, double fee, double surcharge) {
        this("EST-" + String.format("%04d", SEQUENCE.incrementAndGet()), itemTotal, fee, surcharge);
    }

    public CostEstimate(String estimateId, double itemTotal, double fee, double surcharge) {
        this.estimateId = estimateId;
        this.itemTotal = itemTotal;
        this.fee = fee;
        this.surcharge = surcharge;
    }

    public String getEstimateId() { return estimateId; }
    public double getItemTotal() { return itemTotal; }
    public double getFee() { return fee; }
    public double getSurcharge() { return surcharge; }
    public double getTotalAmount() { return totalAmount; }

    /** UML operation calculateTotal(): totalAmount = itemTotal + fee + surcharge. */
    public double calculateTotal() {
        totalAmount = itemTotal + fee + surcharge;
        return totalAmount;
    }

    /** UML operation markAgreed(): the patient agrees the estimate. It can be agreed once only. */
    public void markAgreed() {
        if (agreed) {
            throw new IllegalStateException("estimate " + estimateId + " is already agreed");
        }
        agreed = true;
    }

    public boolean isAgreed() { return agreed; }
}
