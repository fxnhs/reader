package com.example.workshoplibrary.service.Impl;


import com.example.workshoplibrary.Exception.ApiException;
import com.example.workshoplibrary.common.ApiResponse;
import com.example.workshoplibrary.config.GlobalSettings;
import com.example.workshoplibrary.model.DeviceInfo;
import com.example.workshoplibrary.dto.DeviceRegistrationRequest;
import com.example.workshoplibrary.model.type.DeviceType;
import com.example.workshoplibrary.service.BaseApiService;
import com.fasterxml.jackson.core.type.TypeReference;
import org.apache.commons.codec.digest.DigestUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.time.LocalDateTime;
import java.util.Enumeration;

/**
 * 设备信息服务 - 获取设备信息和注册设备
 */
public class DeviceService extends BaseApiService {
    private static final Logger logger = LoggerFactory.getLogger(DeviceService.class);

    private static volatile String deviceFingerprint;

    /**
     * 获取设备指纹（唯一标识）
     */
    public String getDeviceFingerprint() {
        if (deviceFingerprint == null) {
            deviceFingerprint = generateDeviceFingerprint();
        }
        return deviceFingerprint;
    }

    /**
     * 生成设备指纹
     */
    private String generateDeviceFingerprint() {
        try {
            DeviceInfo deviceInfo = getDeviceInfo();

            String hardwareId = deviceInfo.getCpuId() + "|" + deviceInfo.getMacAddress();
            String softwareEnv = deviceInfo.getOsVersion() + "|" + deviceInfo.getBrowserInfo();
            String combined = hardwareId + "|" + softwareEnv;

            // 使用SHA-256确保唯一性和不可篡改性
            return DigestUtils.sha256Hex(combined);

        } catch (Exception e) {
            logger.warn("生成设备指纹失败，使用随机指纹", e);
            return "fallback-" + System.currentTimeMillis();
        }
    }

    /**
     * 获取MAC地址
     */
    private String getMacAddress() {
        try {
            Enumeration<NetworkInterface> networkInterfaces = NetworkInterface.getNetworkInterfaces();
            while (networkInterfaces.hasMoreElements()) {
                NetworkInterface networkInterface = networkInterfaces.nextElement();
                byte[] mac = networkInterface.getHardwareAddress();
                if (mac != null) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < mac.length; i++) {
                        sb.append(String.format("%02X", mac[i]));
                        if (i < mac.length - 1) sb.append(":");
                    }
                    return sb.toString();
                }
            }
        } catch (Exception e) {
            logger.warn("获取MAC地址失败", e);
        }
        return "00:00:00:00:00:00";
    }

    /**
     * 获取设备信息
     */
    public DeviceInfo getDeviceInfo() {
        return DeviceInfo.builder()
                .deviceFingerprint(GlobalSettings.DEVICE_FINGERPRINT)
                .type(DeviceType.OTHER) // 根据实际情况判断
                .deviceName(System.getProperty("user.name") + "'s PC")
                .osVersion(System.getProperty("os.name") + " " + System.getProperty("os.version"))
                .appVersion(GlobalSettings.APP_VERSION) // 从配置读取
                .cpuId(getCpuId())
                .macAddress(getMacAddress())
                .browserInfo("JavaFX Application")
                .lastSeen(LocalDateTime.now())
                .build();
    }

    /**
     * 获取CPU ID（简化版本）
     */
    private String getCpuId() {
        try {
            // 在实际应用中可能需要使用更复杂的方法获取CPU信息
            return System.getenv("PROCESSOR_IDENTIFIER") != null ?
                    System.getenv("PROCESSOR_IDENTIFIER").hashCode() + "" :
                    "unknown-cpu";
        } catch (Exception e) {
            return "unknown-cpu";
        }
    }

    /**
     * 注册设备
     */
    public ApiResponse<DeviceRegistrationRequest> registerDevice(String sharingToken) {
        logger.info("注册设备到云端");

        DeviceInfo deviceInfo = getDeviceInfo();
        String ipAddress = getLocalIpAddress();

        DeviceRegistrationRequest request = new DeviceRegistrationRequest(
                deviceInfo.getType(), deviceInfo, null, sharingToken, ipAddress
        );

        return post("/devices/register/one",
                ApiResponse.success("request", request),
                new TypeReference<>() {
                });
    }

    /**
     * 获取本地IP地址
     */
    private String getLocalIpAddress() {
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }

    /**
     * 检查设备是否已注册
     */
    public ApiResponse<DeviceRegistrationRequest> isDeviceRegistered() throws ApiException {
        try {
            String fingerprint = getDeviceFingerprint();
            return get("/devices/check?fingerprint=" + fingerprint,
                    new TypeReference<>() {});
        } catch (ApiException e) {
            if (e.getMessage().contains("404")) {
                return ApiResponse.fail("失败"); // 设备未找到表示未注册
            }
            throw e;
        }
    }

    /**
     * 更新设备心跳
     */
    public void updateHeartbeat() {
        try {
            String fingerprint = getDeviceFingerprint();
            post("/devices/heartbeat?fingerprint=" + fingerprint, null, String.class);
            logger.debug("设备心跳更新成功");
        } catch (ApiException e) {
            logger.warn("设备心跳更新失败", e);
        }
    }
}
