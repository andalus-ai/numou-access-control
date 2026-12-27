# Numou Access Control — Contributor and Agent Guidelines

These instructions apply to human contributors and AI coding agents.

## Before changing code

1. Read this file and the repository architecture documents, starting with the Overview, Capability Map, Domain Model and Integration Contracts.
2. Inspect the actual repository tree, build files, tests, migrations, published Numou artifacts and consumer contracts. Do not assume a Maven reactor, package layout, dependency version or CI workflow exists.
3. Search for an existing owner before adding a concept. This repository owns physical access invariants only.
4. Make one coherent milestone-sized change with acceptance criteria and evidence. Avoid speculative scaffolding and unrelated changes.

## Ownership and dependency rules

- This repository owns access-relevant facility and space topology, access points, physical-access credentials, access assignments, physical access policies and decisions, readers, controllers, locks, device state, access events and hardware/provider adapters.
- Numou Core owns shared framework and tenancy facilities. Reuse published contracts; never fork shared tenancy, tenant context, identifiers, event infrastructure or common primitives.
- Numou Identity owns canonical people, parties, organizations, profiles, addresses and contact points. Store references; do not recreate a person or organization master.
- Numou Security owns digital authentication, application authorization, security primitives and operator/service access. Do not duplicate general RBAC, sessions, password authentication or application policy engines.
- Numou Workforce owns employment, worker lifecycle, schedules and workforce assignments. Consume its public lifecycle contracts; do not become the HR source of truth.
- Customer, visitor, reservation, hospitality, workflow, notification and other capabilities are integrations, not implicit dependencies. Add them only for a demonstrated use case through stable contracts.
- Never depend on another repository's private classes, persistence entities, database tables, migrations or internal implementation.
- Domain code must not depend on HTTP, CDI/runtime wiring, ORM, message brokers, vendor SDKs, cloud SDKs, network clients or hardware libraries. Use ports and adapters.
- Avoid circular dependencies and product/application dependencies. Keep the capability independently composable.
- Do not introduce a universal credential/person/device model that conflates distinct lifecycle and security semantics.

## Physical security and safety

- Never equate application authorization with permission to unlock a physical door.
- Treat credential presentation, identity resolution, policy evaluation, decision delivery and physical actuation as distinct steps.
- Never log raw card secrets, PINs, biometric samples/templates, private keys, access tokens or other authenticators.
- Prefer opaque credential references and verification assertions over collecting biometric templates centrally.
- MFA assertions must be validated by trusted provider adapters before becoming domain evidence; never bind trusted-evidence factories to untrusted API input.
- Bind verification evidence to one tenant, canonical subject and access-attempt identifier; enforce assertion uniqueness/one-time consumption transactionally in persistence.
- Never treat a domain-level assertion ID check as durable replay prevention; concurrent/repeated requests require an atomic inbox/consumption store.
- Keep factor categories (possession/knowledge/inherence) distinct from credential and verification modalities. Do not store PINs, raw card authenticators, biometric samples/templates, OTPs or challenge responses.
- Require tenant and facility scope on commands and queries; enforce authorization server-side.
- Make credential issue, activation, suspension, revocation, replacement and expiry explicit lifecycle transitions.
- Design idempotent commands, replay protection, clock-skew handling and revocation propagation.
- Offline authorization must have bounded validity, policy versioning, revocation strategy, cache integrity and reconciliation behavior.
- Emergency egress, fire/life-safety interfaces, fail-safe/fail-secure behavior and manual overrides require explicit site-specific requirements and qualified review. Never infer life-safety behavior from a generic default.
- Treat controller/reader firmware, device identity, key provisioning, secure channels and physical tamper signals as security boundaries.
- Record actor, tenant, facility, access point, credential reference, decision reason, policy version, correlation/idempotency identifiers and event time where applicable, without exposing secrets.

## Application layer boundaries

- Keep use cases in `access-control-application`; keep policy invariants and value objects in `access-control-domain`.
- Application commands carry caller intent and idempotency metadata only. Resolve policy, assignment, credential, access-point topology, freshness, facility time zone and verification evidence from authoritative tenant-scoped sources. Never trust client-supplied scope/freshness flags or raw MFA claims.
- Execute idempotency claim, authoritative context resolution, evaluation and immutable audit append within one tenant-scoped transaction. The PostgreSQL adapter uses the shared Numou Core `platform_idempotency` table with a tenant + operation scope; do not create a local idempotency table.
- A repeated idempotency key with a different operation/policy/correlation is a conflict, not a fresh evaluation. Preserve the original audit result for valid retries. Concurrent duplicates must be serialized by the shared unique key and transaction semantics.
- The PostgreSQL adapter is synchronous JDBC and thread-bound. Do not invoke it on a reactive event-loop thread. Set `app.tenant_id` transaction-locally before repository access so PostgreSQL row-level security applies.
- Decision audit rows are append-only. Do not update or delete them; corrections must be new facts.
- Application services do not dispatch controller commands directly. A granted decision may proceed to a separately authorized actuation use case; controller acknowledgement and sensor observations remain independent facts.
- Keep persistence, HTTP, CDI, broker and hardware concerns behind ports/adapters. Do not add a runtime framework until deployment requirements and Numou conventions are verified.

