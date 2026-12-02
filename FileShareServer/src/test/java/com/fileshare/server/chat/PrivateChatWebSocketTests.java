package com.fileshare.server.chat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.fileshare.server.private_share.PrivateShareService;
import com.fileshare.server.user.UserRecord;
import com.fileshare.server.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 点对点聊天 WebSocket 处理测试。
 *
 * @author by AI.Coding
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:private-chat-tests;MODE=MySQL;DATABASE_TO_UPPER=false;DB_CLOSE_DELAY=-1",
        "fileshare.file.max-size=1KB",
        "fileshare.file.allowed-extensions[0]=txt"
})
@AutoConfigureMockMvc
class PrivateChatWebSocketTests {

    /**
     * 文件存储临时目录。
     */
    @TempDir
    static Path storageDir;

    /**
     * MockMvc 用于创建用户与上传文件。
     */
    @Autowired
    private MockMvc mockMvc;

    /**
     * JDBC 模板用于断言历史消息落库状态。
     */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 聊天 WebSocket 处理器。
     */
    @Autowired
    private PrivateChatWebSocketHandler chatHandler;

    /**
     * 聊天握手拦截器。
     */
    @Autowired
    private PrivateChatHandshakeInterceptor handshakeInterceptor;

    /**
     * 用户仓库。
     */
    @Autowired
    private UserRepository userRepository;

    /**
     * 点对点共享业务服务。
     */
    @Autowired
    private PrivateShareService privateShareService;

    /**
     * 当前测试创建的模拟会话。
     */
    private final List<WebSocketSession> sessions = new ArrayList<WebSocketSession>();

