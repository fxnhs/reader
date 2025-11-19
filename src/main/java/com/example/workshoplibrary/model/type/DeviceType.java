package com.example.workshoplibrary.model.type;

import lombok.Data;
import lombok.Getter;

/**
 * 设备类型枚举
 */
@Getter
public enum DeviceType {
    TABLET("平板"),
    DESKTOP("桌面"),
    MOBILE("手机"),
    BROWSER("浏览器"),
    OTHER("其他");

    private final String displayName;

    DeviceType(String displayName) {
        this.displayName = displayName;
    }
}