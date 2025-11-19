package com.example.workshoplibrary.controller;

import com.example.workshoplibrary.component.EpubTocPanel;
import com.example.workshoplibrary.config.GlobalSettings;
import com.example.workshoplibrary.factory.ReaderFactory;
import com.example.workshoplibrary.model.Collection;
import com.example.workshoplibrary.model.ReaderState;
import com.example.workshoplibrary.reader.BookReader;
import com.example.workshoplibrary.dao.BookDao;
import com.example.workshoplibrary.dao.impl.BookDaoImpl;
import com.example.workshoplibrary.reader.impl.UnifiedEpubReader;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import nl.siegmann.epublib.domain.TOCReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

/**
 * 阅读器控制器 - 处理阅读界面的所有交互逻辑[3,6](@ref)
 */
public class ReaderController {
    private static final Logger logger = LoggerFactory.getLogger(ReaderController.class);
    public Label readingTimeLabel;

    @FXML private StackPane contentPane;
    @FXML private Label zoomLabel;
    @FXML private TextField pageField;
    @FXML private Label totalPagesLabel;
    @FXML private ProgressBar progressBar;
    @FXML private Label progressLabel;
    @FXML private Label bookTitleLabel;
    @FXML private Label fileInfoLabel;
    @FXML private Label statusLabel;
    @FXML private EpubTocPanel epubTocView;
    @FXML private VBox tocPanel;
    // JavaFX属性 - 用于FXML数据绑定[7](@ref)
    private boolean showToc = false;

    private boolean fitSwitch = true;

    private BookReader bookReader;
    private Collection currentCollection;
    private BookDao bookDao;
    Node pageContent;
    private Timeline readingTimer;

    // 新增现代化UI控制字段
    private final BooleanProperty compactMode = new SimpleBooleanProperty(false);
    private double baseFontSize = 14.0;
//    private String currentTheme = "light";

    private double zoomLevel = 1.0;
    private static final double ZOOM_STEP = 0.01;
    private static final double MIN_ZOOM = 0.3;
    private static final double MAX_ZOOM = 3.0;

    // 自动滚动相关
    private Timeline autoScrollTimeline;
    private double autoScrollSpeed = 1.0;
    private boolean autoScrollEnabled = false;

    public void initialize() {
        this.bookDao = new BookDaoImpl();
        setupWindowResizeListener();
        setupGlobalSettingsIntegration();
        logger.info("阅读器控制器初始化完成");
    }

    /**
     * 设置全局设置集成
     */
    private void setupGlobalSettingsIntegration() {
        // 应用全局设置到界面
        applyGlobalSettingsToUI();

        // 设置紧凑模式监听
        setupCompactModeListener();

        // 初始化自动滚动（如果启用）
        setupAutoScroll();

        logger.debug("全局设置集成完成");
    }

    /**
     * 将全局设置应用到UI
     */
    private void applyGlobalSettingsToUI() {
        GlobalSettings.ReaderSettings settings = GlobalSettings.readerSettings;

        // 应用字体设置
        applyFontSettings(settings.getFontSize(), settings.getFontFamily());

        // 应用主题设置
        applyThemeSettings(settings.getTheme());

        // 应用滚动设置
        applyScrollSettings(settings.isAutoScroll(), settings.getScrollSpeed());

        // 应用显示选项
        applyDisplaySettings(settings.isShowProgress(), settings.isShowPageNumbers());

        logger.info("应用全局设置: 字体={}pt, 主题={}, 自动滚动={}",
                settings.getFontSize(), settings.getTheme(), settings.isAutoScroll());
    }

    /**
     * 应用字体设置
     */
    private void applyFontSettings(double fontSize, String fontFamily) {
        // 更新基础字体大小
        baseFontSize = fontSize;

        // 应用字体缩放
//        applyFontScaling(baseFontSize);

        // 设置字体家族
        String fontStyle = String.format("-fx-font-family: '%s';", fontFamily);
        zoomLabel.setStyle(zoomLabel.getStyle() + fontStyle);
        statusLabel.setStyle(statusLabel.getStyle() + fontStyle);
        bookTitleLabel.setStyle(bookTitleLabel.getStyle() + fontStyle);

        // 如果BookReader支持字体设置，也应用到内容
        if (bookReader != null) {
            try {
                bookReader.setFontSize(baseFontSize);
                bookReader.setFontFamily(fontFamily);
            } catch (Exception e) {
                logger.debug("BookReader不支持字体设置: {}", e.getMessage());
            }
        }
    }

