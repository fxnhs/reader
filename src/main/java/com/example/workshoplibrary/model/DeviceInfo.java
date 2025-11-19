package com.example.workshoplibrary.model;

import com.example.workshoplibrary.model.type.DeviceType;
import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.time.LocalDateTime;

/**
 * 设备信息模型
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeviceInfo {
    private String deviceFingerprint;  // 设备指纹
    private DeviceType type;           // 设备类型
    private String deviceName;         // 设备名称
    private String osVersion;          // 操作系统版本
    private String appVersion;         // 应用版本
    private String cpuId;              // CPU ID
    private String macAddress;         // MAC地址
    private String browserInfo;        // 浏览器信息
    private LocalDateTime lastSeen;    // 最后在线时间
}
