package lhm.ocl;

import java.util.Collection;
import java.util.List;
import lhm.model.Appointment;
import lhm.model.CostEstimate;
import lhm.model.InsurancePolicy;
import lhm.model.Notification;
import lhm.model.Patient;
import lhm.model.Payment;
import lhm.model.Practitioner;
import lhm.model.TreatmentCourse;
import lhm.model.TreatmentItem;
import lhm.model.TreatmentPayment;

/**
 * Java implementation of the OCL catalogue in ocl/LHM_Constraints.ocl (OCL 2.4).
 * Each constraint is a static predicate that depends only on model types. Values that OCL reads with
 * @pre are passed in as arguments (for example itemsBefore). LHMSystem calls enforce() to turn a
 * false predicate into a ConstraintViolationException.
 */
public final class OclConstraints {

    private OclConstraints() { }

    /** Throws ConstraintViolationException(name) when the predicate is false. */
    public static void enforce(String name, boolean satisfied) {
        if (!satisfied) {
            throw new ConstraintViolationException(name);
        }
    }

    // ===================================================================================
    // INVARIANTS
    // ===================================================================================

    /** <pre>context TreatmentCourse inv ActiveHasItems:
     *   self.status = 'Active' implies self.items->size() >= 1</pre> */
    public static boolean activeHasItems(TreatmentCourse c) {
        return !TreatmentCourse.ACTIVE.equals(c.getStatus()) || c.getItems().size() >= 1;
    }

    /** <pre>context TreatmentCourse inv ActiveHasContactPractitioner:
     *   self.status = 'Active' implies self.contactPractitioner->notEmpty()</pre> */
    public static boolean activeHasContactPractitioner(TreatmentCourse c) {
        return !TreatmentCourse.ACTIVE.equals(c.getStatus()) || c.getContactPractitioner() != null;
    }

    /** <pre>context TreatmentCourse inv ActiveRequiresAgreedEstimate:
     *   self.status = 'Active' implies (self.estimate->notEmpty() and self.estimate.agreed = true)</pre> */
    public static boolean activeRequiresAgreedEstimate(TreatmentCourse c) {
        return !TreatmentCourse.ACTIVE.equals(c.getStatus())
                || (c.getEstimate() != null && c.getEstimate().isAgreed());
    }

    /** <pre>context TreatmentCourse inv PlannedDurationPositive:
     *   self.plannedDuration >= 0 and (self.status = 'Active' implies self.plannedDuration > 0)</pre> */
    public static boolean plannedDurationPositive(TreatmentCourse c) {
        return c.getPlannedDuration() >= 0
                && (!TreatmentCourse.ACTIVE.equals(c.getStatus()) || c.getPlannedDuration() > 0);
    }

    /** <pre>context TreatmentCourse inv ContactPractitionerIsInvolved:
     *   self.contactPractitioner->notEmpty() implies
     *     self.involvement->exists(i | i.practitioner = self.contactPractitioner)</pre> */
    public static boolean contactPractitionerIsInvolved(TreatmentCourse c) {
        return c.getContactPractitioner() == null
                || c.getInvolvements().stream().anyMatch(i -> i.getPractitioner() == c.getContactPractitioner());
    }

    /** <pre>context CostEstimate inv TotalIsSum:
     *   self.totalAmount = self.itemTotal + self.fee + self.surcharge</pre> */
    public static boolean totalIsSum(CostEstimate e) {
        return Math.abs(e.getTotalAmount() - (e.getItemTotal() + e.getFee() + e.getSurcharge())) <= CostEstimate.TOLERANCE;
    }

    /** <pre>context CostEstimate inv NonNegativeAmounts:
     *   self.itemTotal >= 0 and self.fee >= 0 and self.surcharge >= 0 and self.totalAmount >= 0</pre> */
    public static boolean nonNegativeAmounts(CostEstimate e) {
        return e.getItemTotal() >= 0 && e.getFee() >= 0 && e.getSurcharge() >= 0 && e.getTotalAmount() >= 0;
    }

