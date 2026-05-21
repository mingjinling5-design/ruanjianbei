package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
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
    private static final Pattern CHINESE_SEQUENCE_PATTERN = Pattern.compile("[\\u4E00-\\u9FFF]{2,}");

    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeDocumentChunkMapper chunkMapper;
    private final KnowledgeDocumentImageMapper imageMapper;

    public KeywordSearchService(
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentChunkMapper chunkMapper,
            KnowledgeDocumentImageMapper imageMapper
    ) {
        this.documentMapper = documentMapper;
        this.chunkMapper = chunkMapper;
        this.imageMapper = imageMapper;
    }

    public List<RagEvidence> searchTextChunks(String query, Long deviceId, int topK) {
        KeywordTerms terms = extractTerms(query);
        if (!terms.hasSearchTerms()) {
            return List.of();
        }
        List<KnowledgeDocument> documents = approvedDocuments(deviceId);
        if (documents.isEmpty()) {
            return List.of();
        }
        Map<Long, KnowledgeDocument> documentsById = toDocumentMap(documents);
        List<KnowledgeDocumentChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .in(KnowledgeDocumentChunk::getDocumentId, documentsById.keySet())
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
        KeywordTerms terms = extractTerms(query);
        if (!terms.hasSearchTerms()) {
            return List.of();
        }
        List<KnowledgeDocument> documents = approvedDocuments(deviceId);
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

    public boolean hasExactMatchSignal(String query) {
        return extractTerms(query).hasExactSignal();
    }

    private List<KnowledgeDocument> approvedDocuments(Long deviceId) {
        return documentMapper.selectList(new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .eq(KnowledgeDocument::getReviewStatus, ReviewStatus.APPROVED)
                .eq(deviceId != null, KnowledgeDocument::getDeviceId, deviceId));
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
        return new RagEvidence(
                RagEvidenceType.TEXT,
                chunk.getDocumentId(),
                chunk.getId(),
                null,
                document.getTitle(),
                chunk.getChunkText(),
                null,
                null,
                normalizeKeywordScore(matchScore.rawScore(), terms.hasExactSignal()),
                Map.of(
                        "source", "keyword_text",
                        "rawKeywordScore", matchScore.rawScore(),
                        "matchedKeywords", matchScore.matchedTerms()
                )
        );
    }

    private RagEvidence toImageEvidence(KnowledgeDocumentImage image, KnowledgeDocument document, KeywordTerms terms) {
        if (image == null || document == null) {
            return null;
        }
        String content = firstNonBlank(image.getSearchableText(), image.getDescription());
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
                Map.of(
                        "source", "keyword_image",
                        "rawKeywordScore", matchScore.rawScore(),
                        "matchedKeywords", matchScore.matchedTerms()
                )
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

    private boolean containsToken(String normalizedText, String token) {
        return token != null && !token.isBlank() && normalizedText.contains(normalize(token));
    }

    private double normalizeKeywordScore(double rawScore, boolean exactSignal) {
        double divisor = exactSignal ? 6.0D : 4.0D;
        return Math.min(1.0D, rawScore / divisor);
    }

    private KeywordTerms extractTerms(String query) {
        String rawQuery = query == null ? "" : query.strip();
        String normalizedRawQuery = normalize(rawQuery);
        Set<String> technicalTokens = new LinkedHashSet<>();
        Set<String> commonTokens = new LinkedHashSet<>();

        Matcher technicalMatcher = TECHNICAL_TOKEN_PATTERN.matcher(rawQuery);
        while (technicalMatcher.find()) {
            String token = technicalMatcher.group();
            if (isTechnicalToken(token)) {
                technicalTokens.add(token);
            } else if (token.length() >= 2) {
                commonTokens.add(token);
            }
        }

        Matcher chineseMatcher = CHINESE_SEQUENCE_PATTERN.matcher(rawQuery);
        while (chineseMatcher.find()) {
            addChineseTerms(chineseMatcher.group(), commonTokens);
        }

        return new KeywordTerms(
                rawQuery,
                normalizedRawQuery,
                List.copyOf(technicalTokens),
                List.copyOf(commonTokens)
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

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String nullToString(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private record KeywordTerms(
            String rawQuery,
            String normalizedRawQuery,
            List<String> technicalTokens,
            List<String> commonTokens
    ) {
        private boolean hasSearchTerms() {
            return !normalizedRawQuery.isBlank() || !technicalTokens.isEmpty() || !commonTokens.isEmpty();
        }

        private boolean hasExactSignal() {
            return technicalTokens.stream().anyMatch(token -> token.matches(".*\\d.*"));
        }

        private List<String> sqlTerms() {
            Set<String> terms = new LinkedHashSet<>();
            if (!rawQuery.isBlank() && rawQuery.length() <= 100) {
                terms.add(rawQuery);
            }
            terms.addAll(technicalTokens);
            terms.addAll(commonTokens);
            return terms.stream()
                    .filter(term -> term != null && !term.isBlank())
                    .limit(MAX_SQL_TERM_SIZE)
                    .toList();
        }
    }

    private record MatchScore(double rawScore, List<String> matchedTerms) {
    }
}
