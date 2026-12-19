# ADR-0002: Versioned canonical enrollment proof

- Status: Accepted for protocol-v1 contract; deployment algorithm remains host-selected.
- Context: Proof must bind tenant, device, key and challenge context without ambiguous JSON serialization or caller-controlled algorithm identifiers.
- Decision: Encode a domain-separation label, protocol version, length-prefixed UTF-8 identity fields, generation, issue/expiry epoch milliseconds and nonce bytes. Verify with a JCA algorithm selected by trusted host configuration and a public key resolved from trusted custody.
- Consequences: Firmware and server adapters must implement byte-for-byte identical v1 encoding. Incompatible changes require a new version. Algorithm choice is deployment-specific and must be validated against actual device capabilities, cryptographic policy and key formats. The adapter does not imply certificate validation, transport authentication or key custody.
