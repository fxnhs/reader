package com.example.workshoplibrary.reader;

import com.example.workshoplibrary.model.Collection;
import javafx.scene.Node;
import java.io.File;
import java.io.IOException;

/**
 * 阅读器接口 - 支持多种文件格式[1,6](@ref)
 */
public interface BookReader {

    /**
     * 打开书籍文件
     */
    boolean openBook(File file) throws IOException;

    /**
     * 获取书籍信息
     */
    Collection getBookInfo();

    void getBookInfo(File file, Collection collection) throws IOException;

    /**
     * 渲染指定页面
     */
    Node renderPage(int pageNumber) throws IOException;

    /**
     * 获取总页数
     */
    int getTotalPages();

    /**
     * 获取当前页码
     */
    int getCurrentPage();

    /**
     * 跳转到指定页面
     */
    void goToPage(int pageNumber) throws IOException;

    /**
     * 下一页
     */
    boolean nextPage() throws IOException;

    /**
     * 上一页
     */
    boolean previousPage() throws IOException;

    /**
     * 关闭阅读器
     */
    void close() throws IOException;

    /**
     * 获取阅读进度 (0.0 - 1.0)
     */
    double getProgress();

    /**
     * 搜索文本内容[1](@ref)
     */
    // List<SearchResult> searchText(String keyword);
    /**
     * 设置缩放级别
     */
    void setZoom(double zoom);

    /**
     * 获取当前缩放级别
     */
    double getZoom();

    /**
     * 适应容器尺寸
     */
    void fitToSize(double width, double height);

    /**
     * 重置为原始尺寸
     */
    void resetZoom();

    void setFontSize(double fontSize);

    void setFontFamily(String fontFamily);
}
