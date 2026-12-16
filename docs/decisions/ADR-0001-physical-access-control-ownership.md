# ADR-0001: Physical Access Control Capability Ownership

- **Status:** Accepted
- **Date:** 2026-12-16

## Context

The Numou ecosystem separates shared framework, identity, digital security, workforce and other business capabilities. Physical access introduces a distinct domain: physical topology, access credentials, access assignments, physical policy evaluation, readers/controllers/locks, actuation synchronization and access-event history.

Placing this domain in Core would make the framework own a specialized business capability. Placing it in Identity would conflate a person with physical authenticators. Placing it in Security would conflate application authorization with a physical access decision. Placing it in Workforce would exclude residents, guests, contractors and other non-employee subjects.

## Decision

Create and maintain a standalone numou-access-control capability repository.

This repository owns access-relevant facility and space topology; doors, gates, turnstiles and logical access points; physical-access credential registration and lifecycle; subject-to-access assignments; physical access policy and decision evaluation; logical reader, controller, lock and sensor associations; hardware/provider integration contracts and adapters; and physical access events, synchronization state and access-specific audit facts.

Adjacent capabilities remain authoritative for their own domains:
- Numou Core: shared foundation, tenancy and runtime contracts.
- Identity: canonical people, parties and organizations.
- Security: digital authentication and application authorization.
- Workforce: employment and workforce lifecycle.
- Customer and other vertical capabilities: their own subject/customer lifecycle.

## Consequences

Positive:
- The access capability can be deployed standalone or composed into many Numou applications.
- Multiple industries and subject types can reuse the same physical access invariants.
- Hardware and vendor integrations can evolve independently of identity/security modules.
- The ecosystem avoids duplicate identity, workforce and application-security ownership.

Trade-offs:
- Public contracts and lifecycle synchronization are required across repositories.
- Offline operation, hardware security and physical safety increase testing and operational complexity.
- The capability must maintain explicit privacy and device-provider boundaries.

## Alternatives rejected

1. Put access control in Numou Core: rejected because it introduces specialized physical-domain ownership into shared foundation.
2. Put it in numou-identity: rejected because credentials and access permissions are not canonical identity.
3. Put it in numou-security: rejected because physical door authorization is not application RBAC or login authentication.
4. Put it in numou-workforce: rejected because access subjects include non-employees and access lifecycle is not employment lifecycle.
5. Build it as a product-specific feature: rejected because the capability is reusable across offices, hotels, apartments, factories, hospitals and other facilities.

## Follow-up

M1 must inspect actual Numou public contracts, establish the build/module topology and specify the first domain/application contracts. Protocol and vendor selections require separate evidence-backed ADRs.