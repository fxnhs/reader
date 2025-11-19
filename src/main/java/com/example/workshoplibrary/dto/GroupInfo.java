package com.example.workshoplibrary.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 群组信息
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class GroupInfo {
    private String groupId;             // 群组ID
    private String sharingToken;        // 共享令牌
    private LocalDateTime createdAt;    // 创建时间
    private String deviceFingerprints;  // 设备指纹列表
}
