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


## Transaction-bound inbound event processing

- For JDBC inbound consumers, use `ProcessAccessInboundEventJdbc` with the shared Core `JdbcInboxCompletionPort`; do not call reactive `InboxStorePort.markHandled` after committing domain state.
- Domain receipt/effect and inbox handled transition must use the same caller-owned connection and tenant-scoped transaction.
- Concrete `JdbcAccessInboundEventHandler` implementations must use the supplied connection only; never acquire another connection, commit, or roll back.
- Keep the blocking JDBC transaction on a worker thread, never a reactive event-loop thread.
- Lease acquisition remains outside the domain transaction. Preserve at-least-once semantics, token fencing and unique tenant/event receipts; do not claim exactly-once delivery.
- Do not enable production device ingestion until trusted device authentication, tenant/object validation, source ordering and PostgreSQL recovery/concurrency tests are implemented.


## Device trust and inbound authentication

- Keep `AccessDeviceStatus` (administrative lifecycle), `DeviceOperationalState` (health/connectivity), and `DeviceTrustStatus` (cryptographic trust) separate.
- Store only public-key fingerprints and opaque protected key references in this capability. Never persist private keys, shared secrets, raw card data, PINs or biometric templates.
- Resolve devices only under the trusted tenant context. A payload tenant/device field is not an authenticated principal.
- Verify signatures over canonical, versioned event bytes using a protected KMS/HSM/device-key adapter; do not implement cryptography in domain code.
- Enforce proof-of-possession during enrollment, operator authorization, one-time challenge expiry, key rotation/revocation, nonce/sequence replay protection and transactional event receipts before production ingestion.
- Do not enable production ingestion with only a registry row or ACTIVE trust flag; require a concrete verifier and authenticated principal binding.


## Verification challenges and anti-replay (M1.10)

- A verification challenge is short-lived, single-use and bound to tenant, canonical subject, access attempt and required factor.
- Generate nonces with a cryptographically secure random source in an application/crypto adapter. Persist only a one-way cryptographic digest; never log or persist the raw nonce.
- Provider challenge references are opaque correlation values, not proof of verification.
- Verify provider signature/authenticated channel, issuer, audience, nonce digest, challenge ID, tenant/subject/attempt binding, factor, result and assertion validity before accepting evidence.
- Challenge completion and assertion/nonce consumption must be one atomic tenant-scoped transaction with a uniqueness constraint. Domain lifecycle methods alone do not prevent concurrent replay.
- Treat timeout, cancellation, expiry, duplicate consumption and provider unavailability as non-grants. Pending/incomplete verification is INDETERMINATE.
- Enforce bounded challenge lifetime and explicit clock-skew policy at the adapter boundary. Do not silently extend an expired challenge.
- Challenge delivery is an application/provider responsibility; do not put SMS, email, push, WebAuthn, biometric SDK or reader protocol code in the domain.
- Preserve idempotent completion semantics: same idempotency key and same immutable result may replay the original result; a different assertion for a consumed challenge is a conflict.


## Durable verification challenge consumption (M1.11)
- Scope challenge-consumption idempotency keys to the entire tenant operation, not merely one challenge. A tenant must not reuse one key against a different challenge; persist the key + challenge + request fingerprint in the dedicated consumption-idempotency receipt table.
- Release a newly claimed idempotency receipt if the assertion is already consumed, while preserving transaction atomicity. Do not leave a false successful claim behind.
- Schema contract tests are useful regression guards but do not replace PostgreSQL execution, RLS-role tests or concurrent integration tests.


- Register and consume challenge records only inside the active `JdbcAccessControlUnitOfWork`; the adapter must not acquire/commit a second connection.
- Use `VerificationChallengeConsumptionPort` from the application layer and its PostgreSQL adapter for atomic one-time consumption. The tenant-scoped challenge row is locked with `SELECT ... FOR UPDATE`; assertion identity and challenge consumption are protected by database uniqueness constraints.
- Pass only canonical opaque subject references (kind + reference), never names, email addresses, phone numbers or other profile data.
- The request fingerprint must be a stable cryptographic digest of the immutable verified consume request; never include raw nonce, PIN, OTP, biometric material or provider secrets in it.
- Compare nonce digests using a constant-time comparison. The adapter stores only the digest and never receives the raw nonce.
- A successful consume, assertion receipt and challenge completion must share one transaction. Any later evidence registration/application effect must be composed in that same caller-owned transaction before commit; do not treat challenge consumption alone as an access grant.
- Same idempotency key + same fingerprint may replay; same key + different fingerprint is a conflict. A consumed challenge or reused assertion under another key is not a grant.
- Keep challenge and assertion rows under forced tenant RLS. All calls require the active tenant context established by the shared unit of work.
- PostgreSQL integration tests live in `JdbcVerificationChallengeConsumptionPostgresTest` and use PostgreSQL 16 + Testcontainers with a non-owner, `NOBYPASSRLS` application role. They cover competing consumes, tenant-wide idempotency-key reuse, assertion replay, expiry, binding mismatch, rollback recovery and forced-RLS tenant isolation. Keep Docker-enabled CI required for this suite; `disabledWithoutDocker` is a local-development convenience, not a production validation pass.