    /**
     * 应用主题设置
     */
    private void applyThemeSettings(String theme) {
        Scene scene = contentPane.getScene();
        if (scene != null) {
            // 清除现有样式
            scene.getStylesheets().clear();

            // 根据主题加载样式表
            String themeStyleSheet = getThemeStyleSheet(theme);
            if (themeStyleSheet != null) {
                scene.getStylesheets().add(themeStyleSheet);
                logger.debug("应用主题样式表: {}", themeStyleSheet);
            }

            // 更新状态标签
            statusLabel.setText("主题: " + getThemeDisplayName(theme));
        }
    }

    /**
     * 获取主题对应的样式表路径
     */
    private String getThemeStyleSheet(String theme) {
        if(theme.equals("dark")) return Objects.requireNonNull(getClass().getResource("/css/dark-reader.css")).toExternalForm();
        return Objects.requireNonNull(getClass().getResource("/css/reader.css")).toExternalForm();
    }

    /**
     * 获取主题显示名称
     */
    private String getThemeDisplayName(String theme) {
        return switch (theme) {
            case "dark" -> "暗黑";
            case "light" -> "明亮";
            default -> "默认";
        };
    }

    /**
     * 应用滚动设置
     */
    private void applyScrollSettings(boolean autoScroll, double scrollSpeed) {
        this.autoScrollEnabled = autoScroll;
        this.autoScrollSpeed = scrollSpeed;

        if (autoScroll) {
            startAutoScroll();
        } else {
            stopAutoScroll();
        }

        logger.debug("滚动设置: 自动滚动={}, 速度={}", autoScroll, scrollSpeed);
    }

    /**
     * 应用显示选项
     */
    private void applyDisplaySettings(boolean showProgress, boolean showPageNumbers) {
        // 控制进度显示
        progressBar.setVisible(showProgress);
        progressLabel.setVisible(showProgress);

        // 控制页码显示（在状态标签中显示）
        // 这里可以根据需要调整界面元素

        logger.debug("显示设置: 进度条={}, 页码={}", showProgress, showPageNumbers);
    }

    /**
     * 设置自动滚动
     */
    private void setupAutoScroll() {
        autoScrollTimeline = new Timeline(
                new KeyFrame(Duration.millis(50), e -> performAutoScroll())
        );
        autoScrollTimeline.setCycleCount(Timeline.INDEFINITE);
    }

    /**
     * 开始自动滚动
     */
    private void startAutoScroll() {
        if (autoScrollEnabled && autoScrollTimeline != null) {
            autoScrollTimeline.play();
            statusLabel.setText("自动滚动已开启 - 速度: " + autoScrollSpeed + "x");
            logger.info("开始自动滚动，速度: {}", autoScrollSpeed);
        }
    }

    /**
     * 停止自动滚动
     */
    private void stopAutoScroll() {
        if (autoScrollTimeline != null) {
            autoScrollTimeline.stop();
            if (autoScrollEnabled) {
                statusLabel.setText("自动滚动已停止");
            }
            logger.info("停止自动滚动");
        }
    }

    /**
     * 执行自动滚动
     */
    private void performAutoScroll() {
        if (bookReader != null && autoScrollEnabled) {
            try {
                // 简单的自动滚动实现 - 根据速度调整滚动量
                // 实际实现可能需要更复杂的逻辑
                double scrollAmount = 0.5 * autoScrollSpeed;
                // 这里需要根据具体的滚动容器实现滚动逻辑
                // contentPane.setVvalue(contentPane.getVvalue() + scrollAmount);
            } catch (Exception e) {
                logger.warn("自动滚动执行失败", e);
            }
        }
    }

    /**
     * 应用紧凑模式
     */
    private void applyCompactMode(boolean compact) {
        GlobalSettings.ReaderSettings settings = GlobalSettings.readerSettings;
        double baseSize = settings.getFontSize();
        double newFontSize = compact ? baseSize * 0.8 : baseSize;

        applyFontScaling(newFontSize);
        updateControlSizes(compact);

        logger.debug("紧凑模式: {}, 字体大小: {}", compact, newFontSize);
    }

