package com.example.workshoplibrary.dto;

import com.example.workshoplibrary.model.type.BackupType;
import com.example.workshoplibrary.model.type.DeviceType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 应用备份请求
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AppBackupRequest {
    private String deviceFingerprint;   // 设备指纹
    private String deviceGroupId;       // 设备群组ID

    private String backupName;          // 备份名称
    private DeviceType type;            // 设备类型
    private String deviceName;          // 设备名称

    // 备份配置
    private BackupType backupType;
    private String description;         // 备份描述

    //文件验证
    private List<String> filesVerify;

    // 过期时间配置（天）
    private Integer expirationDays;
}
