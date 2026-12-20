# Domain Model

## Physical topology

Site → Building (optional) → Floor (optional) → Zone (nestable) → Space/Room → Access Point → entry/exit point, reader(s), controller association, lock/actuator and door/position sensor(s).

A room is a space; a door is a physical boundary; an access point is a logical controlled interaction with that boundary. They are not interchangeable. A room can have multiple doors, a door can have entry and exit points, and one point may have multiple readers or verification factors.

The model must also support gates, turnstiles, elevators, parking barriers and other controlled boundaries without forcing them into a room-only abstraction.

## Access point configuration and observation

An access point is a tenant-scoped logical controlled boundary associated with a facility and one of its spaces. It has an explicit type (door, gate, turnstile, vehicle barrier or elevator reader), travel direction and administrative lifecycle (draft, active, suspended or retired). The application boundary must validate facility/space membership in the same tenant-scoped operation; the access-point entity does not duplicate or own facility topology.

Release behavior classification is explicit site configuration (fail-safe, fail-secure, site-engineered or not applicable). No universal default is valid. This metadata is not a hardware command and does not replace qualified life-safety design or emergency-egress requirements.

Administrative lifecycle is distinct from observed physical state. Door contact (open/closed/unknown), lock actuator (locked/unlocked/unknown) and operational condition (normal/held-open/forced-open/fault/unknown) are separate observations. Observations require source, timestamp and freshness handling when the telemetry model is introduced. They must never be inferred from an authorization grant or controller acknowledgement.

Reader/controller associations are separate device relationships. One access point may have multiple readers; reader attachment, protocol behavior, actuation and telemetry are deliberately outside this domain entity.

## Principal and subject references

An access subject is an external person, organization, service or other approved principal reference. The authoritative identity remains in its owning capability. A subject reference must be scoped by tenant and carry an explicit subject type and issuer/namespace where identifiers are not globally unique.

A credential is assigned to a subject; it is not itself the person and must not become the canonical identity record.

## Credential concepts

Credential categories are extensible and must not be conflated:
- Physical card/fob, including supported RFID/NFC technologies.
- Mobile credential, for example NFC or BLE-based presentation.
- QR credential, including single-use or time-bounded forms.
- PIN/code credential.
- Biometric verification reference/assertion (fingerprint, face, iris or other modality).
- External credential reference managed by an integrated PACS.

A credential lifecycle should model at least provisioned, active, suspended, revoked, expired and replaced. Exact transitions, reason codes and reactivation rules must be explicit. Secret material is never exposed in ordinary API responses or logs.

Multi-factor requirements belong to policy and verification orchestration, not to a universal credential enum. Factor categories (possession, knowledge, inherence) are separate from methods (card/fob, mobile, PIN, biometric verifier, one-time code).


## Credential registration and lifecycle

A credential is a tenant-owned registration associated with one canonical subject through `AccessSubjectRef`. The reference may identify a person or organization, but Identity remains the source of truth. Credential type (physical card, mobile, QR, PIN, biometric assertion or external) is independent of the reader or presentation device that accepts it.

Credential verification material is represented only by an opaque `CredentialMaterialRef` pointing to a protected provider/vault record. The domain must not persist raw card identifiers where they act as authenticators, PINs, biometric samples/templates, private keys, bearer tokens or other replayable secrets. Provider adapters own secure enrollment and verification.

A credential has a required valid-from instant and optional expiry. All temporal decisions receive an explicit instant from the application; domain entities never read the system clock. Only an active credential within its validity interval is usable. Provisioned and suspended credentials may be activated only within that interval. Revoked, expired and replaced credentials are terminal.

Replacement is an explicit one-way transition that records the replacement credential identifier. The application must provision and verify the replacement before transitioning the old credential; the entity does not claim that external provisioning succeeded. Tenant/subject consistency, uniqueness, issuer scoping, anti-cloning controls and authorization are enforced by application and persistence boundaries.

The credential itself is not an access assignment. Facility/space/access-point scope, schedule, sponsor, purpose, approval and assignment revocation belong to the subsequent assignment capability. A credential may be presented at multiple compatible readers, subject to policy and assignment checks.

## Access assignment

An assignment links a subject reference to one or more credentials and a permitted scope, optionally constrained by schedule, purpose, sponsor, validity interval and approval state.

Assignments must support revocation independently of the person's lifecycle. A single person may have several credentials, and one credential must not silently represent several subjects unless a specifically modeled shared-credential use case permits it with audit and risk controls.


## Access assignments and physical scope

An access assignment binds one registered credential (and therefore its canonical subject) to one explicit physical scope: an entire facility, a space within a facility, or a specific access point. The assignment copies the subject and credential identifiers from the authoritative credential; callers cannot silently assign a credential to another subject. Its tenant must be explicitly supplied and match the credential tenant.

