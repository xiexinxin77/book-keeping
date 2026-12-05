package com.sugarjar.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 截图识别模型配置（PRD 6.3）：服务商、模型、地址、密钥、提示词都不写死。
 * MVP 阶段写在 application-*.yml（密钥走环境变量），V1.0 起迁到数据库表 sys_ai_model_config，由管理后台修改。
 * 识别适配层（排期 3.1）按这里的配置调用 OpenAI 兼容协议的多模态模型，主模型失败时用备用模型重试。
 */
@Data
@ConfigurationProperties(prefix = "sugarjar.ai.recognition")
public class AiRecognitionProperties {

    private boolean enabled = false;
    private Model primary;
    private Model fallback;
    private Duration timeout = Duration.ofSeconds(30);
    private int dailyLimitPerUser = 20;
    private String prompt;

    @Data
    public static class Model {
        /** 服务商标识，如 openai、qwen、doubao、zhipu（只用于展示和统计） */
        private String provider;
        /** OpenAI 兼容接口地址，如 https://dashscope.aliyuncs.com/compatible-mode/v1 */
        private String baseUrl;
        /** 模型名称 */
        private String model;
        /** 密钥，不要写进代码仓库，用环境变量传入 */
        private String apiKey;

        /** 给管理后台看的脱敏版本 */
        public Map<String, Object> masked() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("provider", provider);
            m.put("baseUrl", baseUrl);
            m.put("model", model);
            m.put("apiKey", !StringUtils.hasText(apiKey) ? "（未设置）"
                    : apiKey.substring(0, Math.min(4, apiKey.length())) + "****");
            return m;
        }
    }
}
