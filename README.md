# Numou Access Control

Numou Access Control is the physical access-control capability for the Numou ecosystem. It models facilities, spaces, access points, credentials, policies, authorization decisions, access devices, controllers and auditable access events.

It is designed for standalone deployments, modular monoliths and distributed applications. It is not an ERP-only feature and does not replace Numou Identity or Numou Security.

## Status

**Milestone:** M1.29 — Production device transport and certificate lifecycle boundary.  
**Implementation status:** M1.28 provides a transaction-bound per-event trust gate. M1.29 adds an optional host-integrated X.509 mutual-TLS adapter: live-connection evidence resolution, PKIX chain validation against deployment trust anchors, client-auth EKU and digital-signature key-usage checks, fail-closed certificate revocation status, certificate public-key fingerprint binding and a mapping SPI to the existing tenant-scoped device/key registry. This is a transport adapter, not a listener, CA, OCSP/CRL client, gateway or controller implementation. Production ingestion remains disabled until those host integrations and automated recovery/concurrency tests are verified.

## Ownership

| Concern | Owner |
|---|---|
| Shared runtime, tenancy primitives and framework facilities | [Numou Core](https://github.com/andalus-ai/numu) |
| People, organizations and canonical identity references | [numou-identity](https://github.com/andalus-ai/numou-identity) |
| Digital authentication, application authorization and security primitives | [numou-security](https://github.com/andalus-ai/numou-security) |
| Employment, worker lifecycle, shifts and assignments | [numou-workforce](https://github.com/andalus-ai/numou-workforce) |
| Physical spaces, access points, credentials, physical access policy and decisions, devices, controllers and access history | **This repository** |

This repository owns physical access decisions. It must not recreate people, identity, tenant, workforce or general digital authorization masters.

## Architecture

- access-control-domain: physical access domain invariants and value objects.
- access-control-application: use cases and ports; no transport framework or vendor SDK dependency.
- access-control-postgres-adapter: tenant-scoped PostgreSQL persistence and transaction coordination.
- access-control-crypto-adapter: enrollment proof verification and challenge material generation.
- access-control-transport-tls-adapter: optional X.509/mTLS peer validation boundary. It depends on application contracts and the JDK only.

Transport adapters must use the existing AuthenticateDeviceSession and ProcessAuthenticatedAccessInboundEvent flows. The TLS adapter does not bypass authoritative device/key lookup or the M1.28 transaction-bound per-event gate.

## Device trust boundary

AccessDevice remains the logical device registration and administrative lifecycle. DeviceTrustBinding represents one public-key identity generation for that device. It stores only an opaque external key reference and a public SHA-256 fingerprint; private keys, symmetric secrets, certificate blobs and biometric data stay outside this domain. A TRUSTED binding is necessary but not sufficient to accept an inbound event: a trusted adapter must verify the presented proof and bind it to trusted tenant/device scope. Persistence must make rotation and revocation atomic. No production event ingestion is enabled by this domain contract alone.

## Authenticated device ingestion

External controller and sensor transports must enter through ProcessAuthenticatedAccessInboundEvent, not the lower-level inbox processor. The gate authenticates the live connection, checks current tenant-scoped device/key trust state, binds the event's typed source-device identifier to the authenticated peer, and only then touches the shared inbox. The host still supplies the actual transport authenticator and trusted transactional event handlers.

The TLS adapter's LiveTlsConnectionEvidenceResolver must resolve opaque references against the actual live connection and reject closed or replaced connections. channelBindingReference must originate from the TLS implementation (preferably a TLS exporter), not a caller-controlled header. The certificate identity resolver must map the validated leaf certificate to an authoritative device registration. The adapter independently checks that the registered DeviceKeyFingerprint equals SHA-256 of the leaf public-key encoding; the application use case then rechecks tenant, device, exact generation and current trust state.

## Planned capability areas

Facility and space topology; access points; credential lifecycle; access assignments; policy and decision engine; readers and controllers; device state; visitor access; access events and audit; monitoring; provider integrations; offline authorization and synchronization.

These are architectural capability areas, not a claim that implementation modules already exist.

## Development

Read AGENTS.md and the architecture documents before adding code. Inspect actual Numou Core and capability contracts before selecting dependencies or build versions. Reuse the shared event envelope, reliability ports, serializer, outbox schema, inbox and relay. Never add a capability-local outbox or relay. Do not invent artifact coordinates, APIs, protocols, device support or test results.

M0 deliberately establishes ownership and contracts before selecting a production build topology or implementing vendor integrations.
