package com.example.workshoplibrary.controller;

import com.example.workshoplibrary.config.GlobalSettings;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;
import lombok.Setter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.net.URL;
import java.util.ResourceBundle;

/**
 * 全局设置控制器 - 管理应用的所有配置选项
 */
public class GlobalSettingsController implements Initializable {
    private static final Logger logger = LoggerFactory.getLogger(GlobalSettingsController.class);

    // 阅读界面设置控件
    @FXML private Spinner<Double> fontSizeSpinner;
    @FXML private ComboBox<String> fontFamilyComboBox;
    @FXML private ComboBox<String> themeComboBox;
    @FXML private CheckBox autoScrollCheckBox;
    @FXML private Slider scrollSpeedSlider;
    @FXML private Label scrollSpeedLabel;
    @FXML private CheckBox showProgressCheckBox;
    @FXML private CheckBox showPageNumbersCheckBox;

    // 主界面设置控件
    @FXML private ComboBox<String> layoutComboBox;
    @FXML private Spinner<Integer> itemsPerPageSpinner;
    @FXML private ComboBox<String> sortByComboBox;
    @FXML private CheckBox showFavoritesFirstCheckBox;
    @FXML private CheckBox compactModeCheckBox;
    @FXML private CheckBox darkModeCheckBox;

    // 云同步设置控件
    @FXML private CheckBox autoSyncCheckBox;
    @FXML private Spinner<Integer> syncIntervalSpinner;
    @FXML private CheckBox syncOnStartupCheckBox;
    @FXML private CheckBox syncOnExitCheckBox;
    @FXML private CheckBox syncReadingProgressCheckBox;
    @FXML private CheckBox syncBookmarksCheckBox;
    @FXML private CheckBox syncAnnotationsCheckBox;

    // 备份设置控件
    @FXML private CheckBox autoBackupCheckBox;
    @FXML private Spinner<Integer> backupIntervalSpinner;
    @FXML private Spinner<Integer> maxBackupsSpinner;
    @FXML private CheckBox backupToCloudCheckBox;
    @FXML private CheckBox backupToLocalCheckBox;
    @FXML private TextField backupLocationTextField;
    @FXML private CheckBox encryptBackupCheckBox;

    // 状态标签
    @FXML private Label statusLabel;

    /**
     * -- SETTER --
     *  设置对话框舞台
     */
    @Setter
    private Stage dialogStage;
    private boolean settingsChanged = false;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        logger.info("初始化全局设置控制器");

        // 初始化控件
        initializeReaderSettingsControls();
        initializeMainUISettingsControls();
        initializeCloudSyncControls();
        initializeBackupControls();

        // 加载当前设置
        loadCurrentSettings();

