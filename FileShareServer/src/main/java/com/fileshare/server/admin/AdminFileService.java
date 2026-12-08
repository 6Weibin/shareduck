package com.fileshare.server.admin;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.fileshare.server.file.DownloadFile;
import com.fileshare.server.file.FileService;
import com.fileshare.server.file.SharedFileRecord;
import com.fileshare.server.preview.PreviewTypes;
import com.fileshare.server.user.UserRecord;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

/**
 * 管理端全量文件服务。
 *
 * @author by AI.Coding
 */
@Service
public class AdminFileService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_BATCH_DELETE = 100;
    private static final List<String> SORT_FIELDS = Arrays.asList(
            "uploadedAt", "size", "downloads", "name");

    private final JdbcTemplate jdbcTemplate;
    private final FileService fileService;
    private final AdminSystemUserService adminSystemUserService;

    private final RowMapper<AdminFileResponse> rowMapper = (rs, rowNum) -> {
        AdminFileResponse response = new AdminFileResponse();
        response.setId(rs.getLong("id"));
        response.setName(rs.getString("original_name"));
        response.setSize(rs.getLong("size_bytes"));
        response.setType(rs.getString("category"));
        String uploaderIp = rs.getString("uploader_ip");
        String uploaderRemark = rs.getString("uploader_remark");
        response.setUploader(AdminSystemUserService.ADMIN_IP.equals(uploaderIp)
                ? AdminSystemUserService.ADMIN_DISPLAY_NAME
                : (StringUtils.hasText(uploaderRemark) ? uploaderRemark : uploaderIp));
        response.setUploaderIpAddress(uploaderIp);
        boolean privateFile = rs.getObject("private_id") != null;
        response.setScope(privateFile ? "private" : "public");
        if (privateFile) {
            String receiverIp = rs.getString("receiver_ip");
            String receiverRemark = rs.getString("receiver_remark");
            response.setRecipientIpAddress(receiverIp);
            response.setRecipientName(StringUtils.hasText(receiverRemark) ? receiverRemark : receiverIp);
        }
        Timestamp uploadedAt = rs.getTimestamp("uploaded_at");
        response.setUploadedAt(uploadedAt == null ? null : uploadedAt.toLocalDateTime());
        Timestamp expiresAt = rs.getTimestamp("expires_at");
        response.setExpiresAt(expiresAt == null ? null : expiresAt.toLocalDateTime());
        response.setDownloads(rs.getLong("download_count"));
        response.setDownloadUrl("/api/admin/files/" + response.getId() + "/download");
        response.setPreviewUrl(PreviewTypes.supports(rs.getString("extension"))
                ? "/api/admin/files/" + response.getId() + "/preview" : null);
        return response;
    };

    public AdminFileService(JdbcTemplate jdbcTemplate, FileService fileService,
                            AdminSystemUserService adminSystemUserService) {
        this.jdbcTemplate = jdbcTemplate;
        this.fileService = fileService;
        this.adminSystemUserService = adminSystemUserService;
    }

    /**
     * 分页查询公开与私享的全部文件。
     *
     * @param page 页码
     * @param size 每页数量
     * @param keyword 文件名关键词
     * @param category 分类
     * @param scope 范围
     * @param sort 排序字段
     * @param order 排序方向
     * @return 分页响应
     */
    public AdminFilePageResponse list(int page, int size, String keyword, String category,
                                      String scope, String sort, String order) {
        int normalizedPage = Math.max(1, page);
        int normalizedSize = Math.max(1, Math.min(MAX_PAGE_SIZE, size));
        String sortField = SORT_FIELDS.contains(sort) ? sort : "uploadedAt";
        String sortOrder = "asc".equalsIgnoreCase(order) ? "ASC" : "DESC";

        StringBuilder from = new StringBuilder(
                " FROM fs_file f JOIN fs_user u ON u.id = f.uploader_user_id "
                        + "LEFT JOIN fs_private_share ps ON ps.file_id = f.id "
                        + "LEFT JOIN fs_user r ON r.id = ps.receiver_user_id WHERE 1 = 1");
        List<Object> args = new ArrayList<Object>();
        if (StringUtils.hasText(keyword)) {
            from.append(" AND LOWER(f.original_name) LIKE ?");
            args.add("%" + keyword.trim().toLowerCase(Locale.ENGLISH) + "%");
        }
        if (StringUtils.hasText(category) && !"all".equalsIgnoreCase(category)) {
            from.append(" AND f.category = ?");
            args.add(category.trim().toLowerCase(Locale.ENGLISH));
        }
        if ("private".equalsIgnoreCase(scope)) {
            from.append(" AND ps.id IS NOT NULL");
        } else if ("public".equalsIgnoreCase(scope)) {
            from.append(" AND ps.id IS NULL");
        }

        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*)" + from, Long.class, args.toArray());
        String orderColumn;
        switch (sortField) {
            case "size":
                orderColumn = "f.size_bytes";
                break;
            case "downloads":
                orderColumn = "f.download_count";
                break;
            case "name":
                orderColumn = "f.original_name";
                break;
            case "uploadedAt":
            default:
                orderColumn = "f.uploaded_at";
                break;
        }
        List<Object> queryArgs = new ArrayList<Object>(args);
        queryArgs.add(normalizedSize);
        queryArgs.add((normalizedPage - 1) * normalizedSize);
        List<AdminFileResponse> items = jdbcTemplate.query(
                "SELECT f.*, u.ip_address AS uploader_ip, u.remark_name AS uploader_remark, "
                        + "ps.id AS private_id, r.ip_address AS receiver_ip, r.remark_name AS receiver_remark"
                        + from + " ORDER BY " + orderColumn + " " + sortOrder + ", f.id DESC LIMIT ? OFFSET ?",
                rowMapper,
                queryArgs.toArray());
        return new AdminFilePageResponse(items, total == null ? 0L : total, normalizedPage, normalizedSize);
    }

    /**
     * 管理员上传文件，归属显示为超级管理员。
     *
     * @param file 上传文件
     * @return 文件响应
     */
    public AdminFileResponse upload(MultipartFile file) {
        UserRecord admin = adminSystemUserService.getOrCreate();
        SharedFileRecord record = fileService.createFileRecord(file, admin);
        AdminFileResponse response = new AdminFileResponse();
        response.setId(record.getId());
        response.setName(record.getOriginalName());
        response.setSize(record.getSizeBytes());
        response.setType(record.getCategory());
        response.setUploader(AdminSystemUserService.ADMIN_DISPLAY_NAME);
        response.setUploaderIpAddress(AdminSystemUserService.ADMIN_IP);
        response.setScope("public");
        response.setUploadedAt(record.getUploadedAt());
        response.setExpiresAt(record.getExpiresAt());
        response.setDownloads(0L);
        response.setDownloadUrl("/api/admin/files/" + record.getId() + "/download");
        response.setPreviewUrl(PreviewTypes.supports(record.getExtension())
                ? "/api/admin/files/" + record.getId() + "/preview" : null);
        return response;
    }

    public void delete(Long fileId) {
        fileService.deleteFileAsAdmin(fileId);
    }

    /**
     * 批量删除，单个失败不影响其他文件。
     *
     * @param ids 文件 ID 列表
     * @return 删除结果
     */
    public Map<String, Object> batchDelete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new AdminException(HttpStatus.BAD_REQUEST, "ADMIN_FILE_QUERY_INVALID", "请选择要删除的文件");
        }
        if (ids.size() > MAX_BATCH_DELETE) {
            throw new AdminException(HttpStatus.BAD_REQUEST, "ADMIN_FILE_QUERY_INVALID",
                    "单次最多删除 " + MAX_BATCH_DELETE + " 个文件");
        }
        List<Long> deleted = new ArrayList<Long>();
        List<Map<String, Object>> failed = new ArrayList<Map<String, Object>>();
        for (Long id : ids) {
            try {
                fileService.deleteFileAsAdmin(id);
                deleted.add(id);
            } catch (RuntimeException ex) {
                Map<String, Object> item = new LinkedHashMap<String, Object>();
                item.put("id", id);
                item.put("message", ex.getMessage());
                failed.add(item);
            }
        }
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("deleted", deleted);
        result.put("failed", failed);
        return result;
    }

    public DownloadFile prepareDownload(Long fileId) {
        return fileService.prepareAdminDownload(fileId);
    }

    public DownloadFile preparePreview(Long fileId) {
        return fileService.prepareAdminPreview(fileId);
    }
}
