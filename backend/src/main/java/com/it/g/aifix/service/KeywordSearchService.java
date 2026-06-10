package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.dto.RagSourceLocation;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.service.vector.VectorSearchFilter;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class KeywordSearchService {

    private static final int DEFAULT_TOP_K = 5;
    private static final int MAX_TOP_K = 20;
    private static final int MAX_CANDIDATE_SIZE = 300;
    private static final int MAX_SQL_TERM_SIZE = 24;
    private static final Pattern TECHNICAL_TOKEN_PATTERN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_./:#\\-+\\u00d7\\u00b7]*");
    private static final Pattern NUMERIC_UNIT_PATTERN = Pattern.compile(
            "(?i)(\\d+(?:\\.\\d+)?\\s*(?:mm|cm|m|n\\s*[\\u00b7.]?\\s*m|nm|v|a|kw|w|mpa|bar|psi|rpm|r/min|%|\\u6beb\\u7c73|\\u5398\\u7c73|\\u4f0f|\\u5b89|\\u5343\\u74e6|\\u725b\\u7c73|\\u8f6c/\\u5206|\\u2103))"
    );
    private static final Pattern CHINESE_SEQUENCE_PATTERN = Pattern.compile("[\\u4E00-\\u9FFF]{2,}");

    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeDocumentChunkMapper chunkMapper;
    private final KnowledgeDocumentImageMapper imageMapper;
    private final RagSourceLocationFactory sourceLocationFactory;

    public KeywordSearchService(
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentChunkMapper chunkMapper,
            KnowledgeDocumentImageMapper imageMapper
    ) {
        this.documentMapper = documentMapper;
        this.chunkMapper = chunkMapper;
        this.imageMapper = imageMapper;
        this.sourceLocationFactory = new RagSourceLocationFactory(new ObjectMapper());
    }

    public List<RagEvidence> searchTextChunks(String query, Long deviceId, int topK) {
        return searchTextChunks(query, VectorSearchFilter.device(deviceId), topK);
    }

    public List<RagEvidence> searchTextChunks(String query, VectorSearchFilter filter, int topK) {
        KeywordTerms terms = extractTerms(query);
        if (!terms.hasSearchTerms()) {
            return List.of();
        }
        List<KnowledgeDocument> documents = approvedDocuments(filter);
        if (documents.isEmpty()) {
            return List.of();
        }
        Map<Long, KnowledgeDocument> documentsById = toDocumentMap(documents);
        List<KnowledgeDocumentChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .in(KnowledgeDocumentChunk::getDocumentId, documentsById.keySet())
                .eq(filter != null && hasText(filter.sourceType()), KnowledgeDocumentChunk::getSourceType, filter == null ? null : filter.sourceType())
                .and(wrapper -> applyTextChunkLike(wrapper, terms.sqlTerms()))
                .last("LIMIT " + candidateLimit(topK)));

        return chunks.stream()
                .map(chunk -> toTextEvidence(chunk, documentsById.get(chunk.getDocumentId()), terms))
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing((RagEvidence evidence) -> safeScore(evidence.score())).reversed())
                .limit(normalizeTopK(topK))
                .toList();
    }

    public List<RagEvidence> searchImageDescriptions(String query, Long deviceId, int topK) {
        return searchImageDescriptions(query, VectorSearchFilter.device(deviceId), topK);
    }

    public List<RagEvidence> searchImageDescriptions(String query, VectorSearchFilter filter, int topK) {
        if (filter != null && hasText(filter.sourceType()) && !"IMAGE_DESCRIPTION".equalsIgnoreCase(filter.sourceType())) {
            return List.of();
        }
        KeywordTerms terms = extractTerms(query);
        if (!terms.hasSearchTerms()) {
            return List.of();
        }
        List<KnowledgeDocument> documents = approvedDocuments(filter);
        if (documents.isEmpty()) {
            return List.of();
        }
        Map<Long, KnowledgeDocument> documentsById = toDocumentMap(documents);
        List<KnowledgeDocumentImage> images = imageMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentImage>()
                .eq(KnowledgeDocumentImage::getDeleted, 0)
                .in(KnowledgeDocumentImage::getDocumentId, documentsById.keySet())
                .and(wrapper -> applyImageLike(wrapper, terms.sqlTerms()))
                .last("LIMIT " + candidateLimit(topK)));

        return images.stream()
                .map(image -> toImageEvidence(image, documentsById.get(image.getDocumentId()), terms))
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing((RagEvidence evidence) -> safeScore(evidence.score())).reversed())
                .limit(normalizeTopK(topK))
                .toList();
    }

    public List<RagEvidence> searchExactTextChunks(String query, VectorSearchFilter filter, int topK) {
        KeywordTerms terms = extractTerms(query);
        if (!terms.hasExactTerms()) {
            return List.of();
        }
        List<KnowledgeDocument> documents = approvedDocuments(filter);
        if (documents.isEmpty()) {
            return List.of();
        }
        Map<Long, KnowledgeDocument> documentsById = toDocumentMap(documents);
        List<KnowledgeDocumentChunk> chunks = uniqueChunks(
                chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .in(KnowledgeDocumentChunk::getDocumentId, documentsById.keySet())
                .eq(filter != null && hasText(filter.sourceType()), KnowledgeDocumentChunk::getSourceType, filter == null ? null : filter.sourceType())
                .and(wrapper -> applyTextExactLike(wrapper, terms.exactSqlTerms()))
                .last("LIMIT " + candidateLimit(topK))),
                findTitleMatchedTextChunks(documents, terms, filter, topK)
        );
        if (chunks == null || chunks.isEmpty()) {
            return List.of();
        }
        return chunks.stream()
                .map(chunk -> toExactTextEvidence(chunk, documentsById.get(chunk.getDocumentId()), terms))
                .filter(Objects::nonNull)
                .sorted(exactEvidenceComparator())
                .limit(normalizeTopK(topK))
                .toList();
    }

    public List<RagEvidence> searchExactImageDescriptions(String query, VectorSearchFilter filter, int topK) {
        if (filter != null && hasText(filter.sourceType()) && !"IMAGE_DESCRIPTION".equalsIgnoreCase(filter.sourceType())) {
            return List.of();
        }
        KeywordTerms terms = extractTerms(query);
        if (!terms.hasExactTerms()) {
            return List.of();
        }
        List<KnowledgeDocument> documents = approvedDocuments(filter);
        if (documents.isEmpty()) {
            return List.of();
        }
        Map<Long, KnowledgeDocument> documentsById = toDocumentMap(documents);
        List<KnowledgeDocumentImage> images = uniqueImages(
                imageMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentImage>()
                .eq(KnowledgeDocumentImage::getDeleted, 0)
                .in(KnowledgeDocumentImage::getDocumentId, documentsById.keySet())
                .and(wrapper -> applyImageLike(wrapper, terms.exactSqlTerms()))
                .last("LIMIT " + candidateLimit(topK))),
                findTitleMatchedImages(documents, terms, topK)
        );
        if (images == null || images.isEmpty()) {
            return List.of();
        }
        return images.stream()
                .map(image -> toExactImageEvidence(image, documentsById.get(image.getDocumentId()), terms))
                .filter(Objects::nonNull)
                .sorted(exactEvidenceComparator())
                .limit(normalizeTopK(topK))
                .toList();
    }

    public boolean hasExactMatchSignal(String query) {
        return extractTerms(query).hasExactSignal();
    }

    public List<RagEvidence> searchExactTextChunks(String query, Long deviceId, int topK) {
        return searchExactTextChunks(query, VectorSearchFilter.device(deviceId), topK);
    }

    public List<RagEvidence> searchExactImageDescriptions(String query, Long deviceId, int topK) {
        return searchExactImageDescriptions(query, VectorSearchFilter.device(deviceId), topK);
    }

    private List<KnowledgeDocument> approvedDocuments(VectorSearchFilter filter) {
        List<KnowledgeDocument> documents = documentMapper.selectList(new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .eq(KnowledgeDocument::getReviewStatus, ReviewStatus.APPROVED)
                .and(filter != null && filter.deviceId() != null,
                        wrapper -> wrapper.eq(KnowledgeDocument::getDeviceId, filter.deviceId())
                                .or()
                                .isNull(KnowledgeDocument::getDeviceId))
                .in(filter != null && !filter.effectiveDocumentIds().isEmpty(), KnowledgeDocument::getId, filter == null ? List.of() : filter.effectiveDocumentIds())
                .in(filter != null && !filter.effectiveFileTypes().isEmpty(), KnowledgeDocument::getFileType, filter == null ? List.of() : filter.effectiveFileTypes()));
        return documents == null ? List.of() : documents;
    }

    private RagEvidence toTextEvidence(KnowledgeDocumentChunk chunk, KnowledgeDocument document, KeywordTerms terms) {
        if (chunk == null || document == null || chunk.getChunkText() == null || chunk.getChunkText().isBlank()) {
            return null;
        }
        MatchScore matchScore = score(
                terms,
                document.getTitle(),
                chunk.getChunkText(),
                null,
                null
        );
        if (matchScore.rawScore() <= 0) {
            return null;
        }
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "keyword_text");
        metadata.put("rawKeywordScore", matchScore.rawScore());
        metadata.put("matchedKeywords", matchScore.matchedTerms());
        RagSourceLocation sourceLocation = sourceLocationFactory.fromChunk(document, chunk);
        Map<String, Object> locator = chunkLocator(chunk);
        if (!locator.isEmpty()) {
            metadata.put("locator", locator);
        }
        putIfNotNull(metadata, "sourceLocation", sourceLocation);
        putIfNotNull(metadata, "sectionTitle", chunk.getSectionTitle());
        putIfNotNull(metadata, "sourceType", chunk.getSourceType());
        putIfNotNull(metadata, "parserName", chunk.getParserName());
        return new RagEvidence(
                RagEvidenceType.TEXT,
                chunk.getDocumentId(),
                chunk.getId(),
                null,
                document.getTitle(),
                chunk.getChunkText(),
                null,
                chunk.getPageNumber(),
                normalizeKeywordScore(matchScore.rawScore(), terms.hasExactSignal()),
                sourceLocation,
                metadata
        );
    }

    private RagEvidence toExactTextEvidence(KnowledgeDocumentChunk chunk, KnowledgeDocument document, KeywordTerms terms) {
        if (chunk == null || document == null || chunk.getChunkText() == null || chunk.getChunkText().isBlank()) {
            return null;
        }
        MatchScore matchScore = scoreExact(
                terms,
                document.getTitle(),
                chunk.getChunkText(),
                null,
                chunk.getSectionTitle()
        );
        if (matchScore.rawScore() <= 0) {
            return null;
        }
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "exact_text");
        metadata.put("rawExactScore", matchScore.rawScore());
        metadata.put("matchedKeywords", matchScore.matchedTerms());
        metadata.put("exactMatch", true);
        RagSourceLocation sourceLocation = sourceLocationFactory.fromChunk(document, chunk);
        Map<String, Object> locator = chunkLocator(chunk);
        if (!locator.isEmpty()) {
            metadata.put("locator", locator);
        }
        putIfNotNull(metadata, "sourceLocation", sourceLocation);
        putIfNotNull(metadata, "sectionTitle", chunk.getSectionTitle());
        putIfNotNull(metadata, "sourceType", chunk.getSourceType());
        putIfNotNull(metadata, "parserName", chunk.getParserName());
        return new RagEvidence(
                RagEvidenceType.TEXT,
                chunk.getDocumentId(),
                chunk.getId(),
                null,
                document.getTitle(),
                chunk.getChunkText(),
                null,
                chunk.getPageNumber(),
                normalizeExactScore(matchScore.rawScore()),
                sourceLocation,
                metadata
        );
    }

    private RagEvidence toImageEvidence(KnowledgeDocumentImage image, KnowledgeDocument document, KeywordTerms terms) {
        if (image == null || document == null) {
            return null;
        }
        String content = displayImageContent(image.getDescription(), image.getSearchableText());
        MatchScore matchScore = score(
                terms,
                document.getTitle(),
                String.join("\n",
                        nullToString(image.getSearchableText()),
                        nullToString(image.getDescription()),
                        nullToString(image.getImageType()),
                        nullToString(image.getFileName())
                ),
                image.getChapterTitle(),
                image.getSectionTitle()
        );
        if (matchScore.rawScore() <= 0) {
            return null;
        }
        RagSourceLocation sourceLocation = sourceLocationFactory.fromImage(document, image);
        return new RagEvidence(
                RagEvidenceType.IMAGE,
                image.getDocumentId(),
                image.getChunkId(),
                image.getId(),
                document.getTitle(),
                content == null ? "" : content,
                image.getImageUrl(),
                image.getPageNo(),
                normalizeKeywordScore(matchScore.rawScore(), terms.hasExactSignal()),
                sourceLocation,
                imageMetadata(image, matchScore, sourceLocation)
        );
    }

    private RagEvidence toExactImageEvidence(KnowledgeDocumentImage image, KnowledgeDocument document, KeywordTerms terms) {
        if (image == null || document == null) {
            return null;
        }
        String content = displayImageContent(image.getDescription(), image.getSearchableText());
        MatchScore matchScore = scoreExact(
                terms,
                document.getTitle(),
                String.join("\n",
                        nullToString(image.getSearchableText()),
                        nullToString(image.getDescription()),
                        nullToString(image.getImageType()),
                        nullToString(image.getFileName())
                ),
                image.getChapterTitle(),
                image.getSectionTitle()
        );
        if (matchScore.rawScore() <= 0) {
            return null;
        }
        RagSourceLocation sourceLocation = sourceLocationFactory.fromImage(document, image);
        Map<String, Object> metadata = imageMetadata(image, matchScore, sourceLocation);
        metadata.put("source", "exact_image");
        metadata.put("rawExactScore", matchScore.rawScore());
        metadata.put("exactMatch", true);
        return new RagEvidence(
                RagEvidenceType.IMAGE,
                image.getDocumentId(),
                image.getChunkId(),
                image.getId(),
                document.getTitle(),
                content == null ? "" : content,
                image.getImageUrl(),
                image.getPageNo(),
                normalizeExactScore(matchScore.rawScore()),
                sourceLocation,
                metadata
        );
    }

    private MatchScore score(
            KeywordTerms terms,
            String title,
            String body,
            String chapterTitle,
            String sectionTitle
    ) {
        String normalizedTitle = normalize(title);
        String normalizedBody = normalize(body);
        String normalizedChapter = normalize(chapterTitle);
        String normalizedSection = normalize(sectionTitle);
        double score = 0.0D;
        Set<String> matchedTerms = new LinkedHashSet<>();

        if (!terms.normalizedRawQuery().isBlank()) {
            if (normalizedBody.contains(terms.normalizedRawQuery())) {
                score += 4.0D;
                matchedTerms.add(terms.rawQuery());
            }
            if (normalizedTitle.contains(terms.normalizedRawQuery())
                    || normalizedChapter.contains(terms.normalizedRawQuery())
                    || normalizedSection.contains(terms.normalizedRawQuery())) {
                score += 2.0D;
                matchedTerms.add(terms.rawQuery());
            }
        }

        for (String token : terms.technicalTokens()) {
            if (containsToken(normalizedBody, token)) {
                score += 2.4D;
                matchedTerms.add(token);
            }
            if (containsToken(normalizedTitle, token)
                    || containsToken(normalizedChapter, token)
                    || containsToken(normalizedSection, token)) {
                score += 1.6D;
                matchedTerms.add(token);
            }
        }

        for (String token : terms.numericUnitTokens()) {
            if (containsToken(normalizedBody, token)) {
                score += 2.8D;
                matchedTerms.add(token);
            }
            if (containsToken(normalizedTitle, token)
                    || containsToken(normalizedChapter, token)
                    || containsToken(normalizedSection, token)) {
                score += 1.8D;
                matchedTerms.add(token);
            }
        }

        for (String token : terms.commonTokens()) {
            if (containsToken(normalizedBody, token)) {
                score += 0.45D;
                matchedTerms.add(token);
            }
            if (containsToken(normalizedTitle, token)
                    || containsToken(normalizedChapter, token)
                    || containsToken(normalizedSection, token)) {
                score += 0.65D;
                matchedTerms.add(token);
            }
        }

        return new MatchScore(score, List.copyOf(matchedTerms));
    }

    private MatchScore scoreExact(
            KeywordTerms terms,
            String title,
            String body,
            String chapterTitle,
            String sectionTitle
    ) {
        String normalizedTitle = normalize(title);
        String normalizedBody = normalize(body);
        String normalizedChapter = normalize(chapterTitle);
        String normalizedSection = normalize(sectionTitle);
        double score = 0.0D;
        Set<String> matchedTerms = new LinkedHashSet<>();

        if (!terms.normalizedRawQuery().isBlank()) {
            if (containsToken(normalizedBody, terms.rawQuery())) {
                score += 2.0D;
                matchedTerms.add(terms.rawQuery());
            }
            if (containsToken(normalizedTitle, terms.rawQuery())
                    || containsToken(normalizedChapter, terms.rawQuery())
                    || containsToken(normalizedSection, terms.rawQuery())) {
                score += 6.0D;
                matchedTerms.add(terms.rawQuery());
            }
        }

        for (String token : terms.exactTokens()) {
            if (containsToken(normalizedBody, token)) {
                score += exactTokenWeight(token, false);
                matchedTerms.add(token);
            }
            if (containsToken(normalizedTitle, token)
                    || containsToken(normalizedChapter, token)
                    || containsToken(normalizedSection, token)) {
                score += exactTokenWeight(token, true);
                matchedTerms.add(token);
            }
        }

        return new MatchScore(score, List.copyOf(matchedTerms));
    }

    private boolean containsToken(String normalizedText, String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        String normalizedToken = normalize(token);
        return normalizedText.contains(normalizedToken)
                || normalizedText.replace(" ", "").contains(normalizedToken.replace(" ", ""));
    }

    private double normalizeKeywordScore(double rawScore, boolean exactSignal) {
        double divisor = exactSignal ? 6.0D : 4.0D;
        return Math.min(1.0D, rawScore / divisor);
    }

    private double normalizeExactScore(double rawScore) {
        return Math.min(1.0D, rawScore / 8.0D);
    }

    private Comparator<RagEvidence> exactEvidenceComparator() {
        return Comparator.comparingDouble((RagEvidence evidence) -> safeScore(evidence.score())).reversed()
                .thenComparing(Comparator.comparingDouble((RagEvidence evidence) -> metadataScore(evidence, "rawExactScore")).reversed());
    }

    private double metadataScore(RagEvidence evidence, String key) {
        if (evidence == null || evidence.metadata() == null) {
            return 0.0D;
        }
        Object value = evidence.metadata().get(key);
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String text) {
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException ignored) {
                return 0.0D;
            }
        }
        return 0.0D;
    }

    private double exactTokenWeight(String token, boolean headingMatch) {
        if (token == null) {
            return 0.0D;
        }
        boolean numericUnit = NUMERIC_UNIT_PATTERN.matcher(token).matches();
        boolean technical = isTechnicalToken(token);
        if (numericUnit) {
            return headingMatch ? 3.0D : 4.0D;
        }
        if (technical) {
            return headingMatch ? 2.8D : 3.4D;
        }
        return headingMatch ? 3.2D : 2.4D;
    }

    private KeywordTerms extractTerms(String query) {
        String rawQuery = query == null ? "" : query.strip();
        String normalizedRawQuery = normalize(rawQuery);
        Set<String> technicalTokens = new LinkedHashSet<>();
        Set<String> numericUnitTokens = new LinkedHashSet<>();
        Set<String> commonTokens = new LinkedHashSet<>();
        Set<String> exactTokens = new LinkedHashSet<>();

        Matcher technicalMatcher = TECHNICAL_TOKEN_PATTERN.matcher(rawQuery);
        while (technicalMatcher.find()) {
            String token = technicalMatcher.group();
            if (isTechnicalToken(token)) {
                technicalTokens.add(token);
            } else if (token.length() >= 2) {
                commonTokens.add(token);
            }
        }

        Matcher numericUnitMatcher = NUMERIC_UNIT_PATTERN.matcher(rawQuery);
        while (numericUnitMatcher.find()) {
            String token = numericUnitMatcher.group();
            if (token != null && !token.isBlank()) {
                numericUnitTokens.add(token.strip());
            }
        }

        Matcher chineseMatcher = CHINESE_SEQUENCE_PATTERN.matcher(rawQuery);
        while (chineseMatcher.find()) {
            String sequence = chineseMatcher.group();
            exactTokens.add(sequence);
            addChineseTerms(sequence, commonTokens);
        }

        if (!rawQuery.isBlank() && rawQuery.length() <= 100) {
            exactTokens.add(rawQuery);
        }
        exactTokens.addAll(numericUnitTokens);
        exactTokens.addAll(technicalTokens);

        return new KeywordTerms(
                rawQuery,
                normalizedRawQuery,
                List.copyOf(numericUnitTokens),
                List.copyOf(technicalTokens),
                List.copyOf(commonTokens),
                List.copyOf(exactTokens)
        );
    }

    private boolean isTechnicalToken(String token) {
        if (token == null || token.length() < 2) {
            return false;
        }
        boolean hasDigit = false;
        boolean hasLetter = false;
        boolean hasTechnicalSymbol = false;
        for (int index = 0; index < token.length(); index++) {
            char current = token.charAt(index);
            if (Character.isDigit(current)) {
                hasDigit = true;
            } else if (isAsciiLetter(current)) {
                hasLetter = true;
            } else {
                hasTechnicalSymbol = true;
            }
        }
        return hasTechnicalSymbol || (hasDigit && hasLetter) || (hasDigit && token.length() <= 8);
    }

    private boolean isAsciiLetter(char value) {
        return (value >= 'a' && value <= 'z') || (value >= 'A' && value <= 'Z');
    }

    private void addChineseTerms(String sequence, Set<String> commonTokens) {
        if (sequence == null || sequence.length() < 2) {
            return;
        }
        commonTokens.add(sequence);
        int maxWindow = Math.min(4, sequence.length());
        for (int window = 2; window <= maxWindow; window++) {
            for (int start = 0; start + window <= sequence.length(); start++) {
                commonTokens.add(sequence.substring(start, start + window));
            }
        }
    }

    private void applyTextChunkLike(LambdaQueryWrapper<KnowledgeDocumentChunk> wrapper, List<String> terms) {
        int[] count = {0};
        for (String term : terms) {
            if (count[0] > 0) {
                wrapper.or();
            }
            wrapper.like(KnowledgeDocumentChunk::getChunkText, term);
            count[0]++;
        }
    }

    private void applyTextExactLike(LambdaQueryWrapper<KnowledgeDocumentChunk> wrapper, List<String> terms) {
        int[] count = {0};
        for (String term : terms) {
            orTextLike(wrapper, term, count, KnowledgeDocumentChunk::getChunkText);
            orTextLike(wrapper, term, count, KnowledgeDocumentChunk::getSectionTitle);
        }
    }

    private void orTextLike(
            LambdaQueryWrapper<KnowledgeDocumentChunk> wrapper,
            String term,
            int[] count,
            com.baomidou.mybatisplus.core.toolkit.support.SFunction<KnowledgeDocumentChunk, ?> column
    ) {
        if (count[0] > 0) {
            wrapper.or();
        }
        wrapper.like(column, term);
        count[0]++;
    }

    private void applyImageLike(LambdaQueryWrapper<KnowledgeDocumentImage> wrapper, List<String> terms) {
        int[] count = {0};
        for (String term : terms) {
            orImageLike(wrapper, term, count, KnowledgeDocumentImage::getSearchableText);
            orImageLike(wrapper, term, count, KnowledgeDocumentImage::getDescription);
            orImageLike(wrapper, term, count, KnowledgeDocumentImage::getChapterTitle);
            orImageLike(wrapper, term, count, KnowledgeDocumentImage::getSectionTitle);
            orImageLike(wrapper, term, count, KnowledgeDocumentImage::getImageType);
            orImageLike(wrapper, term, count, KnowledgeDocumentImage::getFileName);
        }
    }

    private void orImageLike(
            LambdaQueryWrapper<KnowledgeDocumentImage> wrapper,
            String term,
            int[] count,
            com.baomidou.mybatisplus.core.toolkit.support.SFunction<KnowledgeDocumentImage, ?> column
    ) {
        if (count[0] > 0) {
            wrapper.or();
        }
        wrapper.like(column, term);
        count[0]++;
    }

    private List<KnowledgeDocumentChunk> findTitleMatchedTextChunks(
            List<KnowledgeDocument> documents,
            KeywordTerms terms,
            VectorSearchFilter filter,
            int topK
    ) {
        List<Long> documentIds = titleMatchedDocumentIds(documents, terms);
        if (documentIds.isEmpty()) {
            return List.of();
        }
        List<KnowledgeDocumentChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .in(KnowledgeDocumentChunk::getDocumentId, documentIds)
                .eq(filter != null && hasText(filter.sourceType()), KnowledgeDocumentChunk::getSourceType, filter == null ? null : filter.sourceType())
                .last("LIMIT " + candidateLimit(topK)));
        return chunks == null ? List.of() : chunks;
    }

    private List<KnowledgeDocumentImage> findTitleMatchedImages(
            List<KnowledgeDocument> documents,
            KeywordTerms terms,
            int topK
    ) {
        List<Long> documentIds = titleMatchedDocumentIds(documents, terms);
        if (documentIds.isEmpty()) {
            return List.of();
        }
        List<KnowledgeDocumentImage> images = imageMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentImage>()
                .eq(KnowledgeDocumentImage::getDeleted, 0)
                .in(KnowledgeDocumentImage::getDocumentId, documentIds)
                .last("LIMIT " + candidateLimit(topK)));
        return images == null ? List.of() : images;
    }

    private List<Long> titleMatchedDocumentIds(List<KnowledgeDocument> documents, KeywordTerms terms) {
        if (documents == null || documents.isEmpty() || terms == null || !terms.hasExactTerms()) {
            return List.of();
        }
        return documents.stream()
                .filter(document -> document != null && document.getId() != null)
                .filter(document -> titleMatchesExactTerms(document.getTitle(), terms))
                .map(KnowledgeDocument::getId)
                .toList();
    }

    private boolean titleMatchesExactTerms(String title, KeywordTerms terms) {
        String normalizedTitle = normalize(title);
        if (normalizedTitle.isBlank()) {
            return false;
        }
        if (!terms.rawQuery().isBlank() && containsToken(normalizedTitle, terms.rawQuery())) {
            return true;
        }
        int strongMatches = 0;
        for (String token : terms.exactTokens()) {
            if (!isStrongTitleToken(token)) {
                continue;
            }
            if (containsToken(normalizedTitle, token)) {
                strongMatches++;
            }
        }
        return strongMatches >= 2 || (strongMatches == 1 && terms.exactTokens().size() == 1);
    }

    private boolean isStrongTitleToken(String token) {
        String normalized = normalize(token);
        return normalized.length() >= 4 || isTechnicalToken(token);
    }

    private List<KnowledgeDocumentChunk> uniqueChunks(
            List<KnowledgeDocumentChunk> primary,
            List<KnowledgeDocumentChunk> secondary
    ) {
        Map<String, KnowledgeDocumentChunk> byKey = new LinkedHashMap<>();
        addChunks(byKey, primary);
        addChunks(byKey, secondary);
        return new ArrayList<>(byKey.values());
    }

    private void addChunks(Map<String, KnowledgeDocumentChunk> byKey, List<KnowledgeDocumentChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return;
        }
        for (KnowledgeDocumentChunk chunk : chunks) {
            if (chunk != null) {
                byKey.putIfAbsent(chunkKey(chunk), chunk);
            }
        }
    }

    private String chunkKey(KnowledgeDocumentChunk chunk) {
        if (chunk.getId() != null) {
            return "ID:" + chunk.getId();
        }
        return "DOC:" + nullToString(chunk.getDocumentId())
                + ":IDX:" + nullToString(chunk.getChunkIndex())
                + ":TEXT:" + normalize(chunk.getChunkText());
    }

    private List<KnowledgeDocumentImage> uniqueImages(
            List<KnowledgeDocumentImage> primary,
            List<KnowledgeDocumentImage> secondary
    ) {
        Map<String, KnowledgeDocumentImage> byKey = new LinkedHashMap<>();
        addImages(byKey, primary);
        addImages(byKey, secondary);
        return new ArrayList<>(byKey.values());
    }

    private void addImages(Map<String, KnowledgeDocumentImage> byKey, List<KnowledgeDocumentImage> images) {
        if (images == null || images.isEmpty()) {
            return;
        }
        for (KnowledgeDocumentImage image : images) {
            if (image != null) {
                byKey.putIfAbsent(imageKey(image), image);
            }
        }
    }

    private String imageKey(KnowledgeDocumentImage image) {
        if (image.getId() != null) {
            return "ID:" + image.getId();
        }
        return "DOC:" + nullToString(image.getDocumentId())
                + ":CHUNK:" + nullToString(image.getChunkId())
                + ":PAGE:" + nullToString(image.getPageNo())
                + ":FILE:" + normalize(image.getFileName());
    }

    private Map<Long, KnowledgeDocument> toDocumentMap(List<KnowledgeDocument> documents) {
        Map<Long, KnowledgeDocument> result = new LinkedHashMap<>();
        for (KnowledgeDocument document : documents) {
            if (document != null && document.getId() != null) {
                result.put(document.getId(), document);
            }
        }
        return result;
    }

    private int normalizeTopK(int topK) {
        if (topK <= 0) {
            return DEFAULT_TOP_K;
        }
        return Math.min(topK, MAX_TOP_K);
    }

    private int candidateLimit(int topK) {
        return Math.min(MAX_CANDIDATE_SIZE, Math.max(60, normalizeTopK(topK) * 30));
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replace('\u00d7', 'x')
                .replace('\u00b7', '.')
                .replaceAll("\\s+", " ")
                .strip();
    }

    private double safeScore(Double score) {
        return score == null ? 0.0D : score;
    }

    private Map<String, Object> imageMetadata(
            KnowledgeDocumentImage image,
            MatchScore matchScore,
            RagSourceLocation sourceLocation
    ) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "keyword_image");
        metadata.put("rawKeywordScore", matchScore.rawScore());
        metadata.put("matchedKeywords", matchScore.matchedTerms());
        putIfNotNull(metadata, "sourceLocation", sourceLocation);
        putIfNotNull(metadata, "sourceType", "IMAGE_DESCRIPTION");
        putIfNotNull(metadata, "imageType", image.getImageType());
        putIfNotNull(metadata, "chapterTitle", image.getChapterTitle());
        putIfNotNull(metadata, "sectionTitle", image.getSectionTitle());
        return metadata;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String displayImageContent(String... candidates) {
        for (String candidate : candidates) {
            String cleaned = cleanImageDisplayText(candidate);
            if (!cleaned.isBlank()) {
                return cleaned;
            }
        }
        return "";
    }

    private String cleanImageDisplayText(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String text = value.strip();
        int descriptionIndex = indexOfDescriptionBlock(text);
        if (descriptionIndex >= 0) {
            text = text.substring(descriptionIndex).strip();
        }
        text = text
                .replaceAll("(?im)^\\s*(imageType|pageNo|imageIndex|imageUrl|score|vectorId|metadata)\\s*[:：].*$", "")
                .replaceAll("\\n{3,}", "\n\n")
                .strip();
        if (text.startsWith("{") || text.startsWith("[")
                || text.contains("metadataJson")
                || text.contains("relatedChunkIdsJson")) {
            return "";
        }
        return text;
    }

    private int indexOfDescriptionBlock(String text) {
        int colonIndex = text.indexOf("description:");
        int chineseColonIndex = text.indexOf("description：");
        if (colonIndex < 0) {
            return chineseColonIndex < 0 ? -1 : chineseColonIndex + "description：".length();
        }
        if (chineseColonIndex < 0) {
            return colonIndex + "description:".length();
        }
        return Math.min(colonIndex + "description:".length(), chineseColonIndex + "description：".length());
    }

    private String nullToString(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private Map<String, Object> chunkLocator(KnowledgeDocumentChunk chunk) {
        Map<String, Object> locator = new LinkedHashMap<>();
        if (chunk == null) {
            return locator;
        }
        putIfNotNull(locator, "sourceType", chunk.getSourceType());
        putIfNotNull(locator, "chunkIndex", chunk.getChunkIndex());
        putIfNotNull(locator, "pageNumber", chunk.getPageNumber());
        putIfNotNull(locator, "sectionTitle", chunk.getSectionTitle());
        putIfNotNull(locator, "textStartOffset", chunk.getTextStartOffset());
        putIfNotNull(locator, "textEndOffset", chunk.getTextEndOffset());
        putIfNotNull(locator, "pageTextStartOffset", chunk.getPageTextStartOffset());
        putIfNotNull(locator, "pageTextEndOffset", chunk.getPageTextEndOffset());
        putIfNotNull(locator, "bbox", sourceLocationFactory.parseJsonOrText(chunk.getBboxJson()));
        putIfNotNull(locator, "bboxJson", chunk.getBboxJson());
        putIfNotNull(locator, "sourceUrl", documentSourceUrl(chunk.getDocumentId(), chunk.getSourceUrl()));
        putIfNotNull(locator, "anchor", chunk.getAnchor());
        putIfNotNull(locator, "sourceLocation", chunk.getSourceLocation());
        putIfNotNull(locator, "viewerUrl", viewerUrl(chunk.getDocumentId(), chunk.getPageNumber(), chunk.getId(), null, chunk.getAnchor()));
        putIfNotNull(locator, "parserName", chunk.getParserName());
        putIfNotNull(locator, "ocrProvider", chunk.getOcrProvider());
        putIfNotNull(locator, "ocrConfidence", chunk.getOcrConfidence());
        putIfNotNull(locator, "metadataJson", chunk.getMetadataJson());
        return locator;
    }

    private void putIfNotNull(Map<String, Object> target, String key, Object value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String documentSourceUrl(Long documentId, String fallback) {
        if (documentId == null) {
            return fallback;
        }
        return "/api/knowledge/documents/" + documentId + "/file";
    }

    private String viewerUrl(Long documentId, Integer pageNumber, Long chunkId, Long imageId, String anchor) {
        if (documentId == null) {
            return anchor;
        }
        StringBuilder builder = new StringBuilder("/knowledge/viewer?documentId=").append(documentId);
        if (pageNumber != null) {
            builder.append("&page=").append(pageNumber);
        }
        if (chunkId != null) {
            builder.append("&chunkId=").append(chunkId);
        }
        if (imageId != null) {
            builder.append("&imageId=").append(imageId);
        }
        if (anchor != null && !anchor.isBlank()) {
            builder.append("&anchor=").append(URLEncoder.encode(anchor, StandardCharsets.UTF_8));
        }
        return builder.toString();
    }

    private record KeywordTerms(
            String rawQuery,
            String normalizedRawQuery,
            List<String> numericUnitTokens,
            List<String> technicalTokens,
            List<String> commonTokens,
            List<String> exactTokens
    ) {
        private boolean hasSearchTerms() {
            return !normalizedRawQuery.isBlank() || !technicalTokens.isEmpty() || !commonTokens.isEmpty();
        }

        private boolean hasExactTerms() {
            return exactTokens != null && !exactTokens.isEmpty();
        }

        private boolean hasExactSignal() {
            return !numericUnitTokens.isEmpty() || technicalTokens.stream().anyMatch(token -> token.matches(".*\\d.*"));
        }

        private List<String> sqlTerms() {
            Set<String> terms = new LinkedHashSet<>();
            if (!rawQuery.isBlank() && rawQuery.length() <= 100) {
                terms.add(rawQuery);
            }
            terms.addAll(numericUnitTokens);
            terms.addAll(technicalTokens);
            terms.addAll(commonTokens);
            return terms.stream()
                    .filter(term -> term != null && !term.isBlank())
                    .limit(MAX_SQL_TERM_SIZE)
                    .toList();
        }

        private List<String> exactSqlTerms() {
            return exactTokens.stream()
                    .filter(term -> term != null && !term.isBlank() && term.length() <= 100)
                    .limit(MAX_SQL_TERM_SIZE)
                    .toList();
        }
    }

    private record MatchScore(double rawScore, List<String> matchedTerms) {
    }
}
