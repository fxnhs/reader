package com.example.workshoplibrary.component;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import lombok.Data;

public class EmptyStateComponent {
    public static VBox createEmptyState(EmptyStateType type, Runnable primaryAction) {
        VBox emptyState = new VBox(20);
        emptyState.setAlignment(Pos.CENTER);
        emptyState.setPadding(new Insets(60, 40, 60, 40));
        emptyState.getStyleClass().add("enhanced-empty-state");

        EmptyStateConfig config = getConfigForType(type);

        // 图标
        Label iconLabel = new Label(config.getIcon());
        iconLabel.getStyleClass().add("empty-state-icon");

        // 标题
        Label titleLabel = new Label(config.getTitle());
        titleLabel.getStyleClass().add("empty-state-title");

        // 描述
        Label descLabel = new Label(config.getDescription());
        descLabel.getStyleClass().add("empty-state-description");

        // 操作按钮
        HBox actionBox = new HBox(12);
        actionBox.setAlignment(Pos.CENTER);
        actionBox.getStyleClass().add("empty-state-actions");

        Button primaryBtn = new Button(config.getPrimaryActionText());
        primaryBtn.getStyleClass().addAll("compact-button", "primary");
        primaryBtn.setOnAction(e -> primaryAction.run());

        if (config.getSecondaryActionText() != null) {
            Button secondaryBtn = new Button(config.getSecondaryActionText());
            secondaryBtn.getStyleClass().add("compact-button");
            secondaryBtn.setOnAction(e -> config.getSecondaryAction().run());
            actionBox.getChildren().addAll(primaryBtn, secondaryBtn);
        } else {
            actionBox.getChildren().add(primaryBtn);
        }

        emptyState.getChildren().addAll(iconLabel, titleLabel, descLabel, actionBox);
        return emptyState;
    }

    private static EmptyStateConfig getConfigForType(EmptyStateType type) {
        return null;
    }

    private static void clearSearch() {
    }

    private static void showDemoGuide() {
    }
}

enum EmptyStateType {
    NO_BOOKS, NO_RESULTS, FILTERED_OUT
}

@Data
class EmptyStateConfig {
    private final String icon;
    private final String title;
    private final String description;
    private final String primaryActionText;
    private final String secondaryActionText;
    private final Runnable secondaryAction;

    // 构造函数和getter方法
}
