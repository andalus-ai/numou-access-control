# Numou Access Control

Numou Access Control is the physical access-control capability for the Numou ecosystem. It models facilities, spaces, access points, credentials, policies, authorization decisions, access devices, controllers and auditable access events.

It is designed for standalone deployments, modular monoliths and distributed applications. It is not an ERP-only feature and does not replace Numou Identity or Numou Security.

## Status

**Milestone:** M1.32 — Gateway enrollment ceremony and durable replay protection.  
**Implementation status:** M1.28 provides a transaction-bound per-event trust gate. M1.29 adds an optional host-integrated X.509 mutual-TLS adapter: live-connection evidence resolution, PKIX chain validation against deployment trust anchors, client-auth EKU and digital-signature key-usage checks, fail-closed certificate revocation status, certificate public-key fingerprint binding and a mapping SPI to the existing tenant-scoped device/key registry. This is a transport adapter, not a listener, CA, OCSP/CRL client, gateway or controller implementation. Production ingestion remains disabled until those host integrations and automated recovery/concurrency tests are verified.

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
- [M1.14 — PostgreSQL audit persistence and transactional idempotency](docs/roadmap/M1.14-POSTGRES-PERSISTENCE-AND-IDEMPOTENCY.md)
- [M1.15 — Transactional outbox and event publication](docs/roadmap/M1.15-TRANSACTIONAL-OUTBOX-AND-EVENT-PUBLICATION.md)
- [M1.16 — Transactional inbound event processing](docs/roadmap/M1.16-TRANSACTIONAL-INBOUND-EVENT-PROCESSING.md)
- [M1.18 — Transaction-bound inbound processing](docs/roadmap/M1.18-TRANSACTION-BOUND-INBOUND-PROCESSING.md)
- [M1.19 — Trusted device identity and key lifecycle](docs/roadmap/M1.19-TRUSTED-DEVICE-IDENTITY-AND-KEY-LIFECYCLE.md)
- [M1.20 — Device enrollment and proof of possession](docs/roadmap/M1.20-DEVICE-ENROLLMENT-AND-PROOF-OF-POSSESSION.md)
- [M1.21 — PostgreSQL enrollment persistence](docs/roadmap/M1.21-POSTGRES-ENROLLMENT-PERSISTENCE.md)
- [M1.22 — Enrollment cryptographic adapters](docs/roadmap/M1.22-ENROLLMENT-CRYPTO-ADAPTERS.md)
- [M1.23 — Authenticated device sessions](docs/roadmap/M1.23-AUTHENTICATED-DEVICE-SESSIONS.md)
- [M1.24 — Authenticated inbound event gate](docs/roadmap/M1.24-AUTHENTICATED-INBOUND-DEVICE-EVENT-GATE.md)
- [M1.25 — Persistent device registry and trust-state resolution](docs/roadmap/M1.25-PERSISTENT-DEVICE-REGISTRY-AND-TRUST-STATE.md)
- [M1.26 — Atomic device key lifecycle](docs/roadmap/M1.26-ATOMIC-DEVICE-KEY-LIFECYCLE.md)
- [M1.27 — Device session revocation enforcement](docs/roadmap/M1.27-DEVICE-SESSION-REVOCATION-ENFORCEMENT.md)
- [M1.28 — Transactional inbound session-gate integration](docs/roadmap/M1.28-TRANSACTIONAL-INBOUND-SESSION-GATE-INTEGRATION.md)
- [M1.31 — Durable gateway trust registry and signing-key lifecycle](docs/roadmap/M1.31-GATEWAY-TRUST-REGISTRY-AND-SIGNING-KEY-LIFECYCLE.md)
- [M1.32 — Gateway enrollment ceremony and durable replay protection](docs/roadmap/M1.32-GATEWAY-ENROLLMENT-AND-DURABLE-REPLAY-PROTECTION.md)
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
## M1.31–M1.32 — Gateway trust boundary