## Hardware and protocol integration

- Put protocol and vendor integrations behind stable provider SPIs.
- Keep protocol-specific behavior out of domain and application policy logic.
- Do not claim support for a reader, controller, lock, biometric device or protocol until there is an implemented adapter and reproducible integration evidence.
- Evaluate OSDP (including Secure Channel) for reader-controller integration, ONVIF interfaces where applicable, and legacy Wiegand only when required. Protocol selection is an ADR backed by device and threat-model evidence.
- Do not assume a reader protocol alone secures the complete controller-to-lock path.
- Treat hardware commands as asynchronous, potentially duplicated and potentially unavailable. Model acknowledgement, timeout, retry, reconciliation and terminal failure.

## Data, events and compatibility

- Carry tenant, actor/service principal, correlation, causation and idempotency context across relevant commands and events.
- Version public API and event contracts. Prefer additive evolution and document breaking changes.
- Use durable outbox/inbox or equivalent patterns when delivery reliability requires them; never claim exactly-once delivery without evidence.
- Reuse Numou Core's published numou-event-domain and numou-reliability contracts for BusinessEvent/EventEnvelope, outbox, inbox, idempotency, relay and consumer processing. Never add Access Control-local copies of those facilities.
- For the current shared InboxStorePort API, qualify event deduplication keys with tenant identity using AccessEventInboxKey; validate envelope tenant metadata independently before handler execution.
- Append outbound events to the shared outbox in the same transaction as the originating access-state change. Keep inbound business effects and inbox completion transactionally coordinated, using shared claim-token fencing.
- Treat event delivery as at-least-once; consumers and projections must be idempotent. Preserve source occurrence and platform receipt timestamps, and prevent stale observations from overwriting newer projections.
- Separate authoritative state from projections, telemetry and device-reported observations.
- Keep access decision history append-only or otherwise tamper-evident according to the approved history design. Corrections should be new facts, not silent rewrites.
- Never expose cross-tenant identifiers or query results.

## Testing and verification

- For schedule evaluation, always use the authoritative facility IANA time zone and an explicit evaluation instant; never use host, browser, reader or user-default time zones.
- Test half-open window boundaries, overnight windows, closed-date precedence, DST gaps and overlaps, and missing/mismatched facility time-zone configuration. Document the selected ambiguity semantics.

- Unit-test domain invariants and state transitions without hardware or infrastructure.
- Test policy evaluation with allow, deny, expiry, schedule, zone, anti-passback (when enabled), tenant isolation and emergency/override cases.
- Contract-test provider SPIs and adapters; use simulators or deterministic fakes where appropriate.
- Test duplicate, delayed, reordered and lost messages; offline controller behavior; revocation propagation; clock skew; retries and reconciliation.
- Add architecture tests to enforce dependency direction and module boundaries.
- Run the narrowest relevant build and tests first, then broader CI where practical.
- Distinguish code failures from unavailable hardware, external services, Docker or dependency repositories.
- Never claim a build, test, device certification, deployment or CI pass without tool evidence.

## Change discipline

- Update architecture documents and ADRs when ownership, security posture, domain invariants, protocols or public contracts change.
- Do not add dependency versions or build plugins by guess. Align with currently published Numou conventions and verify artifact availability.
- Do not delete or relocate code without inspecting consumers and migration evidence.
- Do not weaken tests or security controls to make CI green.
- Do not merge pull requests or make destructive repository changes without explicit user authorization.
- Prefer a single coherent PR per milestone over many tiny PRs.

## Pull request checklist

A non-trivial PR must state the problem and evidence; owning capability and boundary rationale; domain/API/event/data/dependency changes; threat, privacy, physical-safety and tenant-isolation implications; tests and CI evidence; migration, rollback, operational and compatibility implications; and remaining risks.

