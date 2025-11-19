package com.example.workshoplibrary.component;

import com.example.workshoplibrary.model.Collection;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import lombok.Setter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;

/**
 * 现代化书籍卡片组件
 */
@Setter
public class ModernBookCard extends VBox {
    private static final Logger logger = LoggerFactory.getLogger(ModernBookCard.class);

    private final Collection collection;
    private Runnable onReadAction;
    private Runnable onInfoAction;
    private Runnable onFavoriteAction;

    public ModernBookCard(Collection collection) {
        this.collection = collection;
        initializeCard();
    }

    private void initializeCard() {
        // 基础样式
        getStyleClass().add("book-card");
        setSpacing(12);
        setAlignment(Pos.TOP_CENTER);
        setPrefWidth(180);
        setMaxWidth(180);

        // 创建卡片内容
        createCardContent();
    }

    public void createCardContent() {
        // 封面区域
        StackPane coverContainer = createCoverSection();

        // 信息区域
        VBox infoSection = createInfoSection();

        // 进度区域
        VBox progressSection = createProgressSection();

        // 操作按钮区域
        HBox actionSection = createActionSection();

        getChildren().addAll(coverContainer, infoSection, progressSection, actionSection);
    }

    private StackPane createCoverSection() {
        StackPane coverContainer = new StackPane();
        coverContainer.setPrefSize(120, 160);
        coverContainer.setMaxSize(120, 160);

        // 封面图片或占位符
        if (collection.getCoverImage() != null && collection.getCoverImage().length > 0) {
            try {
                Image coverImage = new Image(new ByteArrayInputStream(collection.getCoverImage()));
                ImageView imageView = new ImageView(coverImage);
                imageView.setFitWidth(120);
                imageView.setFitHeight(160);
                imageView.setPreserveRatio(false);
                imageView.getStyleClass().add("book-cover");
                coverContainer.getChildren().add(imageView);
            } catch (Exception e) {
                createCoverPlaceholder(coverContainer);
            }
        } else {
            createCoverPlaceholder(coverContainer);
        }

        // 状态角标
        Label statusBadge = createStatusBadge();
        if (statusBadge != null) {
            StackPane.setAlignment(statusBadge, Pos.TOP_RIGHT);
            StackPane.setMargin(statusBadge, new javafx.geometry.Insets(8));
            coverContainer.getChildren().add(statusBadge);
        }

        return coverContainer;
    }

    private void createCoverPlaceholder(StackPane container) {
        VBox placeholder = new VBox();
        placeholder.getStyleClass().add("book-cover-placeholder");
        placeholder.setPrefSize(120, 160);
        placeholder.setAlignment(Pos.CENTER);

        Label iconLabel = new Label("📚");
        iconLabel.setStyle("-fx-font-size: 32; -fx-text-fill: #9ca3af;");

        placeholder.getChildren().add(iconLabel);
        container.getChildren().add(placeholder);
    }

    private Label createStatusBadge() {
        if (Boolean.TRUE.equals(collection.getIsFavorite())) {
            Label badge = new Label("⭐ 收藏");
            badge.getStyleClass().add("status-badge");
            badge.getStyleClass().add("favorite");
            return badge;
        } else if (collection.getReadingProgress() >= 0.9) {
            Label badge = new Label("✅ 已读");
            badge.getStyleClass().add("status-badge");
            badge.getStyleClass().add("read");
            return badge;
        } else if (collection.getReadingProgress() > 0) {
            Label badge = new Label("📖 阅读中");
            badge.getStyleClass().add("status-badge");
            return badge;
        }
        return null;
    }

    private VBox createInfoSection() {
        VBox infoSection = new VBox(4);
        infoSection.setAlignment(Pos.CENTER_LEFT);
        infoSection.setPrefWidth(160);

        // 书名
        Label titleLabel = new Label(truncateText(collection.getTitle(), 20));
        titleLabel.getStyleClass().add("book-title");
        titleLabel.setWrapText(true);
        titleLabel.setMaxWidth(160);

        // 作者
        String author = collection.getAuthor() != null ? collection.getAuthor() : "未知作者";
        Label authorLabel = new Label(truncateText(author, 25));
        authorLabel.getStyleClass().add("book-author");

        // 元数据
        String metaInfo = getMetaInfo();
        if (metaInfo != null) {
            Label metaLabel = new Label(metaInfo);
            metaLabel.getStyleClass().add("book-meta");
            infoSection.getChildren().addAll(titleLabel, authorLabel, metaLabel);
        } else {
            infoSection.getChildren().addAll(titleLabel, authorLabel);
        }

        return infoSection;
    }

    private String getMetaInfo() {
        StringBuilder meta = new StringBuilder();

        if (collection.getPublisher() != null && !collection.getPublisher().isEmpty()) {
            meta.append(truncateText(collection.getPublisher(), 15));
        }

        if (collection.getPublishDate() != null) {
            if (!meta.isEmpty()) meta.append(" · ");
            meta.append(collection.getPublishDate().getYear());
        }

        return !meta.isEmpty() ? meta.toString() : null;
    }

    private VBox createProgressSection() {
        VBox progressSection = new VBox(6);
        progressSection.setAlignment(Pos.CENTER_LEFT);
        progressSection.setPrefWidth(160);

        if (collection.getReadingProgress() > 0) {
            int progressPercent = (int) (collection.getReadingProgress() * 100);
            Label progressLabel = new Label(progressPercent + "%");
            progressLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");

            ProgressBar progressBar = new ProgressBar(collection.getReadingProgress());
            progressBar.setPrefWidth(160);
            progressBar.setPrefHeight(4);

            progressSection.getChildren().addAll(progressLabel, progressBar);
        } else {
            Label unreadLabel = new Label("尚未阅读");
            unreadLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #9ca3af; -fx-font-style: italic;");
            progressSection.getChildren().add(unreadLabel);
        }

        return progressSection;
    }

    private HBox createActionSection() {
        HBox actionSection = new HBox(6);
        actionSection.setAlignment(Pos.CENTER);

        // 阅读按钮
        Button readButton = new Button("阅读");
        readButton.getStyleClass().addAll("action-button", "primary");
        readButton.setOnAction(e -> {
            if (onReadAction != null) onReadAction.run();
        });

        // 信息按钮
        Button infoButton = new Button("⋯");
        infoButton.getStyleClass().addAll("action-button", "icon");
        infoButton.setTooltip(new javafx.scene.control.Tooltip("查看详情"));
        infoButton.setOnAction(e -> {
            if (onInfoAction != null) onInfoAction.run();
        });

        // 收藏按钮
        String favoriteIcon = Boolean.TRUE.equals(collection.getIsFavorite()) ? "★" : "☆";
        Button favoriteButton = new Button(favoriteIcon);
        favoriteButton.getStyleClass().addAll("action-button", "icon");
        favoriteButton.setTooltip(new javafx.scene.control.Tooltip(
                Boolean.TRUE.equals(collection.getIsFavorite()) ? "取消收藏" : "加入收藏"
        ));
        favoriteButton.setOnAction(e -> {
            if (onFavoriteAction != null) onFavoriteAction.run();
        });

        actionSection.getChildren().addAll(readButton, infoButton, favoriteButton);
        return actionSection;
    }

    private String truncateText(String text, int maxLength) {
        if (text == null) return "";
        return text.length() > maxLength ? text.substring(0, maxLength - 3) + "..." : text;
    }
}
