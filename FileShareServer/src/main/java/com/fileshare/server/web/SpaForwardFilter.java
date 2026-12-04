package com.fileshare.server.web;

import java.io.IOException;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 前端单页应用路由回退过滤器。
 *
 * @author by AI.Coding
 */
@Component
public class SpaForwardFilter extends OncePerRequestFilter {

    private static final String INDEX_PATH = "/index.html";

    /**
     * 判断当前请求是否跳过前端路由回退。
     *
     * @param request 当前 HTTP 请求
     * @return true 表示跳过过滤器，false 表示执行前端首页转发
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = getRequestPath(request);

        // 只有浏览器页面 GET 请求需要回退，后端接口、WebSocket、Actuator、静态资源和首页交给原有处理链。
        return !"GET".equalsIgnoreCase(request.getMethod())
                || "/".equals(path)
                || path.startsWith("/api/")
                || "/api".equals(path)
                || path.startsWith("/ws/")
                || "/ws".equals(path)
                || path.startsWith("/actuator/")
                || "/actuator".equals(path)
                || hasFileExtension(path);
    }

    /**
     * 将前端页面路由转发到 SPA 入口文件。
     *
     * @param request 当前 HTTP 请求
     * @param response 当前 HTTP 响应
     * @param filterChain 过滤器链
     * @throws ServletException 转发异常
     * @throws IOException IO 异常
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        // 前端路由由浏览器端接管，服务端只负责返回同一个 index.html 入口。
        request.getRequestDispatcher(INDEX_PATH).forward(request, response);
    }

    /**
     * 获取去掉上下文路径后的请求路径。
     *
     * @param request 当前 HTTP 请求
     * @return 应用内请求路径
     */
    private String getRequestPath(HttpServletRequest request) {
        String contextPath = request.getContextPath();
        String requestUri = request.getRequestURI();
        if (contextPath == null || contextPath.length() == 0) {
            return requestUri;
        }
        return requestUri.substring(contextPath.length());
    }

    /**
     * 判断路径最后一段是否包含文件扩展名。
     *
     * @param path 应用内请求路径
     * @return true 表示该路径像静态资源文件
     */
    private boolean hasFileExtension(String path) {
        int lastSlashIndex = path.lastIndexOf('/');
        String lastSegment = lastSlashIndex >= 0 ? path.substring(lastSlashIndex + 1) : path;
        // 带扩展名的资源交给 Spring 静态资源处理器，避免不存在资源被伪装成前端页面。
        return lastSegment.contains(".");
    }
}