## Transactional event publication (M1.15)
- Publish public business events only through Numou Core's shared EventEnvelope, EventTypeRegistry, JsonEventSerializer and reliability outbox contracts.
- The application depends on the shared reliability API, not the Core PostgreSQL implementation. The PostgreSQL adapter depends on the published reliability SPI and receives a host-provided JdbcOutboxAppendPort.
- Append through the active JdbcAccessControlUnitOfWork connection. Never open a second connection, commit independently, publish directly to a broker from a use case, or add a local outbox/relay/schema.
- An outbox append failure must fail the complete use-case transaction. An idempotency replay must not emit a new event.
- Register every enabled public Access Control event class in the host EventTypeRegistry. Unknown event types must fail visibly.
- Keep event IDs stable for the same immutable fact. Decision-recorded event ID equals audit ID; controller/sensor event IDs derive from tenant + source device + provider event reference.
- Delivery is at-least-once. Consumers must use shared inbox/idempotency facilities. Never claim exactly-once delivery.
- A decision event is not evidence of actuation or entry. Keep controller acknowledgement and sensor observation separate.


## Inbound event processing (M1.16)
- Consume controller acknowledgements and sensor observations only through Numou Core's shared InboxStorePort. Never add an Access Control-local inbox, lease store or retry scheduler.
- Always derive the inbox key from AccessEventInboxKey (tenant + event ID). Never use an unqualified provider event reference or bare event UUID.
- Validate trusted tenant context against envelope metadata and payload before inbox access. Reject unknown event types and mismatched event IDs.
- Acknowledge and observation handlers must authenticate device provenance, validate authoritative tenant/device/access-point/request relationships, enforce event-time ordering and write a unique (tenant_id, event_id) receipt in the same transaction as the domain effect.
- Core InboxStorePort currently uses a separate reactive Pool and cannot share the M1.14 blocking JDBC UnitOfWork connection. Do not claim inbox completion and domain mutation are atomic. The domain receipt is mandatory to make redelivery safe after a crash between domain commit and inbox markHandled.
- Use lease-token-fenced markHandled and release claims on handler failure. Treat failed lease completion as retryable.
- Never infer door opening, person passage or entry from a controller acknowledgement. Sensor state remains independent evidence.
- Do not enable production ingestion until concrete trusted device handlers and PostgreSQL recovery/concurrency tests are present.


## Transaction-bound inbound processing (M1.18)

- Prefer `ProcessAccessInboundEventTransactionally` for new JDBC-backed consumers. The older reactive `ProcessAccessInboundEvent` and `AccessInboundEventHandler` are compatibility APIs and must not be represented as atomically completing domain effects and inbox state.
- M1.18 depends on Numou Core PR #2201, which introduces `JdbcInboxCompletionPort` and `JdbcInboxCompletionAdapter`. Do not merge or publish the dependent Access Control change until the Core SPI and adapter are merged and resolvable.
- Use Core's reactive `InboxStorePort` only for arrival recording and lease acquisition; use the transaction-bound completion port for completion inside the same JDBC transaction as domain effects.
- JDBC processing must run on a worker thread, never on a reactive event-loop. `ProcessAccessInboundEventTransactionally` performs this offload.
- Host handlers implement `JdbcAccessInboundEventHandler`, use only the supplied connection for database effects, and must not commit, roll back, close the connection or perform network/hardware/broker side effects inside the transaction.
- The adapter must roll back all domain writes when the shared inbox claim token is no longer current. A failed transaction releases its lease through the shared reactive inbox.
- Lease acquisition is separate from the processing transaction. Claim fencing plus transaction-bound completion provides at-least-once, idempotent processing; do not claim exactly-once delivery.
- Keep trusted device authentication, tenant/device/request/access-point validation, event ordering and source watermarks inside concrete host-owned handlers. Do not enable production ingestion until these exist and are tested.

## Device trust lifecycle (M1.19)

- AccessDevice remains the logical device registration; DeviceTrustBinding represents one key generation associated with it.
- A key reference is an opaque handle into an external KMS/HSM/secret or certificate store. A fingerprint is public metadata only. Never store private key bytes, symmetric secrets, bearer tokens or raw biometric material.
- A TRUSTED binding records administrative trust state, not proof of possession. A trusted adapter must verify cryptographic proof against the registered public identity for each authenticated channel/session.
- Inbound device identity must be derived from verified transport/proof and trusted tenant context, never from a payload-supplied device ID, fingerprint or key reference alone.
- Device registration ACTIVE and key binding TRUSTED are separate gates; both must be satisfied before event acceptance.
- Key rotation must be an atomic tenant-scoped persistence operation: stage a new generation, prove possession, activate it, and retire/revoke the prior generation according to an explicit overlap policy. Enforce unique generation and at most one active trusted generation unless an approved multi-key overlap policy exists.
- Revocation and device suspension must take effect before further event acceptance; define cache invalidation and bounded propagation before distributed/offline ingestion.
- Keep enrollment, certificate validation, challenge/signature verification, secure-channel setup, key custody and rotation scheduling in trusted adapters or dedicated provisioning services.