    /**
     * 应用字体缩放
     */
    private void applyFontScaling(double fontSize) {
        String style = String.format("-fx-font-size: %.1fpx;", fontSize);

        // 应用到底部状态栏标签
        zoomLabel.setStyle(style);
        statusLabel.setStyle(style);
        bookTitleLabel.setStyle(style);
        fileInfoLabel.setStyle(style);
        progressLabel.setStyle(style);
        totalPagesLabel.setStyle(style);
        readingTimeLabel.setStyle(style);

        // 应用到输入框和按钮（通过CSS类）
        pageField.setStyle(style);
    }

    /**
     * 更新控件尺寸
     */
    private void updateControlSizes(boolean compact) {
        // 在JavaFX线程中更新UI
        Platform.runLater(() -> {
            if (compact) {
                // 紧凑模式下的尺寸
                applyCompactControlStyles();
            } else {
                // 正常模式下的尺寸
                applyNormalControlStyles();
            }
        });
    }

    /**
     * 应用紧凑控件样式
     */
    private void applyCompactControlStyles() {
        // 减小内边距和间距
        contentPane.setStyle("-fx-padding: 5px;");
        if (tocPanel != null) {
            tocPanel.setStyle("-fx-padding: 5px; -fx-spacing: 5px;");
        }

        // 调整按钮尺寸
        // 可以通过查找按钮并设置样式来实现
    }

    /**
     * 应用正常控件样式
     */
    private void applyNormalControlStyles() {
        // 恢复正常内边距和间距
        contentPane.setStyle("-fx-padding: 10px;");
        if (tocPanel != null) {
            tocPanel.setStyle("-fx-padding: 10px; -fx-spacing: 10px;");
        }
    }

    /**
     * 设置紧凑模式监听
     */
    private void setupCompactModeListener() {
        compactMode.addListener((obs, oldVal, newVal) -> {
            applyCompactMode(newVal);
        });
    }

    /**
     * 将全局设置应用到BookReader
     */
    private void applyGlobalSettingsToBookReader() {
        if (bookReader == null) return;

        GlobalSettings.ReaderSettings settings = GlobalSettings.readerSettings;

        try {
            // 设置字体
            bookReader.setFontSize(settings.getFontSize());
            bookReader.setFontFamily(settings.getFontFamily());

            // 设置缩放（根据全局设置调整）
            double baseZoom = calculateBaseZoom();
            bookReader.setZoom(baseZoom);
            zoomLevel = baseZoom;
            updateZoomDisplay();

        } catch (Exception e) {
            logger.debug("BookReader不支持某些设置: {}", e.getMessage());
        }
    }

    /**
     * 根据全局设置计算基础缩放级别
     */
    private double calculateBaseZoom() {
        GlobalSettings.ReaderSettings settings = GlobalSettings.readerSettings;

        // 根据字体大小调整基础缩放
        double fontSize = settings.getFontSize();
        double baseZoom = 1.0;

        if (fontSize > 16) {
            baseZoom = 1.2;
        } else if (fontSize > 14) {
            baseZoom = 1.1;
        } else if (fontSize < 12) {
            baseZoom = 0.9;
        }

        return baseZoom;
    }
    
    public void loadBook(File bookFile) {
        try {
            // 关闭当前阅读器
            if (bookReader != null) {
                bookReader.close();
            }

            // 创建新的阅读器
            bookReader = ReaderFactory.createReader(bookFile);

            bookReader.openBook(bookFile);

            // 应用全局设置到新加载的书籍
            applyGlobalSettingsToBookReader();

            updateUI();

        } catch (Exception e) {
            logger.error("加载书籍失败: {}", bookFile.getAbsolutePath(), e);
            showError("无法打开文件: " + e.getMessage());
        }
    }

