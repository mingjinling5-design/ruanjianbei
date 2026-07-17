package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

@Service
public class SseEventStoreService {

    public static final Duration EVENT_TTL = Duration.ofMinutes(30);
    public static final int MAX_EVENTS_PER_SCOPE = 200;
    private static final int DEFAULT_QUERY_LIMIT = 100;
    private static final String KEY_PREFIX = "aifix:sse";
    private static final String GLOBAL_SEQUENCE_KEY = KEY_PREFIX + ":event:seq";
    private static final Pattern SECRET_VALUE_PATTERN = Pattern.compile(
            "(?i)(authorization\\s*[:=]\\s*bearer\\s+[^\\s,;]+|bearer\\s+[^\\s,;]+|(api[-_ ]?key|access[-_ ]?token|password|secret)\\s*[:=]\\s*[^\\s,;]+)"
    );
    private static final Logger log = LoggerFactory.getLogger(SseEventStoreService.class);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final AtomicLong fallbackSequence = new AtomicLong(System.currentTimeMillis() * 1000L);

    public SseEventStoreService(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public StoredSseEvent append(String runId, String conversationId, String eventName, Object payload) {
        String eventId = nextEventId();
        StoredSseEvent event = new StoredSseEvent(
                eventId,
                normalizeEventName(eventName),
                sanitize(payload),
                blankToNull(runId),
                blankToNull(conversationId),
                LocalDateTime.now()
        );
        try {
            String encoded = objectMapper.writeValueAsString(event);
            List<String> keys = eventKeys(event.runId(), event.conversationId());
            for (String key : keys) {
                redisTemplate.opsForList().rightPush(key, encoded);
                redisTemplate.opsForList().trim(key, -MAX_EVENTS_PER_SCOPE, -1);
                redisTemplate.expire(key, EVENT_TTL.toSeconds(), TimeUnit.SECONDS);
            }
        } catch (Exception exception) {
            log.warn(
                    "SSE event Redis cache degraded; eventId={}, event={}, reason={}",
                    event.id(),
                    event.event(),
                    errorSummary(exception)
            );
            log.debug("SSE event Redis cache failure details", exception);
        }
        return event;
    }

    public List<StoredSseEvent> listByRunId(String runId, String lastEventId, Integer limit) {
        return listByKey(runKey(runId), lastEventId, limit);
    }

    public List<StoredSseEvent> listByConversationId(String conversationId, String lastEventId, Integer limit) {
        return listByKey(conversationKey(conversationId), lastEventId, limit);
    }

    private List<StoredSseEvent> listByKey(String key, String lastEventId, Integer limit) {
        int safeLimit = safeLimit(limit);
        try {
            List<String> values = redisTemplate.opsForList().range(key, 0, -1);
            if (values == null || values.isEmpty()) {
                return List.of();
            }
            Long lastId = parseEventId(lastEventId);
            List<StoredSseEvent> events = new ArrayList<>();
            for (String value : values) {
                StoredSseEvent event = objectMapper.readValue(value, StoredSseEvent.class);
                if (isAfter(event.id(), lastId, lastEventId)) {
                    events.add(event);
                }
            }
            if (events.size() <= safeLimit) {
                return events;
            }
            return events.subList(events.size() - safeLimit, events.size());
        } catch (Exception exception) {
            log.warn("SSE event Redis cache read degraded; key={}, reason={}", key, errorSummary(exception));
            log.debug("SSE event Redis cache read failure details", exception);
            return List.of();
        }
    }

    private String nextEventId() {
        try {
            Long value = redisTemplate.opsForValue().increment(GLOBAL_SEQUENCE_KEY);
            if (value != null) {
                return String.valueOf(value);
            }
        } catch (Exception exception) {
            log.warn("SSE event Redis sequence degraded; using local fallback: {}", errorSummary(exception));
            log.debug("SSE event Redis sequence failure details", exception);
        }
        return String.valueOf(fallbackSequence.incrementAndGet());
    }

    private String errorSummary(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank()
                ? exception.getClass().getSimpleName()
                : exception.getClass().getSimpleName() + ": " + message;
    }

    private List<String> eventKeys(String runId, String conversationId) {
        List<String> keys = new ArrayList<>(2);
        if (runId != null) {
            keys.add(runKey(runId));
        }
        if (conversationId != null) {
            String conversationKey = conversationKey(conversationId);
            if (!keys.contains(conversationKey)) {
                keys.add(conversationKey);
            }
        }
        return keys;
    }

    private String runKey(String runId) {
        return KEY_PREFIX + ":run:" + requireScopeId(runId) + ":events";
    }

    private String conversationKey(String conversationId) {
        return KEY_PREFIX + ":conversation:" + requireScopeId(conversationId) + ":events";
    }

    private Object sanitize(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> sanitized = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = String.valueOf(entry.getKey());
                sanitized.put(key, isSensitiveKey(key) ? "***" : sanitize(entry.getValue()));
            }
            return sanitized;
        }
        if (value instanceof Iterable<?> iterable) {
            List<Object> sanitized = new ArrayList<>();
            for (Object item : iterable) {
                sanitized.add(sanitize(item));
            }
            return sanitized;
        }
        if (value instanceof CharSequence sequence) {
            return SECRET_VALUE_PATTERN.matcher(sequence).replaceAll("***");
        }
        if (isSimpleValue(value)) {
            return value;
        }
        Object converted = objectMapper.convertValue(value, Object.class);
        return sanitize(converted);
    }

    private boolean isSensitiveKey(String key) {
        String normalized = key == null ? "" : key.toLowerCase(Locale.ROOT);
        return normalized.contains("token")
                || normalized.contains("authorization")
                || normalized.contains("apikey")
                || normalized.contains("api_key")
                || normalized.contains("password")
                || normalized.contains("secret");
    }

    private boolean isSimpleValue(Object value) {
        return value instanceof Number || value instanceof Boolean || value instanceof Character;
    }

    private boolean isAfter(String eventId, Long lastId, String rawLastEventId) {
        if (rawLastEventId == null || rawLastEventId.isBlank()) {
            return true;
        }
        Long current = parseEventId(eventId);
        if (current != null && lastId != null) {
            return current > lastId;
        }
        return eventId != null && eventId.compareTo(rawLastEventId) > 0;
    }

    private Long parseEventId(String eventId) {
        if (eventId == null || eventId.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(eventId.strip());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private int safeLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_QUERY_LIMIT;
        }
        return Math.min(limit, MAX_EVENTS_PER_SCOPE);
    }

    private String normalizeEventName(String eventName) {
        return eventName == null || eventName.isBlank() ? "message" : eventName.strip();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private String requireScopeId(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("SSE event scope id must not be blank");
        }
        return value.strip();
    }

    public record StoredSseEvent(
            String id,
            String event,
            Object data,
            String runId,
            String conversationId,
            LocalDateTime createdAt
    ) {
    }
}
