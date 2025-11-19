package com.example.workshoplibrary.controller;

import com.example.workshoplibrary.model.Collection;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.GridPane;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URL;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;

/**
 * 元数据查看控制器 - 显示书籍的完整元数据信息
 */
public class MetadataViewController implements Initializable {
    private static final Logger logger = LoggerFactory.getLogger(MetadataViewController.class);
    public TextArea DescriptionArea;

    // 基本信息区域
    @FXML private ImageView coverImageView;
    @FXML private Label titleLabel;
    @FXML private Label authorLabel;
    @FXML private Label publisherLabel;
    @FXML private Label isbnLabel;
    @FXML private Label publishDateLabel;
    @FXML private Label genreLabel;
    @FXML private Label languageLabel;
//    @FXML private Label descriptionArea;

    // 文件信息区域
    @FXML private Label fileFormatLabel;
    @FXML private Label fileSizeLabel;
    @FXML private Label filePathLabel;
    @FXML private Label compressionLabel;
    @FXML private Label encryptionLabel;
    @FXML private Label characterSetLabel;

    // 阅读统计区域
    @FXML private Label totalPagesLabel;
    @FXML private Label currentPageLabel;
    @FXML private Label progressLabel;
    @FXML private Label readCountLabel;
    @FXML private Label readingTimeLabel;
    @FXML private Label firstReadLabel;
    @FXML private Label lastReadLabel;

    // 扩展信息区域
    @FXML private GridPane extendedMetadataGrid;
    @FXML private TextArea keywordsArea;
    @FXML private Label sourceLabel;
    @FXML private Label rightsLabel;
    @FXML private Label identifierLabel;