    /** <pre>context Patient inv HasMedicalRecord:
     *   self.medicalRecord->size() = 1</pre> */
    public static boolean hasMedicalRecord(Patient p) {
        return p.getMedicalRecord() != null;
    }

    /** <pre>context Payment inv InsurerPaymentHasValidPolicy:
     *   self.payerType = 'Insurer' implies (self.policy->notEmpty() and self.policy.isValid())</pre> */
    public static boolean insurerPaymentHasValidPolicy(Payment p) {
        return !Payment.PAYER_INSURER.equals(p.getPayerType())
                || (p.getPolicy() != null && p.getPolicy().isValid());
    }

    /** <pre>context TreatmentPayment inv AmountMatchesEstimate:
     *   self.course.estimate->notEmpty() and self.amount = self.course.estimate.totalAmount</pre> */
    public static boolean amountMatchesEstimate(TreatmentPayment p) {
        CostEstimate e = p.getCourse().getEstimate();
        return e != null && Math.abs(p.getAmount() - e.getTotalAmount()) <= CostEstimate.TOLERANCE;
    }

    /** <pre>context Notification inv NotificationHasRecipient:
     *   not self.recipient.oclIsUndefined()</pre> */
    public static boolean notificationHasRecipient(Notification n) {
        return n.getRecipient() != null;
    }

    // Aggregate checks: each throws on the first violated invariant of the object.

    public static void checkInvariants(TreatmentCourse c) {
        enforce("TreatmentCourse inv ActiveHasItems", activeHasItems(c));
        enforce("TreatmentCourse inv ActiveHasContactPractitioner", activeHasContactPractitioner(c));
        enforce("TreatmentCourse inv ActiveRequiresAgreedEstimate", activeRequiresAgreedEstimate(c));
        enforce("TreatmentCourse inv PlannedDurationPositive", plannedDurationPositive(c));
        enforce("TreatmentCourse inv ContactPractitionerIsInvolved", contactPractitionerIsInvolved(c));
    }

    public static void checkInvariants(CostEstimate e) {
        enforce("CostEstimate inv TotalIsSum", totalIsSum(e));
        enforce("CostEstimate inv NonNegativeAmounts", nonNegativeAmounts(e));
    }

    public static void checkInvariants(Patient p) {
        enforce("Patient inv HasMedicalRecord", hasMedicalRecord(p));
    }

    public static void checkInvariants(Payment p) {
        enforce("Payment inv InsurerPaymentHasValidPolicy", insurerPaymentHasValidPolicy(p));
        if (p instanceof TreatmentPayment) {
            enforce("TreatmentPayment inv AmountMatchesEstimate", amountMatchesEstimate((TreatmentPayment) p));
        }
    }

    public static void checkInvariants(Notification n) {
        enforce("Notification inv NotificationHasRecipient", notificationHasRecipient(n));
    }

    // ===================================================================================
    // PRECONDITIONS
    // ===================================================================================

    /** Covers PatientExists, AppointmentExists, CourseExists, PaymentExists and ItemNotNull:
     *  <pre>self.patients->exists(p | p.personId = patientId)  (and the same shape for the others)</pre> */
    public static boolean exists(Object found) {
        return found != null;
    }

    /** <pre>pre ValidChannel: channel = 'Walk-in' or channel = 'On-line'</pre> */
    public static boolean validChannel(String channel) {
        return Appointment.WALK_IN.equals(channel) || Appointment.ONLINE.equals(channel);
    }

    /** <pre>pre AppointmentHasNoCourse: ...appointments->any(a | a.appointmentId = appointmentId).course->isEmpty()</pre> */
    public static boolean appointmentHasNoCourse(Appointment a) {
        return a.getCourse() == null;
    }

    /** <pre>pre CourseIsPending: self.courses->any(c | c.courseId = courseId).status = 'Pending'</pre> */
    public static boolean courseIsPending(TreatmentCourse c) {
        return TreatmentCourse.PENDING.equals(c.getStatus());
    }

    /** <pre>pre NoContactYet: ...contactPractitioner->isEmpty()</pre> */
    public static boolean noContactYet(TreatmentCourse c) {
        return c.getContactPractitioner() == null;
    }

