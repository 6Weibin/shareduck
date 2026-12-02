package com.fileshare.server.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 前端单页应用路由回退过滤器测试。
 *
 * @author by AI.Coding
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:spa-filter-tests;MODE=MySQL;DATABASE_TO_UPPER=false;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
class SpaForwardFilterTests {

    /**
     * MockMvc 用于在不启动真实端口的情况下验证 Spring MVC 路由行为。
     */
    @Autowired
    private MockMvc mockMvc;

    /**
     * 验证后端 API 不会被前端路由回退逻辑接管。
     *
     * @throws Exception MockMvc 请求异常
     */
    @Test
    void apiHealthShouldKeepBackendResponse() throws Exception {
        // /api/** 必须优先保持后端接口语义，返回 JSON 健康状态。
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    /**
     * 验证一级前端路由刷新时会回退到前端首页。
     *
     * @throws Exception MockMvc 请求异常
     */
    @Test
    void firstLevelSpaRouteShouldForwardToIndex() throws Exception {
        // 不带扩展名的前端页面路径交给浏览器端路由继续处理。
        mockMvc.perform(get("/files"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    /**
     * 验证多级前端路由刷新时会回退到前端首页。
     *
     * @throws Exception MockMvc 请求异常
     */
    @Test
    void nestedSpaRouteShouldForwardToIndex() throws Exception {
        // 多级页面路径也必须返回同一个 SPA 入口文件。
        mockMvc.perform(get("/users/online"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    /**
     * 验证 WebSocket 握手路径不会被前端路由回退接管。
     */
    @Test
    void websocketPathShouldNotForwardToIndex() {
        SpaForwardFilter filter = new SpaForwardFilter();

        assertThat(filter.shouldNotFilter(new MockHttpServletRequest("GET", "/ws/private-chat"))).isTrue();
        assertThat(filter.shouldNotFilter(new MockHttpServletRequest("GET", "/ws"))).isTrue();
    }

    /**
     * 验证带扩展名的静态资源路径不会被前端路由回退逻辑接管。
     *
     * @throws Exception MockMvc 请求异常
     */
    @Test
    void staticAssetPathShouldNotForwardToIndex() throws Exception {
        // 缺失的静态资源应由 Spring 静态资源机制返回 404，而不是伪装成前端页面。
        mockMvc.perform(get("/assets/app.js"))
                .andExpect(status().isNotFound());
    }
}
