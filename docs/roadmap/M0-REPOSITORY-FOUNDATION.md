# M0 — Repository Foundation and Architecture Baseline

## Goal

Establish a coherent, reviewable foundation for the Numou physical access-control capability before implementing production code or binding to hardware.

## Scope delivered

- Repository purpose and ownership statement.
- Contributor and AI-agent guardrails.
- Capability and dependency map.
- Initial physical domain model and invariants.
- Ecosystem integration boundaries and candidate event semantics.
- Security, privacy, offline and physical-safety baseline.
- Ownership ADR and M1 entry criteria.

## Acceptance criteria

- [x] Repository has a clear standalone PACS purpose.
- [x] Physical access ownership is separated from Core, Identity, Security and Workforce.
- [x] Room, door and access point are explicitly distinct concepts.
- [x] Credential modalities are not coupled to a single reader/vendor.
- [x] Domain, application, contracts, adapters and runtime concerns are separated conceptually.
- [x] Cross-capability integration is contract-based and tenant-aware.
- [x] Biometric privacy, offline authorization and life-safety constraints are documented.
- [x] Agent instructions prohibit invented dependencies, APIs, device support and test claims.
- [ ] Repository build topology and dependency versions are verified against current Numou conventions.
- [ ] CI workflow and repository branch protections are inspected and established where appropriate.
- [ ] Architecture baseline reviewed against actual destination contracts.

## Verification

M0 is a documentation and repository-baseline milestone. No application code, Maven build, hardware simulator, device integration or automated test suite is introduced by this milestone. The unchecked criteria remain follow-up work and must not be reported as complete.

## Exit criteria for M1

1. Inspect current Core, Identity, Security and Workforce public contracts and publication status.
2. Record exact dependency coordinates and compatible platform/toolchain versions from repository evidence.
3. Decide Maven reactor/module boundaries based on actual reuse and release seams.
4. Specify stable domain identifiers, tenant scoping and subject references.
5. Specify credential lifecycle, access assignment, policy evaluation input/output and reason codes.
6. Define the initial persistence and migration strategy only after domain invariants are reviewed.
7. Add unit/architecture tests for the initial domain without requiring hardware.
8. Add CI for the actual build topology and prove a clean reproducible build.

## Deferred

Hardware protocol adapters, vendor SDKs, biometric enrollment, production API, controller synchronization, edge runtime, offline decision cache and industry-specific workflows are intentionally deferred.