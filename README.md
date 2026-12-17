# Numou Access Control

Numou Access Control is the physical access-control capability for the Numou ecosystem. It models facilities, spaces, access points, credentials, policies, authorization decisions, access devices, controllers and auditable access events.

It is designed for standalone deployments, modular monoliths and distributed applications. It is not an ERP-only feature and does not replace Numou Identity or Numou Security.

## Status

**Milestone:** M1.19 — Trusted device identity and key lifecycle (built on M1.18).  
**Implementation status:** Adds immutable per-device key-generation trust metadata, opaque external key references, public SHA-256 fingerprints, validity windows and explicit pending/trusted/suspended/revoked states. This is a domain contract only: cryptographic verification, tenant-scoped persistence, atomic rotation, enrollment workflows, runtime wiring and production ingestion remain outstanding. M1.18 depends on Numou Core PR #2201.

## Ownership

| Concern | Owner |
|---|---|
| Shared runtime, tenancy primitives and framework facilities | [Numou Core](https://github.com/andalus-ai/numu) |
| People, organizations and canonical identity references | [numou-identity](https://github.com/andalus-ai/numou-identity) |
| Digital authentication, application authorization and security primitives | [numou-security](https://github.com/andalus-ai/numou-security) |
| Employment, worker lifecycle, shifts and assignments | [numou-workforce](https://github.com/andalus-ai/numou-workforce) |
| Physical spaces, access points, credentials, physical access policy and decisions, devices, controllers and access history | **This repository** |

This repository owns physical access decisions. It must not create a second person directory, general-purpose identity provider, workforce system or application RBAC engine.

## Start here

- [Agent and contributor instructions](AGENTS.md)
- [Architecture overview](docs/architecture/OVERVIEW.md)
- [Capability map and module boundaries](docs/architecture/CAPABILITY-MAP.md)
- [Domain model](docs/architecture/DOMAIN-MODEL.md)
- [Ecosystem integration contracts](docs/architecture/INTEGRATION-CONTRACTS.md)
- [Security and privacy baseline](docs/security/SECURITY-AND-PRIVACY.md)
- [M0 acceptance criteria](docs/roadmap/M0-REPOSITORY-FOUNDATION.md)
- [M1.1 — Ecosystem principal and authorization boundary](docs/roadmap/M1.1-ECOSYSTEM-PRINCIPAL-AND-AUTHORIZATION.md)
- [M1.2 — Public contract and group ownership audit](docs/roadmap/M1.2-PUBLIC-CONTRACT-AND-GROUP-OWNERSHIP-AUDIT.md)
- [M1.9 — Explicit evaluation context and fail-closed scope resolution](docs/roadmap/M1.9-EXPLICIT-EVALUATION-CONTEXT.md)
- [M1.10 — Decision audit and provenance](docs/roadmap/M1.10-DECISION-AUDIT-AND-PROVENANCE.md)
- [M1.11 — Actuation and physical observation lifecycle](docs/roadmap/M1.11-ACTUATION-AND-PHYSICAL-OBSERVATION-LIFECYCLE.md)
- [M1.12 — Versioned events and reliability integration](docs/roadmap/M1.12-VERSIONED-EVENTS-AND-RELIABILITY-INTEGRATION.md)
- [M1.13 — Application decision orchestration](docs/roadmap/M1.13-APPLICATION-DECISION-ORCHESTRATION.md)
- [M1.14 — PostgreSQL audit persistence and transactional idempotency](docs/roadmap/M1.14-POSTGRES-PERSISTENCE-AND-IDEMPOTENCY.md)\n- [M1.15 — Transactional outbox and event publication](docs/roadmap/M1.15-TRANSACTIONAL-OUTBOX-AND-EVENT-PUBLICATION.md)
- [M1.16 — Transactional inbound event processing](docs/roadmap/M1.16-TRANSACTIONAL-INBOUND-EVENT-PROCESSING.md)
- [M1.18 — Transaction-bound inbound processing](docs/roadmap/M1.18-TRANSACTION-BOUND-INBOUND-PROCESSING.md)
- [M1.19 — Trusted device identity and key lifecycle](docs/roadmap/M1.19-TRUSTED-DEVICE-IDENTITY-AND-KEY-LIFECYCLE.md)
- [ADR-0001: Physical access control ownership](docs/decisions/ADR-0001-physical-access-control-ownership.md)

## Core principles

1. Capability ownership: physical access invariants live here; adjacent capabilities are consumed through public contracts.
2. Identity references, not identity duplication: people and organizations are referenced by stable identifiers and tenant context.
3. Credential neutrality: cards, mobile credentials, QR/PIN and biometric verification are distinct credential methods behind explicit contracts.
4. Hardware isolation: vendor SDKs, protocols, readers, controllers and locks belong in adapters, never in the domain model.
5. Fail-safe behavior is policy-specific: offline and emergency behavior must be explicitly configured per site, door and risk class.
6. Auditable decisions: grants, denials, overrides, revocations, synchronization and device-state changes need attributable records.
7. Privacy by design: biometric templates should remain in appropriately protected systems where feasible; use opaque references and minimal verification assertions.
8. Deployment neutrality: business rules must not depend on whether the capability runs in-process or remotely.

## Planned capability areas

Facility and space topology; access points; credential lifecycle; access assignments; policy and decision engine; readers and controllers; device state; visitor access; access events and audit; monitoring; provider integrations; offline authorization and synchronization.

These are architectural capability areas, not a claim that implementation modules already exist.

## Development

Read AGENTS.md and the architecture documents before adding code. Inspect actual Numou Core and capability contracts before selecting dependencies or build versions. Reuse the shared event envelope, reliability ports, serializer, outbox schema, inbox and relay. Never add a capability-local outbox or relay. Do not invent artifact coordinates, APIs, protocols, device support or test results.

M0 deliberately establishes ownership and contracts before selecting a production build topology or implementing vendor integrations.
## Device trust boundary

AccessDevice remains the logical device registration and administrative lifecycle. DeviceTrustBinding represents one public-key identity generation for that device. It stores only an opaque external key reference and a public SHA-256 fingerprint; private keys, symmetric secrets, certificate blobs and biometric data stay outside this domain. A TRUSTED binding is necessary but not sufficient to accept an inbound event: a trusted adapter must verify the presented proof and bind it to trusted tenant/device scope. Persistence must make rotation and revocation atomic. No production event ingestion is enabled by this domain contract alone.