## Device enrollment and proof of possession (M1.20)

- Enrollment is a distinct ceremony from AccessDevice registration. Do not create a duplicate device registry.
- Require host/Numou Security operator authorization at both challenge issuance and completion. Store only an opaque actor reference; do not add local RBAC or identity records.
- Bind every challenge to trusted tenant, registered device, candidate key reference/fingerprint, monotonically managed key generation, initiating operator and a short expiry.
- Generate at least 256 bits of unpredictable nonce material using a CSPRNG. Return the raw nonce once; persist only its digest and an opaque, short-lived nonce reference. Never log or store raw nonce material in the Access Control database.
- Verify a canonical, domain-separated challenge containing challenge ID, tenant, device, key fingerprint, generation and expiry. The verifier must resolve nonce material through its protected opaque reference and verify proof against the candidate public identity.
- Consume a challenge with a conditional tenant-scoped update and insert the TRUSTED DeviceTrustBinding in the same database transaction. Concurrent completion must allow at most one winner; rollback must restore both operations.
- Do not mark a binding trusted based on an operator action, fingerprint, payload field or domain object construction alone. A concrete trusted verifier must validate device proof of possession.
- Never persist private keys, symmetric secrets, signatures, raw nonce values or biometric samples/templates. Use KMS/HSM or protected device-key custody.
- No production enrollment or inbound event ingestion until concrete crypto/random/persistence adapters, tenant RLS, concurrency and rollback tests, and revocation propagation are implemented.


## PostgreSQL device enrollment persistence (M1.21)
- Persist enrollment challenges and DeviceTrustBinding rows only through the shared JdbcAccessControlUnitOfWork; do not open a second connection inside a use case.
- JdbcAccessControlUnitOfWork implements DeviceEnrollmentTransaction. All challenge repository reads/writes and trust-binding inserts require an active transaction with the matching trusted TenantId.
- Challenge issuance must insert inside a tenant-scoped transaction. Completion may load a challenge in a short read transaction, perform cryptographic proof verification outside the DB transaction, then conditionally consume and insert the trusted binding in one write transaction.
- Consume only with a conditional UPDATE matching tenant, challenge ID, PENDING state, issued_at <= server time and expires_at > server time. Concurrent callers must yield one winner.
- Never use an expired-PENDING partial unique index to block a new enrollment; expired challenges can remain pending until cleanup. Enforce key-generation uniqueness and at most one TRUSTED generation per tenant/device in the trust-binding table.
- DeviceTrustBinding persistence accepts only TRUSTED domain values produced after proof verification. It must not accept caller-supplied key fingerprints as proof.
- Apply the versioned migration after the existing V1 migration. Runtime DB credentials must be non-superuser and must not have BYPASSRLS; test RLS using a least-privileged role.
- Keep all persistence tenant-scoped and preserve transaction rollback across challenge consumption and trust insertion. Run JDBC work on worker threads, never reactive event loops.
- Do not enable production enrollment until concrete nonce-vault/CSPRNG and KMS/HSM verification adapters, authenticated device transport, rotation/revocation controls and integration evidence exist.


## Enrollment cryptographic adapter (M1.22)
- Use the crypto adapter only through the application ports EnrollmentChallengeMaterialProvider and DeviceEnrollmentProofVerifier.
- SecureRandomEnrollmentChallengeMaterialProvider generates 256-bit nonce material and delegates raw nonce custody to the host EnrollmentNonceVault. Never replace the vault with process-local memory in a multi-instance or production deployment.
- JcaDeviceEnrollmentProofVerifier uses a host-configured JCA signature algorithm and EnrollmentPublicKeyResolver. Never accept an algorithm, public key, certificate or key reference as authoritative merely because it appears in an enrollment request.
- The protocol-v1 canonical encoding in CanonicalEnrollmentChallenge is a wire contract. Preserve domain separation, field order, length-prefixing, UTF-8 encoding and epoch-millisecond timestamps. Incompatible changes require a new protocol version.
- The host vault must tenant-bind opaque references, enforce expiry, return a fresh caller-owned nonce buffer, protect data at rest and clear transient copies. The host key resolver must bind the resolved key to the authenticated enrollment session and registered device.
- Algorithm choice is per deployed device capability and cryptographic policy. Do not assume Ed25519 or any other algorithm is supported by all readers/controllers.
- The verifier does not provide certificate-path validation, mTLS/session binding, KMS/HSM custody, revocation propagation or hardware interoperability. Keep production enrollment and inbound ingestion disabled until those controls and end-to-end tests exist.


