package com.it.g.aifix.service.model;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dependency-free feature hashing for repeatable offline retrieval.
 *
 * <p>The vector space is intentionally versioned through the Milvus collection name. Never mix
 * these vectors with vectors produced by a hosted embedding model.</p>
 */
public final class LocalHashEmbeddingModelService implements EmbeddingModelService {

    public static final int DEFAULT_DIMENSIONS = 1024;
    private static final Pattern LATIN_TOKEN = Pattern.compile("[a-z0-9]+(?:[-./_][a-z0-9]+)*");
    private static final Pattern CJK_SEQUENCE = Pattern.compile("[\\p{IsHan}]+");

    private final int dimensions;

    public LocalHashEmbeddingModelService(Integer dimensions) {
        this.dimensions = dimensions == null || dimensions <= 0 ? DEFAULT_DIMENSIONS : dimensions;
    }

    @Override
    public List<Double> embedText(String text) {
        double[] vector = new double[dimensions];
        String normalized = normalize(text);
        if (normalized.isBlank()) {
            return zeroVector();
        }

        addLatinTokens(vector, normalized);
        addCjkNgrams(vector, normalized);
        addFeature(vector, "all:" + normalized, 0.25D);

        double norm = 0.0D;
        for (double value : vector) {
            norm += value * value;
        }
        if (norm == 0.0D) {
            addFeature(vector, "raw:" + normalized, 1.0D);
            norm = 1.0D;
        }
        double divisor = Math.sqrt(norm);
        List<Double> result = new ArrayList<>(dimensions);
        for (double value : vector) {
            result.add(value / divisor);
        }
        return List.copyOf(result);
    }

    private void addLatinTokens(double[] vector, String text) {
        Matcher matcher = LATIN_TOKEN.matcher(text);
        while (matcher.find()) {
            String token = matcher.group();
            addFeature(vector, "latin:" + token, 1.5D);
            if (token.length() >= 4) {
                for (int index = 0; index <= token.length() - 3; index++) {
                    addFeature(vector, "latin3:" + token.substring(index, index + 3), 0.35D);
                }
            }
        }
    }

    private void addCjkNgrams(double[] vector, String text) {
        Matcher matcher = CJK_SEQUENCE.matcher(text);
        while (matcher.find()) {
            int[] codePoints = matcher.group().codePoints().toArray();
            for (int index = 0; index < codePoints.length; index++) {
                addFeature(vector, "cjk1:" + codePointSlice(codePoints, index, 1), 0.2D);
                if (index + 1 < codePoints.length) {
                    addFeature(vector, "cjk2:" + codePointSlice(codePoints, index, 2), 1.0D);
                }
                if (index + 2 < codePoints.length) {
                    addFeature(vector, "cjk3:" + codePointSlice(codePoints, index, 3), 1.25D);
                }
            }
        }
    }

    private String codePointSlice(int[] codePoints, int start, int length) {
        return new String(codePoints, start, length);
    }

    private void addFeature(double[] vector, String feature, double weight) {
        long hash = fnv1a64(feature);
        int index = Math.floorMod(hash, dimensions);
        double sign = (hash & (1L << 63)) == 0 ? 1.0D : -1.0D;
        vector[index] += sign * weight;
    }

    private long fnv1a64(String value) {
        long hash = 0xcbf29ce484222325L;
        byte[] bytes = value.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        for (byte current : bytes) {
            hash ^= current & 0xffL;
            hash *= 0x100000001b3L;
        }
        return hash;
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .strip();
    }

    private List<Double> zeroVector() {
        List<Double> result = new ArrayList<>(dimensions);
        for (int index = 0; index < dimensions; index++) {
            result.add(0.0D);
        }
        return List.copyOf(result);
    }
}
