package lhm.ocl;

/** Thrown when an OCL invariant, precondition or postcondition is not satisfied. */
public class ConstraintViolationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String constraint;

    public ConstraintViolationException(String constraint) {
        super("OCL constraint violated: " + constraint);
        this.constraint = constraint;
    }

    /** The qualified name of the violated constraint, for example "LHMSystem::addTreatmentItem pre NoAllergyConflict". */
    public String getConstraint() { return constraint; }
}