    /** <pre>pre NoAllergyConflict:
     *   ...patient.medicalRecord.allergies->forAll(a | not a.conflictsWith(item))</pre> */
    public static boolean noAllergyConflict(TreatmentCourse c, TreatmentItem item) {
        return c.getPatient().getMedicalRecord().getAllergies().stream().allMatch(a -> !a.conflictsWith(item));
    }

    /** <pre>context LHMSystem::setPlannedDuration pre DurationPositive: duration > 0</pre> */
    public static boolean durationPositive(int duration) {
        return duration > 0;
    }

    /** <pre>pre HasItems: ...items->notEmpty()</pre> */
    public static boolean hasItems(TreatmentCourse c) {
        return !c.getItems().isEmpty();
    }

    /** <pre>pre HasContactPractitioner: ...contactPractitioner->notEmpty()</pre> */
    public static boolean hasContactPractitioner(TreatmentCourse c) {
        return c.getContactPractitioner() != null;
    }

    /** <pre>pre EstimateExists: ...estimate->notEmpty()</pre> */
    public static boolean estimateExists(TreatmentCourse c) {
        return c.getEstimate() != null;
    }

    /** <pre>pre EstimateAgreed: ...estimate->notEmpty() and ...estimate.agreed = true</pre> */
    public static boolean estimateAgreed(TreatmentCourse c) {
        return c.getEstimate() != null && c.getEstimate().isAgreed();
    }

    /** <pre>pre ValidPayerType: payerType = 'Patient' or payerType = 'Insurer'</pre> */
    public static boolean validPayerType(String payerType) {
        return Payment.PAYER_PATIENT.equals(payerType) || Payment.PAYER_INSURER.equals(payerType);
    }

    /** <pre>pre InsurerNeedsValidPolicy:
     *   payerType = 'Insurer' implies ...patient.policies->exists(p | p.isValid())</pre> */
    public static boolean insurerNeedsValidPolicy(TreatmentCourse c, String payerType) {
        return !Payment.PAYER_INSURER.equals(payerType) || c.getPatient().findValidPolicy().isPresent();
    }

    /** <pre>pre ClaimableInsurerPayment: pay.payerType = 'Insurer' and pay.status = 'Unsettled'</pre> */
    public static boolean claimableInsurerPayment(Payment p) {
        return Payment.PAYER_INSURER.equals(p.getPayerType()) && Payment.UNSETTLED.equals(p.getStatus());
    }

    /** <pre>pre PolicyIsValid: pay.policy->notEmpty() and pay.policy.isValid()</pre> */
    public static boolean policyIsValid(Payment p) {
        return p.getPolicy() != null && p.getPolicy().isValid();
    }

    /** <pre>pre ReadyToActivate:
     *   c.items->notEmpty() and c.contactPractitioner->notEmpty() and c.estimate->notEmpty()
     *   and c.estimate.agreed = true and c.plannedDuration > 0</pre> */
    public static boolean readyToActivate(TreatmentCourse c) {
        return hasItems(c) && hasContactPractitioner(c) && estimateAgreed(c) && c.getPlannedDuration() > 0;
    }

    /** <pre>pre PaymentSettled: ...payments->exists(p | p.status = 'Settled')</pre> */
    public static boolean paymentSettled(TreatmentCourse c) {
        return c.getPayments().stream().anyMatch(p -> Payment.SETTLED.equals(p.getStatus()));
    }

    /** <pre>pre MessageNotBlank: not message.oclIsUndefined() and message.size() > 0
     *  (Java is slightly stricter: whitespace-only text is also rejected)</pre> */
    public static boolean messageNotBlank(String message) {
        return message != null && !message.isBlank();
    }

    /** <pre>context Practitioner::estimateCost pre ItemsNotEmpty: items->notEmpty()</pre> */
    public static boolean itemsNotEmpty(List<TreatmentItem> items) {
        return items != null && !items.isEmpty();
    }

    /** <pre>context CostEstimate::markAgreed pre NotYetAgreed: not self.agreed</pre> */
    public static boolean notYetAgreed(CostEstimate e) {
        return !e.isAgreed();
    }