Scope factories validate active facility/access-point state and space membership using the supplied aggregate snapshot. These checks are useful domain guards, not a substitute for transactional application checks: commands must reload authoritative records under tenant scope and revalidate ownership, facility topology, lifecycle and caller authorization before persistence or activation.

Assignment validity must be contained within credential validity. An assignment becomes active only when the same referenced credential is active and usable at the supplied instant. An effective assignment still does not itself grant access: policy evaluation must combine assignment, credential, access point, schedules, direction and other configured controls. Assignment revocation is independent of the credential lifecycle.

Schedules, facility time zones, visitor sponsorship, purpose, approval, anti-passback and emergency overrides require explicit policy semantics and are not implied by this base assignment model.

## Policy and decision

Policy inputs can include tenant, site, zone, room and access point; subject and credential status; access assignment and validity interval; time zone and schedule window; required factors and verification result; direction and anti-passback state when configured; escort, occupancy or capacity constraints when explicitly enabled; threat state, emergency mode and site-specific override rules; policy version and data freshness.

Policy evaluation must be deterministic for a fixed input snapshot and policy version. Return a decision outcome, stable reason codes, policy version, evaluation time and safe diagnostic metadata. Do not return secrets or unnecessary personal data.

A grant is permission to request actuation; it is not evidence that the door unlocked or opened. Actuation command and physical observation have separate lifecycle and event records.

## Device concepts

Separate logical device identity from physical model/manufacturer and from provider adapter. Model reader, controller, lock/actuator, door sensor, gateway and biometric verifier as distinct roles. A single physical unit may implement multiple roles, but those capabilities must be explicit.

Device state should distinguish desired configuration, last acknowledged configuration, observed state, connectivity/health and synchronization status. A reported state is not automatically authoritative.

## Device registration and reader association

A registered physical device has a stable access-device identifier, facility scope, administrative lifecycle and an explicit set of capabilities. Capabilities include reader, controller, lock actuator, door sensor, gateway and biometric verifier. A single physical unit may expose several roles, but those roles are declared individually rather than inferred from its product name.

Reader-capable devices declare one or more presentation modes (card, NFC, BLE, QR, PIN, mobile credential or biometric assertion). Non-reader devices cannot declare reader presentation modes. A biometric assertion is a verification result/reference; raw biometric samples and templates are not part of this model.

A reader attachment links a reader-capable device to an access point and records its logical position (entry side, exit side or shared). Multiple readers may attach to one access point. Attachment creation checks facility equality and endpoint lifecycle; the application transaction must additionally enforce tenant scope, authoritative existence, caller authorization and any uniqueness rules.

Device administrative lifecycle (draft/active/suspended/retired) is distinct from operational observation (online/offline/degraded/fault/unknown). Connectivity is time-sensitive telemetry and requires source, observation time and freshness semantics before it can drive operational decisions. Registration does not prove device authenticity, secure-channel establishment or protocol compatibility.

## Core invariants

1. Every tenant-owned record and operation is tenant-scoped; cross-tenant references are rejected.
2. A credential cannot be active for an assignment outside its validity or lifecycle state.
3. Revocation and suspension are explicit, attributable and idempotent.
4. An access decision is tied to a policy version and input snapshot/freshness metadata.
5. A denied or indeterminate decision never becomes a grant due to missing data or an integration timeout.
6. A controller acknowledgement is not equivalent to a confirmed physical door-open observation.
7. Commands and external events are replay-safe and carry correlation/idempotency context.
8. Emergency overrides are explicit, bounded, authorized, reasoned and auditable.
9. Time-based policy uses an explicit facility/site time zone and well-defined daylight-saving behavior.
10. Biometric templates and raw samples are not required in the central domain model.

## Deferred domain decisions

M1 must decide and document identifier strategy, topology cardinality, subject reference contract, credential uniqueness, policy composition/precedence, anti-passback semantics, occupancy integration, time source and retention requirements before persistence/API schemas are frozen.

## Versioned access policy and decision evaluation

An access policy is an immutable, versioned rule set scoped to one access point and tenant. Each version has an explicit effective interval, allowed credential types, allowed travel directions and an optional subject allowlist. An empty subject allowlist means any subject; credential-type and direction allowlists must be explicit and non-empty. Policy version is part of every decision record and must not be silently overwritten when rules change.

The initial domain evaluator handles one policy version against one trusted input snapshot. It checks tenant consistency, policy and access-point lifecycle, policy validity, assignment effectiveness, topology-resolved assignment scope, credential type, subject allowlist and requested direction. The evaluator is deterministic: the caller supplies the evaluation instant and freshness assessment; it reads no clock and performs no I/O.

