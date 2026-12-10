# Event-time semantics

A window start is floor(timestamp / windowSize) * windowSize, including for negative timestamps. Each event contributes to one half-open tumbling interval [start, end). An event is accepted only if its timestamp is greater than or equal to the current watermark. Advancing the watermark closes every open window whose end is less than or equal to the new watermark. Closed windows are emitted once and removed.

Watermarks are monotonic lower bounds; this implementation does not infer them from source partitions. A checkpoint captures the current watermark and all open aggregates. The caller must persist checkpoints atomically if durability is required. Sum, count and boundary arithmetic use checked long operations and fail on overflow.