    // ===================================================================================
    // POSTCONDITIONS
    // ===================================================================================

    /** <pre>post AppointmentRecorded: result.channel = channel and result.patient = p
     *   and p.appointments->includes(result) and p.appointments->size() = p.appointments@pre->size() + 1</pre> */
    public static boolean appointmentRecorded(Appointment result, Patient p, String channel, int appointmentsBefore) {
        return result != null && channel.equals(result.getChannel()) && result.getPatient() == p
                && p.getAppointments().contains(result)
                && p.getAppointments().size() == appointmentsBefore + 1;
    }

    /** <pre>post CoursePending: result.status = 'Pending' and result.items->isEmpty()
     *   and result.appointment.appointmentId = appointmentId and self.courses->includes(result)
     *   and self.courses->size() = self.courses@pre->size() + 1</pre> */
    public static boolean courseStarted(TreatmentCourse result, Appointment a,
                                        Collection<TreatmentCourse> courses, int coursesBefore) {
        return result != null && TreatmentCourse.PENDING.equals(result.getStatus())
                && result.getItems().isEmpty() && result.getAppointment() == a
                && courses.contains(result) && courses.size() == coursesBefore + 1;
    }

    /** <pre>post ContactAllocated: if self.practitioners@pre->exists(p | p.isAvailable())
     *   then result->notEmpty() and result.isAvailable() and c.contactPractitioner = result
     *        and c.involvement->exists(i | i.practitioner = result)
     *   else result.oclIsUndefined() and c.status = 'Cancelled' endif</pre> */
    public static boolean practitionerAllocated(TreatmentCourse c, Practitioner result, boolean anyAvailableBefore) {
        if (anyAvailableBefore) {
            return result != null && result.isAvailable() && c.getContactPractitioner() == result
                    && c.getInvolvements().stream().anyMatch(i -> i.getPractitioner() == result);
        }
        return result == null && TreatmentCourse.CANCELLED.equals(c.getStatus());
    }

    /** <pre>post ItemAdded: c.items->includes(item) and c.items->size() = c.items@pre->size() + 1</pre> */
    public static boolean itemAdded(TreatmentCourse c, TreatmentItem item, int itemsBefore) {
        return c.getItems().contains(item) && c.getItems().size() == itemsBefore + 1;
    }

    /** <pre>post EstimateProduced: c.estimate = result and result.itemTotal = c.calculateItemTotal()
     *   and result.totalAmount = result.itemTotal + result.fee + result.surcharge and result.agreed = false</pre> */
    public static boolean estimateProduced(TreatmentCourse c, CostEstimate result) {
        return c.getEstimate() == result
                && Math.abs(result.getItemTotal() - c.calculateItemTotal()) <= CostEstimate.TOLERANCE
                && totalIsSum(result) && !result.isAgreed();
    }

    /** <pre>post FeeIsProviderCharges: result.fee = c.items->collect(i | i.providerCharge)->sum()</pre> */
    public static boolean feeIsProviderCharges(TreatmentCourse c, CostEstimate result) {
        double sum = c.getItems().stream().mapToDouble(TreatmentItem::getProviderCharge).sum();
        return Math.abs(result.getFee() - sum) <= CostEstimate.TOLERANCE;
    }

    /** <pre>post SurchargeFromValidPolicy: result.surcharge = if pol.oclIsUndefined() then 0
     *   else c.items->collect(i | pol.calculateSurcharge(i))->sum() endif</pre> */
    public static boolean surchargeFromValidPolicy(TreatmentCourse c, CostEstimate result) {
        double expected = c.getPatient().findValidPolicy()
                .map(pol -> c.getItems().stream().mapToDouble(pol::calculateSurcharge).sum())
                .orElse(0.0);
        return Math.abs(result.getSurcharge() - expected) <= CostEstimate.TOLERANCE;
    }

    /** <pre>post DecisionRecorded: result = agreed and (agreed implies c.estimate.agreed = true)
     *   and (not agreed implies c.status = 'Cancelled')</pre> */
    public static boolean decisionRecorded(TreatmentCourse c, boolean agreed, boolean result) {
        return result == agreed
                && (!agreed || c.getEstimate().isAgreed())
                && (agreed || TreatmentCourse.CANCELLED.equals(c.getStatus()));
    }

