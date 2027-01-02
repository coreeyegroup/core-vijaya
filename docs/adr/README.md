# Architecture decision records

One file per decision. A new library, infrastructure component or pattern needs a new ADR before it is merged.

- [ADR-0001](0001-modular-monolith.md): Modular monolith with Spring Modulith
- [ADR-0002](0002-version-matrix-and-pinning.md): Version matrix and pinning policy
- [ADR-0003](0003-deployment-on-core-node.md): Deployment layout on core-node (temporary server)
- [ADR-0004](0004-public-address-and-shared-domain.md): Public address: https://coreeye.in/core-vijaya (temporary, shared origin)
- [ADR-0005](0005-authentication-bff.md): Authentication: Keycloak OIDC with a backend-for-frontend session
- [ADR-0006](0006-application-owned-authorisation.md): Application-owned authorisation
- [ADR-0007](0007-tenant-and-centre-isolation.md): Tenant and centre isolation in the database
- [ADR-0008](0008-audit-integrity.md): Audit integrity
- [ADR-0009](0009-first-administrator-bootstrap.md): First-administrator bootstrap
- [ADR-0010](0010-demonstration-data.md): Demonstration data separated from production onboarding
- [ADR-0016](0016-own-server-and-ip-address.md): Own repository and server; IP address until a domain exists
- [ADR-0017](0017-vijaya-organisation.md): Vijaya Eye Clinic as its own organisation, with a full-access developer login
- [ADR-0018](0018-profiles-and-update-command.md): Staff profiles, branch details and the update command
- [ADR-0019](0019-access-levels-and-branch-switch.md): Access levels and the branch switch
- [ADR-0020](0020-daily-workflow-options.md): Daily workflow options per branch, patient papers and shared history
- [ADR-0021](0021-corrections-refunds-and-recovery.md): Corrections, refunds, GST papers, duplicate patients and recovery
- [ADR-0022](0022-live-system-beside-the-test-system.md): Live system beside the test system
- [ADR-0023](0023-one-system-with-test-patients.md): One system, with test patients inside it
- [ADR-0024](0024-data-from-excel-training-and-opening.md): Data from Excel, training and opening a branch
- [ADR-0025](0025-optional-modules.md): Optional modules, switched on one by one
