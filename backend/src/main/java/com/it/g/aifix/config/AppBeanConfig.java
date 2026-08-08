package com.it.g.aifix.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.concurrent.Executor;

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
     *
     * @return 自动注册时间模块且禁用时间戳输出的 ObjectMapper
     */
    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper()
                .findAndRegisterModules()
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    /**
     * 后端异步任务线程池（知识图谱重建、文档索引任务并发处理等）。
     * 线程数由 aifix.task.concurrency (AIFIX_TASK_CONCURRENCY) 控制，默认 4。
     */
    @Bean(name = "aifixTaskExecutor")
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
}