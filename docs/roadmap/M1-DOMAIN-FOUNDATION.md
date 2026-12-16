# M1 — Domain Foundation

## Goal

Introduce the first compilable domain module and establish the dependency boundary for physical access-control concepts. Domain behavior must remain framework-free and reusable in standalone, modular-monolith and distributed compositions.

## Repository evidence used

The initial build follows conventions observed in the current public repositories:

- Core publishes the repository-neutral Maven parent as `tech.kayys.numou:numou-parent:0.1.0-SNAPSHOT`.
- Core Foundation's domain artifact is `tech.kayys.numou:numou-foundation:0.1.0-SNAPSHOT`.
- Core Foundation owns the canonical `DomainId<T>`, `TenantId`, `PersonRef` and `OrganizationRef` primitives.
- The shared parent currently declares Java 21 and Quarkus platform 4.0.2. This domain-only module does not depend on Quarkus.
- Identity consumes the same Foundation artifact and keeps its domain module separate from application and adapter modules.
- Security and Workforce use the same shared parent and Core package repository conventions.

These are source-repository declarations. Successful resolution of the snapshot artifacts from GitHub Packages has not yet been demonstrated by a clean build.

## Implemented

- Root Maven reactor with one real module: `access-control-domain`.
- Domain module consumes Core Foundation rather than duplicating generic identifiers or canonical identity references.
- Typed identifiers: `FacilityId`, `SpaceId`, `AccessPointId` and `CredentialId`.
- `AccessSubjectRef` is a typed union of Core `PersonRef` and `OrganizationRef`; it does not copy person or organization data.
- Unit tests cover UUID/string construction, null rejection and subject-reference typing.

## Dependency rules

- Domain depends only on Numou Foundation at production compile scope.
- No Quarkus, CDI, ORM, HTTP, messaging, hardware SDK or vendor dependency is introduced.
- No direct dependency on Identity, Security or Workforce implementation artifacts is introduced. Their public data is referenced through Foundation reference types; lifecycle facts and authorization integration will be added through explicit contracts in later milestones.
- No application, SPI, persistence or runtime module is created until a real use case and dependency seam justify it.

## Deliberately not implemented

- Facility/space aggregate lifecycle and topology invariants.
- Credential enrollment, activation, suspension, revocation and expiry.
- Access assignments and policy evaluation.
- Tenant-scoped application ports and authorization enforcement.
- Persistence, event publication, outbox/inbox, API, controller synchronization and hardware adapters.
- Quarkus runtime integration.

These are subsequent domain/application milestones; the initial identifiers do not imply these capabilities are complete.

## Verification status

- [x] Repository and adjacent capability Maven conventions inspected.
- [x] Root reactor and domain module descriptors committed.
- [x] Typed identifiers and canonical subject-reference wrapper committed.
- [x] Unit tests authored for the initial domain primitives.
- [ ] Maven dependency resolution from GitHub Packages verified in a clean environment.
- [ ] `mvn -B -ntp verify` executed successfully.
- [ ] CI workflow and branch protections inspected/configured.
- [ ] Architecture tests and cross-module contract tests executed.

Do not report M1 as build-verified until the pending checks are completed.
