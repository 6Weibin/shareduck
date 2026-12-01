package com.fileshare.server.file;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 文件配置测试。
 *
 * @author by AI.Coding
 */
class FilePropertiesTests {

    /**
     * 验证保存期限默认配置。
     */
    @Test
    void defaultsShouldMatchRetentionPolicy() {
        FileProperties properties = new FileProperties();

        assertThat(properties.getPublicRetentionMinutes()).isEqualTo(7200);
        assertThat(properties.getPrivateRetentionMinutes()).isEqualTo(21600);
        assertThat(properties.getCleanupIntervalMs()).isEqualTo(60000L);
        assertThat(properties.getCleanupBatchSize()).isEqualTo(100);
    }

    /**
     * 验证保存期限配置必须大于 0。
     */
    @Test
    void validationShouldRejectNonPositiveValues() {
        FileProperties properties = new FileProperties();
        properties.setPublicRetentionMinutes(0);

        assertThatThrownBy(properties::afterPropertiesSet)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("public-retention-minutes");
    }
}
