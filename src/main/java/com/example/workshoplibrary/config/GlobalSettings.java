package com.example.workshoplibrary.config;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.prefs.Preferences;

@Data
@Slf4j
public class GlobalSettings {
    private static final Preferences prefs = Preferences.userNodeForPackage(GlobalSettings.class);

    // 配置键名
    public static final String API_BASE_URL = "api.base_url";
    public static String DEVICE_FINGERPRINT = "device.fingerprint";
    public static String DEVICE_GROUP_ID = "device.group_id";
    public static final String APP_VERSION = "1.0.0";
    public static final String CLOUD_SYNC_ENABLED = "cloud.sync_enabled";
    public static final String AUTO_BACKUP_ENABLED = "backup.auto_enabled";
    public static final Integer EXPIRATION_DAYS = 30;

    // 默认值
    public static final String DEFAULT_API_URL = "https://api.your-backend.com/v1";

    //UI及云服务
    public static ReaderSettings readerSettings = new ReaderSettings();
    public static MainUISettings mainUISettings = new MainUISettings();
    public static CloudSyncSettings cloudSyncSettings = new CloudSyncSettings();
    public static BackupSettings backupSettings = new BackupSettings();

    // 私有静态最终实例
    private static final GlobalSettings INSTANCE = new GlobalSettings();

    private CloudSyncSettings cloudSyncSettingsJSON;
    private BackupSettings backupSettingsJSON;
    private ReaderSettings readerSettingsJSON;

    // 私有化构造函数
    private GlobalSettings() {}

    // 全局访问点
    public static GlobalSettings getInstance() {
        return INSTANCE;
    }

    /**
     * 阅读界面设置DTO
     */
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    static public class ReaderSettings {
        private double fontSize = 14.0;
        private String fontFamily = "Microsoft YaHei";
        private String theme = "light";
        private boolean autoScroll = false;
        private double scrollSpeed = 1.0;
        private boolean showProgress = true;
        private boolean showPageNumbers = true;
    }

