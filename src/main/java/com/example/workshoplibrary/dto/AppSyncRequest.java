package com.example.workshoplibrary.dto;

import com.example.workshoplibrary.model.type.DeviceType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 应用同步请求
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AppSyncRequest {
    private String deviceFingerprint;   // 设备指纹
    private String deviceGroupId;       // 设备群组ID
    private DeviceType type;            // 设备类型
    private String deviceName;          // 设备名称
    private Integer positionValue;      // 位置值
    private String positionType;        // 位置类型
    private Double progressPercentage;  // 进度百分比
}
