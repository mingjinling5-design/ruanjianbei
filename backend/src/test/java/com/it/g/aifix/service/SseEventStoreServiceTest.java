package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class SseEventStoreServiceTest {

    @Test
    void appendsIncrementingEventsAndListsAfterLastEventId() {
        FakeRedisTemplate redisTemplate = new FakeRedisTemplate();
        SseEventStoreService service = newService(redisTemplate);

        SseEventStoreService.StoredSseEvent first = service.append("run-1", null, "run", Map.of("status", "RUNNING"));
        SseEventStoreService.StoredSseEvent second = service.append("run-1", null, "step_finished", Map.of("stepIndex", 1));
        List<SseEventStoreService.StoredSseEvent> restored = service.listByRunId("run-1", "1", 10);

        assertThat(first.id()).isEqualTo("1");
        assertThat(second.id()).isEqualTo("2");
        assertThat(restored).hasSize(1);
        assertThat(restored.get(0).id()).isEqualTo("2");
        assertThat(restored.get(0).event()).isEqualTo("step_finished");
        assertThat(redisTemplate.ttlSeconds("aifix:sse:run:run-1:events"))
                .isEqualTo(SseEventStoreService.EVENT_TTL.toSeconds());
    }

    @Test
    void resumesRunEventsInConsecutivePagesWithoutSkippingUnreadEvents() {
        FakeRedisTemplate redisTemplate = new FakeRedisTemplate();
        SseEventStoreService service = newService(redisTemplate);
        for (int step = 1; step <= 5; step++) {
            service.append("run-pages", null, "step_finished", Map.of("stepIndex", step));
        }

        List<SseEventStoreService.StoredSseEvent> firstPage = service.listByRunId("run-pages", "1", 2);

        assertThat(firstPage).extracting(SseEventStoreService.StoredSseEvent::id).containsExactly("2", "3");
        String nextCursor = firstPage.get(firstPage.size() - 1).id();
        List<SseEventStoreService.StoredSseEvent> secondPage = service.listByRunId("run-pages", nextCursor, 2);
        assertThat(secondPage).extracting(SseEventStoreService.StoredSseEvent::id).containsExactly("4", "5");
        assertThat(service.listByRunId("run-pages", secondPage.get(secondPage.size() - 1).id(), 2)).isEmpty();
    }

    @Test
    void resumesConversationEventsWithoutSkippingWhenDefaultLimitIsExceeded() {
        FakeRedisTemplate redisTemplate = new FakeRedisTemplate();
        SseEventStoreService service = newService(redisTemplate);
        for (int step = 1; step <= 150; step++) {
            service.append(null, "conv-pages", "message", Map.of("stepIndex", step));
        }

        List<SseEventStoreService.StoredSseEvent> firstPage = service.listByConversationId("conv-pages", "1", null);

        assertThat(firstPage).hasSize(100);
        assertThat(firstPage.get(0).id()).isEqualTo("2");
        assertThat(firstPage.get(firstPage.size() - 1).id()).isEqualTo("101");
        List<SseEventStoreService.StoredSseEvent> secondPage = service.listByConversationId("conv-pages", "101", null);
        assertThat(secondPage).hasSize(49);
        assertThat(secondPage.get(0).id()).isEqualTo("102");
        assertThat(secondPage.get(secondPage.size() - 1).id()).isEqualTo("150");
    }

    @Test
    void keepsLatestEventsWhenNoResumeCursorIsProvided() {
        FakeRedisTemplate redisTemplate = new FakeRedisTemplate();
        SseEventStoreService service = newService(redisTemplate);
        for (int step = 1; step <= 5; step++) {
            service.append("run-latest", null, "step_finished", Map.of("stepIndex", step));
        }

        assertThat(service.listByRunId("run-latest", null, 2))
                .extracting(SseEventStoreService.StoredSseEvent::id).containsExactly("4", "5");
        assertThat(service.listByRunId("run-latest", " ", 2))
                .extracting(SseEventStoreService.StoredSseEvent::id).containsExactly("4", "5");
    }

    @Test
    void cachedPayloadScrubsSensitiveTokens() {
        FakeRedisTemplate redisTemplate = new FakeRedisTemplate();
        SseEventStoreService service = newService(redisTemplate);

        service.append(null, "conv-1", "message", Map.of(
                "apiKey", "SECRET-KEY",
                "content", "Authorization: Bearer abc.def",
                "nested", Map.of("accessToken", "TOKEN-1")
        ));

        String encoded = redisTemplate.values("aifix:sse:conversation:conv-1:events").get(0);
        assertThat(encoded)
                .doesNotContain("SECRET-KEY")
                .doesNotContain("abc.def")
                .doesNotContain("TOKEN-1");

        SseEventStoreService.StoredSseEvent restored = service.listByConversationId("conv-1", null, 10).get(0);

        assertThat(restored.id()).isEqualTo("1");
        assertThat(restored.data()).asString().contains("***");
    }

    @Test
    void redisFailureDoesNotBlockEventCreation() {
        FakeRedisTemplate redisTemplate = new FakeRedisTemplate();
        redisTemplate.fail = true;
        SseEventStoreService service = newService(redisTemplate);

        SseEventStoreService.StoredSseEvent event = service.append("run-2", null, "error", Map.of("error", "failed"));

        assertThat(event.id()).isNotBlank();
        assertThat(event.event()).isEqualTo("error");
    }

    private SseEventStoreService newService(StringRedisTemplate redisTemplate) {
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
        return new SseEventStoreService(redisTemplate, objectMapper);
    }

    private static class FakeRedisTemplate extends StringRedisTemplate {
        private final Map<String, List<String>> lists = new HashMap<>();
        private final Map<String, Long> ttlByKey = new HashMap<>();
        private long sequence;
        private boolean fail;

        @Override
        public ValueOperations<String, String> opsForValue() {
            return proxy(ValueOperations.class, (methodName, args) -> {
                if ("increment".equals(methodName)) {
                    if (fail) {
                        throw new IllegalStateException("redis down");
                    }
                    return ++sequence;
                }
                return defaultValue(methodName);
            });
        }

        @Override
        public ListOperations<String, String> opsForList() {
            if (fail) {
                throw new IllegalStateException("redis down");
            }
            return proxy(ListOperations.class, (methodName, args) -> switch (methodName) {
                case "rightPush" -> rightPush((String) args[0], (String) args[1]);
                case "trim" -> {
                    trim((String) args[0], (Long) args[1], (Long) args[2]);
                    yield null;
                }
                case "range" -> range((String) args[0], (Long) args[1], (Long) args[2]);
                default -> defaultValue(methodName);
            });
        }

        @Override
        public Boolean expire(String key, long timeout, TimeUnit unit) {
            ttlByKey.put(key, unit.toSeconds(timeout));
            return true;
        }

        private Long rightPush(String key, String value) {
            List<String> values = lists.computeIfAbsent(key, ignored -> new ArrayList<>());
            values.add(value);
            return (long) values.size();
        }

        private void trim(String key, long start, long end) {
            List<String> values = lists.get(key);
            if (values == null || values.isEmpty()) {
                return;
            }
            int from = normalizeIndex(start, values.size());
            int to = normalizeIndex(end, values.size());
            if (from > to) {
                values.clear();
                return;
            }
            lists.put(key, new ArrayList<>(values.subList(from, to + 1)));
        }

        private List<String> range(String key, long start, long end) {
            List<String> values = lists.getOrDefault(key, List.of());
            if (values.isEmpty()) {
                return List.of();
            }
            int from = normalizeIndex(start, values.size());
            int to = normalizeIndex(end, values.size());
            if (from > to) {
                return List.of();
            }
            return new ArrayList<>(values.subList(from, to + 1));
        }

        private int normalizeIndex(long index, int size) {
            long resolved = index < 0 ? size + index : index;
            if (resolved < 0) {
                return 0;
            }
            if (resolved >= size) {
                return size - 1;
            }
            return (int) resolved;
        }

        private List<String> values(String key) {
            return lists.getOrDefault(key, List.of());
        }

        private Long ttlSeconds(String key) {
            return ttlByKey.get(key);
        }

        @SuppressWarnings("unchecked")
        private <T> T proxy(Class<T> type, Invocation invocation) {
            return (T) Proxy.newProxyInstance(
                    type.getClassLoader(),
                    new Class<?>[]{type},
                    (ignored, method, args) -> invocation.invoke(method.getName(), args == null ? new Object[0] : args)
            );
        }

        private Object defaultValue(String methodName) {
            return methodName.startsWith("is") ? Boolean.FALSE : null;
        }
    }

    private interface Invocation {
        Object invoke(String methodName, Object[] args);
    }
}