    /**
     * 注册测试文件存储目录。
     *
     * @param registry 动态配置注册器
     */
    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("fileshare.file.storage-dir", () -> storageDir.toString());
    }

    /**
     * 每个测试前清理数据。
     *
     * @throws Exception 清理异常
     */
    @BeforeEach
    void setUp() throws Exception {
        jdbcTemplate.update("DELETE FROM fs_private_message");
        jdbcTemplate.update("DELETE FROM fs_private_share");
        jdbcTemplate.update("DELETE FROM fs_file");
        jdbcTemplate.update("DELETE FROM fs_user");
        Files.list(storageDir).forEach(path -> {
            try {
                Files.deleteIfExists(path);
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        });
    }

    /**
     * 每个测试后注销模拟会话，避免影响其他用例。
     */
    @AfterEach
    void tearDown() {
        for (WebSocketSession session : sessions) {
            chatHandler.afterConnectionClosed(session, CloseStatus.NORMAL);
        }
        sessions.clear();
    }

    /**
     * 验证文本消息先落库，再实时推送给接收方和发送方。
     *
     * @throws Exception 测试异常
     */
    @Test
    void textMessageShouldBePushedToReceiverAndPersisted() throws Exception {
        Long senderId = createUser("10.7.0.1");
        Long receiverId = createUser("10.7.0.2");
        UserRecord sender = userRepository.findById(senderId);
        UserRecord receiver = userRepository.findById(receiverId);

        List<String> senderPayloads = new ArrayList<String>();
        List<String> receiverPayloads = new ArrayList<String>();
        WebSocketSession senderSession = createSession("sender-1", sender, senderPayloads);
        WebSocketSession receiverSession = createSession("receiver-1", receiver, receiverPayloads);
        chatHandler.afterConnectionEstablished(senderSession);
        chatHandler.afterConnectionEstablished(receiverSession);
        senderPayloads.clear();
        receiverPayloads.clear();

        chatHandler.handleTextMessage(senderSession, new TextMessage(
                "{\"type\":\"send\",\"peerUserId\":" + receiverId
                        + ",\"content\":\"hello\",\"clientMessageId\":\"c-1\"}"));

        assertThat(receiverPayloads).anyMatch(payload ->
                payload.contains("\"type\":\"message\"")
                        && payload.contains("\"content\":\"hello\"")
                        && payload.contains("\"mine\":false"));
        assertThat(senderPayloads).anyMatch(payload ->
                payload.contains("\"type\":\"sent\"")
                        && payload.contains("\"clientMessageId\":\"c-1\"")
                        && payload.contains("\"mine\":true"));
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM fs_private_message", Integer.class);
        assertThat(count).isEqualTo(1);
    }

    /**
     * 验证已读上报会更新数据库历史状态并通知发送方。
     *
     * @throws Exception 测试异常
     */
    @Test
    void readEventShouldMarkDatabaseAndNotifySender() throws Exception {
        Long senderId = createUser("10.7.0.3");
        Long receiverId = createUser("10.7.0.4");
        UserRecord sender = userRepository.findById(senderId);
        UserRecord receiver = userRepository.findById(receiverId);
        privateShareService.sendTextRecord(sender, receiverId, "unread");

        List<String> senderPayloads = new ArrayList<String>();
        List<String> receiverPayloads = new ArrayList<String>();
        WebSocketSession senderSession = createSession("sender-2", sender, senderPayloads);
        WebSocketSession receiverSession = createSession("receiver-2", receiver, receiverPayloads);
        chatHandler.afterConnectionEstablished(senderSession);
        chatHandler.afterConnectionEstablished(receiverSession);
        senderPayloads.clear();
        receiverPayloads.clear();

        chatHandler.handleTextMessage(receiverSession, new TextMessage(
                "{\"type\":\"read\",\"peerUserId\":" + senderId + "}"));

        Integer unread = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM fs_private_message WHERE receiver_read_at IS NULL", Integer.class);
        assertThat(unread).isZero();
        assertThat(senderPayloads).anyMatch(payload ->
                payload.contains("\"type\":\"read\"") && payload.contains("\"readerUserId\":" + receiverId));
        assertThat(receiverPayloads).anyMatch(payload ->
                payload.contains("\"type\":\"read\"") && payload.contains("\"unreadCount\":0"));
    }

    /**
     * 验证握手阶段按客户端 IP 识别并创建用户。
     */
    @Test
    void handshakeShouldBindCurrentIpUser() {
        MockHttpServletRequest servletRequest = new MockHttpServletRequest();
        servletRequest.setRemoteAddr("10.7.0.9");
        ServletServerHttpRequest request = new ServletServerHttpRequest(servletRequest);
        ServletServerHttpResponse response = new ServletServerHttpResponse(new MockHttpServletResponse());
        Map<String, Object> attributes = new HashMap<String, Object>();

        boolean accepted = handshakeInterceptor.beforeHandshake(request, response, chatHandler, attributes);

        assertThat(accepted).isTrue();
        UserRecord user = (UserRecord) attributes.get(PrivateChatHandshakeInterceptor.ATTR_USER);
        assertThat(user).isNotNull();
        assertThat(user.getIpAddress()).isEqualTo("10.7.0.9");
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM fs_user WHERE ip_address = ?", Integer.class, "10.7.0.9");
        assertThat(count).isEqualTo(1);
    }

    /**
     * 验证文件通过 HTTP 上传后，接收方通过 WebSocket 实时收到文件消息。
     *
     * @throws Exception 测试异常
     */
    @Test
    void uploadedPrivateFileShouldBePushedToReceiver() throws Exception {
        Long receiverId = createUser("10.7.0.6");
        UserRecord receiver = userRepository.findById(receiverId);
        List<String> receiverPayloads = new ArrayList<String>();
        WebSocketSession receiverSession = createSession("receiver-3", receiver, receiverPayloads);
        chatHandler.afterConnectionEstablished(receiverSession);
        receiverPayloads.clear();

        MockMultipartFile file = new MockMultipartFile("file", "doc.txt", "text/plain", "hi".getBytes());
        mockMvc.perform(multipart("/api/private-shares/conversations/{peerUserId}/files", receiverId)
                        .file(file)
                        .with(request -> {
                            request.setRemoteAddr("10.7.0.5");
                            return request;
                        }))
                .andExpect(status().isOk());

        assertThat(receiverPayloads).anyMatch(payload ->
                payload.contains("\"type\":\"message\"")
                        && payload.contains("\"kind\":\"file\"")
                        && payload.contains("\"name\":\"doc.txt\"")
                        && payload.contains("\"mine\":false"));
    }

    /**
     * 通过心跳接口创建用户并返回 ID。
     *
     * @param remoteAddr 远端 IP
     * @return 用户 ID
     * @throws Exception MockMvc 异常
     */
    private Long createUser(String remoteAddr) throws Exception {
        mockMvc.perform(post("/api/users/current/heartbeat")
                        .with(request -> {
                            request.setRemoteAddr(remoteAddr);
                            return request;
                        }))
                .andExpect(status().isOk());
        return jdbcTemplate.queryForObject(
                "SELECT id FROM fs_user WHERE ip_address = ?", Long.class, remoteAddr);
    }

    /**
     * 创建模拟 WebSocket 会话并记录推送内容。
     *
     * @param sessionId 会话 ID
     * @param user 当前用户
     * @param payloads 推送内容收集列表
     * @return 模拟会话
     * @throws Exception 模拟异常
     */
    private WebSocketSession createSession(String sessionId, UserRecord user, List<String> payloads)
            throws Exception {
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn(sessionId);
        when(session.isOpen()).thenReturn(true);
        Map<String, Object> attributes = new HashMap<String, Object>();
        attributes.put(PrivateChatHandshakeInterceptor.ATTR_USER, user);
        when(session.getAttributes()).thenReturn(attributes);
        doAnswer(invocation -> {
            TextMessage message = invocation.getArgument(0);
            payloads.add(message.getPayload());
            return null;
        }).when(session).sendMessage(any(TextMessage.class));
        sessions.add(session);
        return session;
    }
}
