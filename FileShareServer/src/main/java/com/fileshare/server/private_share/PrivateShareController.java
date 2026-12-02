package com.fileshare.server.private_share;

import java.nio.charset.StandardCharsets;
import java.util.List;

import javax.servlet.http.HttpServletRequest;

import com.fileshare.server.chat.PrivateChatNotifier;
import com.fileshare.server.file.DownloadFile;
import com.fileshare.server.file.SharedFileRecord;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 点对点共享接口控制器。
 *
 * @author by AI.Coding
 */
@RestController
@RequestMapping("/api/private-shares")
public class PrivateShareController {

    private final PrivateShareService privateShareService;
    private final PrivateChatNotifier privateChatNotifier;

    /**
     * 创建点对点共享接口控制器。
     *
     * @param privateShareService 点对点共享业务服务
     * @param privateChatNotifier 聊天实时推送器
     */
    public PrivateShareController(PrivateShareService privateShareService,
                                  PrivateChatNotifier privateChatNotifier) {
        this.privateShareService = privateShareService;
        this.privateChatNotifier = privateChatNotifier;
    }

    /**
     * 查询当前用户会话摘要。
     *
     * @param request HTTP 请求
     * @return 会话摘要列表
     */
    @GetMapping("/conversations")
    public List<PrivateShareConversationResponse> listConversations(HttpServletRequest request) {
        return privateShareService.listConversations(request);
    }

    /**
     * 查询与指定用户的共享文件消息。
     *
     * @param peerUserId 对方用户 ID
     * @param request HTTP 请求
     * @return 文件消息列表
     */
    @GetMapping("/conversations/{peerUserId}/files")
    public List<PrivateShareFileResponse> listConversationFiles(@PathVariable Long peerUserId, HttpServletRequest request) {
        return privateShareService.listConversationFiles(peerUserId, request);
    }

    /**
     * 上传文件并指定共享给对方用户。
     *
     * @param peerUserId 对方用户 ID
     * @param file 上传文件
     * @param request HTTP 请求
     * @return 文件消息，结构与 WebSocket 推送保持一致
     */
    @PostMapping("/conversations/{peerUserId}/files")
    public PrivateConversationMessageResponse upload(@PathVariable Long peerUserId,
                                                     @RequestParam("file") MultipartFile file,
                                                     HttpServletRequest request) {
        PrivateShareFileRecord record = privateShareService.uploadRecord(peerUserId, file, request);
        // 文件走 HTTP 上传，但接收方仍通过 WebSocket 实时收到文件消息。
        privateChatNotifier.notifyFile(record);
        return PrivateConversationMessageResponse.fromFile(record, record.getSenderUserId());
    }

    /**
     * 查询与指定用户的完整会话时间线，包含文件消息和文本消息。
     *
     * @param peerUserId 对方用户 ID
     * @param request HTTP 请求
     * @return 会话消息列表
     */
    @GetMapping("/conversations/{peerUserId}/messages")
    public List<PrivateConversationMessageResponse> listConversationMessages(@PathVariable Long peerUserId,
                                                                             HttpServletRequest request) {
        return privateShareService.listConversationMessages(peerUserId, request);
    }

    /**
     * 向指定用户发送文本消息。
     *
     * @param peerUserId 对方用户 ID
     * @param requestBody 发送消息请求
     * @param request HTTP 请求
     * @return 文本消息
     */
    @PostMapping("/conversations/{peerUserId}/messages")
    public PrivateConversationMessageResponse sendText(@PathVariable Long peerUserId,
                                                       @RequestBody(required = false) SendPrivateMessageRequest requestBody,
                                                       HttpServletRequest request) {
        PrivateTextMessageRecord record = privateShareService.sendTextRecord(peerUserId, requestBody, request);
        // 长连接不可用时的 HTTP 回退发送，同样实时推送给接收方。
        privateChatNotifier.notifyText(record, null);
        return PrivateConversationMessageResponse.fromText(record, record.getSenderUserId());
    }

    /**
     * 下载点对点共享文件。
     *
     * @param shareId 共享记录 ID
     * @param request HTTP 请求
     * @return 文件下载响应
     */
    @GetMapping("/files/{shareId}/download")
    public ResponseEntity<Resource> download(@PathVariable Long shareId, HttpServletRequest request) {
        DownloadFile downloadFile = privateShareService.prepareDownload(shareId, request);
        FileSystemResource resource = new FileSystemResource(downloadFile.getPath().toFile());
        return ResponseEntity.ok()
                .contentType(resolveMediaType(downloadFile.getRecord()))
                .contentLength(downloadFile.getRecord().getSizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition(downloadFile.getRecord().getOriginalName()))
                .body(resource);
    }

    /**
     * 在线预览点对点共享文件，仅用于会话内图片/视频展示，不增加下载次数。
     *
     * @param shareId 共享记录 ID
     * @param request HTTP 请求
     * @return 文件预览响应
     */
    @GetMapping("/files/{shareId}/preview")
    public ResponseEntity<Resource> preview(@PathVariable Long shareId, HttpServletRequest request) {
        DownloadFile previewFile = privateShareService.preparePreview(shareId, request);
        FileSystemResource resource = new FileSystemResource(previewFile.getPath().toFile());
        return ResponseEntity.ok()
                .contentType(resolveMediaType(previewFile.getRecord()))
                .contentLength(previewFile.getRecord().getSizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, inlineContentDisposition(previewFile.getRecord().getOriginalName()))
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=300")
                .body(resource);
    }

    /**
     * 标记指定会话为已读。
     *
     * @param peerUserId 对方用户 ID
     * @param request HTTP 请求
     * @return 已读响应
     */
    @PostMapping("/conversations/{peerUserId}/read")
    public PrivateShareReadResponse markRead(@PathVariable Long peerUserId, HttpServletRequest request) {
        return privateShareService.markRead(peerUserId, request);
    }

    /**
     * 解析下载媒体类型。
     *
     * @param record 文件记录
     * @return 媒体类型
     */
    private MediaType resolveMediaType(SharedFileRecord record) {
        if (record.getContentType() == null || record.getContentType().trim().length() == 0) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        try {
            return MediaType.parseMediaType(record.getContentType());
        } catch (IllegalArgumentException ex) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    /**
     * 生成下载响应 Content-Disposition。
     *
     * @param fileName 下载文件名
     * @return 响应头值
     */
    private String contentDisposition(String fileName) {
        return ContentDisposition.attachment()
                .filename(fileName, StandardCharsets.UTF_8)
                .build()
                .toString();
    }

    /**
     * 生成在线预览响应 Content-Disposition。
     *
     * @param fileName 文件名
     * @return 响应头值
     */
    private String inlineContentDisposition(String fileName) {
        return ContentDisposition.inline()
                .filename(fileName, StandardCharsets.UTF_8)
                .build()
                .toString();
    }
}
