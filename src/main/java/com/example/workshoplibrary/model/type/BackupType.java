package com.example.workshoplibrary.model.type;

import lombok.Getter;

@Getter
public enum BackupType {
    FULL("全量备份"),           // 备份所有数据
    INCREMENTAL("增量备份"),     // 只备份变更数据
    COLLECTION("收藏物备份"),    // 备份特定收藏物
    AUTO("自动备份"),       // 自动备份
    MANUAL("手动备份"),     // 手动备份
    SCHEDULED("计划备份");   // 计划备份

    private final String description;

    BackupType(String description) {
        this.description = description;
    }
}