Gateway identities are distinct from physical controller devices. Each gateway is registered within a tenant and owns independent public signing-key generations. A gateway-attested VerifiedDeviceSession carries the exact gateway/key generation, which is revalidated and row-locked in the same transaction as the physical device trust check, inbound effect and shared inbox completion. M1.32 requires operator authorization and proof of possession before initial key registration, stores only the public key and challenge metadata, consumes enrollment challenges atomically, and persists nonce digests for replay detection. Exact retries of the same signed assertion are idempotent; reuse with different event/content is rejected. The signed tenant and gateway-session reference must also match the tenant-bound live gateway mTLS peer. See [M1.31 roadmap](docs/roadmap/M1.31-GATEWAY-TRUST-REGISTRY-AND-SIGNING-KEY-LIFECYCLE.md) and [M1.32 roadmap](docs/roadmap/M1.32-GATEWAY-ENROLLMENT-AND-DURABLE-REPLAY-PROTECTION.md).

## Device trust boundary

AccessDevice remains the logical device registration and administrative lifecycle. DeviceTrustBinding represents one public-key identity generation for that device. It stores only an opaque external key reference and a public SHA-256 fingerprint; private keys, symmetric secrets, certificate blobs and biometric data stay outside this domain. A TRUSTED binding is necessary but not sufficient to accept an inbound event: a trusted adapter must verify the presented proof and bind it to trusted tenant/device scope. Persistence must make rotation and revocation atomic. No production event ingestion is enabled by this domain contract alone.

## Authenticated device ingestion

External controller and sensor transports must enter through `ProcessAuthenticatedAccessInboundEvent`, not the lower-level inbox processor. The gate authenticates the live connection, checks current tenant-scoped device/key trust state, binds the event's typed source-device identifier to the authenticated peer, and only then touches the shared inbox. The host still supplies the actual transport authenticator and trusted transactional event handlers; this library does not enable a production listener or claim hardware interoperability.


## TLS device transport boundary (M1.29)

The optional access-control-transport-tls-adapter resolves opaque references against the live host TLS connection, validates the X.509 chain and fails closed when certificate revocation status is REVOKED or UNKNOWN. Its identity resolver maps the validated leaf certificate to the existing device/key registration and checks the SHA-256 fingerprint of the public-key encoding. The existing AuthenticateDeviceSession use case remains responsible for authoritative tenant, device, generation and current trust-state checks.

The host must supply the TLS listener integration, live-connection registry, TLS-exporter/channel-binding evidence, CA trust anchors, CRL/OCSP provider and any gateway-to-service authentication. No TLS listener, CA, gateway, controller protocol or production interoperability is implemented by this adapter. Production ingestion remains disabled until these integrations and the M1.28 recovery/concurrency tests are verified.


## TLS-terminating gateway integration (M1.30)

The optional `access-control-transport-gateway-adapter` verifies a gateway-signed, event-bound device attestation together with the actual authenticated gateway-to-service mTLS connection. The signature covers the tenant, physical device, exact key generation and fingerprint, audience, original device connection reference, digest of the original device TLS channel binding, event ID/type, digest of the exact event bytes, nonce and bounded lifetime. A durable replay-guard port allows only a byte-identical retry of the same assertion and event; reuse of the nonce for different content is rejected.

The service-side session is bound to the current gateway-to-service TLS channel binding, while the signed assertion attests the original device-side connection. This distinction is required: the device-to-gateway TLS exporter and gateway-to-service TLS exporter are different channel bindings and must never be compared as if they were the same connection.

The host must authenticate the gateway peer using its actual mTLS connection, resolve assertions from trusted ingress state, compute the event digest from the exact received bytes, and wire the tenant-scoped gateway registry and PostgreSQL replay-guard adapter. The host still supplies operator authorization and the KMS/HSM nonce protector. The gateway itself must authenticate the original controller before signing. Forwarded headers are never identity evidence. No gateway runtime, CA, CRL/OCSP client or controller protocol is included; production ingress remains disabled until host integrations and tests are verified.


- [M1.30 — Gateway trust and end-to-end connection binding](docs/roadmap/M1.30-GATEWAY-TRUST-AND-END-TO-END-CONNECTION-BINDING.md)


## Gateway enrollment and replay controls

Gateway enrollment challenges bind tenant, operator, gateway, key ID/generation, algorithm, exact public SPKI bytes, fingerprint and a short-lived 256-bit nonce. The nonce is held only by a tenant-aware protected vault; PostgreSQL stores an opaque reference and digest. Proof verification uses a versioned, domain-separated canonical representation. Challenge consumption and gateway trust registration share one JDBC transaction. Gateway attestation replay claims are persisted atomically using a digest of the nonce; raw nonces are not stored. Replay rows are retained beyond the maximum attestation lifetime and are append-only; retention cleanup is a privileged operational task, not an automatic application delete.