## Authenticated device sessions (M1.23)
- Build TransportConnectionContext only from the live server-side transport handshake. Never deserialize it from request payloads or trust client-supplied device identity headers.
- DeviceTransportAuthenticator is a host security boundary: validate certificate chain/trust anchors, EKU/key usage, validity, revocation, tenant/device mapping and session/channel binding before returning AuthenticatedDevicePeer.
- AuthenticateDeviceSession requires a trusted tenant context, verifies the peer's channel-binding reference equals the current connection's reference, then loads the canonical registration and exact key generation through a tenant-scoped DeviceSessionTrustStateRepository.
- Require AccessDeviceStatus.ACTIVE and DeviceTrustBinding.isTrustedAt(now), including exact key reference, fingerprint and generation match. Do not rely on cached state without a documented bounded revocation propagation policy.
- VerifiedDeviceSession is an in-process short-lived assertion, not a bearer token or client DTO. Downstream handlers must validate its expiry and compare its channel-binding reference with the current live connection on every event.
- If TLS terminates at a gateway, authenticate the gateway-to-service hop and protect the original peer identity assertion against header spoofing, replay and substitution. Strip untrusted identity headers at the edge.
- This contract does not implement TLS, certificate path validation, OCSP/CRL, device protocol or hardware support. Do not enable production ingestion until a concrete host adapter and replay/order/transactional recovery tests exist.


## Authenticated inbound device event gate (M1.24)
- External controller and sensor ingress must invoke `ProcessAuthenticatedAccessInboundEvent`; do not expose `ProcessAccessInboundEventTransactionally` directly to an untrusted network adapter.
- Authenticate the live server-side transport and load current tenant-scoped device/key trust state before inbox arrival or claim.
- Bind `ControllerAccessAcknowledged.controllerDeviceId` or `AccessPointStateObserved.sourceDeviceId` to the authenticated `VerifiedDeviceSession.deviceId`. Payload identity is a comparison target only, never authentication evidence.
- Re-check the session lifetime and channel-binding reference against the current live connection for every event.
- Reject tenant/source mismatch, inactive device, non-trusted/expired key and unsupported event before touching inbox state.
- Preserve the shared Core inbox and the JDBC atomic domain-effect + inbox-completion transaction. No local inbox, lease table or transaction manager.
- Downstream JDBC handlers still validate authoritative request/access-point relationships, source sequence/watermarks and domain-side replay receipts in the same transaction.
- Do not add caching without a documented revocation SLA, invalidation path and tests. Keep production ingress disabled until concrete transport, nonce custody, key custody, trusted handler and end-to-end recovery adapters are deployed and verified.


## Persistent device registry and session trust resolution (M1.25)

- `AccessDevice` is the canonical physical-device registration; persist it through the application `AccessDeviceRepository` port. Do not create a second device registry in the crypto, transport or integration modules.
- Persist registrations and resolve them only inside the active `JdbcAccessControlUnitOfWork` tenant transaction. The adapter must call `currentConnection(tenantId)`; never open an independent connection or trust a tenant ID from the device payload.
- `DeviceTrustBinding` remains the only key-generation trust record. Implement `DeviceSessionTrustStateRepository` by joining the canonical device row to the exact tenant/device/key-generation binding in one query.
- A missing device, missing generation or cross-tenant lookup must return empty. Preserve DRAFT, SUSPENDED and RETIRED device states and PENDING_VERIFICATION, SUSPENDED and REVOKED key states; never normalize them to ACTIVE/TRUSTED.
- Keep device status and key status as independent gates. `AuthenticateDeviceSession` requires ACTIVE registration and a key binding that is TRUSTED at the current instant.
- Apply V4 after V1–V3. RLS must be enabled and forced. Runtime credentials must not be superuser or BYPASSRLS.
- The V4 foreign key is initially NOT VALID only to preserve legacy trust-binding rows created before registration persistence existed. New/changed rows are still checked. Reconcile legacy orphan bindings before validating the constraint.
- Do not persist private keys, symmetric secrets, certificate blobs, raw nonce material, biometric templates or bearer session tokens. Keep key custody in host KMS/HSM/certificate systems.
- Saving a device registration is not operator authorization. Enforce operator/service permissions through Numou Security at the application command boundary.
- Keep JDBC work on worker threads, never reactive event loops. Add PostgreSQL tests for tenant RLS, exact key generation, missing registration, lifecycle states and FK enforcement.


## Atomic device key lifecycle (M1.26)

