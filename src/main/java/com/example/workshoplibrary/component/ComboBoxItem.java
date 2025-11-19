package com.example.workshoplibrary.component;

import lombok.Getter;
import org.jetbrains.annotations.NotNull;

/**
 * 用于ComboBox的数据模型，封装图标代码和显示文本
 */
@Getter
public class ComboBoxItem {
    // Getters
    private final String iconCode; // 例如: "fa-cloud"
    private final String displayText; // 例如: "备份数据"

    public ComboBoxItem(String iconCode, String displayText) {
        this.iconCode = iconCode;
        this.displayText = displayText;
    }

    /**
     * 可选：为了兼容旧代码或简单显示，可以重写toString方法。
     * 但我们的自定义渲染器将不再依赖它。
     */
    @Override
    public String toString() {
        return displayText;
    }
}