    public void loadBook(Collection collection) {
        try {
            File bookFile = new File(collection.getFilePath());
            if (!bookFile.exists()) {
                throw new IllegalArgumentException("文件不存在: " + collection.getFilePath());
            }

            currentCollection = collection;
            loadBook(bookFile);

            // 增强：恢复阅读进度和阅读统计
            restoreReadingState(collection);

            // 现代化适配
            bookReader.fitToSize(getAvailableContentWidth(), getAvailableContentHeight());
            zoomLevel = bookReader.getZoom();
            applyUniversalZoom();

            // 添加阅读时间跟踪
            trackReadingTime();

        } catch (Exception e) {
            logger.error("加载数据库书籍失败: {}", collection.getTitle(), e);
            showModernError("加载书籍失败", e.getMessage());
        }
    }

    /**
     * 恢复阅读状态 - 第四阶段数据集成
     */
    private void restoreReadingState(Collection collection) {
        if (collection.getCurrentPage() >= 0) {
            int currentPage = collection.getCurrentPage();
            pageField.setText(String.valueOf(currentPage + 1)); // 显示1-based页码
            showPage(currentPage);
        } else {
            pageField.setText("1");
            showPage(0);
        }

        // 更新阅读统计
        updateReadCount(collection);

        // 显示阅读历史
        displayReadingHistory(collection);
    }

    /**
     * 更新阅读次数统计
     */
    private void updateReadCount(Collection collection) {
        int currentReadCount = collection.getReadCount();
        collection.setReadCount(currentReadCount + 1);
        collection.setLastReadDate(LocalDateTime.now());

        if (collection.getFirstReadDate() == null) {
            collection.setFirstReadDate(LocalDateTime.now());
        }

        // 异步保存统计
        new Thread(() -> {
            try {
                bookDao.updateBook(collection);
                logger.debug("更新阅读统计: {}", collection.getTitle());
            } catch (Exception e) {
                logger.error("更新阅读统计失败", e);
            }
        }).start();
    }

    /**
     * 显示阅读历史信息
     */
    private void displayReadingHistory(Collection collection) {
        if (collection.getReadCount() > 0) {
            String historyInfo = String.format("已阅读 %d 次, 最后阅读: %s",
                    collection.getReadCount(),
                    formatRelativeTime(collection.getLastReadDate()));
            statusLabel.setText(historyInfo);
        }
    }

    private void showPage(int pageNumber) {
        try {
            // 重新渲染页面
            pageContent = bookReader.renderPage(pageNumber);

            contentPane.getChildren().clear();
            contentPane.getChildren().add(pageContent);

            // 现代化进度更新
            updateModernProgress(pageNumber);

            // 显示页面状态
            showPageStatus(pageNumber);

            // 如果自动滚动启用，重新开始滚动
            if (autoScrollEnabled) {
                startAutoScroll();
            }

        } catch (Exception e) {
            logger.error("显示页面失败: {}", pageNumber, e);
            showModernError("页面显示错误", e.getMessage());
        }
    }

    /**
     * 现代化进度更新
     */
    private void updateModernProgress(int pageNumber) {
        if (bookReader != null) {
            double progress = bookReader.getProgress();
            progressBar.setProgress(progress);

            // 现代化进度显示
            String progressText = String.format("%.0f%%", progress * 100);
            progressLabel.setText(progressText);
            progressLabel.setStyle(getProgressStyle(progress));

            // 更新当前集合的进度
            if (currentCollection != null) {
                currentCollection.setReadingProgress(progress);
                currentCollection.setCurrentPage(pageNumber);
            }
        }
    }

    /**
     * 获取进度条样式（根据进度值动态变化）
     */
    private String getProgressStyle(double progress) {
        if (progress >= 0.9) {
            return "-fx-text-fill: #10b981; -fx-font-weight: bold;"; // 完成状态
        } else if (progress >= 0.5) {
            return "-fx-text-fill: #f59e0b; -fx-font-weight: bold;"; // 进行中
        } else {
            return "-fx-text-fill: #6b7280;"; // 刚开始
        }
    }

    /**
     * 显示页面状态信息
     */
    private void showPageStatus(int pageNumber) {
        String statusText = String.format("📖 第 %d/%d 页",
                pageNumber + 1, bookReader.getTotalPages());
        statusLabel.setText(statusText);
    }