    /**
     * 主界面设置DTO
     */
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    static public class MainUISettings {
        private String layout = "grid";
        private int itemsPerPage = 20;
        private boolean showFavoritesFirst = true;
        private String sortBy = "title";
        private boolean compactMode = false;
        private boolean darkMode = false;
        private Long width = 1200L;
        private Long height = 800L;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    static public class CloudSyncSettings {
        private boolean autoSync = false;
        private int syncInterval = 30; // 分钟
        private boolean syncOnStartup = false;
        private boolean syncOnExit = false;
        private boolean syncReadingProgress = false;
        private boolean syncBookmarks = false;
        private boolean syncAnnotations = false;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    static public class BackupSettings {
        private boolean autoBackup = false;
        private int backupInterval = 24; // 小时
        private int maxBackups = 10;
        private boolean backupToCloud = false;
        private boolean backupToLocal = false;
        private String backupLocation = "./restore";
        private boolean encryptBackup = true;
    }

    // Jackson ObjectMapper实例（线程安全）
    private static final ObjectMapper OBJECT_MAPPER = createConfiguredObjectMapper();
    private static final String CONFIG_FILE_PATH = "C:\\Develop Software\\Test\\Workshop-Library\\config.json";

    /**
     * 创建并配置ObjectMapper
     */
    private static ObjectMapper createConfiguredObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();

        // 关键配置：忽略未知JSON属性，避免配置版本升级时反序列化失败
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

        // 美化输出，便于阅读和调试
        mapper.enable(SerializationFeature.INDENT_OUTPUT);

        // 空值不序列化，减少配置文件大小
        mapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);

        // 配置日期时间格式（如果需要）
        mapper.setDateFormat(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss"));

        return mapper;
    }

    public void loadConfig() {
        try {
            File configFile = new File(CONFIG_FILE_PATH);
            if (configFile.exists()) {
                GlobalSettings globalSettings = OBJECT_MAPPER.readValue(configFile, GlobalSettings.class);

                // 将加载的配置复制到单例实例中
                cloudSyncSettings.setAutoSync(globalSettings.cloudSyncSettingsJSON.autoSync);
                cloudSyncSettings.setSyncInterval(globalSettings.cloudSyncSettingsJSON.syncInterval);
                cloudSyncSettings.setSyncOnStartup(globalSettings.cloudSyncSettingsJSON.syncOnStartup);
                cloudSyncSettings.setSyncOnExit(globalSettings.cloudSyncSettingsJSON.syncOnExit);
                cloudSyncSettings.setSyncReadingProgress(globalSettings.cloudSyncSettingsJSON.syncReadingProgress);
                cloudSyncSettings.setSyncBookmarks(globalSettings.cloudSyncSettingsJSON.syncBookmarks);
                cloudSyncSettings.setSyncAnnotations(globalSettings.cloudSyncSettingsJSON.syncAnnotations);

                backupSettings.setAutoBackup(globalSettings.backupSettingsJSON.autoBackup);
                backupSettings.setBackupInterval(globalSettings.backupSettingsJSON.backupInterval);
                backupSettings.setMaxBackups(globalSettings.backupSettingsJSON.maxBackups);
                backupSettings.setBackupToCloud(globalSettings.backupSettingsJSON.backupToCloud);
                backupSettings.setBackupToLocal(globalSettings.backupSettingsJSON.backupToLocal);
                backupSettings.setBackupLocation(globalSettings.backupSettingsJSON.backupLocation);
                backupSettings.setEncryptBackup(globalSettings.backupSettingsJSON.encryptBackup);

                readerSettings.setAutoScroll(globalSettings.readerSettingsJSON.autoScroll);
                readerSettings.setScrollSpeed(globalSettings.readerSettingsJSON.scrollSpeed);
                readerSettings.setShowProgress(globalSettings.readerSettingsJSON.showProgress);
                readerSettings.setShowPageNumbers(globalSettings.readerSettingsJSON.showPageNumbers);
                readerSettings.setFontSize(globalSettings.readerSettingsJSON.fontSize);
                readerSettings.setFontFamily(globalSettings.readerSettingsJSON.fontFamily);
                readerSettings.setTheme(globalSettings.readerSettingsJSON.theme);


                log.info("配置文件加载成功: {}", CONFIG_FILE_PATH);
            } else {
                // 配置文件不存在，使用默认值并保存
                saveConfig();
                log.info("创建默认配置文件: {}", CONFIG_FILE_PATH);
            }
        } catch (IOException e) {
            log.error("配置文件加载失败，使用默认配置", e);
        } catch (Exception e) {
            log.error("配置复制过程出错", e);
        }
    }

    /**
     * 保存当前配置到文件
     */
    public void saveConfig() {
        try {
            Path path = Paths.get(CONFIG_FILE_PATH);

            GlobalSettings globalSettings = getInstance();
            globalSettings.cloudSyncSettingsJSON = new CloudSyncSettings();
            globalSettings.backupSettingsJSON = new BackupSettings();
            globalSettings.readerSettingsJSON = new ReaderSettings();

            globalSettings.cloudSyncSettingsJSON.setAutoSync(GlobalSettings.cloudSyncSettings.isAutoSync());
            globalSettings.cloudSyncSettingsJSON.setSyncInterval(GlobalSettings.cloudSyncSettings.getSyncInterval());
            globalSettings.cloudSyncSettingsJSON.setSyncOnStartup(GlobalSettings.cloudSyncSettings.isSyncOnStartup());
            globalSettings.cloudSyncSettingsJSON.setSyncOnExit(GlobalSettings.cloudSyncSettings.isSyncOnExit());
            globalSettings.cloudSyncSettingsJSON.setSyncReadingProgress(GlobalSettings.cloudSyncSettings.isSyncReadingProgress());
            globalSettings.cloudSyncSettingsJSON.setSyncBookmarks(GlobalSettings.cloudSyncSettings.isSyncBookmarks());
            globalSettings.cloudSyncSettingsJSON.setSyncAnnotations(GlobalSettings.cloudSyncSettings.isSyncAnnotations());

            globalSettings.backupSettingsJSON.setAutoBackup(GlobalSettings.backupSettings.isAutoBackup());
            globalSettings.backupSettingsJSON.setBackupInterval(GlobalSettings.backupSettings.getBackupInterval());
            globalSettings.backupSettingsJSON.setMaxBackups(GlobalSettings.backupSettings.getMaxBackups());
            globalSettings.backupSettingsJSON.setBackupToCloud(GlobalSettings.backupSettings.isBackupToCloud());
            globalSettings.backupSettingsJSON.setBackupToLocal(GlobalSettings.backupSettings.isBackupToLocal());
            globalSettings.backupSettingsJSON.setBackupLocation(GlobalSettings.backupSettings.getBackupLocation());
            globalSettings.backupSettingsJSON.setEncryptBackup(GlobalSettings.backupSettings.isEncryptBackup());

            globalSettings.readerSettingsJSON.setAutoScroll(GlobalSettings.readerSettings.isAutoScroll());
            globalSettings.readerSettingsJSON.setScrollSpeed(GlobalSettings.readerSettings.getScrollSpeed());
            globalSettings.readerSettingsJSON.setShowProgress(GlobalSettings.readerSettings.isShowProgress());
            globalSettings.readerSettingsJSON.setShowPageNumbers(GlobalSettings.readerSettings.isShowPageNumbers());
            globalSettings.readerSettingsJSON.setFontSize(GlobalSettings.readerSettings.getFontSize());
            globalSettings.readerSettingsJSON.setFontFamily(GlobalSettings.readerSettings.getFontFamily());
            globalSettings.readerSettingsJSON.setTheme(GlobalSettings.readerSettings.getTheme());

            if(Files.exists(path) && Files.isRegularFile(path)) {  // 确保目录存在
                File configFile = new File(CONFIG_FILE_PATH);
                OBJECT_MAPPER.writeValue(configFile, globalSettings);
                log.info("配置文件保存成功: {}", CONFIG_FILE_PATH);
            }else {
                OBJECT_MAPPER.writeValue(Files.createFile(path).toFile(), globalSettings);
            }
        } catch (IOException e) {
            log.error("配置文件保存失败", e);
            throw new RuntimeException("配置保存失败", e);
        }
    }
}
