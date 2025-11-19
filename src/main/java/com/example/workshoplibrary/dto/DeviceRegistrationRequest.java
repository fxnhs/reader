package com.example.workshoplibrary.dto;

import com.example.workshoplibrary.model.DeviceInfo;
import com.example.workshoplibrary.model.type.DeviceType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 设备注册请求
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DeviceRegistrationRequest {
    private DeviceType deviceType = DeviceType.DESKTOP;      // 设备类型
    private DeviceInfo deviceInfo;      // 设备信息
    private String groupId;
    private String sharingToken = "";        // 共享令牌
    private String ipAddress;           // IP地址
}
