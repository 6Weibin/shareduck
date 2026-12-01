package com.fileshare.server.private_share;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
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

    private final PrivateShareRepository privateShareRepository;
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
     * @param userService 用户服务
     * @param userRepository 用户仓库
     * @param fileService 文件服务
     * @param fileStorageService 文件存储服务
     * @param fileRepository 文件仓库
     * @param fileProperties 文件配置
     */
    public PrivateShareService(PrivateShareRepository privateShareRepository, UserService userService,
                               UserRepository userRepository, FileService fileService,
                               FileStorageService fileStorageService, FileRepository fileRepository,
                               FileProperties fileProperties) {
        this.privateShareRepository = privateShareRepository;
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
        return privateShareRepository.findConversations(current.getId()).stream()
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
     * 上传文件并指定共享给对方用户。
     *
     * @param peerUserId 对方用户 ID
     * @param file 上传文件
     * @param request HTTP 请求
     * @return 文件消息响应
     */
    @Transactional
    public PrivateShareFileResponse upload(Long peerUserId, MultipartFile file, HttpServletRequest request) {
        UserRecord current = userService.getOrCreateCurrentUserRecord(request);
        validatePeer(current, peerUserId);
        SharedFileRecord fileRecord = fileService.createFileRecord(file, current);
        updatePrivateFileExpiration(fileRecord);
        PrivateShareFileRecord shareRecord = privateShareRepository.create(buildShare(fileRecord, current, peerUserId));
        return PrivateShareFileResponse.from(shareRecord, current.getId());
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
     * 标记与对方会话的接收文件为已读。
     *
     * @param peerUserId 对方用户 ID
     * @param request HTTP 请求
     * @return 已读响应
     */
    @Transactional
    public PrivateShareReadResponse markRead(Long peerUserId, HttpServletRequest request) {
        UserRecord current = userService.getOrCreateCurrentUserRecord(request);
        validatePeer(current, peerUserId);
        privateShareRepository.markRead(current.getId(), peerUserId, LocalDateTime.now());
        long unreadCount = privateShareRepository.countUnread(current.getId(), peerUserId);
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
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot share file to yourself");
        }
        if (userRepository.findById(peerUserId) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Peer user not found");
        }
    }
}
