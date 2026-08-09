package com.it.g.aifix.service.ai.visual;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 真实联调（需要龙芯 18083 服务在线）:走 frp 模型网关调用龙芯图文塔。
 * 不参与常规单测（依赖外部服务），仅在联调时手动执行。
 */
class LocalHttpVisualEmbeddingLiveTest {

    @Test
    void liveImageAndTextEmbeddingViaFrpGateway() {
        LocalHttpVisualEmbeddingService service = new LocalHttpVisualEmbeddingService(
                "https://***REMOVED***:31780/v1", 300, 512, new ObjectMapper());

        List<Double> imageVector = service.embedImage(
                "data:image/png;base64," + "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");
        assertThat(imageVector).hasSize(512);
        System.out.println("image embedding dims=" + imageVector.size() + " first=" + imageVector.get(0));

        List<Double> textVector = service.embedText("更换发动机机油滤清器");
        assertThat(textVector).hasSize(512);
        System.out.println("text embedding dims=" + textVector.size() + " first=" + textVector.get(0));
    }
}
