# Architecture Overview

## Purpose

Numou Access Control provides reusable physical access-control capabilities for doors, rooms, gates, zones and other controlled access points. It supports multiple credential modalities and heterogeneous reader/controller/lock hardware without coupling the domain to a manufacturer or deployment topology.

## System boundary

The capability is responsible for:
- Modeling physical places and access points relevant to authorization.
- Registering and managing physical-access credentials and their lifecycle.
- Assigning access rights to external subject references.
- Evaluating physical access policies and producing explainable decisions.
- Managing logical devices, reader/controller associations and synchronization intent.
- Recording access attempts, decisions, overrides, device observations and reconciliation outcomes.
- Exposing provider ports for hardware and external access-control systems.

It is not responsible for canonical identity, employee lifecycle, general application authentication/RBAC, building-management systems, fire alarm control or vendor firmware.

## Conceptual flow

Credential presentation → reader or external verification provider → credential resolution and subject reference → access decision engine (policy, assignment, schedule, topology) → grant/deny/indeterminate decision → controller command adapter → device acknowledgement/observation → access event and reconciliation.

The physical actuation path may be controller-local. A cloud service must not be assumed to sit synchronously between every credential read and door actuation.

## Architectural layers

1. **Domain:** entities, value objects, invariants, lifecycle transitions and policy semantics. No framework or infrastructure dependencies.
2. **Application:** use cases and ports for identity resolution, policy evaluation, credential lifecycle, device synchronization and event publication.
3. **Contracts:** versioned public APIs, events and provider SPIs. Only intentional, stable contracts are exposed.
4. **Adapters:** persistence, transport, protocol, vendor and external capability integrations.
5. **Composition/runtime:** deployment wiring, configuration, health, security integration and operational endpoints. This layer does not own domain rules.

Exact Maven modules, artifact coordinates and runtime frameworks are deferred until repository build conventions and Numou dependency publications are inspected.

## Decision semantics

- **GRANTED:** policy and credential checks permit the requested access.
- **DENIED:** a definitive rule denies access.
- **INDETERMINATE:** the system cannot safely establish a valid decision, such as missing authoritative data or unavailable required verification.

A decision is not proof that a physical door opened. Controller acknowledgement, lock state and door-position sensor observations are separate facts.

## Offline and local operation

Some installations require a local controller to make decisions while disconnected. The architecture must support bounded, integrity-protected policy/credential snapshots, explicit expiry, version tracking, revocation strategy, local audit buffering and later reconciliation. Offline behavior is not a blanket bypass and must be configured by site risk and operational requirements.

## Deployment models

- Embedded capability in a modular monolith.
- Standalone service with local edge gateways/controllers.
- Multi-site central management with site-local decision components.
- Integration façade over an existing third-party PACS.

The same domain invariants and contracts should be reused across these topologies. Deployment separation is an operational decision, not a reason to fork business logic.