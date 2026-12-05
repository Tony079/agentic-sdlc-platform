package com.zbank.creditrating.domain;

/** EXISTING = score supplied by a bureau / already on file; CALCULATED = derived from salary and cards held. */
public enum ScoreSource {
    EXISTING,
    CALCULATED
}
