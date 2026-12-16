package tech.kayys.numou.accesscontrol.domain;
import tech.kayys.numou.foundation.domain.ref.OrganizationRef;
import tech.kayys.numou.foundation.domain.ref.PersonRef;
import java.util.Objects;
/** Reference to a canonical person or organization; Identity owns the referenced data. */
public sealed interface AccessSubjectRef permits AccessSubjectRef.Person, AccessSubjectRef.Organization {
  record Person(PersonRef reference) implements AccessSubjectRef {
    public Person { Objects.requireNonNull(reference, "Person reference must not be null"); }
  }
  record Organization(OrganizationRef reference) implements AccessSubjectRef {
    public Organization { Objects.requireNonNull(reference, "Organization reference must not be null"); }
  }
  static AccessSubjectRef person(PersonRef reference) { return new Person(reference); }
  static AccessSubjectRef organization(OrganizationRef reference) { return new Organization(reference); }
}
