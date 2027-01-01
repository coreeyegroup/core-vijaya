# ADR-0017: Vijaya Eye Clinic as its own organisation, with a full-access developer login

- Status: Accepted by the owner
- Date: 2027-01-01

**Context.** The platform becomes the system of a small eye hospital with two branches, while the demonstration group and unused modules stay for later growth.

**Decision.**
1. Vijaya Eye Clinic is a separate tenant built by `ops/vijaya-setup.sh` through the normal services. The command can be run again; it adds what is missing and never restores access that was ended or revoked.
2. Small-hospital roles (one per job) instead of the 57 demonstration positions. Access is given per branch, so one login can work at several branches.
3. The owner decided that the developer has a login with every permission, including patient records. It is one named person, with a one-time code, and every action is audited. This replaces, for this organisation, the earlier rule that no developer signs in to live data.
4. Two-person approval stays: nobody approves their own access, discount or day close, the developer included.

**Consequences.** The developer login is the most valuable account on the system: never shared, and reviewed at go-live. Sample logins are refused outside `CORE_VIJAYA_ENVIRONMENT=demo`; the production setup needs its own onboarding with real people (Phase 6).
