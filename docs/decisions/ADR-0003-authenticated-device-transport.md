# ADR-0003: Authenticated device transport and session identity binding

- Status: Accepted as the application boundary; concrete transport mechanism remains deployment-specific.
- Context: Device payloads are untrusted. A caller-provided device ID or public-key fingerprint does not prove which physical controller opened a connection or sent an event.
- Decision: A host transport adapter derives peer identity from the live authenticated connection and returns a verified peer assertion. The application resolves the exact tenant-scoped device registration and trusted key generation, requiring ACTIVE registration and TRUSTED, currently valid key binding. The result is a short-lived session assertion bound to the current connection.
- Consequences: Host adapters must validate certificate path, identity mapping, revocation, handshake freshness and channel binding. A gateway termination model requires authenticated gateway-to-service propagation. No production ingestion is enabled by this contract alone; event freshness, replay, ordering, and transactional processing remain independent controls.