    /**
     * 阅读时间跟踪
     */
    private void trackReadingTime() {
        // 如果已有定时器，先停止
        if (readingTimer != null) {
            readingTimer.stop();
            readingTimer = null;
        }

        // 简单的阅读时间跟踪（每分钟更新一次）
        readingTimer = new Timeline(
                new KeyFrame(Duration.minutes(1), e -> updateReadingTime())
        );
        readingTimer.setCycleCount(Timeline.INDEFINITE);
        readingTimer.play();

        // 在状态栏显示更多统计信息
        String statsText = String.format("📊 阅读%d次 • ⏱ %d分钟",
                currentCollection.getReadCount(),
                currentCollection.getTotalReadingTime());

        // 更新文件信息标签
        fileInfoLabel.setText(statsText);
    }

    /**
     * 更新阅读时间
     */
    private void updateReadingTime() {
        if (currentCollection != null) {
            // 检查云同步设置
            GlobalSettings.CloudSyncSettings cloudSettings = GlobalSettings.cloudSyncSettings;
            if (cloudSettings.isSyncReadingProgress()) {
                // 如果启用了阅读进度同步，更新阅读时间
                int currentTime = currentCollection.getTotalReadingTime();
                currentCollection.setTotalReadingTime(currentTime + 1);

                // 更新显示
                updateReadingStatsDisplay();

                // 异步保存到数据库
                new Thread(() -> {
                    try {
                        saveReadingProgress();
                        logger.debug("更新阅读时间: {}分钟", currentTime + 1);
                    } catch (Exception e) {
                        logger.error("更新阅读时间失败", e);
                    }
                }).start();
            }
        }
    }

    /**
     * 现代化错误显示
     */
    private void showModernError(String title, String message) {
        // 使用现代化对话框或Toast提示
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);

        // 现代化样式
        DialogPane dialogPane = alert.getDialogPane();
        dialogPane.getStylesheets().add(
                Objects.requireNonNull(getClass().getResource("/css/modern-modern-reader.css")).toExternalForm()
        );
        dialogPane.getStyleClass().add("modern-alert");

        alert.showAndWait();
    }

    /**
     * 现代化缩放控制
     */
    @FXML
    private void zoomIn() {
        zoomLevel = Math.min(MAX_ZOOM, zoomLevel + ZOOM_STEP);
        fitSwitch = false;
        applyModernZoom();
    }

    @FXML
    private void zoomOut() {
        zoomLevel = Math.max(MIN_ZOOM, zoomLevel - ZOOM_STEP);
        fitSwitch = false;
        applyModernZoom();
    }

    /**
     * 现代化缩放应用
     */
    private void applyModernZoom() {
        if (bookReader != null) {
            bookReader.setZoom(zoomLevel);
            try {
                showPage(bookReader.getCurrentPage());
            } catch (Exception e) {
                logger.error("应用缩放失败", e);
            }
            updateModernZoomDisplay();
        }
    }

    /**
     * 现代化缩放显示
     */
    private void updateModernZoomDisplay() {
        zoomLabel.setText(String.format("%d%%", (int)(zoomLevel * 100)));
        zoomLabel.setStyle(getZoomLabelStyle(zoomLevel));
    }

    /**
     * 根据缩放级别获取标签样式
     */
    private String getZoomLabelStyle(double zoom) {
        if (zoom > 1.5) {
            return "-fx-text-fill: #ef4444; -fx-font-weight: bold;"; // 过大警告
        } else if (zoom < 0.8) {
            return "-fx-text-fill: #8b5cf6; -fx-font-weight: bold;"; // 过小提示
        } else {
            return "-fx-text-fill: #6b7280;"; // 正常范围
        }
    }

//    /**
//     * 切换主题
//     */
//    @FXML
//    private void toggleTheme() {
//        currentTheme = currentTheme.equals("light") ? "dark" : "light";
//        applyTheme(currentTheme);
//        statusLabel.setText("主题: " + (currentTheme.equals("light") ? "明亮" : "暗黑"));
//    }