The application boundary must resolve whether a facility-, space- or access-point-scoped assignment actually covers the requested access point using authoritative tenant-scoped topology. The resulting scope-match input is trusted application data, never a client assertion. A missing required input produces INDETERMINATE; stale context produces INDETERMINATE; known policy or authorization failures produce DENIED. Only a complete matching snapshot can produce GRANTED.

This milestone intentionally evaluates a single policy. Multi-policy precedence/conflict handling, anti-passback, emergency overrides, persistence and policy publication history require separate explicit designs. A grant is permission to request actuation, not proof of physical unlock or entry.


## Facility-local schedules and time zones

A facility's time zone is an explicit IANA zone identifier loaded from authoritative facility configuration. It is never inferred from the server, device, browser or caller's locale. A scheduled policy carries immutable weekly local-time windows and whole-day closed-date exceptions. The evaluation snapshot must carry the time-zone configuration for the same facility as the access point; missing or mismatched configuration produces an indeterminate decision rather than a grant.

Schedule windows are half-open. An end time earlier than its start denotes an overnight window owned by its starting weekday; equal endpoints are invalid. A closed local date blocks both its own weekly windows and overnight carry-over. The evaluator converts the supplied instant to facility-local time using the IANA zone rules, so daylight-saving transitions are deterministic: nonexistent local times have no matching instant, and both instants in a repeated fall-back interval match the repeated local window. This default overlap behavior must be revisited if a deployment requires a stricter ambiguity policy.

Closed-date exceptions are supported; date-specific opening overrides, external holiday calendars and workforce calendar synchronization are not yet modeled. Policy, assignment and credential validity intervals remain independent gates and must all be satisfied.


## Explicit evaluation context and fail-closed scope resolution

The evaluation snapshot represents freshness and topology resolution as explicit states rather than booleans. Freshness is FRESH, STALE or UNKNOWN; assignment-scope resolution is MATCH, MISMATCH or UNRESOLVED. The application boundary derives these values from authoritative, tenant-scoped records and records the source/freshness evidence in its audit context. A caller-supplied request field must never control either result.

A stale or unknown snapshot produces INDETERMINATE. An unresolved assignment-to-access-point topology produces INDETERMINATE; a verified mismatch produces DENIED. Only a fresh snapshot with a verified MATCH can continue through the remaining policy checks. This prevents a missing topology lookup or unknown freshness state from being collapsed into a permissive boolean default.


## Decision audit and provenance

Each authorization evaluation can produce an immutable `AccessDecisionAudit` containing tenant, correlation and idempotency references; policy ID/version; available assignment, credential and access-point IDs; outcome/reason; evaluation instant; context freshness; scope-resolution result; and opaque references to the evaluated snapshot and topology evidence. It deliberately excludes names and credential/biometric secret material.

An actuation request is linked by a separate optional opaque reference and only after a GRANTED decision. The link does not prove controller acknowledgement, lock movement, door opening or passage. Those are separate command and observation records. Persistence adapters must enforce tenant-scoped idempotency uniqueness and append-only/version-protected audit storage; the domain value object alone cannot provide those guarantees.


## Multi-factor policy and verification evidence

A policy version may require an explicit OR-of-AND factor expression: each alternative is a complete set of factor categories, and any one complete alternative satisfies the requirement. For example, possession + knowledge OR possession + inherence. Existing policy factories remain single-factor/legacy-compatible and impose no additional MFA requirement; MFA-required policies must use the explicit requirement factories.

Verification evidence is a sanitized provider assertion bound to tenant, canonical subject and one access attempt. It contains an opaque evidence reference, issuer, factor/method, result and bounded issue/expiry instants only. It never contains PINs, raw card data, biometric samples/templates, private keys, OTPs or reusable challenge material. A provider adapter must validate signature/authenticity, issuer trust, audience and assertion semantics before constructing trusted evidence. Do not deserialize client-supplied claims directly into trusted evidence.

The evaluator rejects untrusted, replay-marked, duplicate-in-one-context, mismatched, future-dated and expired assertions. Missing evidence or unavailable verification infrastructure yields INDETERMINATE; explicit verification failure or a completed but unsatisfied factor expression yields DENIED. The evaluator is pure and cannot guarantee durable anti-replay: persistence/application orchestration must atomically consume assertion IDs (or provider nonces) and enforce uniqueness across concurrent requests, with tenant and attempt scope.

The possession/knowledge/inherence taxonomy is intentionally separate from modality (card, mobile, PIN, biometric verifier, one-time code). A single factor may have multiple methods. Biometric evidence means a trusted verifier's assertion, not centrally stored biometric material.


