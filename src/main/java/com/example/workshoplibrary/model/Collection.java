package com.example.workshoplibrary.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Collection {
    private Integer id;
    private String title;
    private String author;
    private String filePath;
    private String fileType;                // PDF, TXT, EPUB等
    private Long fileSize;
    private byte[] coverImage;
    private LocalDateTime addedDate;
    private Integer totalPages;
    private Integer currentPage;
    private Double readingProgress;
    private Boolean isFavorite;

    // 新增元数字段
    private String publisher;           // 出版商
    private String isbn;                // ISBN号
    private String language = "zh-CN";  // 语言
    private String description;         // 书籍描述
    private LocalDateTime publishDate;  // 出版日期
    private String genre;               // 体裁/分类
    private String keywords;            // 关键词
    private String source;              // 来源
    private String rights;              // 版权信息
    private String identifier;          // 唯一标识符

    // 扩展元数据（用于存储自定义字段）
    private Map<String, String> extendedMetadata = new HashMap<>();

    // 文件技术信息
    private String fileFormat;         // 文件格式（详细）
    private String compression;         // 压缩信息
    private String encryption;          // 加密信息
    private String characterSet = "UTF-8"; // 字符编码

    // 阅读统计
    private int totalReadingTime;      // 总阅读时间（分钟）
    private int readCount;             // 阅读次数
    private LocalDateTime firstReadDate; // 首次阅读时间
    private LocalDateTime lastReadDate;     // 最后阅读时间

    // 物理书信息（适用于扫描版）
    private int originalPageCount;     // 原书页数
    private String paperSize;          // 纸张尺寸
    private String printQuality;       // 印刷质量

    //分类信息
    private String category;

    /**
     * 添加扩展元数据
     */
    public void addExtendedMetadata(String key, String value) {
        this.extendedMetadata.put(key, value);
    }

    /**
     * 获取格式化的文件大小
     */
    public String getFormattedFileSize() {
        if (fileSize <= 0) return "0 B";

        final String[] units = new String[] { "B", "KB", "MB", "GB", "TB" };
        int digitGroups = (int) (Math.log10(fileSize) / Math.log10(1024));

        return String.format("%.1f %s", fileSize / Math.pow(1024, digitGroups), units[digitGroups]);
    }

    /**
     * 获取格式化的阅读时间
     */
    public String getFormattedReadingTime() {
        if (totalReadingTime <= 0) return "未阅读";

        int hours = totalReadingTime / 60;
        int minutes = totalReadingTime % 60;

        if (hours > 0) {
            return String.format("%d小时%d分钟", hours, minutes);
        } else {
            return String.format("%d分钟", minutes);
        }
    }

    /**
     * 获取阅读进度描述
     */
    public String getProgressDescription() {
        if (readingProgress <= 0) return "未开始阅读";
        if (readingProgress >= 1.0) return "已完成阅读";

        return String.format("已阅读 %.1f%%", readingProgress * 100);
    }
}
