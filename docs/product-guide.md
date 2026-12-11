# StreamForge — product guide and edition specification

**Public engineering preview; no paid edition is available.** Product focus: Offline partition watermark diagnostics. Existing core and merged preview are implemented; remaining tiers are proposed requirements.

## Setup and first workflow

Java 17+. Compile and run the README tests with `javac -Xlint:all -Werror`.

Call `PartitionDiagnostics.summarize(aggregator.snapshot())` in Java. The report counts active and uninitialized partitions, exposes optional min/max initialized active watermarks and uses BigInteger for skew. When all active partitions are uninitialized, both bounds are empty and skew is zero; do not interpret zero as measured synchronization.

## Verification and troubleshooting

- Run README verification commands on the checked-out revision, where permitted.
- [Post-merge CI evidence](https://github.com/srikarreddy-dev/StreamForge/actions/runs/48640588844) is historical, not a warranty.
- Use synthetic inputs. Report revision, environment, configuration and sanitized errors; never submit secrets.
- Do not infer safety or correctness from a missing finding or failed report.

## Edition specification

| Edition | Scope | Release requirement |
|---|---|---|
| Community | Existing documented core | Publicly viewable; reuse rights not established |
| Pro | Partition watermark diagnostics and skew gates; bounded event/lateness reports and checkpoint comparisons | Preview implemented; remaining features require documented API, positive and negative tests, clean-install verification and versioned outputs |
| Team | Shared stream definitions, replay review and configuration history | Planned; demonstrate scope isolation, authorized collaboration, configuration history and conflict handling |
| Enterprise | Durable offsets, verified checkpoint/recovery and sink semantics, access control and independent load/security tests | Planned; threat model, least privilege, recovery/retention tests, independent review and support terms |
| Commercial/OEM | Support, integration and separately negotiated add-ons | Not offered; ownership, dependency and written agreement review required |

## Security and operational boundaries

Local caller-driven event-time model; no broker, durable partition offsets or distributed exactly-once guarantee. No service-level agreement, hosted service or compliance certification is promised.

## Licensing and distribution

No LICENSE file is present and the README does not declare reuse rights. Public visibility is not a grant of redistribution or commercial rights. Maintainer ownership, contributor and dependency review and an approved license are required before distribution. This guide sets no commercial terms, pricing, or entitlement service and grants no additional rights.

## Release checklist

- [ ] Confirm ownership and approved license/notices.
- [ ] Complete remaining Pro functionality with end-to-end tests.
- [ ] Complete Team and Enterprise isolation, governance and audit controls.
- [ ] Publish versioned artifacts, user/administrator guides and upgrade/rollback notes.
- [ ] Independently review release and document support/security contact arrangements.

## Partition skew gate preview

Call `PartitionDiagnostics.gate(snapshot, BigInteger.valueOf(1000), 0)` for a maximum initialized-active watermark skew of 1,000 ms and zero uninitialized active partitions. Findings include skew_limit, uninitialized_limit, no_active_partitions and no_initialized_watermarks. Empty/all-idle/uninitialized snapshots cannot pass merely because computed skew is zero. This reports one local snapshot; it does not advance watermarks or establish distributed synchronization.

## Versioned review profile (local collaboration preview)

Call `PartitionDiagnostics.review(snapshot, new PartitionDiagnostics.Profile(1, "ops", 2, BigInteger.valueOf(1000), 0))`. The report carries the versioned thresholds and snapshot gate findings. Invalid schema/revision, oversized or negative skew and invalid partition limits fail. Keep typed profiles in source control; the check never changes state or establishes distributed synchronization.

## Audit evidence preview

Call `PartitionDiagnostics.evidence(snapshot, profile)` to bind sorted partition IDs, activity flags, watermarks and profile thresholds to the gate. It excludes event contents and is not a full checkpoint hash. Length-prefixed UTF-8 fields are hashed; retain the digest independently. Not signed or immutable logging.

## Release source inventory

Run `python3 tools/release_inventory.py > /tmp/source-inventory.json` from a clean repository root and `python3 tools/release_inventory.py --verify /tmp/source-inventory.json` against the same revision. CI tests the inventory tool and archives a bounded, deterministic manifest of tracked regular files, Git blob IDs and SHA-256 hashes of checkout bytes. Dirty tracked files and unsupported file types fail closed; untracked files are intentionally excluded. This requires a trusted checkout with no concurrent writer, and line-ending conversion can change hashes. It is a source inventory, not a dependency SBOM, signed provenance, reproducible binary build or security certification. Retain the manifest independently.