## Multi-factor requirements and trusted verification evidence

A policy version may declare an OR-of-AND factor requirement. Each alternative is a complete set of factor categories, and any one complete set satisfies the requirement. For example, possession + knowledge OR possession + inherence. Legacy policy factories remain compatible and impose no additional factor requirement; MFA-required policies use explicit factories, including a scheduled variant.

Verification evidence is an assertion from a trusted verifier, not a credential secret. It is bound to one tenant, canonical subject and access attempt, and contains issuer, opaque evidence reference, factor/method, result and issue/expiry instants. Provider adapters validate signature/authenticated channel, issuer trust, audience, challenge/nonce binding and result semantics before constructing trusted evidence. Do not bind trusted evidence directly from client payloads.

The evaluator rejects untrusted, replay-marked, duplicate-in-context, mismatched, future-dated and expired evidence. Missing evidence or unavailable verification produces INDETERMINATE; an explicit failed verification or unsatisfied factor expression produces DENIED. Durable anti-replay is an application/persistence responsibility: assertion identifiers or provider nonces must be consumed atomically under tenant scope, including concurrent requests and retries. The domain evaluator alone cannot guarantee one-time use.

No raw PIN, card authenticator, biometric sample/template, private key, OTP or reusable challenge response belongs in this domain. Biometric verification is represented only as a trusted verifier assertion.


## Actuation requests, controller acknowledgements and physical observations

A granted decision audit may be used to create an immutable AccessActuationRequest. The request is tenant-scoped, references the exact decision audit, access point and selected controller, and carries the decision's correlation and idempotency keys. The initial command vocabulary intentionally models only RELEASE_ACCESS; a request is an intent to dispatch, not a successful unlock and not a statement about fail-safe/fail-secure hardware behavior.

A ControllerAcknowledgement is a separate normalized controller fact. Its provider event reference, request, tenant, controller, outcome, correlation ID, controller event time and platform receipt time are retained separately. An ACCEPTED response means only that the controller accepted the command according to its adapter contract. It does not prove lock movement, door opening or passage. Adapters must normalize vendor payloads before constructing this domain fact; raw vendor payloads and secrets do not belong here.

An AccessPointObservation is a separate sensor-reported snapshot. Lock actuator state and door contact state are independent values and may each be UNKNOWN. Source device, access point, source event time and platform receipt time are explicit. Application orchestration must validate that the source device is authorized and capable of reporting the relevant signal, and must apply freshness, ordering and duplicate-event rules when building operational projections.

The domain records do not provide durable idempotency, outbox/inbox delivery, retries, timeout scheduling, event deduplication or a trusted device channel. Those guarantees belong to tenant-scoped application and persistence boundaries. Late or reordered controller events must remain representable; projections must not let an older observation silently overwrite a newer one. Door-open state is not evidence that a person crossed the threshold. Confirmed passage, occupancy and anti-passback require separate, explicit sensor/evidence contracts.
# Domain Model

## Physical topology

Site → Building (optional) → Floor (optional) → Zone (nestable) → Space/Room → Access Point → entry/exit point, reader(s), controller association, lock/actuator and door/position sensor(s).

A room is a space; a door is a physical boundary; an access point is a logical controlled interaction with that boundary. They are not interchangeable. A room can have multiple doors, a door can have entry and exit points, and one point may have multiple readers or verification factors.

The model must also support gates, turnstiles, elevators, parking barriers and other controlled boundaries without forcing them into a room-only abstraction.

## Access point configuration and observation

An access point is a tenant-scoped logical controlled boundary associated with a facility and one of its spaces. It has an explicit type (door, gate, turnstile, vehicle barrier or elevator reader), travel direction and administrative lifecycle (draft, active, suspended or retired). The application boundary must validate facility/space membership in the same tenant-scoped operation; the access-point entity does not duplicate or own facility topology.

Release behavior classification is explicit site configuration (fail-safe, fail-secure, site-engineered or not applicable). No universal default is valid. This metadata is not a hardware command and does not replace qualified life-safety design or emergency-egress requirements.

Administrative lifecycle is distinct from observed physical state. Door contact (open/closed/unknown), lock actuator (locked/unlocked/unknown) and operational condition (normal/held-open/forced-open/fault/unknown) are separate observations. Observations require source, timestamp and freshness handling when the telemetry model is introduced. They must never be inferred from an authorization grant or controller acknowledgement.

Reader/controller associations are separate device relationships. One access point may have multiple readers; reader attachment, protocol behavior, actuation and telemetry are deliberately outside this domain entity.

## Principal and subject references

An access subject is an external person, organization, service or other approved principal reference. The authoritative identity remains in its owning capability. A subject reference must be scoped by tenant and carry an explicit subject type and issuer/namespace where identifiers are not globally unique.

