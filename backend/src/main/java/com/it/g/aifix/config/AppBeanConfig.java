package com.it.g.aifix.config;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.module.SimpleModule;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.concurrent.Executor;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicInteger;

@Configuration
public class AppBeanConfig {

    /**
     * 密码加密器。
     *
     * @return BCrypt 加密器
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 统一 JSON 序列化器。
     * LocalDateTime 反序列化同时接受 "yyyy-MM-dd HH:mm:ss"（项目 API 返回格式，前端会原样回传）
     * 与 ISO "yyyy-MM-dd'T'HH:mm:ss" 两种格式，避免“请求体格式错误”。
     *
     * @return 自动注册时间模块且禁用时间戳输出的 ObjectMapper
     */
    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper()
                .findAndRegisterModules()
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .registerModule(new SimpleModule().addDeserializer(LocalDateTime.class, new LenientLocalDateTimeDeserializer()));
    }

    /** 兼容空格与 ISO 'T' 分隔两种 LocalDateTime 文本格式的反序列化器。 */
    private static final class LenientLocalDateTimeDeserializer extends JsonDeserializer<LocalDateTime> {
        private static final DateTimeFormatter SPACE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        @Override
        public LocalDateTime deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            String text = parser.getText();
            if (text == null || text.isBlank()) {
                return null;
            }
            String trimmed = text.trim();
            try {
                return LocalDateTime.parse(trimmed, SPACE_FORMAT);
            } catch (DateTimeParseException spaceFailure) {
                try {
                    return LocalDateTime.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
                } catch (DateTimeParseException isoFailure) {
                    return (LocalDateTime) context.handleWeirdStringValue(
                            LocalDateTime.class, trimmed,
                            "expected yyyy-MM-dd HH:mm:ss or yyyy-MM-dd'T'HH:mm:ss");
                }
            }
        }
    }

    /**
     * 后端异步任务线程池（知识图谱重建、文档索引任务并发处理等）。
     * 线程数由 aifix.task.concurrency (AIFIX_TASK_CONCURRENCY) 控制，默认 4。
     */
    @Bean(name = "aifixTaskExecutor")
    @Primary
    public Executor aifixTaskExecutor(AiTaskProperties properties) {
        int concurrency = properties.resolvedConcurrency();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(concurrency);
        executor.setMaxPoolSize(Math.max(concurrency, concurrency * 2));
        executor.setQueueCapacity(properties.resolvedQueueCapacity());
        executor.setThreadNamePrefix("aifix-task-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    @Bean(name = "agentRunExecutor")
    public Executor agentRunExecutor(
            @Value("${aifix.agent.executor.core-size:6}") int coreSize,
            @Value("${aifix.agent.executor.max-size:8}") int maxSize,
            @Value("${aifix.agent.executor.queue-capacity:100}") int queueCapacity
    ) {
        return boundedExecutor(coreSize, maxSize, queueCapacity, "agent-run-");
    }

    @Bean(name = "chatStreamExecutor")
    public Executor chatStreamExecutor(
            @Value("${aifix.chat-stream.executor.core-size:6}") int coreSize,
            @Value("${aifix.chat-stream.executor.max-size:8}") int maxSize,
            @Value("${aifix.chat-stream.executor.queue-capacity:100}") int queueCapacity
    ) {
        return boundedExecutor(coreSize, maxSize, queueCapacity, "chat-stream-");
    }

    @Bean(name = "imageInsightExecutor")
    public Executor imageInsightExecutor(
            @Value("${aifix.image-insight.executor.core-size:4}") int coreSize,
            @Value("${aifix.image-insight.executor.max-size:4}") int maxSize,
            @Value("${aifix.image-insight.executor.queue-capacity:20}") int queueCapacity
    ) {
        return boundedExecutor(coreSize, maxSize, queueCapacity, "image-insight-");
    }

    @Bean(name = "sseHeartbeatScheduler", destroyMethod = "shutdownNow")
    public ScheduledExecutorService sseHeartbeatScheduler(
            @Value("${aifix.sse.heartbeat.pool-size:2}") int poolSize
    ) {
        ScheduledThreadPoolExecutor scheduler = new ScheduledThreadPoolExecutor(
                Math.max(1, poolSize),
                namedThreadFactory("sse-heartbeat-")
        );
        scheduler.setRemoveOnCancelPolicy(true);
        return scheduler;
    }

    private Executor boundedExecutor(int coreSize, int maxSize, int queueCapacity, String threadNamePrefix) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        int resolvedCore = Math.max(1, coreSize);
        executor.setCorePoolSize(resolvedCore);
        executor.setMaxPoolSize(Math.max(resolvedCore, maxSize));
        executor.setQueueCapacity(Math.max(1, queueCapacity));
        executor.setThreadNamePrefix(threadNamePrefix);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    private ThreadFactory namedThreadFactory(String prefix) {
        AtomicInteger sequence = new AtomicInteger();
        return runnable -> {
            Thread thread = new Thread(runnable, prefix + sequence.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }
}
