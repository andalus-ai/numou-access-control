# Security and Privacy Baseline

Physical access is safety- and security-sensitive. This document establishes baseline requirements; it is not a substitute for a site-specific threat assessment, privacy impact assessment, legal review or life-safety engineering.

## Threat areas

- Credential cloning, theft, sharing, replay and brute force.
- Unauthorized enrollment, replacement, suspension reversal or revocation delay.
- Compromised reader, controller, gateway, administrator account or provider.
- Tenant/facility boundary bypass and insecure operator/service APIs.
- Spoofed, duplicated, delayed or reordered events and device commands.
- Offline cache tampering, stale policy, clock manipulation and lost audit buffers.
- Biometric data exposure, excessive retention and secondary use.
- Unauthorized emergency override or misuse of manual release.
- Physical tampering, wiring attacks and unsafe controller/actuator behavior.

## Required controls to design

- Strong authentication and least-privilege authorization for administrative and service operations, integrated with Numou Security.
- Tenant and facility authorization on every read, write, command and event ingestion path.
- Secure enrollment, credential binding, replacement and revocation with independent audit.
- Secret storage using approved key-management facilities; no secrets in source, logs, metrics, traces or ordinary exports.
- Encryption in transit and at rest appropriate to deployment and hardware capabilities.
- Mutual authentication and secure channel support where available; device identity and key rotation lifecycle.
- Signed/integrity-protected offline policy snapshots and bounded cache validity.
- Replay protection, idempotency, rate limits and anomaly detection.
- Tamper-evident or append-only access decision and administrative audit records.
- Explicit operator override permissions, reason capture, expiry and notification.
- Secure boot/firmware update and supply-chain controls where supported by selected hardware.
- Backup, recovery, key-loss and controller replacement procedures.

## Biometrics

- Do not collect or centrally store raw fingerprint, face or iris samples by default.
- Prefer on-device matching or a specialized biometric provider that returns a minimal, authenticated verification assertion.
- Store only opaque provider references and minimum metadata required for credential lifecycle, consent/legal basis, retention and audit.
- Separate biometric enrollment and deletion workflows from ordinary card/mobile credential management.
- Define fallback credentials and accessibility procedures.
- Prevent biometric templates, samples and sensitive match diagnostics from appearing in logs, traces, analytics or support exports.
- Review applicable privacy law and jurisdiction-specific obligations before enabling a biometric modality.

## Offline and physical safety

Offline behavior must be explicitly configured for each site/access-point risk class. Define which credentials/policies may be cached, maximum staleness, revocation latency, local audit capacity, time synchronization, tamper response and reconciliation.

Fail-safe/fail-secure behavior is not a universal software default. Emergency egress, fire alarm interfaces, power-loss behavior and manual release must be designed with qualified physical-security and life-safety professionals and applicable local codes. Software must not override certified life-safety systems.

## Audit minimum

For security-relevant events, capture where applicable: tenant, site, access point, credential reference (non-secret), subject reference (minimized), decision and reason code, policy version, actor/service principal, source device/provider, event/recording times, correlation/idempotency IDs, override details and synchronization outcome.

Define retention, legal hold, access restrictions, export controls and deletion/anonymization rules. Do not treat indefinite retention as the default.

## M0 non-goals

No biometric storage implementation, cryptographic protocol implementation, device certification, life-safety certification or compliance claim is delivered by the M0 documentation baseline.