A credential is assigned to a subject; it is not itself the person and must not become the canonical identity record.

## Credential concepts

Credential categories are extensible and must not be conflated:
- Physical card/fob, including supported RFID/NFC technologies.
- Mobile credential, for example NFC or BLE-based presentation.
- QR credential, including single-use or time-bounded forms.
- PIN/code credential.
- Biometric verification reference/assertion (fingerprint, face, iris or other modality).
- External credential reference managed by an integrated PACS.

A credential lifecycle should model at least provisioned, active, suspended, revoked, expired and replaced. Exact transitions, reason codes and reactivation rules must be explicit. Secret material is never exposed in ordinary API responses or logs.

Multi-factor requirements belong to policy and verification orchestration, not to a universal credential enum. Factor categories (possession, knowledge, inherence) are separate from methods (card/fob, mobile, PIN, biometric verifier, one-time code).


## Credential registration and lifecycle

A credential is a tenant-owned registration associated with one canonical subject through `AccessSubjectRef`. The reference may identify a person or organization, but Identity remains the source of truth. Credential type (physical card, mobile, QR, PIN, biometric assertion or external) is independent of the reader or presentation device that accepts it.

Credential verification material is represented only by an opaque `CredentialMaterialRef` pointing to a protected provider/vault record. The domain must not persist raw card identifiers where they act as authenticators, PINs, biometric samples/templates, private keys, bearer tokens or other replayable secrets. Provider adapters own secure enrollment and verification.

A credential has a required valid-from instant and optional expiry. All temporal decisions receive an explicit instant from the application; domain entities never read the system clock. Only an active credential within its validity interval is usable. Provisioned and suspended credentials may be activated only within that interval. Revoked, expired and replaced credentials are terminal.

Replacement is an explicit one-way transition that records the replacement credential identifier. The application must provision and verify the replacement before transitioning the old credential; the entity does not claim that external provisioning succeeded. Tenant/subject consistency, uniqueness, issuer scoping, anti-cloning controls and authorization are enforced by application and persistence boundaries.

The credential itself is not an access assignment. Facility/space/access-point scope, schedule, sponsor, purpose, approval and assignment revocation belong to the subsequent assignment capability. A credential may be presented at multiple compatible readers, subject to policy and assignment checks.

## Access assignment

An assignment links a subject reference to one or more credentials and a permitted scope, optionally constrained by schedule, purpose, sponsor, validity interval and approval state.

Assignments must support revocation independently of the person's lifecycle. A single person may have several credentials, and one credential must not silently represent several subjects unless a specifically modeled shared-credential use case permits it with audit and risk controls.


## Access assignments and physical scope

An access assignment binds one registered credential (and therefore its canonical subject) to one explicit physical scope: an entire facility, a space within a facility, or a specific access point. The assignment copies the subject and credential identifiers from the authoritative credential; callers cannot silently assign a credential to another subject. Its tenant must be explicitly supplied and match the credential tenant.

Scope factories validate active facility/access-point state and space membership using the supplied aggregate snapshot. These checks are useful domain guards, not a substitute for transactional application checks: commands must reload authoritative records under tenant scope and revalidate ownership, facility topology, lifecycle and caller authorization before persistence or activation.

Assignment validity must be contained within credential validity. An assignment becomes active only when the same referenced credential is active and usable at the supplied instant. An effective assignment still does not itself grant access: policy evaluation must combine assignment, credential, access point, schedules, direction and other configured controls. Assignment revocation is independent of the credential lifecycle.

Schedules, facility time zones, visitor sponsorship, purpose, approval, anti-passback and emergency overrides require explicit policy semantics and are not implied by this base assignment model.

## Policy and decision

Policy inputs can include tenant, site, zone, room and access point; subject and credential status; access assignment and validity interval; time zone and schedule window; required factors and verification result; direction and anti-passback state when configured; escort, occupancy or capacity constraints when explicitly enabled; threat state, emergency mode and site-specific override rules; policy version and data freshness.

Policy evaluation must be deterministic for a fixed input snapshot and policy version. Return a decision outcome, stable reason codes, policy version, evaluation time and safe diagnostic metadata. Do not return secrets or unnecessary personal data.

A grant is permission to request actuation; it is not evidence that the door unlocked or opened. Actuation command and physical observation have separate lifecycle and event records.

## Device concepts

Separate logical device identity from physical model/manufacturer and from provider adapter. Model reader, controller, lock/actuator, door sensor, gateway and biometric verifier as distinct roles. A single physical unit may implement multiple roles, but those capabilities must be explicit.

Device state should distinguish desired configuration, last acknowledged configuration, observed state, connectivity/health and synchronization status. A reported state is not automatically authoritative.

