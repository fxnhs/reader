package com.example.workshoplibrary.reader.impl;

import com.example.workshoplibrary.model.Collection;
import com.example.workshoplibrary.reader.BookReader;
import javafx.scene.Node;
import javafx.scene.text.Font;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * 文本阅读器实现 - 支持TXT等文本格式[3,5](@ref)
 */
public class TextBookReader implements BookReader {
    private static final Logger logger = LoggerFactory.getLogger(TextBookReader.class);

    private Collection collection;
    private String fullText;
    private List<String> pages;
    private int currentPage = 0;
    private int pageSize = 1000; // 每页字符数
    private double currentScale = 1.0;
    private double baseFontSize = 14.0;
    private double baseImageScale = 1.0;
    private Font textFont = Font.font("Microsoft YaHei", 14);

    @Override
    public boolean openBook(File file) throws IOException {
        try {
            // 读取文本文件[3](@ref)
            byte[] bytes = Files.readAllBytes(file.toPath());
            fullText = new String(bytes, StandardCharsets.UTF_8);

            // 分页处理
            paginateText();

            this.collection = new Collection();
            this.collection.setTitle(file.getName().replaceFirst("[.][^.]+$", ""));
            this.collection.setFilePath(file.getAbsolutePath());
            this.collection.setFileType(getFileType(file.getName()));
            this.collection.setFileSize(file.length());
            this.collection.setTotalPages(pages.size());

            logger.info("成功打开文本文件: {}, 总页数: {}, 总字符数: {}",
                    file.getName(), getTotalPages(), fullText.length());
            return true;

        } catch (IOException e) {
            logger.error("打开文本文件失败: {}", file.getAbsolutePath(), e);
            throw e;
        }
    }

    private void paginateText() {
        pages = new ArrayList<>();
        if (fullText == null || fullText.isEmpty()) {
            pages.add("(空内容)");
            return;
        }

        int length = fullText.length();
        for (int i = 0; i < length; i += pageSize) {
            int end = Math.min(i + pageSize, length);

            // 尝试在段落边界分页
            if (end < length) {
                // 查找最近的换行符作为分页点
                int lineBreak = fullText.lastIndexOf('\n', end);
                if (lineBreak > i && lineBreak - i > pageSize * 0.7) {
                    end = lineBreak + 1;
                }
            }

            pages.add(fullText.substring(i, end));
            i = end - pageSize; // 调整索引
        }

        if (pages.isEmpty()) {
            pages.add("(空内容)");
        }
    }

    @Override
    public Node renderPage(int pageNumber) throws IOException {
        return null;
    }

    private void updateBookProgress() {
    }

    @Override
    public void goToPage(int pageNumber) throws IOException {
        if (pageNumber >= 0 && pageNumber < getTotalPages()) {
            currentPage = pageNumber;
        }
    }

    @Override
    public boolean nextPage() throws IOException {
        if (currentPage < getTotalPages() - 1) {
            currentPage++;
            return true;
        }
        return false;
    }

    @Override
    public boolean previousPage() throws IOException {
        if (currentPage > 0) {
            currentPage--;
            return true;
        }
        return false;
    }

    @Override
    public int getTotalPages() {
        return pages != null ? pages.size() : 0;
    }

    @Override
    public int getCurrentPage() {
        return currentPage;
    }

    @Override
    public Collection getBookInfo() {
        return collection;
    }

    @Override
    public void getBookInfo(File file, Collection collection) throws IOException {
    }

    @Override
    public double getProgress() {
        if (getTotalPages() == 0) return 0.0;
        return (double) (currentPage + 1) / getTotalPages();
    }

    @Override
    public void setZoom(double zoom) {
        this.currentScale = Math.max(0.5, Math.min(3.0, zoom));
    }

    @Override
    public double getZoom() {
        return currentScale;
    }

    @Override
    public void fitToSize(double width, double height) {
        // 文本模式：基于字体大小适应
        double optimalFontSize = Math.max(12, Math.min(24, height / 30));
        setZoom(optimalFontSize / baseFontSize);
    }

    @Override
    public void resetZoom() {
        setZoom(1.0);
    }

    @Override
    public void close() throws IOException {
        pages = null;
        fullText = null;
        logger.info("文本阅读器已关闭");
    }

    private String getFileType(String filename) {
        if (filename.toLowerCase().endsWith(".txt")) return "TXT";
        if (filename.toLowerCase().endsWith(".java")) return "JAVA";
        if (filename.toLowerCase().endsWith(".xml")) return "XML";
        if (filename.toLowerCase().endsWith(".json")) return "JSON";
        return "TEXT";
    }

    // 字体大小调整
    public void setFontSize(double size) {
        this.textFont = Font.font(textFont.getFamily(), size);
    }

    public void setPageSize(int charsPerPage) {
        this.pageSize = Math.max(100, Math.min(10000, charsPerPage));
        if (fullText != null) {
            paginateText();
        }
    }

    @Override
    public void setFontFamily(String fontFamily) {
        this.textFont = Font.font(fontFamily);
    }
}