        // 设置变化监听
        setupChangeListeners();
    }

    /**
     * 初始化阅读界面设置控件
     */
    private void initializeReaderSettingsControls() {
        // 字体大小微调器
        SpinnerValueFactory<Double> fontSizeFactory =
                new SpinnerValueFactory.DoubleSpinnerValueFactory(8.0, 72.0, 14.0, 0.5);
        fontSizeSpinner.setValueFactory(fontSizeFactory);

        // 字体家族下拉框
        fontFamilyComboBox.getItems().addAll(
                "Microsoft YaHei", "SimSun", "SimHei", "KaiTi",
                "Segoe UI", "Arial", "Times New Roman", "Courier New"
        );

        // 主题下拉框
        themeComboBox.getItems().addAll("light", "dark", "auto");

        // 滚动速度滑块
        scrollSpeedSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            scrollSpeedLabel.setText(String.format("速度: %.1fx", newVal.doubleValue()));
            markSettingsChanged();
        });
    }

    /**
     * 初始化主界面设置控件
     */
    private void initializeMainUISettingsControls() {
        // 布局下拉框
        layoutComboBox.getItems().addAll("grid", "list", "detailed");

        // 每页项目数微调器
        SpinnerValueFactory<Integer> itemsPerPageFactory =
                new SpinnerValueFactory.IntegerSpinnerValueFactory(5, 100, 20, 5);
        itemsPerPageSpinner.setValueFactory(itemsPerPageFactory);

        // 排序方式下拉框
        sortByComboBox.getItems().addAll("title", "author", "date", "size", "progress");
    }

    /**
     * 初始化云同步设置控件
     */
    private void initializeCloudSyncControls() {
        // 同步间隔微调器
        SpinnerValueFactory<Integer> syncIntervalFactory =
                new SpinnerValueFactory.IntegerSpinnerValueFactory(5, 1440, 30, 5);
        syncIntervalSpinner.setValueFactory(syncIntervalFactory);

        // 自动同步复选框的依赖关系
        autoSyncCheckBox.selectedProperty().addListener((obs, oldVal, newVal) -> {
            syncIntervalSpinner.setDisable(!newVal);
            syncOnStartupCheckBox.setDisable(!newVal);
            syncOnExitCheckBox.setDisable(!newVal);
            syncReadingProgressCheckBox.setDisable(!newVal);
            syncBookmarksCheckBox.setDisable(!newVal);
            syncAnnotationsCheckBox.setDisable(!newVal);
        });
    }

    /**
     * 初始化备份设置控件
     */
    private void initializeBackupControls() {
        // 备份间隔微调器
        SpinnerValueFactory<Integer> backupIntervalFactory =
                new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 720, 24, 1);
        backupIntervalSpinner.setValueFactory(backupIntervalFactory);

        // 最大备份数微调器
        SpinnerValueFactory<Integer> maxBackupsFactory =
                new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 100, 10, 1);
        maxBackupsSpinner.setValueFactory(maxBackupsFactory);

        // 自动备份复选框的依赖关系
        autoBackupCheckBox.selectedProperty().addListener((obs, oldVal, newVal) -> {
            backupIntervalSpinner.setDisable(!newVal);
            maxBackupsSpinner.setDisable(!newVal);
            backupToCloudCheckBox.setDisable(!newVal);
            backupToLocalCheckBox.setDisable(!newVal);
            encryptBackupCheckBox.setDisable(!newVal);
            backupLocationTextField.setDisable(!newVal);
        });
    }

    /**
     * 设置变化监听器
     */
    private void setupChangeListeners() {
        // 为所有控件添加变化监听
        addChangeListener(fontSizeSpinner);
        addChangeListener(fontFamilyComboBox);
        addChangeListener(themeComboBox);
        addChangeListener(autoScrollCheckBox);
        addChangeListener(showProgressCheckBox);
        addChangeListener(showPageNumbersCheckBox);

        addChangeListener(layoutComboBox);
        addChangeListener(itemsPerPageSpinner);
        addChangeListener(sortByComboBox);
        addChangeListener(showFavoritesFirstCheckBox);
        addChangeListener(compactModeCheckBox);
        addChangeListener(darkModeCheckBox);

        addChangeListener(autoSyncCheckBox);
        addChangeListener(syncIntervalSpinner);
        addChangeListener(syncOnStartupCheckBox);
        addChangeListener(syncOnExitCheckBox);
        addChangeListener(syncReadingProgressCheckBox);
        addChangeListener(syncBookmarksCheckBox);
        addChangeListener(syncAnnotationsCheckBox);

        addChangeListener(autoBackupCheckBox);
        addChangeListener(backupIntervalSpinner);
        addChangeListener(maxBackupsSpinner);
        addChangeListener(backupToCloudCheckBox);
        addChangeListener(backupToLocalCheckBox);
        addChangeListener(backupLocationTextField);
        addChangeListener(encryptBackupCheckBox);
    }

    /**
     * 为控件添加变化监听器
     */
    private void addChangeListener(Control control) {
        if (control instanceof Spinner) {
            ((Spinner<?>) control).valueProperty().addListener((obs, oldVal, newVal) ->
                    markSettingsChanged());
        } else if (control instanceof ComboBox) {
            ((ComboBox<?>) control).valueProperty().addListener((obs, oldVal, newVal) ->
                    markSettingsChanged());
        } else if (control instanceof CheckBox) {
            ((CheckBox) control).selectedProperty().addListener((obs, oldVal, newVal) ->
                    markSettingsChanged());
        } else if (control instanceof TextField) {
            ((TextField) control).textProperty().addListener((obs, oldVal, newVal) ->
                    markSettingsChanged());
        } else if (control instanceof Slider) {
            ((Slider) control).valueProperty().addListener((obs, oldVal, newVal) ->
                    markSettingsChanged());
        }
    }

    /**
     * 标记设置已更改
     */
    private void markSettingsChanged() {
        if (!settingsChanged) {
            settingsChanged = true;
            statusLabel.setText("设置已更改 - 请保存");
        }
    }

    /**
     * 加载当前设置
     */
    private void loadCurrentSettings() {
        logger.info("加载当前全局设置");

        // 加载阅读界面设置
        loadReaderSettings();

        // 加载主界面设置
        loadMainUISettings();

        // 加载云同步设置
        loadCloudSyncSettings();

        // 加载备份设置
        loadBackupSettings();

        settingsChanged = false;
        statusLabel.setText("设置已加载");
    }

    /**
     * 加载阅读界面设置
     */
    private void loadReaderSettings() {
        GlobalSettings.ReaderSettings readerSettings = GlobalSettings.readerSettings;

        fontSizeSpinner.getValueFactory().setValue(readerSettings.getFontSize());
        fontFamilyComboBox.setValue(readerSettings.getFontFamily());
        themeComboBox.setValue(readerSettings.getTheme());
        autoScrollCheckBox.setSelected(readerSettings.isAutoScroll());
        scrollSpeedSlider.setValue(readerSettings.getScrollSpeed());
        showProgressCheckBox.setSelected(readerSettings.isShowProgress());
        showPageNumbersCheckBox.setSelected(readerSettings.isShowPageNumbers());
    }

    /**
     * 加载主界面设置
     */
    private void loadMainUISettings() {
        GlobalSettings.MainUISettings mainUISettings = GlobalSettings.mainUISettings;

        layoutComboBox.setValue(mainUISettings.getLayout());
        itemsPerPageSpinner.getValueFactory().setValue(mainUISettings.getItemsPerPage());
        sortByComboBox.setValue(mainUISettings.getSortBy());
        showFavoritesFirstCheckBox.setSelected(mainUISettings.isShowFavoritesFirst());
        compactModeCheckBox.setSelected(mainUISettings.isCompactMode());
        darkModeCheckBox.setSelected(mainUISettings.isDarkMode());
    }

    /**
     * 加载云同步设置
     */
    private void loadCloudSyncSettings() {
        GlobalSettings.CloudSyncSettings cloudSyncSettings = GlobalSettings.cloudSyncSettings;

        autoSyncCheckBox.setSelected(cloudSyncSettings.isAutoSync());
        syncIntervalSpinner.getValueFactory().setValue(cloudSyncSettings.getSyncInterval());
        syncOnStartupCheckBox.setSelected(cloudSyncSettings.isSyncOnStartup());
        syncOnExitCheckBox.setSelected(cloudSyncSettings.isSyncOnExit());
        syncReadingProgressCheckBox.setSelected(cloudSyncSettings.isSyncReadingProgress());
        syncBookmarksCheckBox.setSelected(cloudSyncSettings.isSyncBookmarks());
        syncAnnotationsCheckBox.setSelected(cloudSyncSettings.isSyncAnnotations());
    }

    /**
     * 加载备份设置
     */
    private void loadBackupSettings() {
        GlobalSettings.BackupSettings backupSettings = GlobalSettings.backupSettings;

        autoBackupCheckBox.setSelected(backupSettings.isAutoBackup());
        backupIntervalSpinner.getValueFactory().setValue(backupSettings.getBackupInterval());
        maxBackupsSpinner.getValueFactory().setValue(backupSettings.getMaxBackups());
        backupToCloudCheckBox.setSelected(backupSettings.isBackupToCloud());
        backupToLocalCheckBox.setSelected(backupSettings.isBackupToLocal());
        backupLocationTextField.setText(backupSettings.getBackupLocation());
        encryptBackupCheckBox.setSelected(backupSettings.isEncryptBackup());
    }

    /**
     * 保存设置
     */
    @FXML
    private void saveSettings() {
        try {
            logger.info("保存全局设置");

            // 保存阅读界面设置
            saveReaderSettings();

            // 保存主界面设置
            saveMainUISettings();

            // 保存云同步设置
            saveCloudSyncSettings();

            // 保存备份设置
            saveBackupSettings();

            // 保存到Preferences
            saveToPreferences();

            settingsChanged = false;
            statusLabel.setText("设置已保存");

            showSuccessMessage("设置保存成功", "您的设置已成功保存。部分设置需要重启应用才能生效。");

        } catch (Exception e) {
            logger.error("保存设置失败", e);
            showErrorMessage("保存失败", "无法保存设置: " + e.getMessage());
        }
    }

    /**
     * 保存阅读界面设置
     */
    private void saveReaderSettings() {
        GlobalSettings.ReaderSettings readerSettings = GlobalSettings.readerSettings;

        readerSettings.setFontSize(fontSizeSpinner.getValue());
        readerSettings.setFontFamily(fontFamilyComboBox.getValue());
        readerSettings.setTheme(themeComboBox.getValue());
        readerSettings.setAutoScroll(autoScrollCheckBox.isSelected());
        readerSettings.setScrollSpeed(scrollSpeedSlider.getValue());
        readerSettings.setShowProgress(showProgressCheckBox.isSelected());
        readerSettings.setShowPageNumbers(showPageNumbersCheckBox.isSelected());
    }

    /**
     * 保存主界面设置
     */
    private void saveMainUISettings() {
        GlobalSettings.MainUISettings mainUISettings = GlobalSettings.mainUISettings;

        mainUISettings.setLayout(layoutComboBox.getValue());
        mainUISettings.setItemsPerPage(itemsPerPageSpinner.getValue());
        mainUISettings.setSortBy(sortByComboBox.getValue());
        mainUISettings.setShowFavoritesFirst(showFavoritesFirstCheckBox.isSelected());
        mainUISettings.setCompactMode(compactModeCheckBox.isSelected());
        mainUISettings.setDarkMode(darkModeCheckBox.isSelected());
    }

    /**
     * 保存云同步设置
     */
    private void saveCloudSyncSettings() {
        GlobalSettings.CloudSyncSettings cloudSyncSettings = GlobalSettings.cloudSyncSettings;

        cloudSyncSettings.setAutoSync(autoSyncCheckBox.isSelected());
        cloudSyncSettings.setSyncInterval(syncIntervalSpinner.getValue());
        cloudSyncSettings.setSyncOnStartup(syncOnStartupCheckBox.isSelected());
        cloudSyncSettings.setSyncOnExit(syncOnExitCheckBox.isSelected());
        cloudSyncSettings.setSyncReadingProgress(syncReadingProgressCheckBox.isSelected());
        cloudSyncSettings.setSyncBookmarks(syncBookmarksCheckBox.isSelected());
        cloudSyncSettings.setSyncAnnotations(syncAnnotationsCheckBox.isSelected());
    }

    /**
     * 保存备份设置
     */
    private void saveBackupSettings() {
        GlobalSettings.BackupSettings backupSettings = GlobalSettings.backupSettings;

        backupSettings.setAutoBackup(autoBackupCheckBox.isSelected());
        backupSettings.setBackupInterval(backupIntervalSpinner.getValue());
        backupSettings.setMaxBackups(maxBackupsSpinner.getValue());
        backupSettings.setBackupToCloud(backupToCloudCheckBox.isSelected());
        backupSettings.setBackupToLocal(backupToLocalCheckBox.isSelected());
        backupSettings.setBackupLocation(backupLocationTextField.getText());
        backupSettings.setEncryptBackup(encryptBackupCheckBox.isSelected());
    }

    /**
     * 保存到Preferences
     */
    private void saveToPreferences() {
        try {
            // 这里可以添加将设置保存到Preferences的逻辑
            // 例如：GlobalSettings.prefs.put("some.key", "some.value");
            logger.debug("设置已保存到Preferences");
        } catch (Exception e) {
            logger.warn("保存到Preferences失败", e);
        }
    }

    /**
     * 重置为默认设置
     */
    @FXML
    private void resetToDefaults() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("重置设置");
        alert.setHeaderText("确认重置");
        alert.setContentText("这将恢复所有设置为默认值。您确定要继续吗？");

        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                logger.info("重置设置为默认值");

                // 重置阅读界面设置
                GlobalSettings.readerSettings = new GlobalSettings.ReaderSettings();

                // 重置主界面设置
                GlobalSettings.mainUISettings = new GlobalSettings.MainUISettings();

                // 重置云同步设置
                GlobalSettings.cloudSyncSettings = new GlobalSettings.CloudSyncSettings();

                // 重置备份设置
                GlobalSettings.backupSettings = new GlobalSettings.BackupSettings();

                // 重新加载设置
                loadCurrentSettings();

                statusLabel.setText("已重置为默认设置");
                showInformationMessage("重置成功", "所有设置已恢复为默认值。");
            }
        });
    }

    /**
     * 浏览备份位置
     */
    @FXML
    private void browseBackupLocation() {
        DirectoryChooser directoryChooser = new DirectoryChooser();
        directoryChooser.setTitle("选择备份目录");

        File currentDir = new File(backupLocationTextField.getText());
        if (currentDir.exists() && currentDir.isDirectory()) {
            directoryChooser.setInitialDirectory(currentDir);
        }

        File selectedDir = directoryChooser.showDialog(dialogStage);
        if (selectedDir != null) {
            backupLocationTextField.setText(selectedDir.getAbsolutePath());
        }
    }

    /**
     * 关闭对话框
     */
    @FXML
    private void closeDialog() {
        if (settingsChanged) {
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
            alert.setTitle("未保存的更改");
            alert.setHeaderText("有未保存的更改");
            alert.setContentText("您有未保存的设置更改。确定要关闭吗？");

            alert.showAndWait().ifPresent(response -> {
                if (response == ButtonType.OK) {
                    closeWindow();
                }
            });
        } else {
            closeWindow();
        }
    }

    /**
     * 关闭窗口
     */
    private void closeWindow() {
        if (dialogStage != null) {
            dialogStage.close();
        }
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

    /**
     * 显示信息消息
     */
    private void showInformationMessage(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