//    /**
//     * 应用主题
//     */
//    private void applyTheme(String theme) {
//        Scene scene = contentPane.getScene();
//        if (scene != null) {
//            scene.getStylesheets().clear();
//            if (theme.equals("dark")) {
//                scene.getStylesheets().add(
//                        Objects.requireNonNull(getClass().getResource("/css/dark-modern-reader.css")).toExternalForm()
//                );
//            } else {
//                scene.getStylesheets().add(
//                        Objects.requireNonNull(getClass().getResource("/css/modern-reader.css")).toExternalForm()
//                );
//            }
//        }
//    }

    /**
     * 切换紧凑模式
     */
    @FXML
    private void toggleCompactMode() {
        compactMode.set(!compactMode.get());

        // 更新全局设置
        GlobalSettings.MainUISettings mainUISettings = GlobalSettings.mainUISettings;
        mainUISettings.setCompactMode(compactMode.get());

        statusLabel.setText("模式: " + (compactMode.get() ? "紧凑" : "标准"));
        logger.info("切换紧凑模式: {}", compactMode.get());
    }

    /**
     * 切换自动滚动
     */
    @FXML
    private void toggleAutoScroll() {
        GlobalSettings.ReaderSettings settings = GlobalSettings.readerSettings;
        boolean newAutoScrollState = !settings.isAutoScroll();
        settings.setAutoScroll(newAutoScrollState);

        applyScrollSettings(newAutoScrollState, settings.getScrollSpeed());

        statusLabel.setText("自动滚动: " + (newAutoScrollState ? "开启" : "关闭"));
    }

    /**
     * 调整滚动速度
     */
    @FXML
    private void adjustScrollSpeed(boolean increase) {
        GlobalSettings.ReaderSettings settings = GlobalSettings.readerSettings;
        double currentSpeed = settings.getScrollSpeed();
        double newSpeed = increase ?
                Math.min(3.0, currentSpeed + 0.1) :
                Math.max(0.1, currentSpeed - 0.1);

        settings.setScrollSpeed(newSpeed);
        applyScrollSettings(settings.isAutoScroll(), newSpeed);

        statusLabel.setText(String.format("滚动速度: %.1fx", newSpeed));
    }

    /**
     * 现代化阅读统计显示
     */
    private void updateReadingStatsDisplay() {
        if (currentCollection != null) {
            String statsText = String.format("📊 阅读%d次 • ⏱ %d分钟",
                    currentCollection.getReadCount(),
                    currentCollection.getTotalReadingTime());

            fileInfoLabel.setText(statsText);
            readingTimeLabel.setText(currentCollection.getTotalReadingTime() + "分钟");
        }
    }

    /**
     * 格式化相对时间
     */
    private String formatRelativeTime(LocalDateTime dateTime) {
        if (dateTime == null) return "从未";

        Duration duration = Duration.seconds(dateTime.getSecond());
        double hours = duration.toHours();

        if (hours < 1) return "刚刚";
        if (hours < 24) return hours + "小时前";
        if (hours < 168) return (hours / 24) + "天前";

        return dateTime.format(DateTimeFormatter.ofPattern("MM-dd"));
    }

    @FXML
    private void nextPage() {
        try {
            if (bookReader != null && bookReader.nextPage()) {
                int currentPage = bookReader.getCurrentPage();

                pageField.setText(String.valueOf(currentPage + 1));
                showPage(currentPage);
            }
        } catch (Exception e) {
            logger.error("翻到下一页失败", e);
        }
    }

    @FXML
    private void previousPage() {
        try {
            if (bookReader != null && bookReader.previousPage()) {
                int currentPage = bookReader.getCurrentPage();

                pageField.setText(String.valueOf(currentPage + 1));
                showPage(currentPage);
            }
        } catch (Exception e) {
            logger.error("翻到上一页失败", e);
        }
    }

    @FXML
    private void goToPage() {
        try {
            String pageText = pageField.getText().trim();
            if (!pageText.isEmpty()) {
                int pageNum = Integer.parseInt(pageText) - 1; // 转换为0-based
                if (pageNum >= 0 && pageNum < bookReader.getTotalPages()) {
                    bookReader.goToPage(pageNum);
                    showPage(pageNum);
                }
            }
        } catch (Exception e) {
            logger.error("跳转页面失败: {}", pageField.getText(), e);
            showError("无效的页码");
        }
    }

    @FXML
    private void resetZoom() {
        zoomLevel = 1.0;
        fitSwitch = false;
        applyUniversalZoom();
    }

    @FXML
    private void goBack() {
        try {
            // 保存阅读进度
            readingTimer.stop();
            readingTimer = null;

            saveReadingProgress();

            // 获取主控制器并返回主界面
            MainController mainController = MainController.getInstance();
            bookReader.close();
            if (mainController != null) {
                mainController.showMainView();

                logger.info("从阅读器返回主界面");
            } else {
                logger.warn("主控制器实例未找到，使用备用返回方案");
                showBackupReturn();
            }
        } catch (Exception e) {
            logger.error("返回主界面失败", e);
            showBackupReturn();
        }
    }

    /**
     * 备用返回方案 - 当主控制器不可用时
     */
    private void showBackupReturn() {
        try {
            // 直接重新加载主界面FXML
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/MainView.fxml"));
            Parent root = loader.load();

            MainController mainController = loader.getController();
            Scene mainScene = new Scene(root, 1200, 800);
            mainScene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/css/main.css")).toExternalForm());

            // 获取当前stage并设置主场景
            Stage currentStage = (Stage) contentPane.getScene().getWindow();
            currentStage.setScene(mainScene);
            currentStage.setTitle("智能阅读器 - 本地阅读专家");

            logger.info("通过备用方案返回主界面");

        } catch (Exception e) {
            logger.error("备用返回方案也失败了", e);
            showError("界面错误" + "返回主界面失败，请重启应用");
        }
    }

    @FXML
    private void toggleFavorite() {
        if (currentCollection != null) {
            boolean newFavoriteState = !currentCollection.getIsFavorite();
            currentCollection.setIsFavorite(newFavoriteState);
            bookDao.updateBook(currentCollection);

            String message = newFavoriteState ? "已添加到收藏" : "已从收藏移除";
            statusLabel.setText(message);
            logger.info("{}: {}", message, currentCollection.getTitle());
        }
    }

    private void updateUI() {
        if (currentCollection != null) {
            bookTitleLabel.setText(currentCollection.getTitle());
            fileInfoLabel.setText(String.format("%s | %.2f MB",
                    currentCollection.getFileType(),
                    currentCollection.getFileSize() / (1024.0 * 1024.0)));

            totalPagesLabel.setText(String.valueOf(bookReader.getTotalPages()));
        }
    }

    private void saveReadingProgress() {
        if (bookReader != null && currentCollection != null) {
            try {
                currentCollection.setCurrentPage(bookReader.getCurrentPage());
                currentCollection.setReadingProgress(bookReader.getProgress());
                currentCollection.setLastReadDate(LocalDateTime.now());
                bookDao.updateBook(currentCollection);
                logger.info("保存阅读进度: {} - 第{}页",
                        currentCollection.getTitle(), bookReader.getCurrentPage() + 1);
            } catch (Exception e) {
                logger.error("保存阅读进度失败", e);
            }
        }
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("错误");
        alert.setHeaderText("操作失败");
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * EPUB书籍内搜索
     */
    @FXML
    private void searchInBook() {
        if (bookReader instanceof UnifiedEpubReader) {
            // 实现EPUB内容搜索
            showSearchDialog();
        }
    }

    private void showSearchDialog() {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("搜索内容");
        dialog.setHeaderText("在书籍中搜索");
        dialog.setContentText("请输入搜索关键词:");

        dialog.showAndWait().ifPresent(keyword -> {
            // 实现搜索逻辑
            statusLabel.setText("搜索: " + keyword);
        });
    }

    /**
     * 设置窗口大小变化监听器[8](@ref)
     */
    private void setupWindowResizeListener() {
        // 监听场景可用性
        contentPane.sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (newScene != null) setupSceneResizeListeners(newScene);
        });
    }

    private void setupSceneResizeListeners(Scene scene) {
        // 使用防抖机制，避免频繁更新
        Timeline resizeTimer = new Timeline(new KeyFrame(Duration.millis(100), event -> {
            Platform.runLater(this::handleWindowResize);
        }));
        resizeTimer.setCycleCount(1);

        // 添加尺寸变化监听，使用弱引用避免内存泄漏
        Runnable resizeHandler = () -> {
            if (fitSwitch) {
                resizeTimer.stop();
                resizeTimer.playFromStart();
            }
        };

        // 监听内容面板尺寸变化
        contentPane.widthProperty().addListener((obs, oldWidth, newWidth) -> {
            if (newWidth.doubleValue() > 0 && fitSwitch) {
                resizeHandler.run();
            }
        });

        contentPane.heightProperty().addListener((obs, oldHeight, newHeight) -> {
            if (newHeight.doubleValue() > 0 && fitSwitch) {
                resizeHandler.run();
            }
        });
    }

    /**
     * 通用缩放应用方法
     */
    private void applyUniversalZoom() {
        if (bookReader != null) {
            bookReader.setZoom(zoomLevel);
            try {
                showPage(bookReader.getCurrentPage());
            } catch (Exception e) {
                logger.error("应用缩放失败", e);
            }
            updateZoomDisplay();
        }
    }

    private void updateZoomDisplay() {
        zoomLabel.setText(String.format("%d%%", (int)(zoomLevel * 100)));
    }

    /**
     * 刷新全局设置 - 供外部调用
     */
    public void refreshGlobalSettings() {
        logger.info("刷新全局设置");
        applyGlobalSettingsToUI();
        applyGlobalSettingsToBookReader();

        // 重新显示当前页面以应用新设置
        if (bookReader != null) {
            showPage(bookReader.getCurrentPage());
        }
    }

    /**
     * 获取当前阅读器状态（用于设置同步）
     */
    public ReaderState getCurrentReaderState() {
        ReaderState state = new ReaderState();
        state.setZoomLevel(zoomLevel);
        state.setCurrentPage(bookReader != null ? bookReader.getCurrentPage() : 0);
        state.setAutoScrollEnabled(autoScrollEnabled);
        state.setAutoScrollSpeed(autoScrollSpeed);
        state.setCompactMode(compactMode.get());

        return state;
    }

    /**
     * 获取实际可用的内容区域宽度（考虑边栏等）
     */
    private double getAvailableContentWidth() {
        double width = contentPane.getWidth();
        if (width <= 0) {
            // 使用场景宽度作为后备
            Scene scene = contentPane.getScene();
            if (scene != null) {
                width = scene.getWidth() - 40; // 减去边距
            } else {
                width = 800; // 默认值
            }
        }
        return Math.max(100, width - 20); // 确保最小宽度，减去内边距
    }

    /**
     * 获取实际可用的内容区域高度
     */
    private double getAvailableContentHeight() {
        double height = contentPane.getHeight();
        if (height <= 0) {
            Scene scene = contentPane.getScene();
            if (scene != null) {
                height = scene.getHeight() - 100; // 减去工具栏和状态栏高度
            } else {
                height = 600;
            }
        }
        return Math.max(100, height - 2); // 确保最小高度，减去内边距
    }

    @FXML
    private void fitToScreen() {
        if (bookReader != null) {
            double availableWidth = getAvailableContentWidth();
            double availableHeight = getAvailableContentHeight();
            bookReader.fitToSize(availableWidth, availableHeight);
            zoomLevel = bookReader.getZoom();
            applyUniversalZoom();

            fitSwitch = !fitSwitch;
        }
    }


    /**
     * 优化的窗口大小变化处理
     */
    private void handleWindowResize() {
        if (bookReader != null) {
            try {
                // 获取当前尺寸
                double availableWidth = getAvailableContentWidth();
                double availableHeight = getAvailableContentHeight();

                if (availableWidth > 50 && availableHeight > 50) {
                    // 只在必要时重新渲染
                    bookReader.fitToSize(availableWidth, availableHeight);
                    zoomLevel = bookReader.getZoom();
                    updateZoomDisplay();

                    showPage(bookReader.getCurrentPage());

                    logger.debug("窗口调整: {}x{}", availableWidth, availableHeight);
                }
            } catch (Exception e) {
                logger.error("处理窗口大小变化失败", e);
            }
        }
    }

    /**
     * 增加滚动速度
     */
    @FXML
    private void increaseScrollSpeed() {
        adjustScrollSpeed(true);
    }

    /**
     * 减少滚动速度
     */
    @FXML
    private void decreaseScrollSpeed() {
        adjustScrollSpeed(false);
    }
}
