package com.example.workshoplibrary;

import com.example.workshoplibrary.common.ApiResponse;
import com.example.workshoplibrary.component.ThreadServiceRegistry;
import com.example.workshoplibrary.config.GlobalSettings;
import com.example.workshoplibrary.controller.MainController;
import com.example.workshoplibrary.dto.DeviceRegistrationRequest;
import com.example.workshoplibrary.service.Impl.DeviceService;
import javafx.application.Application;
import com.example.workshoplibrary.database.DatabaseManager;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Pair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

public class Launcher extends Application {
    private static final Logger logger = LoggerFactory.getLogger(Launcher.class);
    private Stage primaryStage;
    private MainController mainController;
    private final DeviceService deviceService = new DeviceService();

    private void ConfigurationInitialization() {
        GlobalSettings globalSettings = GlobalSettings.getInstance();
        globalSettings.loadConfig();
    }

    public static String getSystemFontPath() {
        String osName = System.getProperty("os.name").toLowerCase();

        System.out.println("OS name: " + osName);

        // 更精确的系统判断
        if (osName.contains("win")) {
            // Windows: 使用微软雅黑，并设置备选字体
            return "Microsoft YaHei, Segoe UI, sans-serif";
        } else if (osName.contains("nix") || osName.contains("nux") || osName.contains("aix")) {
            // Linux/WSL: 提供多个备选字体，确保至少有一个可用
            System.out.println("进入linux字体选择 " + osName);
            return "WenQuanYi Micro Hei, Noto Sans CJK SC, Noto Sans CJK TC, sans-serif";
        } else if (osName.contains("mac")) {
            // macOS: 虽然您的场景不涉及，但加上以备不时之需
            return "PingFang SC, Hiragino Sans GB, Heiti SC, sans-serif";
        } else {
            // 最终回退方案
            return "Roboto, Droid Sans, sans-serif";
        }
    }

    public Pair<Double, Double> getSystemSize() {
        String osName = System.getProperty("os.name").toLowerCase();
        Rectangle2D visualBounds = Screen.getPrimary().getVisualBounds();
        System.out.println("OS name: " + osName);

        // 更精确的系统判断
        if (osName.contains("win")) {
            // Windows: 使用微软雅黑，并设置备选字体
            return new Pair<>(1200.0, 800.0);
        } else if (osName.contains("nix") || osName.contains("nux") || osName.contains("aix")) {
            // Linux/WSL: 提供多个备选字体，确保至少有一个可用
            System.out.println("进入linux字体选择 " + osName);
            return new Pair<>(1200.0, 800.0);
        } else if (osName.contains("mac")) {
            // macOS: 虽然您的场景不涉及，但加上以备不时之需
            return new Pair<>(1200.0, 800.0);
        }

        return new Pair<>(visualBounds.getHeight(), visualBounds.getWidth());
    }

    private void loadMainUI(Stage primaryStage) throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/MainView.fxml"));
        Parent root = loader.load();

        MainController mainController = loader.getController();
        mainController.setPrimaryStage(primaryStage);

        Pair<Double, Double> size = getSystemSize();
        // 使用适合移动设备的尺寸
        Scene scene = new Scene(root, size.getKey(), size.getValue()); // 移动端友好尺寸
        scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/css/modern-main.css")).toExternalForm());

        // 使用安全的移动端字体
        scene.getRoot().setStyle("-fx-font-family: '" + getSystemFontPath().split(",")[0].trim() + "';");

        mainController.setMainScene(scene);
        primaryStage.setScene(scene);
        primaryStage.getIcons().add(new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/OIP-C.jpg"))));

        primaryStage.show();
    }

    private void performNetworkOperationsInBackground() {
        if(GlobalSettings.cloudSyncSettings.isAutoSync()) {
            try {
                ApiResponse<DeviceRegistrationRequest> deviceRegistered = deviceService.isDeviceRegistered();
                if(deviceRegistered.getCode() == 401) {
                    DeviceRegistrationRequest deviceRegistrationRequest = deviceService.registerDevice(null).getData();
                    GlobalSettings.DEVICE_FINGERPRINT = deviceRegistrationRequest.getDeviceInfo().getDeviceFingerprint();
                    GlobalSettings.DEVICE_GROUP_ID = deviceRegistrationRequest.getGroupId();
                } else {
                    GlobalSettings.DEVICE_FINGERPRINT = deviceService.getDeviceFingerprint();
                    GlobalSettings.DEVICE_GROUP_ID = deviceRegistered.getData().getGroupId();
                }
            } catch (Exception e) {
                logger.error("网络请求失败，但应用继续运行", e);
            }
        }
    }

    /**
     * 显示错误界面
     */
    private void showErrorScreen(Exception error) {
        Label errorLabel = new Label("启动失败: " + error.getMessage());
        errorLabel.setStyle("-fx-font-size: 16px; -fx-padding: 20px;");

        Scene errorScene = new Scene(new VBox(errorLabel), 400, 200);
        primaryStage.setScene(errorScene);
        primaryStage.setTitle("启动错误");
        primaryStage.show();
    }

    @Override
    public void start(Stage primaryStage) {
        this.primaryStage = primaryStage;
        primaryStage.setTitle("智能阅读器 - 本地阅读专家");

        // 在后台线程执行所有耗时操作
        Thread initThread = new Thread(() -> {
            try {
                // 1. 执行配置初始化
                ConfigurationInitialization();

                // 2. 在后台线程执行网络请求
                performNetworkOperationsInBackground();

                // 3. 完成后回到UI线程加载主界面
                javafx.application.Platform.runLater(() -> {
                    try {
                        loadMainUI(primaryStage);
                    } catch (Exception e) {
                        logger.error("加载主界面失败", e);
                        showErrorScreen(e);
                    }
                });

            } catch (Exception e) {
                logger.error("初始化失败", e);
                javafx.application.Platform.runLater(() ->
                        showErrorScreen(e));
            }
        });

        initThread.setDaemon(true);
        initThread.start();
    }

    @Override
    public void stop() {
        GlobalSettings globalSettings = GlobalSettings.getInstance();
        globalSettings.saveConfig();
        ThreadServiceRegistry.shutdownAllServices();
        DatabaseManager.closeConnection();
        logger.info("应用程序已关闭");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
