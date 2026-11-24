-- =====================================================================
-- Daily Check-In: STANDALONE state table (operator applies ONCE; AI does not execute DDL).
-- The server degrades to in-memory-only if this table is absent (no character-load failure).
-- Idempotent: CREATE TABLE IF NOT EXISTS.
-- =====================================================================
CREATE TABLE IF NOT EXISTS `checkin_state` (
  `characterid`       INT  NOT NULL,
  `checkinDay`        INT  NOT NULL DEFAULT 0 COMMENT 'last claimed day this 28-day cycle (0..28)',
  `checkinClaimed`    INT  NOT NULL DEFAULT 0 COMMENT '28-bit mask of days claimed this cycle',
  `checkinLastClaim`  BIGINT NOT NULL DEFAULT 0 COMMENT 'epoch millis of last claim (24h gate)',
  PRIMARY KEY (`characterid`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