- Keep `DeviceTrustBinding` as the single source of truth for a device key generation. Do not add a second key registry or session store.
- Rotation must use the existing enrollment challenge, operator authorization and proof-of-possession verifier. Never trust a fingerprint or operator command as proof of key possession.
- Verify proof outside the write transaction, then re-check challenge expiry and consume it conditionally inside the transaction.
- In one `JdbcAccessControlUnitOfWork` transaction, consume the challenge, compare-and-set the old TRUSTED generation to REVOKED, insert the next TRUSTED generation and append immutable lifecycle audit. Any failure must roll back every step.
- Require the next generation to be exactly current generation + 1. Keep the partial unique index allowing at most one TRUSTED generation per tenant/device. Do not add overlapping trusted keys without an approved overlap policy and changed uniqueness invariant.
- Use `SELECT ... FOR UPDATE` and conditional expected-status updates; concurrent rotations must have one winner. Do not implement read-then-write transitions without compare-and-set.
- Suspension, resumption and revocation must be explicit legal domain transitions, authorized by Numou Security, and recorded with actor, reason, previous/resulting generation and status, tenant and event time.
- Lifecycle audit is append-only, tenant-RLS protected and written in the same transaction as its state change. Corrections are new facts.
- Resume must not bypass the one-TRUSTED-generation invariant. If another generation is trusted, fail and require a deliberate rotation/reconciliation path.
- Re-read authoritative device/key state for every authenticated inbound event. Do not add a cache until invalidation and a bounded revocation SLA are implemented and tested.
- Keep KMS/HSM key custody, certificate validation/revocation, nonce custody and controller transport outside domain persistence. Never store private keys, raw nonces, signatures, certificate blobs, biometric templates or bearer sessions.
- Apply V5 after V4. Runtime database credentials must be non-superuser and must not have BYPASSRLS. Run JDBC on worker threads, never reactive event loops.


## Per-event authenticated device session enforcement (M1.27)

- A successful transport handshake is not a durable authorization grant. Every controller acknowledgement and sensor event must revalidate the exact tenant/device/key-generation state.
- Use `ExecuteAuthenticatedDeviceEvent` around the complete inbound domain effect. Do not call it as a preflight check and then execute the effect after its transaction returns.
- The callback must use the caller-owned `JdbcAccessControlUnitOfWork` connection; it must not acquire another connection, commit or roll back.
- The PostgreSQL `DeviceSessionTrustStateRepository.findForEvent` implementation locks both the canonical device row and exact trust-binding row with `FOR SHARE` until the event transaction commits. A concurrent device/key suspension or revocation must wait; events serialized after the lifecycle commit must fail closed.
- Verify the session expiry and live TLS channel-binding reference on every event. Re-check device ACTIVE status, exact generation, fingerprint and TRUSTED-at-current-time state inside the transaction.
- Do not cache positive trust decisions or rely on asynchronous invalidation for correctness. Any future distributed cache is only an acceleration layer and requires a documented revocation SLA, invalidation/reconciliation path and fail-closed behavior when freshness cannot be established.
- Event receipt/inbox completion, domain mutation and session trust check must remain in the same transaction where the shared reliability integration supports it. Preserve at-least-once delivery and tenant-qualified event receipts.
- A denied stale session must not mutate domain state, mark the event handled or acknowledge successful processing. Release/retry the inbox claim according to the shared Core lease contract.
- This gate does not solve offline-controller policy; offline authorization requires bounded credential/session validity and a site-specific fail-safe policy.


## Mandatory inbound session gate integration (M1.28)

- The production ingress chain is `ProcessAuthenticatedAccessInboundEvent` -> `ProcessAccessInboundEventTransactionally` -> `AccessInboundEventTransaction` -> `JdbcAccessInboundEventTransaction`.
- Never route production controller/sensor events through the deprecated reactive `ProcessAccessInboundEvent` path. It does not provide the transaction-bound session trust gate.
- The authenticated ingress must pass the server-created `VerifiedDeviceSession` and the current live connection's channel-binding reference all the way to the transaction adapter. Never accept either value from an event payload or remote request.
- `JdbcAccessInboundEventTransaction` must invoke `ExecuteAuthenticatedDeviceEvent` around the complete handler effect and `JdbcInboxCompletionPort.markHandled`. The gate owns the tenant JDBC transaction; do not open a nested transaction.
- The gate's `findForEvent` must lock the canonical device and exact trust-generation rows until the transaction commits. The event handler must use the same active connection and must not commit, roll back, or open a second connection.
- If trust validation, handler execution or inbox completion fails, the entire JDBC transaction rolls back and the reactive coordinator releases the inbox lease. A failed or stale session must never mark the event handled.
- Every event type added to the authenticated transport must expose an authenticated source-device identity and be checked against the verified session before inbox arrival.
- Keep the compatibility reactive handler deprecated and unavailable to production transport wiring.


