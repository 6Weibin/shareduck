package com.fileshare.server.file;

/**
 * 文件保存后的存储信息。
 *
 * @author by AI.Coding
 */
class StoredFile {

    private final String storageName;

    /**
     * 创建存储文件信息。
     *
     * @param storageName 后端唯一存储文件名
     */
    StoredFile(String storageName) {
        this.storageName = storageName;
    }

    /**
     * 返回后端唯一存储文件名。
     *
     * @return 后端唯一存储文件名
     */
    String getStorageName() {
        return storageName;
    }
}
