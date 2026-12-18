package lhm.model;

/** A consultation or check-up. Cost rule: baseCost + durationMinutes x 2.0. */
public class Consultation extends TreatmentItem {

    /** Variable fee per minute of consultation (assumption A-COST-1). */
    public static final double RATE_PER_MINUTE = 2.0;

    private final int durationMinutes;

    public Consultation(String itemId, String description, double baseCost, double providerCharge, int durationMinutes) {
        super(itemId, description, baseCost, providerCharge);
        if (durationMinutes < 0) {
            throw new IllegalArgumentException("durationMinutes must not be negative");
        }
        this.durationMinutes = durationMinutes;
    }

    public int getDurationMinutes() { return durationMinutes; }

    @Override
    public double calculateCost() { return getBaseCost() + durationMinutes * RATE_PER_MINUTE; }

    @Override
    public String getCategory() { return CAT_CONSULTATIONS; }
}
