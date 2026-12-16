package com.libra.search;

/**
 * Classification of how a catalogue book matched a user search query.
 */
public enum SearchMatchType {
    EXACT,
    PARTIAL,
    FUZZY
}
