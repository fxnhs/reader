package com.example.workshoplibrary.common;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ApiResponse<T> {
    private int code;
    private String message;
    private T data;
    private long timestamp;

    // 成功响应
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(200, "success", data, System.currentTimeMillis());
    }

    public static <T> ApiResponse<T> success(String message) {
        return new ApiResponse<>(200, message, null, System.currentTimeMillis());
    }

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(200, message, data, System.currentTimeMillis());
    }

    // 失败响应
    public static <T> ApiResponse<T> fail(int code, String message) {
        return new ApiResponse<>(code, message, null, System.currentTimeMillis());
    }

    public static <T> ApiResponse<T> fail(String message) {
        return new ApiResponse<>(400, message, null, System.currentTimeMillis());
    }

    public static <T> ApiResponse<T> fail(String messageCode, String message) {
        switch (messageCode) {
            case "BACKUP_CREATION_ERROR":
            case "NO_FILES":
            case "TOO_MANY_FILES":
            case "UPLOAD_ERROR":
            case "LIST_BACKUPS_ERROR":
            case "DELETE_BACKUP_ERROR":
            case "RESTORE_ERROR":
            default: return new ApiResponse<>(400, message, null, System.currentTimeMillis());
        }
    }
}