## TLS device transport boundary (M1.29)

- The optional access-control-transport-tls-adapter is a JDK-only adapter over application ports. Keep TLS framework, gateway, CA, KMS/HSM and vendor/controller SDK dependencies out of domain and application modules.
- Resolve transport references against the actual live server-side TLS connection. Reject closed, replaced or mismatched connections. Never construct peer certificate evidence, connection identity or channel binding from request headers, query parameters or event payloads.
- Bind the certificate-chain reference, connection reference and channel-binding reference to the same live connection. The channel binding must be produced by the TLS stack (preferably an exporter) and must be checked again against the current connection at event processing time.
- Validate the X.509 path against deployment-configured trust anchors, certificate validity, client-auth EKU, digitalSignature key usage and revocation status. REVOKED and UNKNOWN revocation results both fail closed. Do not silently fall back to soft-fail or stale cached revocation state.
- Resolve the validated leaf certificate to an existing tenant/device/key-generation registration. Its public-key SHA-256 fingerprint must equal the registered DeviceKeyFingerprint. AuthenticateDeviceSession remains responsible for authoritative tenant, device, exact key-generation and current trust-state checks.
- Do not create a second device registry, certificate lifecycle aggregate or key-generation store. Reuse DeviceTrustBinding and the existing atomic rotate/suspend/resume/revoke use cases. CA issuance and certificate distribution remain deployment/provider responsibilities until a separately approved lifecycle contract exists.
- A gateway-terminated TLS deployment must authenticate the gateway-to-service hop and convey an authenticated, integrity-protected binding to the original peer connection. Strip untrusted forwarded identity headers. Never treat a gateway header as proof of device identity.
- Keep ProcessAuthenticatedAccessInboundEvent and the M1.28 transaction-bound per-event trust gate mandatory. A TLS handshake is not a substitute for per-event trust revalidation and inbox/domain atomicity.
- No offline authorization, certificate soft-fail, listener, controller protocol, or production-ready claim is implied by this adapter. Offline behavior needs a separately approved bounded site policy and reconciliation design.


## Trusted gateway transport boundary (M1.30)

- A TLS-terminating gateway is a separate principal. Authenticate its actual service-side mTLS connection and map the peer certificate to an active gateway registration; do not trust X-Forwarded-*, client-certificate headers, arbitrary metadata or a gateway ID supplied by the request.
- The gateway must sign a versioned, domain-separated attestation binding gateway ID/key ID, audience, tenant, device, exact device key reference/fingerprint/generation, original device connection reference, digest of the original device TLS channel binding, event ID/type, digest of the exact received event bytes, nonce and bounded issued/expiry times.
- The host must construct TransportConnectionContext from its live server-side connection and exact event bytes. It must resolve the gateway peer and signed assertion from trusted connection/request state, never deserialize the assertion from untrusted forwarding headers.
- The gateway assertion is verified against an authoritative gateway signing-key registry. Restrict algorithms to approved asymmetric signatures; do not accept shared HMAC secrets as gateway identity proofs.
- The attestation audience must equal this service's configured audience. The assertion must match the authenticated gateway peer, current service-side channel binding, exact event ID/type/payload digest and maximum lifetime. Reject unknown keys, expired/future assertions and any mismatch.
- GatewayAttestationReplayGuard must be a durable atomic store keyed by tenant, gateway identity and nonce digest. The PostgreSQL adapter stores nonce digests rather than raw nonces. Permit SAME_ASSERTION only for the exact same signed assertion and event (safe retry through the shared inbox); reject nonce reuse with different content. Replay rows must be retained beyond the maximum assertion lifetime and clock skew. Expired assertions must not be accepted merely because a replay row was purged.
- The VerifiedDeviceSession channel binding for gateway deployments is the live gateway-to-service channel binding. The signed assertion separately attests the original device connection and its TLS channel-binding digest. This keeps M1.28's current-connection comparison meaningful without pretending the device's original TLS exporter is the service-side exporter.
- The existing AuthenticateDeviceSession must still validate tenant, device, exact key generation and current trust state. Every event must still pass the M1.28 row-lock gate in the same transaction as domain effects and shared inbox completion.
- The gateway's attestation signature is only as trustworthy as the gateway's own device-side authentication. The gateway must verify original controller mTLS/certificate status and device registration before signing. This repository does not implement that gateway runtime.
- Never accept a forwarded identity header as a fallback if the attestation, gateway mTLS peer, replay guard or event binding is missing. Fail closed.


