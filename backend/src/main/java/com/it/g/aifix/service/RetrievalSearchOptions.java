package com.it.g.aifix.service;

public record RetrievalSearchOptions(
        boolean vector,
        boolean keyword,
        boolean exact
) {
    public static RetrievalSearchOptions hybrid() {
        return new RetrievalSearchOptions(true, true, true);
    }

    public static RetrievalSearchOptions legacyHybrid() {
        return new RetrievalSearchOptions(true, true, false);
    }

    public boolean hasAnyRecall() {
        return vector || keyword || exact;
    }
}
