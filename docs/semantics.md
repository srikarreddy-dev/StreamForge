# Event-time semantics

A window start is floor(timestamp / windowSize) * windowSize, including for negative timestamps. Each event contributes to one tumbling interval [start, end). A window closes when end + allowedLateness <= watermark. Events for an open window are accepted even when their event timestamp is behind the current watermark; once the close horizon has passed they are rejected.

Watermarks are monotonic lower bounds; this implementation does not infer them from source partitions. A checkpoint captures the current watermark, allowed-lateness setting and all open aggregates. The caller must persist checkpoints atomically if durability is required. Sum, count and boundary arithmetic use checked long operations and fail on overflow.
