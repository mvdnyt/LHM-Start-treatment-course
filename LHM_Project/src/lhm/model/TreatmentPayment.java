package lhm.model;

/** Bridge role: RefinedAbstraction. A payment for one treatment course. */
public class TreatmentPayment extends Payment {

    private final String courseId;
    private final TreatmentCourse course;

    public TreatmentPayment(String paymentId, TreatmentCourse course, double amount,
                            String payerType, SettlementMethod settlement) {
        super(paymentId, amount, payerType, settlement);
        if (course == null) {
            throw new IllegalArgumentException("course is required");
        }
        this.course = course;
        this.courseId = course.getCourseId();
    }

    public String getCourseId() { return courseId; }
    public TreatmentCourse getCourse() { return course; }

    /** Refines settle(): the amount must equal the agreed estimate of the course (BR1). */
    @Override
    public boolean settle() {
        CostEstimate estimate = course.getEstimate();
        if (estimate == null || !estimate.isAgreed()
                || Math.abs(getAmount() - estimate.getTotalAmount()) > CostEstimate.TOLERANCE) {
            throw new IllegalStateException("payment " + getPaymentId()
                    + " does not match the agreed estimate of course " + courseId);
        }
        return super.settle();
    }
}