## Device registration and reader association

A registered physical device has a stable access-device identifier, facility scope, administrative lifecycle and an explicit set of capabilities. Capabilities include reader, controller, lock actuator, door sensor, gateway and biometric verifier. A single physical unit may expose several roles, but those roles are declared individually rather than inferred from its product name.

Reader-capable devices declare one or more presentation modes (card, NFC, BLE, QR, PIN, mobile credential or biometric assertion). Non-reader devices cannot declare reader presentation modes. A biometric assertion is a verification result/reference; raw biometric samples and templates are not part of this model.

A reader attachment links a reader-capable device to an access point and records its logical position (entry side, exit side or shared). Multiple readers may attach to one access point. Attachment creation checks facility equality and endpoint lifecycle; the application transaction must additionally enforce tenant scope, authoritative existence, caller authorization and any uniqueness rules.

Device administrative lifecycle (draft/active/suspended/retired) is distinct from operational observation (online/offline/degraded/fault/unknown). Connectivity is time-sensitive telemetry and requires source, observation time and freshness semantics before it can drive operational decisions. Registration does not prove device authenticity, secure-channel establishment or protocol compatibility.

## Core invariants

1. Every tenant-owned record and operation is tenant-scoped; cross-tenant references are rejected.
2. A credential cannot be active for an assignment outside its validity or lifecycle state.
3. Revocation and suspension are explicit, attributable and idempotent.
4. An access decision is tied to a policy version and input snapshot/freshness metadata.
5. A denied or indeterminate decision never becomes a grant due to missing data or an integration timeout.
6. A controller acknowledgement is not equivalent to a confirmed physical door-open observation.
7. Commands and external events are replay-safe and carry correlation/idempotency context.
8. Emergency overrides are explicit, bounded, authorized, reasoned and auditable.
9. Time-based policy uses an explicit facility/site time zone and well-defined daylight-saving behavior.
10. Biometric templates and raw samples are not required in the central domain model.

## Deferred domain decisions

M1 must decide and document identifier strategy, topology cardinality, subject reference contract, credential uniqueness, policy composition/precedence, anti-passback semantics, occupancy integration, time source and retention requirements before persistence/API schemas are frozen.

## Versioned access policy and decision evaluation

An access policy is an immutable, versioned rule set scoped to one access point and tenant. Each version has an explicit effective interval, allowed credential types, allowed travel directions and an optional subject allowlist. An empty subject allowlist means any subject; credential-type and direction allowlists must be explicit and non-empty. Policy version is part of every decision record and must not be silently overwritten when rules change.

The initial domain evaluator handles one policy version against one trusted input snapshot. It checks tenant consistency, policy and access-point lifecycle, policy validity, assignment effectiveness, topology-resolved assignment scope, credential type, subject allowlist and requested direction. The evaluator is deterministic: the caller supplies the evaluation instant and freshness assessment; it reads no clock and performs no I/O.

The application boundary must resolve whether a facility-, space- or access-point-scoped assignment actually covers the requested access point using authoritative tenant-scoped topology. The resulting scope-match input is trusted application data, never a client assertion. A missing required input produces INDETERMINATE; stale context produces INDETERMINATE; known policy or authorization failures produce DENIED. Only a complete matching snapshot can produce GRANTED.

This milestone intentionally evaluates a single policy. Multi-policy precedence/conflict handling, anti-passback, emergency overrides, persistence and policy publication history require separate explicit designs. A grant is permission to request actuation, not proof of physical unlock or entry.


## Facility-local schedules and time zones

A facility's time zone is an explicit IANA zone identifier loaded from authoritative facility configuration. It is never inferred from the server, device, browser or caller's locale. A scheduled policy carries immutable weekly local-time windows and whole-day closed-date exceptions. The evaluation snapshot must carry the time-zone configuration for the same facility as the access point; missing or mismatched configuration produces an indeterminate decision rather than a grant.

Schedule windows are half-open. An end time earlier than its start denotes an overnight window owned by its starting weekday; equal endpoints are invalid. A closed local date blocks both its own weekly windows and overnight carry-over. The evaluator converts the supplied instant to facility-local time using the IANA zone rules, so daylight-saving transitions are deterministic: nonexistent local times have no matching instant, and both instants in a repeated fall-back interval match the repeated local window. This default overlap behavior must be revisited if a deployment requires a stricter ambiguity policy.

Closed-date exceptions are supported; date-specific opening overrides, external holiday calendars and workforce calendar synchronization are not yet modeled. Policy, assignment and credential validity intervals remain independent gates and must all be satisfied.


## Explicit evaluation context and fail-closed scope resolution

