# Changelog

## 1.0.0-rc.1

- Consolidated v0.5–v0.9 tumbling, sliding and partition coordination work.
- Added fixed partition membership, minimum active watermark and explicit idleness.
- Added in-memory coordinator snapshot/restore, event accounting and benchmark coverage.
- Clarified that coordinator and sliding state are not persisted by the tumbling disk checkpoint.
- Documented the absence of broker, sink transaction and exactly-once guarantees.

## 0.9.0

- Added partition-aware watermarks, idleness, coordinator snapshots and event accounting.