    private Collection currentCollection;
    private final DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy年MM月dd日 HH:mm");

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        logger.info("元数据查看控制器初始化完成");
    }

    /**
     * 加载并显示集合的元数据
     */
    public void loadCollectionMetadata(Collection collection) {
        this.currentCollection = collection;
        updateAllMetadataSections();
        logger.info("加载元数据: {}", collection.getTitle());
    }

    /**
     * 更新所有元数据区域
     */
    private void updateAllMetadataSections() {
        updateBasicInfoSection();
        updateFileInfoSection();
        updateReadingStatsSection();
        updateExtendedInfoSection();
    }

    /**
     * 更新基本信息区域
     */
    private void updateBasicInfoSection() {
        // 封面图片
        if (currentCollection.getCoverImage() != null) {
            Image coverImage = new Image(new java.io.ByteArrayInputStream(
                    currentCollection.getCoverImage()));
            coverImageView.setImage(coverImage);
            coverImageView.setPreserveRatio(true);
            coverImageView.setFitWidth(120);
            coverImageView.setFitHeight(160);
        } else {
            // 设置默认封面
            coverImageView.setImage(getDefaultCoverImage());
        }

        // 文本信息
        titleLabel.setText(getSafeString(currentCollection.getTitle(), "未知标题"));
        authorLabel.setText(getSafeString(currentCollection.getAuthor(), "未知作者"));
        publisherLabel.setText(getSafeString(currentCollection.getPublisher(), "未知出版商"));
        isbnLabel.setText(getSafeString(currentCollection.getIsbn(), "无"));
        genreLabel.setText(getSafeString(currentCollection.getGenre(), "未分类"));
        languageLabel.setText(getSafeString(currentCollection.getLanguage(), "未知"));

        // 出版日期
        if (currentCollection.getPublishDate() != null) {
            publishDateLabel.setText(currentCollection.getPublishDate().format(dateFormatter));
        } else {
            publishDateLabel.setText("未知");
        }

        // 描述
        DescriptionArea.setText(getSafeString(currentCollection.getDescription(),
                "暂无书籍描述"));
    }

    /**
     * 更新文件信息区域
     */
    private void updateFileInfoSection() {
        fileFormatLabel.setText(getSafeString(currentCollection.getFileFormat(),
                currentCollection.getFileType()));
        fileSizeLabel.setText(currentCollection.getFormattedFileSize());
        filePathLabel.setText(getSafeString(currentCollection.getFilePath(), "未知"));
        compressionLabel.setText(getSafeString(currentCollection.getCompression(), "无"));
        encryptionLabel.setText(getSafeString(currentCollection.getEncryption(), "无"));
        characterSetLabel.setText(getSafeString(currentCollection.getCharacterSet(), "未知"));
    }

    /**
     * 更新阅读统计区域
     */
    private void updateReadingStatsSection() {
        totalPagesLabel.setText(String.valueOf(currentCollection.getTotalPages()));
        currentPageLabel.setText(String.valueOf(currentCollection.getCurrentPage() + 1));
        progressLabel.setText(currentCollection.getProgressDescription());
        readCountLabel.setText(String.valueOf(currentCollection.getReadCount()));
        readingTimeLabel.setText(currentCollection.getFormattedReadingTime());

        // 阅读日期
        if (currentCollection.getFirstReadDate() != null) {
            firstReadLabel.setText(currentCollection.getFirstReadDate().format(dateFormatter));
        } else {
            firstReadLabel.setText("从未阅读");
        }

        if (currentCollection.getLastReadDate() != null) {
            lastReadLabel.setText(currentCollection.getLastReadDate().format(dateFormatter));
        } else {
            lastReadLabel.setText("从未阅读");
        }
    }

    /**
     * 更新扩展信息区域
     */
    private void updateExtendedInfoSection() {
        // 关键词
        keywordsArea.setText(getSafeString(currentCollection.getKeywords(), "无"));

        // 其他扩展信息
        sourceLabel.setText(getSafeString(currentCollection.getSource(), "未知"));
        rightsLabel.setText(getSafeString(currentCollection.getRights(), "未知"));
        identifierLabel.setText(getSafeString(currentCollection.getIdentifier(), "无"));

        // 动态生成扩展元数据网格
        updateExtendedMetadataGrid();
    }

    /**
     * 动态创建扩展元数据网格
     */
    private void updateExtendedMetadataGrid() {
        extendedMetadataGrid.getChildren().clear();

        if (currentCollection.getExtendedMetadata() != null &&
                !currentCollection.getExtendedMetadata().isEmpty()) {

            int row = 0;
            for (Map.Entry<String, String> entry : currentCollection.getExtendedMetadata().entrySet()) {
                // 添加键标签
                Label keyLabel = new Label(entry.getKey() + ":");
                keyLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #666;");
                extendedMetadataGrid.add(keyLabel, 0, row);

                // 添加值标签
                Label valueLabel = new Label(getSafeString(entry.getValue(), "无"));
                valueLabel.setWrapText(true);
                extendedMetadataGrid.add(valueLabel, 1, row);

                row++;
            }
        } else {
            Label noDataLabel = new Label("无扩展元数据");
            noDataLabel.setStyle("-fx-text-fill: #999; -fx-font-style: italic;");
            extendedMetadataGrid.add(noDataLabel, 0, 0, 2, 1);
        }
    }

    /**
     * 安全获取字符串，处理null值
     */
    private String getSafeString(String value, String defaultValue) {
        return value != null && !value.trim().isEmpty() ? value.trim() : defaultValue;
    }

    /**
     * 获取默认封面图片
     */
    private Image getDefaultCoverImage() {
        try {
            return new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/default-cover.png")));
        } catch (Exception e) {
            logger.warn("无法加载默认封面图片", e);
            return null;
        }
    }

    /**
     * 关闭对话框
     */
    @FXML
    private void closeDialog() {
        // 获取当前舞台并关闭
        coverImageView.getScene().getWindow().hide();
    }

    /**
     * 复制元数据到剪贴板
     */
    @FXML
    private void copyMetadata() {
        StringBuilder metadataText = new StringBuilder();
        metadataText.append("=== 书籍元数据 ===\n\n");

        // 基本信息
        metadataText.append("标题: ").append(titleLabel.getText()).append("\n");
        metadataText.append("作者: ").append(authorLabel.getText()).append("\n");
        metadataText.append("出版商: ").append(publisherLabel.getText()).append("\n");
        metadataText.append("ISBN: ").append(isbnLabel.getText()).append("\n");
        metadataText.append("出版日期: ").append(publishDateLabel.getText()).append("\n\n");

        // 文件信息
        metadataText.append("文件格式: ").append(fileFormatLabel.getText()).append("\n");
        metadataText.append("文件大小: ").append(fileSizeLabel.getText()).append("\n");
        metadataText.append("字符编码: ").append(characterSetLabel.getText()).append("\n\n");

        // 复制到系统剪贴板
        ClipboardContent content = new ClipboardContent();
        content.putString(metadataText.toString());
        Clipboard.getSystemClipboard().setContent(content);

        // 显示成功消息
        showInfo("提示", "元数据已复制到剪贴板");
    }

    private void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}