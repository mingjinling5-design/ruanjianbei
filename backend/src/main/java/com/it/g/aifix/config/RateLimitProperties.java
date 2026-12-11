package com.it.g.aifix.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aifix.rate-limit")
public class RateLimitProperties {

    private boolean enabled = true;
    private boolean failOpen = false;
    private boolean trustForwardedHeaders = false;
    private String keyPrefix = "aifix:rate_limit";
    private Rule defaultRule = new Rule(120, 60);
    private Rule auth = new Rule(5, 60);
    private Rule chat = new Rule(20, 60);
    private Rule upload = new Rule(10, 60);
    private Rule search = new Rule(60, 60);
    private Rule admin = new Rule(30, 60);

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isFailOpen() {
        return failOpen;
    }

    public void setFailOpen(boolean failOpen) {
        this.failOpen = failOpen;
    }

    /**
     * 是否信任 X-Forwarded-For / X-Real-IP 来判定客户端 IP。
     * <p>
     * 默认关闭：这两个头由客户端任意构造，信任它们等于让攻击者每次请求
     * 伪造一个新 IP，从而绕过按 IP 计数的限流（尤其是 5 次/分钟的登录限流）。
     * 只有当服务部署在可信反向代理之后、且代理会覆盖这两个头时才应开启。
     * </p>
     */
    public boolean isTrustForwardedHeaders() {
        return trustForwardedHeaders;
    }

    public void setTrustForwardedHeaders(boolean trustForwardedHeaders) {
        this.trustForwardedHeaders = trustForwardedHeaders;
    }

    public String getKeyPrefix() {
        return keyPrefix;
    }

    public void setKeyPrefix(String keyPrefix) {
        this.keyPrefix = keyPrefix;
    }

    public Rule getDefaultRule() {
        return defaultRule;
    }

    public void setDefaultRule(Rule defaultRule) {
        this.defaultRule = defaultRule;
    }

    public Rule getAuth() {
        return auth;
    }

    public void setAuth(Rule auth) {
        this.auth = auth;
    }

    public Rule getChat() {
        return chat;
    }

    public void setChat(Rule chat) {
        this.chat = chat;
    }

    public Rule getUpload() {
        return upload;
    }

    public void setUpload(Rule upload) {
        this.upload = upload;
    }

    public Rule getSearch() {
        return search;
    }

    public void setSearch(Rule search) {
        this.search = search;
    }

    public Rule getAdmin() {
        return admin;
    }

    public void setAdmin(Rule admin) {
        this.admin = admin;
    }

    public Rule ruleFor(String group) {
        if ("auth".equals(group)) {
            return normalized(auth);
        }
        if ("chat".equals(group)) {
            return normalized(chat);
        }
        if ("upload".equals(group)) {
            return normalized(upload);
        }
        if ("search".equals(group)) {
            return normalized(search);
        }
        if ("admin".equals(group)) {
            return normalized(admin);
        }
        return normalized(defaultRule);
    }

    private Rule normalized(Rule rule) {
        if (rule == null) {
            return defaultRule;
        }
        if (rule.maxRequests < 1) {
            rule.maxRequests = 1;
        }
        if (rule.windowSeconds < 1) {
            rule.windowSeconds = 60;
        }
        return rule;
    }

    public static class Rule {

        private int maxRequests;
        private int windowSeconds;

        public Rule() {
        }

        public Rule(int maxRequests, int windowSeconds) {
            this.maxRequests = maxRequests;
            this.windowSeconds = windowSeconds;
        }

        public int getMaxRequests() {
            return maxRequests;
        }

        public void setMaxRequests(int maxRequests) {
            this.maxRequests = maxRequests;
        }

        public int getWindowSeconds() {
            return windowSeconds;
        }

        public void setWindowSeconds(int windowSeconds) {
            this.windowSeconds = windowSeconds;
        }
    }
}
