package com.fileshare.server.private_share;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;

import com.fileshare.server.file.DownloadFile;
import com.fileshare.server.file.FileProperties;
import com.fileshare.server.file.FileRepository;
import com.fileshare.server.file.FileService;
import com.fileshare.server.file.FileStorageService;
import com.fileshare.server.file.SharedFileRecord;
import com.fileshare.server.user.UserRecord;
import com.fileshare.server.user.UserRepository;
import com.fileshare.server.user.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * 点对点共享业务服务。
 *
 * @author by AI.Coding
 */
@Service
public class PrivateShareService {

    private static final int MAX_MESSAGE_LENGTH = 2000;

    private final PrivateShareRepository privateShareRepository;
    private final PrivateMessageRepository privateMessageRepository;
    private final UserService userService;
    private final UserRepository userRepository;
    private final FileService fileService;
    private final FileStorageService fileStorageService;
    private final FileRepository fileRepository;
    private final FileProperties fileProperties;

    /**
     * 创建点对点共享业务服务。
     *
     * @param privateShareRepository 点对点共享仓库
     * @param privateMessageRepository 点对点文本消息仓库
     * @param userService 用户服务
     * @param userRepository 用户仓库
     * @param fileService 文件服务
     * @param fileStorageService 文件存储服务
     * @param fileRepository 文件仓库
     * @param fileProperties 文件配置
     */
    public PrivateShareService(PrivateShareRepository privateShareRepository,
                               PrivateMessageRepository privateMessageRepository, UserService userService,
                               UserRepository userRepository, FileService fileService,
                               FileStorageService fileStorageService, FileRepository fileRepository,
                               FileProperties fileProperties) {
        this.privateShareRepository = privateShareRepository;
        this.privateMessageRepository = privateMessageRepository;
        this.userService = userService;
        this.userRepository = userRepository;
        this.fileService = fileService;
        this.fileStorageService = fileStorageService;
        this.fileRepository = fileRepository;
        this.fileProperties = fileProperties;
    }