The evaluation snapshot represents freshness and topology resolution as explicit states rather than booleans. Freshness is FRESH, STALE or UNKNOWN; assignment-scope resolution is MATCH, MISMATCH or UNRESOLVED. The application boundary derives these values from authoritative, tenant-scoped records and records the source/freshness evidence in its audit context. A caller-supplied request field must never control either result.

A stale or unknown snapshot produces INDETERMINATE. An unresolved assignment-to-access-point topology produces INDETERMINATE; a verified mismatch produces DENIED. Only a fresh snapshot with a verified MATCH can continue through the remaining policy checks. This prevents a missing topology lookup or unknown freshness state from being collapsed into a permissive boolean default.


## Decision audit and provenance

Each authorization evaluation can produce an immutable `AccessDecisionAudit` containing tenant, correlation and idempotency references; policy ID/version; available assignment, credential and access-point IDs; outcome/reason; evaluation instant; context freshness; scope-resolution result; and opaque references to the evaluated snapshot and topology evidence. It deliberately excludes names and credential/biometric secret material.

An actuation request is linked by a separate optional opaque reference and only after a GRANTED decision. The link does not prove controller acknowledgement, lock movement, door opening or passage. Those are separate command and observation records. Persistence adapters must enforce tenant-scoped idempotency uniqueness and append-only/version-protected audit storage; the domain value object alone cannot provide those guarantees.


## Multi-factor policy and verification evidence

A policy version may require an explicit OR-of-AND factor expression: each alternative is a complete set of factor categories, and any one complete alternative satisfies the requirement. For example, possession + knowledge OR possession + inherence. Existing policy factories remain single-factor/legacy-compatible and impose no additional MFA requirement; MFA-required policies must use the explicit requirement factories.

Verification evidence is a sanitized provider assertion bound to tenant, canonical subject and one access attempt. It contains an opaque evidence reference, issuer, factor/method, result and bounded issue/expiry instants only. It never contains PINs, raw card data, biometric samples/templates, private keys, OTPs or reusable challenge material. A provider adapter must validate signature/authenticity, issuer trust, audience and assertion semantics before constructing trusted evidence. Do not deserialize client-supplied claims directly into trusted evidence.

The evaluator rejects untrusted, replay-marked, duplicate-in-one-context, mismatched, future-dated and expired assertions. Missing evidence or unavailable verification infrastructure yields INDETERMINATE; explicit verification failure or a completed but unsatisfied factor expression yields DENIED. The evaluator is pure and cannot guarantee durable anti-replay: persistence/application orchestration must atomically consume assertion IDs (or provider nonces) and enforce uniqueness across concurrent requests, with tenant and attempt scope.

The possession/knowledge/inherence taxonomy is intentionally separate from modality (card, mobile, PIN, biometric verifier, one-time code). A single factor may have multiple methods. Biometric evidence means a trusted verifier's assertion, not centrally stored biometric material.


## Multi-factor requirements and trusted verification evidence

A policy version may declare an OR-of-AND factor requirement. Each alternative is a complete set of factor categories, and any one complete set satisfies the requirement. For example, possession + knowledge OR possession + inherence. Legacy policy factories remain compatible and impose no additional factor requirement; MFA-required policies use explicit factories, including a scheduled variant.

Verification evidence is an assertion from a trusted verifier, not a credential secret. It is bound to one tenant, canonical subject and access attempt, and contains issuer, opaque evidence reference, factor/method, result and issue/expiry instants. Provider adapters validate signature/authenticated channel, issuer trust, audience, challenge/nonce binding and result semantics before constructing trusted evidence. Do not bind trusted evidence directly from client payloads.

The evaluator rejects untrusted, replay-marked, duplicate-in-context, mismatched, future-dated and expired evidence. Missing evidence or unavailable verification produces INDETERMINATE; an explicit failed verification or unsatisfied factor expression produces DENIED. Durable anti-replay is an application/persistence responsibility: assertion identifiers or provider nonces must be consumed atomically under tenant scope, including concurrent requests and retries. The domain evaluator alone cannot guarantee one-time use.

No raw PIN, card authenticator, biometric sample/template, private key, OTP or reusable challenge response belongs in this domain. Biometric verification is represented only as a trusted verifier assertion.


## Actuation requests, controller acknowledgements and physical observations

A granted decision audit may be used to create an immutable AccessActuationRequest. The request is tenant-scoped, references the exact decision audit, access point and selected controller, and carries the decision's correlation and idempotency keys. The initial command vocabulary intentionally models only RELEASE_ACCESS; a request is an intent to dispatch, not a successful unlock and not a statement about fail-safe/fail-secure hardware behavior.

