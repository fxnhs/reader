package com.example.workshoplibrary.controller;

import com.example.workshoplibrary.Exception.ApiException;
import com.example.workshoplibrary.common.ApiResponse;
import com.example.workshoplibrary.component.ComboBoxItem;
import com.example.workshoplibrary.component.ModernBookCard;
import com.example.workshoplibrary.config.GlobalSettings;
import com.example.workshoplibrary.dto.AppBackupRequest;
import com.example.workshoplibrary.dto.DeviceRegistrationRequest;
import com.example.workshoplibrary.factory.ReaderFactory;
import com.example.workshoplibrary.model.Collection;
import com.example.workshoplibrary.dao.BookDao;
import com.example.workshoplibrary.dao.impl.BookDaoImpl;
import com.example.workshoplibrary.model.DeviceInfo;
import com.example.workshoplibrary.model.type.BackupType;
import com.example.workshoplibrary.reader.BookReader;
import com.example.workshoplibrary.service.Impl.CloudSyncService;
import com.example.workshoplibrary.service.Impl.DeviceService;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Callback;
import javafx.util.Duration;
import lombok.Getter;
import lombok.Setter;
import org.kordamp.ikonli.javafx.FontIcon;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class MainController {
    private static final Logger logger = LoggerFactory.getLogger(MainController.class);
    private final BookDao bookDao = new BookDaoImpl();
    private final DeviceService deviceService = new DeviceService();
    public VBox importProgressContainer;

    @Setter private Stage primaryStage;
    @Setter private Scene mainScene;

    // FXML组件
    @FXML private HBox searchContainer;
    @FXML private TextField searchField;
    @FXML private ComboBox<String> filterComboBox;
    @FXML private ComboBox<String> sortComboBox;
    @FXML private GridPane booksGrid;
    @FXML private Label statusLabel;
    @FXML private Label bookCountLabel;
    @FXML private ProgressBar importProgressBar;
    @FXML private Label importProgressLabel;
    // 新增UI组件引用
    @FXML private Label filterStatsLabel;
    @FXML private StackPane contentStackPane;
    @FXML private VBox emptyStateContainer;
    @FXML private ComboBox<ComboBoxItem> backupComboBox;

    // 用于保存回车键事件处理器，以便后续移除
    private final EventHandler<KeyEvent> enterKeyHandler = event -> {
        if (event.getCode() == KeyCode.ENTER) {
            event.consume(); // 阻止事件继续传播
            searchBooks(); // 执行搜索操作
        }else if (event.getCode() == KeyCode.ESCAPE) {
            event.consume();
            searchField.setText("");
            searchBooks();
        }
    };

    // 单例模式，便于其他控制器访问
    @Getter
    private static MainController instance;

    // 格式化器
    @Getter
    private DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Setter
    private Long width;
    @Setter
    private Long height;

    public MainController() {
        instance = this;
    }

    @FXML
    public void initialize() {
        logger.info("初始化主控制器 - 紧凑优化版");
        setupFilterComboBox();
        setupSortComboBox();
        setupEmptyState(); // 初始化空状态
        loadBooks();
        setupEnterKeyListener();
        setupBackupComboBox();
        updateStatus("就绪");
    }

    /**
     * 设置回车键监听逻辑
     */
    private void setupEnterKeyListener() {
        // 3. 添加视觉反馈，让用户知道区域可点击
        searchContainer.hoverProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal) {
                searchContainer.setStyle("-fx-background-color: #f1f5f9;");
            }else searchContainer.setStyle("-fx-background-color: -background-secondary;");
        });

        searchField.focusedProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal) {
                // 搜索区域获得焦点：激活回车键监听
                searchField.getScene().addEventHandler(KeyEvent.KEY_PRESSED, enterKeyHandler);
            } else {
                // 搜索区域失去焦点：取消回车键监听
                searchField.getScene().removeEventHandler(KeyEvent.KEY_PRESSED, enterKeyHandler);
            }
        });
    }

    /**
     * 设置现代化空状态显示
     */
    private void setupEmptyState() {
        emptyStateContainer.getChildren().clear();

        VBox emptyContent = new VBox(20);
        emptyContent.setAlignment(Pos.CENTER);
        emptyContent.setPadding(new Insets(40));

        // 图标
        Label iconLabel = new Label("📚");
        iconLabel.getStyleClass().add("empty-state-icon");

        // 标题
        Label titleLabel = new Label("您的图书馆是空的");
        titleLabel.getStyleClass().add("empty-state-title");

        // 描述
        Label descLabel = new Label("开始构建您的个人数字图书馆\n支持 PDF、EPUB、TXT 等多种格式，轻松管理您的阅读收藏");
        descLabel.getStyleClass().add("empty-state-description");

        // 操作按钮
        HBox actionBox = new HBox(12);
        actionBox.setAlignment(Pos.CENTER);
        actionBox.getStyleClass().add("empty-state-actions");

        Button importButton = new Button("导入书籍");
        importButton.getStyleClass().addAll("compact-button", "primary");
        importButton.setOnAction(e -> importBook());

        Button demoButton = new Button("查看示例");
        demoButton.getStyleClass().add("compact-button");
        demoButton.setOnAction(e -> showDemoBooks());

        actionBox.getChildren().addAll(importButton, demoButton);

        emptyContent.getChildren().addAll(iconLabel, titleLabel, descLabel, actionBox);
        emptyStateContainer.getChildren().add(emptyContent);
    }


    /**
     * 显示主界面 - 供其他控制器调用
     */
    public void showMainView() {
        if (primaryStage != null && mainScene != null) {
            primaryStage.setScene(mainScene);
            primaryStage.setTitle("智能阅读器 - 本地阅读专家");
            loadBooks(); // 刷新书籍列表
            updateStatus("返回主界面");
            logger.info("切换到主界面");
        }
    }

    private void setupFilterComboBox() {
        filterComboBox.setValue("全部书籍");
        filterComboBox.setOnAction(e -> applyFilters());
    }

    private void setupSortComboBox() {
        sortComboBox.setValue("最近添加");
        sortComboBox.setOnAction(e -> loadBooks());
    }

    /**
     * 加载并显示书籍列表
     */
    @FXML
    private void loadBooks() {
        try {
            List<Collection> collections = bookDao.getAllBooks();

            if(collections == null || collections.isEmpty()) return ;

            // 应用排序
            applySorting(collections);

            // 应用筛选
            List<Collection> filteredCollections = applyFiltering(collections);

            displayBooks(filteredCollections);
            bookCountLabel.setText(String.format("书籍: %d/%d", filteredCollections.size(), collections.size()));
            logger.info("加载了 {} 本书籍 (筛选后: {})", collections.size(), filteredCollections.size());

        } catch (Exception e) {
            logger.error("加载书籍失败", e);
            showAlert("错误", "加载书籍失败: " + e.getMessage());
        }
    }

    /**
     * 应用筛选
     */
    private List<Collection> applyFiltering(List<Collection> collections) {
        String filter = filterComboBox.getValue();
        if (filter == null || "全部类型".equals(filter)) {
            return collections;
        }

        return collections.stream().filter(collection -> switch (filter) {
            case "图片漫画" -> "comic".equals(collection.getCategory()) || collection.getFileType().toLowerCase().matches("(jpg|jpeg|png|gif|bmp)");
            case "PDF文档" -> "PDF".equals(collection.getFileType());
            case "文本文件" -> "TXT".equals(collection.getFileType());
            case "EPUB电子书" -> "application/epub+zip".equals(collection.getFileType());
            case "我的收藏" -> Boolean.TRUE.equals(collection.getIsFavorite());
            case "最近阅读" -> collection.getLastReadDate() != null && collection.getFirstReadDate() != null &&
                    collection.getLastReadDate().isAfter(LocalDateTime.now().minusDays(30));
            default -> true;
        }).toList();
    }

    @FXML
    private void applyFilters() {
        loadBooks();
    }

    /**
     * 显示书籍网格
     */
    private void displayBooks(List<Collection> collections) {
        // 清空现有内容
        booksGrid.getChildren().clear();

        boolean hasBooks = collections != null && !collections.isEmpty();

        // 切换显示状态
        booksGrid.setVisible(hasBooks);
        booksGrid.setManaged(hasBooks);
        emptyStateContainer.setVisible(!hasBooks);
        emptyStateContainer.setManaged(!hasBooks);

        if (hasBooks) {
            displayBooksGrid(collections);
        } else {
            updateEmptyState(); // 更新空状态信息
        }

        updateFilterStats(collections);
    }


    /**
     * 显示书籍网格
     */
    private void displayBooksGrid(List<Collection> collections) {
        int numColumns = calculateOptimalColumns();

        for (int i = 0; i < collections.size(); i++) {
            Collection collection = collections.get(i);
            int row = i / numColumns;
            int column = i % numColumns;

            ModernBookCard bookCard = createModernBookCard(collection);
            booksGrid.add(bookCard, column, row);
        }

        // 添加网格动画
        addGridAnimation();
    }

    /**
     * 更新空状态信息
     */
    private void updateEmptyState() {
        // 可以根据不同的空状态显示不同的信息
        Label suggestionLabel = (Label) emptyStateContainer.lookup(".empty-state-description");
        if (suggestionLabel != null) {
            String suggestion = "尝试导入书籍或调整筛选条件\n我们支持多种电子书格式，让阅读更便捷";
            suggestionLabel.setText(suggestion);
        }
    }


    /**
     * 更新筛选统计信息
     */
    private void updateFilterStats(List<Collection> collections) {
        int totalCount = bookDao.getAllBooks().size();
        int filteredCount = collections != null ? collections.size() : 0;

        bookCountLabel.setText(String.format("共 %d 本书", totalCount));

        if (filteredCount < totalCount && filteredCount > 0) {
            filterStatsLabel.setText(String.format("筛选: %d/%d", filteredCount, totalCount));
            filterStatsLabel.setStyle("-fx-text-fill: #3b82f6; -fx-font-weight: bold;");
        } else {
            filterStatsLabel.setText("显示全部");
            filterStatsLabel.setStyle("-fx-text-fill: #64748b;");
        }
    }


    /**
     * 重置筛选条件
     */
    @FXML
    private void resetFilters() {
        filterComboBox.setValue("全部书籍");
        sortComboBox.setValue("最近添加");
        searchField.clear();
        loadBooks();
        updateStatus("筛选条件已重置");
    }

    /**
     * 显示示例书籍（空状态时）
     */
    private void showDemoBooks() {
        // 可以添加一些示例书籍或教程
        updateStatus("示例功能开发中");

        // 临时示例：显示提示信息
        showModernToast("示例功能将在下一版本中提供", "info");
    }

    /**
     * 创建现代化书籍卡片
     */
    private ModernBookCard createModernBookCard(Collection collection) {
        ModernBookCard card = new ModernBookCard(collection);

        // 设置回调
        card.setOnReadAction(() -> showReaderView(collection));
        card.setOnInfoAction(() -> showMetadataView(collection));
        card.setOnFavoriteAction(() -> toggleFavoriteModern(collection, card));

        // 添加点击事件
        card.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) { // 双击打开
                showReaderView(collection);
            }
        });

        return card;
    }

    /**
     * 现代化切换收藏
     */
    private void toggleFavoriteModern(Collection collection, ModernBookCard card) {
        boolean newFavoriteState = !Boolean.TRUE.equals(collection.getIsFavorite());
        collection.setIsFavorite(newFavoriteState);

        if (bookDao.updateBook(collection)) {
            // 更新卡片状态
            card.getChildren().clear(); // 重新创建内容
            card.createCardContent();

            // 设置回调（需要重新设置）
            card.setOnReadAction(() -> showReaderView(collection));
            card.setOnInfoAction(() -> showMetadataView(collection));
            card.setOnFavoriteAction(() -> toggleFavoriteModern(collection, card));

            showModernToast(newFavoriteState ? "已添加到收藏" : "已从收藏移除",
                    newFavoriteState ? "success" : "info");
        }
    }

    /**
     * 现代化Toast提示
     */
    private void showModernToast(String message, String type) {
        // 创建Toast样式
        String style = "-fx-background-color: " +
                ("success".equals(type) ? "#10b981" : "#3b82f6") +
                "; -fx-text-fill: white; -fx-padding: 8 16; -fx-background-radius: 20;";

        Label toast = new Label(message);
        toast.setStyle(style);

        StackPane toastContainer = new StackPane(toast);
        toastContainer.setAlignment(Pos.BOTTOM_CENTER);
        toastContainer.setPadding(new Insets(0, 0, 20, 0));

        // 添加到场景
        Parent parent = booksGrid.getParent();
        if (parent instanceof StackPane parentPane) {
            parentPane.getChildren().add(toastContainer);

            // 3秒后自动消失
            PauseTransition delay = new PauseTransition(Duration.seconds(1));
            delay.setOnFinished(e -> {
                parentPane.getChildren().remove(toastContainer);
            });
            delay.play();
        } else {
            System.err.println("Warning: booksGrid's parent is not a StackPane.");
        }
    }

    /**
     * 添加网格动画效果
     */
    private void addGridAnimation() {
        // 为每个卡片添加延迟动画
        for (int i = 0; i < booksGrid.getChildren().size(); i++) {
            Node card = booksGrid.getChildren().get(i);

            // 创建淡入动画
            FadeTransition fadeIn = new FadeTransition(Duration.millis(300), card);
            fadeIn.setFromValue(0);
            fadeIn.setToValue(1);
            fadeIn.setDelay(Duration.millis(i * 50)); // 交错延迟

            // 创建上浮动画
            TranslateTransition slideUp = new TranslateTransition(Duration.millis(400), card);
            slideUp.setFromY(0);
            slideUp.setToY(0);
            slideUp.setDelay(Duration.millis(i * 50));

            // 同时播放
            ParallelTransition parallelTransition = new ParallelTransition(fadeIn, slideUp);
            parallelTransition.play();
        }
    }

    /**
     * 计算最优列数（响应式布局）
     */
    private int calculateOptimalColumns() {
        double availableWidth = contentStackPane.getWidth(); // 减去边距
        double cardWidth = 180 + 16; // 卡片宽度 + 间距

        if (availableWidth <= 0) {
            availableWidth = GlobalSettings.mainUISettings.getWidth();
        }

        int columns = Math.max(1, (int) (availableWidth / cardWidth));

        // 限制最大列数
        return Math.min(columns, 7);
    }
    /**
     * 显示元数据查看界面（阶段四新增）
     */
    @FXML
    private void showMetadataView(Collection collection) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/MetadataView.fxml"));
            Parent metadataRoot = loader.load();

            MetadataViewController metadataController = loader.getController();
            metadataController.loadCollectionMetadata(collection);

            Stage dialogStage = new Stage();
            dialogStage.setTitle("元数据 - " + collection.getTitle());
            dialogStage.initModality(javafx.stage.Modality.WINDOW_MODAL);
            dialogStage.initOwner(primaryStage);



            Scene scene = new Scene(metadataRoot, 800, 600);
            scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/css/metadata.css")).toExternalForm());

            dialogStage.setScene(scene);
            dialogStage.setResizable(true);

            // 设置合适的最小尺寸
            dialogStage.setMinWidth(600);
            dialogStage.setMinHeight(500);

            dialogStage.showAndWait();

        } catch (Exception e) {
            logger.error("打开元数据查看器失败", e);
            showAlert("错误", "无法查看元数据: " + e.getMessage());
        }
    }

    @FXML
    private void openGlobalSettings() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/GlobalSettingsView.fxml"));
            Parent root = loader.load();

            GlobalSettingsController controller = loader.getController();

            Stage dialogStage = new Stage();
            dialogStage.setTitle("全局设置");
            dialogStage.initModality(Modality.WINDOW_MODAL);
            dialogStage.initOwner(primaryStage);

            Scene scene = new Scene(root);
            scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/css/global-settings.css")).toExternalForm());

            dialogStage.setScene(scene);
            dialogStage.setResizable(true);

            // 设置控制器引用
            controller.setDialogStage(dialogStage);

            dialogStage.showAndWait();

            // 设置更改后可能需要更新界面
            applyGlobalSettings();

            if(GlobalSettings.cloudSyncSettings.isAutoSync() && GlobalSettings.DEVICE_GROUP_ID.equals("device.group_id")) {
                ApiResponse<DeviceRegistrationRequest> deviceRegistered = deviceService.isDeviceRegistered();
                if(deviceRegistered.getCode() == 401) {
                    DeviceRegistrationRequest deviceRegistrationRequest = deviceService.registerDevice(null).getData();

                    GlobalSettings.DEVICE_FINGERPRINT = deviceRegistrationRequest.getDeviceInfo().getDeviceFingerprint();
                    GlobalSettings.DEVICE_GROUP_ID = deviceRegistrationRequest.getGroupId();
                }else {
                    GlobalSettings.DEVICE_FINGERPRINT = deviceService.getDeviceFingerprint();
                    GlobalSettings.DEVICE_GROUP_ID = deviceRegistered.getData().getGroupId();
                }
            }

        } catch (Exception e) {
            logger.error("打开全局设置失败", e);
            showAlert("无法打开设置", e.getMessage());
        }
    }

    /**
     * 应用全局设置到界面
     */
    private void applyGlobalSettings() {
        // 应用阅读界面设置
        applyReaderSettings();

        // 应用主界面设置
        applyMainUISettings();

        // 应用主题设置
        applyThemeSettings();

        logger.info("全局设置已应用到界面");
    }

    /**
     * 应用阅读界面设置
     */
    private void applyReaderSettings() {
        GlobalSettings.ReaderSettings settings = GlobalSettings.readerSettings;

        // 这里可以更新阅读器的字体、主题等设置
        logger.debug("应用阅读设置: 字体大小={}, 主题={}", settings.getFontSize(), settings.getTheme());
    }

    /**
     * 应用主界面设置
     */
    private void applyMainUISettings() {
        GlobalSettings.MainUISettings settings = GlobalSettings.mainUISettings;

        // 更新主界面布局和显示
        if (settings.isDarkMode()) {
            applyDarkTheme();
        } else {
            applyLightTheme();
        }

        // 更新排序和显示
        loadBooks(); // 重新加载书籍以应用新设置

        logger.debug("应用主界面设置: 布局={}, 暗黑模式={}", settings.getLayout(), settings.isDarkMode());
    }

    /**
     * 应用主题设置
     */
    private void applyThemeSettings() {
        GlobalSettings.ReaderSettings readerSettings = GlobalSettings.readerSettings;
        GlobalSettings.MainUISettings mainUISettings = GlobalSettings.mainUISettings;

        String theme = readerSettings.getTheme();
        if ("auto".equals(theme)) {
            // 根据系统设置自动选择主题
            theme = isSystemDarkMode() ? "dark" : "light";
        }

        if ("dark".equals(theme) || mainUISettings.isDarkMode()) {
            applyDarkTheme();
        } else {
            applyLightTheme();
        }
    }

    /**
     * 应用明亮主题
     */
    private void applyLightTheme() {
        // 实现明亮主题应用逻辑
        primaryStage.getScene().getStylesheets().clear();
        primaryStage.getScene().getStylesheets().add(
                Objects.requireNonNull(getClass().getResource("/css/modern-main.css")).toExternalForm()
        );
    }

    /**
     * 应用暗黑主题
     */
    private void applyDarkTheme() {
        // 实现暗黑主题应用逻辑
        primaryStage.getScene().getStylesheets().clear();
        primaryStage.getScene().getStylesheets().add(
                Objects.requireNonNull(getClass().getResource("/css/dark-main.css")).toExternalForm()
        );
    }

    /**
     * 检查系统是否为暗黑模式
     */
    private boolean isSystemDarkMode() {
        // 简化实现 - 实际应用中需要检测系统主题
        return false;
    }

    /**
     * 应用排序
     */
    private void applySorting(List<Collection> collections) {
        String sortBy = sortComboBox.getValue();
        if (sortBy == null) return;

        switch (sortBy) {
            case "按标题":
                collections.sort((a, b) -> a.getTitle().compareToIgnoreCase(b.getTitle()));
                break;
            case "按作者":
                collections.sort((a, b) -> {
                    String authorA = a.getAuthor() != null ? a.getAuthor() : "未知作者";
                    String authorB = b.getAuthor() != null ? b.getAuthor() : "未知作者";
                    return authorA.compareToIgnoreCase(authorB);
                });
                break;
            case "按添加时间":
                collections.sort((a, b) -> {
                    LocalDateTime dateA = a.getAddedDate() != null ? a.getAddedDate() : LocalDateTime.MIN;
                    LocalDateTime dateB = b.getAddedDate() != null ? b.getAddedDate() : LocalDateTime.MIN;
                    return dateB.compareTo(dateA); // 最新的在前
                });
                break;
            case "按最后阅读":
                collections.sort((a, b) -> {
                    LocalDateTime dateA = a.getLastReadDate() != null ? a.getLastReadDate() : LocalDateTime.MIN;
                    LocalDateTime dateB = b.getLastReadDate() != null ? b.getLastReadDate() : LocalDateTime.MIN;
                    return dateB.compareTo(dateA);
                });
                break;
            case "按文件大小":
                collections.sort((a, b) -> Long.compare(b.getFileSize(), a.getFileSize()));
                break;
        }
    }

    /**
     * 打开阅读器界面
     */
    public void showReaderView(Collection collection) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/ReaderView.fxml"));
            Parent readerRoot = loader.load();

            Scene readerScene = new Scene(readerRoot, 1200, 800);

            if(collection.getFirstReadDate() == null) {
                collection.setFirstReadDate(LocalDateTime.now());
                bookDao.updateBook(collection);
            }

            ReaderController readerController = loader.getController();
            readerController.loadBook(collection);

            readerScene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/css/modern-reader.css")).toExternalForm());

            primaryStage.setScene(readerScene);
            primaryStage.setTitle("阅读中: " + collection.getTitle());

            logger.info("打开阅读器: {}", collection.getTitle());

        } catch (Exception e) {
            logger.error("打开阅读器失败", e);
            showAlert("错误", "无法打开阅读器: " + e.getMessage());
        }
    }

    @FXML
    private void importBook() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("选择书籍文件");
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("所有支持格式", "*.pdf", "*.txt", "*.epub", "*.jpg", "*.jpeg", "*.png", "*.gif"),
                new FileChooser.ExtensionFilter("PDF文件", "*.pdf"),
                new FileChooser.ExtensionFilter("文本文件", "*.txt"),
                new FileChooser.ExtensionFilter("EPUB文件", "*.epub"),
                new FileChooser.ExtensionFilter("图片文件", "*.jpg", "*.jpeg", "*.png", "*.gif")
        );

        List<File> selectedFiles = fileChooser.showOpenMultipleDialog(primaryStage);
        if (selectedFiles != null && !selectedFiles.isEmpty()) {
            showImportProgress(selectedFiles.size());

            new Thread(() -> {
                int successCount = 0;
                for (int i = 0; i < selectedFiles.size(); i++) {
                    File file = selectedFiles.get(i);
                    boolean success = importSingleBook(file);
                    if (success) successCount++;

                    final int current = i + 1;
                    final int successful = successCount;

                    // 更新UI（必须在JavaFX线程中执行）
                    javafx.application.Platform.runLater(() -> {
                        updateImportProgress(current, selectedFiles.size(), successful);
                    });
                }

                try {
                    if (GlobalSettings.backupSettings.isBackupToCloud()) {
                        DeviceService deviceService = new DeviceService();
                        DeviceInfo deviceInfo = deviceService.getDeviceInfo();

                        CloudSyncService cloudSyncService = new CloudSyncService();

                        ApiResponse<Long> backupId = cloudSyncService.createBackup(AppBackupRequest.builder()
                                .backupName("SHISAN")
                                .backupType(BackupType.AUTO)
                                .deviceFingerprint(GlobalSettings.DEVICE_FINGERPRINT)
                                .deviceName(deviceInfo.getDeviceName())
                                .deviceGroupId(GlobalSettings.DEVICE_GROUP_ID)
                                .expirationDays(GlobalSettings.EXPIRATION_DAYS)
                                .build());

                        logger.info("{},备份ID：{}", backupId.getMessage(), backupId.getData());
                        if (backupId.getCode() == 200)
                            cloudSyncService.uploadFiles(backupId.getData(), GlobalSettings.DEVICE_FINGERPRINT, selectedFiles);
                    }
                }catch (ApiException e) {
                    logger.error("网络请求失败：{},但是继续执行", e.getMessage());
                }finally {
                    // 导入完成
                    int finalSuccessCount = successCount;
                    javafx.application.Platform.runLater(() -> {
                        finishImport(finalSuccessCount, selectedFiles.size());
                        loadBooks(); // 刷新列表
                    });
                }
            }).start();
        }
    }

    /**
     * 显示导入进度
     */
    private void showImportProgress(int totalFiles) {
        importProgressBar.setVisible(true);
        importProgressLabel.setVisible(true);
        importProgressBar.setProgress(0);
        importProgressLabel.setText("准备导入 " + totalFiles + " 个文件...");
    }

    /**
     * 更新导入进度
     */
    private void updateImportProgress(int current, int total, int successCount) {
        double progress = (double) current / total;
        importProgressBar.setProgress(progress);
        importProgressLabel.setText(String.format("导入中... %d/%d (成功: %d)", current, total, successCount));
    }

    /**
     * 完成导入
     */
    private void finishImport(int successCount, int totalFiles) {
        importProgressBar.setProgress(1.0);
        importProgressLabel.setText(String.format("导入完成: %d/%d 个文件", successCount, totalFiles));

        // 3秒后隐藏进度条
        new Thread(() -> {
            try {
                Thread.sleep(3000);
                javafx.application.Platform.runLater(() -> {
                    importProgressBar.setVisible(false);
                    importProgressLabel.setVisible(false);
                });
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }).start();

        if (successCount == totalFiles) {
            updateStatus("成功导入 " + successCount + " 本书籍");
        } else {
            updateStatus("导入完成: " + successCount + " 成功, " + (totalFiles - successCount) + " 失败");
        }
    }


    private boolean importSingleBook(File file) {
        try {
            Collection collection = new Collection();
            BookReader reader = ReaderFactory.createReader(file);

            // 使用阶段四增强的元数据提取
            reader.getBookInfo(file, collection);
            collection.setCurrentPage(0);
            collection.setAddedDate(LocalDateTime.now());

            if (bookDao.addBook(collection)) {
                logger.info("成功导入书籍: {} (作者: {}, 出版: {})",
                        collection.getTitle(), collection.getAuthor(), collection.getPublisher());
                return true;
            } else {
                logger.warn("导入书籍失败: {}", file.getName());
                return false;
            }


        } catch (Exception e) {
            logger.error("导入书籍时出错: {}", file.getName(), e);
            return false;
        }
    }

    @FXML
    private void searchBooks() {
        String keyword = searchField.getText().trim();
        if (!keyword.isEmpty()) {
            // 实现搜索逻辑
            List<Collection> searchResults = bookDao.searchBooks(keyword);
            displayBooks(searchResults);
            updateStatus("搜索: " + keyword + " (找到 " + searchResults.size() + " 个结果)");
        } else {
            loadBooks();
        }
    }

    private String getFileExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        if (lastDot > 0) {
            return filename.substring(lastDot + 1).toLowerCase();
        }
        return "unknown";
    }

    /**
     * 实用工具方法
     */
    private String truncateText(String text, int maxLength) {
        if (text == null) return "";
        return text.length() > maxLength ? text.substring(0, maxLength - 3) + "..." : text;
    }

    private String formatRelativeTime(LocalDateTime dateTime) {
        long hours = java.time.Duration.between(dateTime, LocalDateTime.now()).toHours();
        if (hours < 1) return "刚刚";
        if (hours < 24) return hours + "小时前";
        if (hours < 168) return (hours / 24) + "天前";
        return dateTime.format(DateTimeFormatter.ofPattern("MM-dd"));
    }

    private void updateStatus(String message) {
        statusLabel.setText(message);
    }

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText("操作失败");
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * 显示统计对话框（阶段四新增）
     */
    @FXML
    private void showStatisticsDialog() {
        try {
            List<Collection> allBooks = bookDao.getAllBooks();

            long totalBooks = allBooks.size();
            long favoriteBooks = allBooks.stream().filter(b -> Boolean.TRUE.equals(b.getIsFavorite())).count();
            long readBooks = allBooks.stream().filter(b -> b.getReadingProgress() > 0).count();
            long completedBooks = allBooks.stream().filter(b -> b.getReadingProgress() >= 0.99).count();

            long totalReadingTime = allBooks.stream().mapToLong(Collection::getTotalReadingTime).sum();
            long totalPagesRead = allBooks.stream().mapToInt(b -> b.getCurrentPage() + 1).sum();

            String statsMessage = String.format(
                    """
                            📊 阅读统计
                            
                            📚 总书籍数: %d
                            ⭐ 收藏书籍: %d
                            📖 已阅读: %d
                            ✅ 已完成: %d
                            ⏱️ 总阅读时间: %d分钟
                            📄 总阅读页数: %d页""",
                    totalBooks, favoriteBooks, readBooks, completedBooks, totalReadingTime, totalPagesRead
            );

            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("阅读统计");
            alert.setHeaderText("您的阅读概况");
            alert.setContentText(statsMessage);
            alert.showAndWait();

        } catch (Exception e) {
            logger.error("显示统计信息失败", e);
            showAlert("错误", "无法生成统计信息");
        }
    }

    private void reorganizeGridLayout() {
        List<Node> cards = new ArrayList<>(booksGrid.getChildren());
        booksGrid.getChildren().clear();

        int numColumns = calculateOptimalColumns();

        for (int i = 0; i < cards.size(); i++) {
            int row = i / numColumns;
            int column = i % numColumns;
            booksGrid.add(cards.get(i), column, row);
        }
    }

    /**
     * 设置备份下拉列表
     */
    private void setupBackupComboBox() {
        // 初始化数据项
        ComboBoxItem comboBox = new ComboBoxItem("fa-floppy-o", "💾 数据管理");
        ComboBoxItem backupItem = new ComboBoxItem("fa-cloud", "备份数据");
        ComboBoxItem restoreItem = new ComboBoxItem("fa-cloud-download", "恢复数据");

        // 添加项到ComboBox
        backupComboBox.getItems().addAll(backupItem, restoreItem);

        initializeComboBox();

        backupComboBox.setValue(comboBox);

        // 设置事件处理
        backupComboBox.setOnAction(event -> {
            ComboBoxItem selectedItem = backupComboBox.getValue();
            if (selectedItem != null) {
                handleBackupSelection(selectedItem); // 记得修改你的handleBackupSelection方法以接受ComboBoxItem参数
            }
        });
    }

    private void initializeComboBox() {
        // 创建一个方法来生成单元格的图形视图
        Callback<ListView<ComboBoxItem>, ListCell<ComboBoxItem>> cellFactory =
                (ListView<ComboBoxItem> param) -> new ListCell<ComboBoxItem>() {

                    private final HBox content = new HBox(5); // 使用布局容器管理图标和文本
                    private final FontIcon icon = new FontIcon();
                    private final Label label = new Label();

                    {
                        // 初始化单元格的UI结构
                        content.setAlignment(Pos.CENTER_LEFT);
                        content.getChildren().addAll(icon, label);
                        icon.setIconSize(14);
                        icon.setIconColor(javafx.scene.paint.Color.valueOf("#3b82f6"));
                    }

                    @Override
                    protected void updateItem(ComboBoxItem item, boolean empty) {
                        super.updateItem(item, empty);
                        // 关键：彻底重置单元格状态
                        setText(null);
                        setGraphic(null);

                        if (empty || item == null) {
                            // 单元格为空，不显示任何内容
                        } else {
                            // 根据数据模型设置图标和文本
                            icon.setIconLiteral(item.getIconCode());
                            label.setText(item.getDisplayText());
                            // 将包含图标和文本的容器设置为单元格的图形
                            setGraphic(content);
                        }
                    }
                };

        // 1. 为下拉列表设置单元格工厂
        backupComboBox.setCellFactory(cellFactory);

        // 2. 关键优化：为按钮区域设置单元格，统一提示文本与选项的显示风格
        backupComboBox.setButtonCell(new ListCell<>() {
            private final HBox content = new HBox(5); // 用于显示选中项（图标+文字）
            private final FontIcon icon = new FontIcon();

            // 为提示状态专门创建一个图形容器
            private final HBox promptContent = new HBox(5);
            private final FontIcon promptIcon = new FontIcon();
            private final Label promptLabel = new Label();

            {
                // 初始化选中项的显示样式
                content.setAlignment(Pos.CENTER_LEFT);
                icon.setIconSize(14);
                icon.setIconColor(javafx.scene.paint.Color.valueOf("#3b82f6"));

                // 初始化提示状态的显示样式（可以设置不同的样式，如灰色）
                promptContent.setAlignment(Pos.CENTER_LEFT);
                promptContent.getChildren().addAll(promptIcon, promptLabel);
                promptIcon.setIconSize(14);
                promptIcon.setIconColor(javafx.scene.paint.Color.GRAY); // 提示文本使用灰色
                promptLabel.setTextFill(javafx.scene.paint.Color.GRAY);
                promptLabel.setText("数据管理"); // 直接设置提示文本
                promptIcon.setIconLiteral("fa-floppy-o"); // 直接设置提示图标
            }

            @Override
            protected void updateItem(ComboBoxItem item, boolean empty) {
                super.updateItem(item, empty);
                // 关键：彻底重置单元格状态
                setText(null);
                setGraphic(null);

                if (empty || item == null) {
                    // 有选中项时，正常显示该项
                    setText("💾 数据管理");
                } else {
                    setText("💾 数据管理");
                }
            }
        });
    }

    /**
     * 处理备份选项选择
     */
    private void handleBackupSelection(ComboBoxItem selectedItem) {
        String selectedValue = selectedItem.getDisplayText();
        if (selectedValue == null) return;

        switch (selectedValue) {
            case "备份数据":
                performBackup();
                break;
            case "恢复数据":
                performRestore();
                break;
        }

        // 重置选择，以便再次选择同一项
        backupComboBox.getSelectionModel().clearSelection();
    }

    /**
     * 执行数据备份
     */
    private void performBackup() {
        logger.info("开始执行数据备份");

        try {
            // 调用备份服务
            DeviceInfo deviceInfo = deviceService.getDeviceInfo();

            CloudSyncService backupService = new CloudSyncService();
            ApiResponse<Long> backupId = backupService.createBackup(AppBackupRequest.builder()
                    .backupName(deviceInfo.getBrowserInfo())
                    .deviceFingerprint(GlobalSettings.DEVICE_FINGERPRINT)
                    .deviceName(deviceInfo.getDeviceName())
                    .deviceGroupId(GlobalSettings.DEVICE_GROUP_ID)
                    .build());

            if (backupId.getCode() == 200) {
                List<File> files = new ArrayList<>();
                bookDao.getAllBooks().forEach(book -> {
                    files.add(new File(book.getFilePath()));
                });

                backupService.uploadFiles(backupId.getData() == 0L ? 0L : backupId.getData(), deviceInfo.getDeviceFingerprint(), files);

                showSuccessMessage("备份成功", "数据已成功备份到云端");
                logger.info("数据备份完成");
            } else {
                showErrorMessage("备份失败", "请检查网络连接后重试");
            }
        } catch (Exception e) {
            logger.error("备份过程出错", e);
            showErrorMessage("备份错误", "备份过程中发生错误: " + e.getMessage());
        }
    }

    /**
     * 执行数据恢复
     */
    private void performRestore() {
        logger.info("开始执行数据恢复");

        // 显示恢复对话框
        showRestoreDialog();
    }

    /**
     * 显示恢复对话框
     */
    private void showRestoreDialog() {
        executeRestore();
    }

    /**
     * 执行具体的恢复操作
     */
    private void executeRestore() {
        try {
            CloudSyncService restoreService = new CloudSyncService();
            boolean success = restoreService.restoreBackup(GlobalSettings.APP_VERSION);

            if (success) {
                showSuccessMessage("恢复成功", "数据已从 " + GlobalSettings.APP_VERSION + " 恢复");
                logger.info("数据恢复完成: {}", GlobalSettings.APP_VERSION);

                File file = new File(GlobalSettings.backupSettings.getBackupLocation());

                if(file.exists() && file.isDirectory()){
                    File[] files = file.listFiles();
                    BookDao bookDao = new BookDaoImpl();
                    if(files != null){
                        for (File fileItem : files) {
                            Collection collection = new Collection();
                            BookReader reader = ReaderFactory.createReader(fileItem);
                            reader.getBookInfo(fileItem, collection);
                            bookDao.addBook(collection);
                        }
                    }
                }

                // 刷新界面数据
                refreshDataAfterRestore();
            } else {
                showErrorMessage("恢复失败", "恢复过程中出现错误");
            }

        } catch (Exception e) {
            logger.error("恢复过程出错", e);
            showErrorMessage("恢复错误", "恢复过程中发生错误: " + e.getMessage());
        }
    }

    /**
     * 恢复后刷新数据
     */
    private void refreshDataAfterRestore() {
        // 重新加载书籍列表
        loadBooks();

        // 更新状态显示
        updateStatus("数据已恢复，界面已刷新");
    }

    /**
     * 显示成功消息
     */
    private void showSuccessMessage(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * 显示错误消息
     */
    private void showErrorMessage(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
