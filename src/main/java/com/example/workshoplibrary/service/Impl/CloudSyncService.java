package com.example.workshoplibrary.service.Impl;

import com.example.workshoplibrary.common.ApiResponse;
import com.example.workshoplibrary.config.GlobalSettings;
import com.example.workshoplibrary.dto.*;
import com.example.workshoplibrary.Exception.ApiException;
import com.example.workshoplibrary.service.BaseApiService;

import com.example.workshoplibrary.model.Collection;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.Data;
import okhttp3.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.Paths;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 云同步和备份服务
 */
public class CloudSyncService extends BaseApiService {
    private static final Logger logger = LoggerFactory.getLogger(CloudSyncService.class);

    /**
     * 创建备份
     */
    public ApiResponse<Long> createBackup(AppBackupRequest backupRequest) throws ApiException {
        logger.info("创建云备份: {}", backupRequest.getBackupName());
        return post("/backup/backups", backupRequest, new TypeReference<>() {
        });
    }

    public void uploadFiles(Long backupId, String deviceFingerprint, List<File> files) throws ApiException {
        logger.info("上传文件: {}", files.get(0).getAbsolutePath());

        MultipartBody.Builder multipartBodyBuilder = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("backupId", String.valueOf(backupId))
                .addFormDataPart("batchUpload", "true");

        for (File file : files) {
            multipartBodyBuilder.addFormDataPart("files", file.getName(),
                    RequestBody.create(file, MediaType.parse("application/octet-stream")));
        }

        RequestBody requestBody = multipartBodyBuilder.build();
        Request request = new Request.Builder()
                .url(BASE_URL + "/backup/batchUpload")
                .addHeader("X-Device-Fingerprint", deviceFingerprint)
                .post(requestBody)
                .build();

        try(Response response = client.newCall(request).execute()) {
            if (response.isSuccessful()) {
                System.out.println("批量上传成功，共上传 " + files.size() + " 个文件。");
            } else {
                throw new IOException("批量上传失败: " + response.code());
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 获取备份列表
     */
    public List<AppBackupRequest> getBackupList(String deviceFingerprint) throws ApiException {
        logger.debug("获取备份列表: {}", deviceFingerprint);
        return get("/backups?deviceFingerprint=" + deviceFingerprint,
                new TypeReference<List<AppBackupRequest>>() {});
    }

    /**
     * 恢复备份
     */
    public boolean restoreBackup(String backupId) throws ApiException {
        logger.info("恢复备份: {}", backupId);

        Request request = new Request.Builder()
                .url(BASE_URL + "/backup/restore?backupId=" + 1)
                .addHeader("X-Device-Fingerprint", GlobalSettings.DEVICE_FINGERPRINT)
                .get()
                .build();

        // 重要：使用try-with-resources确保Response和ResponseBody被正确关闭
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new ApiException("HTTP错误: " + response.code() + " - " + response.message());
            }

            ResponseBody body = response.body();
            if (body == null) {
                throw new ApiException("响应体为空");
            }

            // 关键修改：直接获取字节流，而不是转换为字符串
            InputStream fileStream = body.byteStream();

            // 直接进行流式解压，不保存中间文件
            return unzipBackup(fileStream);

        } catch (IOException e) {
            logger.error("恢复备份过程发生IO异常", e);
            throw new ApiException("恢复过程失败: " + e.getMessage());
        }
    }

    public boolean unzipBackup(InputStream  inputStream) throws ApiException, FileNotFoundException {
        // 使用try-with-resources确保所有流被正确关闭
        try (ZipInputStream zipInputStream = new ZipInputStream(inputStream)) {
            ZipEntry zipEntry;
            byte[] buffer = new byte[8192]; // 使用更大的缓冲区提高效率

            String baseRestorePath = Paths.get(GlobalSettings.backupSettings.getBackupLocation()).toAbsolutePath().toString(); // 定义解压基目录

            while ((zipEntry = zipInputStream.getNextEntry()) != null) {
                String fileName = zipEntry.getName();
                // 构建完整解压路径，并防止路径遍历攻击
                File outputFile = new File(baseRestorePath, fileName).getCanonicalFile();

                // 安全验证：确保解压文件不超出目标目录
                if (!outputFile.toPath().startsWith(Paths.get(baseRestorePath).toAbsolutePath())) {
                    throw new SecurityException("拒绝解压可能包含路径遍历攻击的文件: " + fileName);
                }

                if (zipEntry.isDirectory()) {
                    // 创建目录
                    if (!outputFile.exists() && !outputFile.mkdirs()) {
                        throw new IOException("无法创建目录: " + outputFile.getAbsolutePath());
                    }
                } else {
                    // 创建父目录
                    File parentDir = outputFile.getParentFile();
                    if (!parentDir.exists() && !parentDir.mkdirs()) {
                        throw new IOException("无法创建父目录: " + parentDir.getAbsolutePath());
                    }

                    // 解压文件
                    try (FileOutputStream fos = new FileOutputStream(outputFile);
                         BufferedOutputStream bos = new BufferedOutputStream(fos)) {

                        int len;
                        while ((len = zipInputStream.read(buffer)) > 0) {
                            bos.write(buffer, 0, len);
                        }
                    }
                    logger.debug("解压文件: {}", outputFile.getAbsolutePath());
                }
                zipInputStream.closeEntry();
            }
            logger.info("备份解压完成");
            return true;

        } catch (IOException e) {
            logger.error("解压备份文件时发生错误", e);
            throw new ApiException("解压失败: " + e.getMessage());
        }
    }

    /**
     * 删除备份
     */
    public boolean deleteBackup(String backupId) throws ApiException {
        logger.info("删除备份: {}", backupId);
        String result = delete("/backups/" + backupId, String.class);
        return "success".equals(result);
    }

    /**
     * 同步阅读进度
     */
    public boolean syncReadingProgress(AppSyncRequest syncRequest) throws ApiException {
        logger.debug("同步阅读进度: {} - {}",
                syncRequest.getDeviceName(), syncRequest.getProgressPercentage());
        String result = post("/sync/progress", syncRequest, String.class);
        return "success".equals(result);
    }

    /**
     * 获取同步状态
     */
    public AppSyncRequest getSyncStatus(String deviceFingerprint, String bookId) throws ApiException {
        logger.debug("获取同步状态: {} - {}", deviceFingerprint, bookId);
        return get("/sync/status?deviceFingerprint=" + deviceFingerprint + "&bookId=" + bookId,
                AppSyncRequest.class);
    }

    /**
     * 批量同步书籍数据
     */
    public boolean batchSyncCollections(List<Collection> collections, String deviceFingerprint) throws ApiException {
        logger.info("批量同步书籍数据: {}本书", collections.size());

        SyncBatchRequest batchRequest = new SyncBatchRequest();
        batchRequest.setDeviceFingerprint(deviceFingerprint);
        batchRequest.setCollections(collections);

        String result = post("/sync/batch", batchRequest, String.class);
        return "success".equals(result);
    }

    /**
     * 下载备份文件
     */
    public byte[] downloadBackup(String backupId) throws ApiException {
        logger.info("下载备份文件: {}", backupId);

        Request request = new Request.Builder()
                .url(BASE_URL + "/backups/" + backupId + "/download")
                .get()
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new ApiException("下载失败: " + response.code());
            }

            ResponseBody body = response.body();
            return body != null ? body.bytes() : new byte[0];
        } catch (Exception e) {
            throw new ApiException("下载备份文件失败", e);
        }
    }
}

/**
 * 批量同步请求DTO
 */
@Data
class SyncBatchRequest {
    // getter和setter
    private String deviceFingerprint;
    private List<Collection> collections;

}