    /**
     * 查询当前用户会话摘要。
     *
     * @param request HTTP 请求
     * @return 会话摘要列表
     */
    public List<PrivateShareConversationResponse> listConversations(HttpServletRequest request) {
        UserRecord current = userService.getOrCreateCurrentUserRecord(request);
        // 会话摘要同时来自文件共享和文本消息，合并后才能反映真实未读与最近活动。
        List<PrivateShareConversationRecord> fileConversations = privateShareRepository.findConversations(current.getId());
        List<PrivateShareConversationRecord> textConversations = privateMessageRepository.findConversations(current.getId());
        return mergeConversations(fileConversations, textConversations).stream()
                .map(PrivateShareConversationResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * 查询两人会话文件。
     *
     * @param peerUserId 对方用户 ID
     * @param request HTTP 请求
     * @return 文件消息列表
     */
    public List<PrivateShareFileResponse> listConversationFiles(Long peerUserId, HttpServletRequest request) {
        UserRecord current = userService.getOrCreateCurrentUserRecord(request);
        validatePeer(current, peerUserId);
        return privateShareRepository.findConversationFiles(current.getId(), peerUserId).stream()
                .map(record -> PrivateShareFileResponse.from(record, current.getId()))
                .collect(Collectors.toList());
    }

    /**
     * 查询两人会话的完整消息时间线，文件与文本消息按发送时间合并。
     *
     * @param peerUserId 对方用户 ID
     * @param request HTTP 请求
     * @return 会话消息列表
     */
    public List<PrivateConversationMessageResponse> listConversationMessages(Long peerUserId, HttpServletRequest request) {
        UserRecord current = userService.getOrCreateCurrentUserRecord(request);
        validatePeer(current, peerUserId);
        List<PrivateConversationMessageResponse> messages = new ArrayList<PrivateConversationMessageResponse>();
        for (PrivateShareFileRecord file : privateShareRepository.findConversationFiles(current.getId(), peerUserId)) {
            messages.add(PrivateConversationMessageResponse.fromFile(file, current.getId()));
        }
        for (PrivateTextMessageRecord text : privateMessageRepository.findConversationMessages(current.getId(), peerUserId)) {
            messages.add(PrivateConversationMessageResponse.fromText(text, current.getId()));
        }
        messages.sort(this::compareMessages);
        return messages;
    }

    /**
     * 通过 HTTP 请求发送文本消息并返回持久化记录，供历史同步与长连接不可用时的回退使用。
     *
     * @param peerUserId 对方用户 ID
     * @param requestBody 发送消息请求
     * @param request HTTP 请求
     * @return 已持久化的文本消息记录
     */
    public PrivateTextMessageRecord sendTextRecord(Long peerUserId, SendPrivateMessageRequest requestBody,
                                                   HttpServletRequest request) {
        UserRecord current = userService.getOrCreateCurrentUserRecord(request);
        return sendTextRecord(current, peerUserId, requestBody == null ? null : requestBody.getContent());
    }

    /**
     * 持久化一条文本消息，WebSocket 实时发送与 HTTP 回退共用。
     *
     * @param current 当前用户
     * @param peerUserId 对方用户 ID
     * @param content 消息正文
     * @return 已持久化的文本消息记录
     */
    @Transactional
    public PrivateTextMessageRecord sendTextRecord(UserRecord current, Long peerUserId, String content) {
        validatePeer(current, peerUserId);
        String normalizedContent = normalizeMessageContent(content);
        return privateMessageRepository.create(
                current.getId(), peerUserId, normalizedContent, LocalDateTime.now());
    }

    /**
     * 上传文件并指定共享给对方用户，返回持久化记录供实时推送使用。
     *
     * @param peerUserId 对方用户 ID
     * @param file 上传文件
     * @param request HTTP 请求
     * @return 已持久化的共享文件记录
     */
    @Transactional
    public PrivateShareFileRecord uploadRecord(Long peerUserId, MultipartFile file, HttpServletRequest request) {
        UserRecord current = userService.getOrCreateCurrentUserRecord(request);
        validatePeer(current, peerUserId);
        SharedFileRecord fileRecord = fileService.createFileRecord(file, current);
        updatePrivateFileExpiration(fileRecord);
        return privateShareRepository.create(buildShare(fileRecord, current, peerUserId));
    }

    /**
     * 准备私有文件下载。
     *
     * @param shareId 共享记录 ID
     * @param request HTTP 请求
     * @return 下载文件
     */
    public DownloadFile prepareDownload(Long shareId, HttpServletRequest request) {
        UserRecord current = userService.getOrCreateCurrentUserRecord(request);
        PrivateShareFileRecord share = privateShareRepository.findAccessibleShare(shareId, current.getId());
        if (share == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Private share not found");
        }
        Path path = fileStorageService.resolveReadablePath(share.getFileRecord().getStorageName());
        fileRepository.incrementDownloadCount(share.getFileRecord().getId());
        return new DownloadFile(share.getFileRecord(), path);
    }

    /**
     * 准备私有文件在线预览，预览不计入下载次数。
     *
     * @param shareId 共享记录 ID
     * @param request HTTP 请求
     * @return 预览文件
     */
    public DownloadFile preparePreview(Long shareId, HttpServletRequest request) {
        UserRecord current = userService.getOrCreateCurrentUserRecord(request);
        PrivateShareFileRecord share = privateShareRepository.findAccessibleShare(shareId, current.getId());
        if (share == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Private share not found");
        }
        // 图片缩略图会在会话中自动加载，预览接口不能增加下载次数。
        Path path = fileStorageService.resolveReadablePath(share.getFileRecord().getStorageName());
        return new DownloadFile(share.getFileRecord(), path);
    }

    /**
     * 标记与对方会话的接收消息为已读。
     *
     * @param peerUserId 对方用户 ID
     * @param request HTTP 请求
     * @return 已读响应
     */
    public PrivateShareReadResponse markRead(Long peerUserId, HttpServletRequest request) {
        UserRecord current = userService.getOrCreateCurrentUserRecord(request);
        return markRead(current, peerUserId);
    }

    /**
     * 标记与对方会话的接收消息为已读，供 WebSocket 与 HTTP 共用。
     *
     * @param current 当前用户
     * @param peerUserId 对方用户 ID
     * @return 已读响应
     */
    @Transactional
    public PrivateShareReadResponse markRead(UserRecord current, Long peerUserId) {
        validatePeer(current, peerUserId);
        LocalDateTime readAt = LocalDateTime.now();
        privateShareRepository.markRead(current.getId(), peerUserId, readAt);
        privateMessageRepository.markRead(current.getId(), peerUserId, readAt);
        long unreadCount = privateShareRepository.countUnread(current.getId(), peerUserId)
                + privateMessageRepository.countUnread(current.getId(), peerUserId);
        return PrivateShareReadResponse.of(peerUserId, unreadCount);
    }

    /**
     * 构建共享记录。
     *
     * @param fileRecord 文件记录
     * @param current 当前用户
     * @param peerUserId 对方用户 ID
     * @return 共享记录
     */
    private PrivateShareRecord buildShare(SharedFileRecord fileRecord, UserRecord current, Long peerUserId) {
        LocalDateTime now = LocalDateTime.now();
        PrivateShareRecord record = new PrivateShareRecord();
        record.setFileId(fileRecord.getId());
        record.setSenderUserId(current.getId());
        record.setReceiverUserId(peerUserId);
        record.setSharedAt(now);
        record.setCreatedAt(now);
        record.setUpdatedAt(now);
        return record;
    }

    /**
     * 指定共享文件使用私有共享保存期限。
     *
     * @param fileRecord 文件记录
     */
    private void updatePrivateFileExpiration(SharedFileRecord fileRecord) {
        LocalDateTime expiresAt = fileRecord.getUploadedAt().plusMinutes(fileProperties.getPrivateRetentionMinutes());
        fileRepository.updateExpiresAt(fileRecord.getId(), expiresAt);
        fileRecord.setExpiresAt(expiresAt);
    }

    /**
     * 校验对方用户存在且不是当前用户。
     *
     * @param current 当前用户
     * @param peerUserId 对方用户 ID
     */
    private void validatePeer(UserRecord current, Long peerUserId) {
        if (peerUserId == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Peer user not found");
        }
        if (current.getId().equals(peerUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot share to yourself");
        }
        if (userRepository.findById(peerUserId) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Peer user not found");
        }
    }

    /**
     * 规范化文本消息正文。
     *
     * @param content 原始消息正文
     * @return 去除首尾空白后的正文
     */
    private String normalizeMessageContent(String content) {
        String normalized = content == null ? "" : content.trim();
        if (normalized.length() == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message content is required");
        }
        if (normalized.length() > MAX_MESSAGE_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Message content must not exceed " + MAX_MESSAGE_LENGTH + " characters");
        }
        return normalized;
    }

    /**
     * 合并文件会话摘要和文本会话摘要。
     *
     * @param fileConversations 文件会话摘要
     * @param textConversations 文本会话摘要
     * @return 按最近活动时间倒序排列的合并结果
     */
    private List<PrivateShareConversationRecord> mergeConversations(
            List<PrivateShareConversationRecord> fileConversations,
            List<PrivateShareConversationRecord> textConversations) {
        Map<Long, PrivateShareConversationRecord> merged = new LinkedHashMap<Long, PrivateShareConversationRecord>();
        for (PrivateShareConversationRecord record : fileConversations) {
            merged.put(record.getPeerUserId(), record);
        }
        for (PrivateShareConversationRecord textRecord : textConversations) {
            PrivateShareConversationRecord existing = merged.get(textRecord.getPeerUserId());
            if (existing == null) {
                merged.put(textRecord.getPeerUserId(), textRecord);
                continue;
            }
            existing.setUnreadCount(existing.getUnreadCount() + textRecord.getUnreadCount());
            if (isLater(textRecord.getLastSharedAt(), existing.getLastSharedAt())) {
                existing.setLastSharedAt(textRecord.getLastSharedAt());
                existing.setLastMessageType(textRecord.getLastMessageType());
                existing.setLastMessagePreview(textRecord.getLastMessagePreview());
            }
        }
        List<PrivateShareConversationRecord> conversations =
                new ArrayList<PrivateShareConversationRecord>(merged.values());
        conversations.sort((left, right) -> compareTime(right.getLastSharedAt(), left.getLastSharedAt()));
        return conversations;
    }

    /**
     * 比较两条会话消息的展示顺序。
     *
     * @param left 左侧消息
     * @param right 右侧消息
     * @return 升序比较结果
     */
    private int compareMessages(PrivateConversationMessageResponse left, PrivateConversationMessageResponse right) {
        int timeCompare = compareTime(left.getSentAt(), right.getSentAt());
        if (timeCompare != 0) {
            return timeCompare;
        }
        int kindCompare = normalizeKind(left.getKind()).compareTo(normalizeKind(right.getKind()));
        if (kindCompare != 0) {
            return kindCompare;
        }
        return Long.compare(left.getId() == null ? 0L : left.getId(), right.getId() == null ? 0L : right.getId());
    }

    /**
     * 比较两个时间，空值排在最前。
     *
     * @param left 左侧时间
     * @param right 右侧时间
     * @return 比较结果
     */
    private int compareTime(LocalDateTime left, LocalDateTime right) {
        if (left == null && right == null) {
            return 0;
        }
        if (left == null) {
            return -1;
        }
        if (right == null) {
            return 1;
        }
        return left.compareTo(right);
    }

    /**
     * 判断候选时间是否晚于当前时间。
     *
     * @param candidate 候选时间
     * @param current 当前时间
     * @return true 表示候选时间更晚
     */
    private boolean isLater(LocalDateTime candidate, LocalDateTime current) {
        if (candidate == null) {
            return false;
        }
        return current == null || candidate.isAfter(current);
    }

    /**
     * 规范化消息类型，避免空值影响排序。
     *
     * @param kind 消息类型
     * @return 非空消息类型
     */
    private String normalizeKind(String kind) {
        return kind == null ? "" : kind;
    }
}