- The gateway transport adapter is optional and separate from direct TLS transport. Its event-bound authenticator requires `TransportConnectionContext` to carry event ID/type and a SHA-256 digest of the exact received event bytes; ingress code must bind those values to the decoded event envelope. Never accept those fields from client-controlled metadata.
- Keep the gateway assertion signature canonicalizer versioned and domain-separated. Any schema or canonical encoding change requires a new protocol version; do not silently change V1 field order or encoding.
- The gateway attestation replay guard is a mandatory durable host port. An in-memory/no-op implementation is not production-safe. SAME_ASSERTION is allowed only for exact assertion digest and event ID; different content under the same gateway nonce is a replay.
- A gateway attestation is not a bearer session. Its expiry must be short and no longer than the authenticated gateway connection. The service-side verified session remains bound to the current gateway-to-service channel binding and must be revalidated on every event by the M1.28 transaction gate.


## Gateway principal and signing-key trust

- A gateway is a distinct transport principal, not an AccessDevice and not a device-key generation. Keep gateway identity and key lifecycle separate from controller identity.
- Gateway registrations and signing keys are tenant-bound. Resolve keys using the attested tenant plus gateway ID and key ID; never perform a global gateway-key lookup.
- Only a currently TRUSTED key on an ACTIVE gateway may verify an attestation. Carry the exact gateway ID, key ID and generation from trusted ingress into the server-created VerifiedDeviceSession.
- Every gateway-attested event must revalidate and lock the exact gateway/key rows in the same tenant JDBC transaction as the device trust check, business effect and inbox completion. Configure ExecuteAuthenticatedDeviceEvent with both device and gateway trust repositories. If gateway identity is present but the gateway trust repository is absent, fail closed.
- Key lifecycle changes are compare-and-set operations with immutable audit provenance. A revoked generation is terminal; rotation uses a strictly increasing generation. Suspend/revoke operations must serialize against event processing through the same row locks.
- Persist only public SubjectPublicKeyInfo, algorithm, fingerprint and lifecycle metadata. Private signing keys belong in a KMS/HSM or gateway secure hardware, never this database.
- The host must authorize gateway enrollment operators and verify proof of possession before calling registry registration. The registry is not itself an enrollment ceremony or operator authorization mechanism.
- Gateway signing-key replay protection remains a separate durable requirement. Do not interpret a valid signature or trust row as replay protection.


## Gateway enrollment and replay lifecycle (M1.32)

- A gateway signing key becomes TRUSTED only after an authorized operator initiates a tenant-scoped enrollment challenge and the gateway proves possession of the private key corresponding to the exact proposed public SPKI.
- The challenge binds tenant, gateway ID, key ID, initial generation, key algorithm, public-key fingerprint and exact SPKI bytes, operator reference, nonce digest/reference, issue time and expiry. Never accept a caller-substituted key at completion.
- Use a CSPRNG nonce with at least 256 bits of entropy. The raw nonce is returned once and held only in a tenant-aware protected vault; persist only an opaque nonce reference and SHA-256 digest. Vault resolution must return a caller-owned byte-array copy because the verifier zeroes it after use.
- The proof encoding is versioned, length-prefixed and domain-separated. Never sign ad-hoc JSON or depend on serializer field order. Signature algorithm is deployment configuration with an explicit asymmetric allowlist, not request input.
- Re-authorize the operator at completion. Verify proof outside the write transaction, recheck challenge expiry, then consume the challenge and register the gateway/key/audit in the same tenant JDBC transaction. A failed key registration must roll back challenge consumption. Host endpoints must rate-limit challenge issuance and failed proof attempts by tenant, gateway and operator; do not permit unlimited offline guessing or challenge flooding.
- PostgreSQL challenge rows permit only PENDING -> CONSUMED; challenge binding fields are immutable. A challenge is single-use under concurrent completion. Privileged cleanup may delete only expired challenges.
- GatewayAttestationReplayGuard is an application port with a PostgreSQL implementation. Key claims by tenant + gateway + SHA-256(nonce); store event ID and exact assertion digest. SAME_ASSERTION is allowed only for identical event and assertion bytes; any changed content is REPLAY.
- Do not persist raw gateway nonces. Replay claims are append-only and retained beyond the maximum two-minute assertion lifetime plus allowed clock skew. Cleanup, if operationally required, must be a privileged bounded maintenance operation after retain_until; never expose deletion through normal application APIs.
- Bind the signed gatewaySessionReference to the live authenticated gateway mTLS peer. Matching only gateway ID and channel binding is insufficient; a valid attestation from a different live gateway session must be rejected.
- This milestone does not provide a production nonce-vault/KMS implementation, operator authorization adapter, gateway runtime, key generation/distribution, or maintenance scheduler. Host deployment must supply and test those boundaries before enabling production gateway ingress.