    /** <pre>post PaymentRecorded: result.amount = c.estimate.totalAmount and result.payerType = payerType
     *   and c.payments->includes(result) and c.payments->size() = c.payments@pre->size() + 1
     *   and (payerType = 'Insurer' implies result.policy->notEmpty())</pre> */
    public static boolean paymentRecorded(TreatmentCourse c, Payment result, String payerType, int paymentsBefore) {
        return result != null
                && Math.abs(result.getAmount() - c.getEstimate().getTotalAmount()) <= CostEstimate.TOLERANCE
                && payerType.equals(result.getPayerType())
                && c.getPayments().contains(result) && c.getPayments().size() == paymentsBefore + 1
                && (!Payment.PAYER_INSURER.equals(payerType) || result.getPolicy() != null);
    }

    /** <pre>post ClaimOutcome: result = (pay.status = 'Settled') and (not result implies pay.status = 'Rejected')</pre> */
    public static boolean claimOutcome(Payment p, boolean result) {
        return result == Payment.SETTLED.equals(p.getStatus())
                && (result || Payment.REJECTED.equals(p.getStatus()));
    }

    /** <pre>context LHMSystem::setPlannedDuration post DurationSet: ...plannedDuration = duration</pre> */
    public static boolean durationSet(TreatmentCourse c, int duration) {
        return c.getPlannedDuration() == duration;
    }

    /** <pre>post CourseActive: ...status = 'Active'</pre> */
    public static boolean courseActive(TreatmentCourse c) {
        return TreatmentCourse.ACTIVE.equals(c.getStatus());
    }

    /** <pre>post CourseCancelled: ...status = 'Cancelled'</pre> */
    public static boolean courseCancelled(TreatmentCourse c) {
        return TreatmentCourse.CANCELLED.equals(c.getStatus());
    }

    /** <pre>post NotificationDelivered: c.patient.notifications->exists(n | n.message = message)
     *   and c.involvement->forAll(i | i.practitioner.notifications->exists(n | n.message = message))</pre> */
    public static boolean notificationDelivered(TreatmentCourse c, String message) {
        return c.getPatient().getNotifications().stream().anyMatch(n -> message.equals(n.getMessage()))
                && c.getInvolvements().stream().allMatch(i ->
                        i.getPractitioner().getNotifications().stream().anyMatch(n -> message.equals(n.getMessage())));
    }

    /** <pre>context Practitioner::estimateCost post EstimateMatchesItems:
     *   result.itemTotal = items->collect(i | i.calculateCost())->sum()
     *   and result.fee = items->collect(i | i.providerCharge)->sum()
     *   and result.totalAmount = result.itemTotal + result.fee + result.surcharge and result.agreed = false</pre> */
    public static boolean estimateMatchesItems(List<TreatmentItem> items, CostEstimate result) {
        double itemTotal = items.stream().mapToDouble(TreatmentItem::calculateCost).sum();
        double fee = items.stream().mapToDouble(TreatmentItem::getProviderCharge).sum();
        return Math.abs(result.getItemTotal() - itemTotal) <= CostEstimate.TOLERANCE
                && Math.abs(result.getFee() - fee) <= CostEstimate.TOLERANCE
                && totalIsSum(result) && !result.isAgreed();
    }

    /** <pre>context CostEstimate::markAgreed post Agreed: self.agreed = true</pre> */
    public static boolean agreed(CostEstimate e) {
        return e.isAgreed();
    }

    /** <pre>context InsurancePolicy::calculateSurcharge post SurchargeIsRateTimesCost:
     *   result = item.calculateCost() * self.rateFor(item.category) and result >= 0</pre> */
    public static boolean surchargeIsRateTimesCost(InsurancePolicy policy, TreatmentItem item, double result) {
        return result >= 0
                && Math.abs(result - item.calculateCost() * policy.rateFor(item.getCategory())) <= CostEstimate.TOLERANCE;
    }
}