A ControllerAcknowledgement is a separate normalized controller fact. Its provider event reference, request, tenant, controller, outcome, correlation ID, controller event time and platform receipt time are retained separately. An ACCEPTED response means only that the controller accepted the command according to its adapter contract. It does not prove lock movement, door opening or passage. Adapters must normalize vendor payloads before constructing this domain fact; raw vendor payloads and secrets do not belong here.

An AccessPointObservation is a separate sensor-reported snapshot. Lock actuator state and door contact state are independent values and may each be UNKNOWN. Source device, access point, source event time and platform receipt time are explicit. Application orchestration must validate that the source device is authorized and capable of reporting the relevant signal, and must apply freshness, ordering and duplicate-event rules when building operational projections.

The domain records do not provide durable idempotency, outbox/inbox delivery, retries, timeout scheduling, event deduplication or a trusted device channel. Those guarantees belong to tenant-scoped application and persistence boundaries. Late or reordered controller events must remain representable; projections must not let an older observation silently overwrite a newer one. Door-open state is not evidence that a person crossed the threshold. Confirmed passage, occupancy and anti-passback require separate, explicit sensor/evidence contracts.


## Versioned access lifecycle business events

Access lifecycle facts are exposed as version-1 Numou BusinessEvent contracts: access-control.actuation.requested, access-control.controller.acknowledged and access-control.access-point.state-observed. They are created from the M1.11 domain records and carry stable event identity, tenant, source occurrence time, correlation/idempotency context and normalized references/states. EventEnvelope metadata must repeat the payload event identity, tenant and occurrence time consistently. These public events are integration facts, not commands to downstream modules.

The shared Numou Event Domain and Reliability capabilities own envelopes, outbox/inbox APIs, idempotency stores, relay/consumer processing and PostgreSQL persistence. Access Control must not duplicate these facilities. The shared InboxStorePort currently accepts a single event key rather than tenant plus event ID, so AccessEventInboxKey composes tenant UUID and event UUID into a stable storage key. Tenant metadata must still be validated independently before processing.

Durable publication and consumption are not implemented by these domain contracts. The future application module must append outbox records in the same transaction as originating access state changes, process inbound facts through the shared leased inbox, and use tenant-scoped idempotency. Delivery remains at-least-once. Late facts are retained for audit, while operational projections must prevent older observations from overwriting newer state.


## Verification challenge lifecycle

`VerificationChallenge` is a short-lived, single-use challenge bound to tenant, canonical subject, access attempt and required factor. It retains only a nonce digest and opaque provider challenge reference. Its lifecycle is PENDING to exactly one of COMPLETED, EXPIRED or CANCELLED. Completion requires an assertion reference and a completion instant inside the challenge validity interval.

The application adapter generates the nonce using a cryptographically secure source, stores only its digest, validates provider authenticity/issuer/audience/challenge/nonce and subject-attempt bindings, and atomically consumes the challenge and assertion identifier in one tenant-scoped transaction. A domain transition is not durable replay protection; concurrent consumption requires persistence uniqueness/locking. Provider references and client-supplied status flags are never verification evidence.


## Durable challenge consumption and assertion replay protection

Idempotency is scoped to the tenant-wide challenge-consumption operation rather than to an individual challenge. A dedicated receipt keyed by (tenant, idempotency key) binds the key to one challenge and one immutable request fingerprint. Reusing the key for another challenge or a different fingerprint is a conflict. This avoids accepting a duplicate caller key merely because it targets a different challenge row.


The application port `VerificationChallengeConsumptionPort` and PostgreSQL adapter persist a tenant-scoped challenge receipt and atomically consume it. A consume request is bound to challenge, attempt, canonical opaque subject reference, factor, nonce digest, assertion ID, idempotency key, request fingerprint and completion instant. The adapter locks the challenge row, verifies every binding and expiry, inserts the assertion receipt under a tenant-scoped unique key, then marks the challenge completed. All writes require the existing tenant-scoped JDBC unit of work and therefore commit or roll back together.

The schema enforces one assertion per tenant/challenge and one use of each assertion ID per tenant. Forced row-level security protects both tables. An identical idempotent retry returns a replay result; reusing the key with a different request fingerprint is a conflict. A duplicate assertion, completed challenge, binding mismatch or expiry is never accepted as verification. The request fingerprint must be computed from canonical verified request fields by the application and must not contain raw secrets.

This adapter is a persistence primitive, not a complete MFA flow. Trusted provider signature/issuer/audience validation, constant-time raw-nonce verification against the stored digest, creation of trusted `VerificationEvidence`, and orchestration of evidence registration with challenge consumption must be composed by the application in the same transaction. Challenge consumption does not grant physical access. PostgreSQL concurrency/recovery integration tests and provider adapters remain required before production enablement.
