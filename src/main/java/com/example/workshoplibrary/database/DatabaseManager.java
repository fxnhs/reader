package com.example.workshoplibrary.database;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.sql.*;
import java.nio.file.*;
import java.util.HashSet;
import java.util.Set;

public class DatabaseManager {
    private static final Logger logger = LoggerFactory.getLogger(DatabaseManager.class);
    private static final String DB_PATH = "data/reader.db";
    private static Connection connection;

    static {
        try {
            initializeDatabase();
        } catch (SQLException e) {
            logger.error("数据库初始化失败", e);
        }
    }

    public static Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            try {
                // 创建数据目录
                Path dataDir = Paths.get("data");
                if (!Files.exists(dataDir)) {
                    Files.createDirectories(dataDir);
                }

                String url = "jdbc:sqlite:" + DB_PATH;
                connection = DriverManager.getConnection(url);
                logger.info("数据库连接已建立: {}", DB_PATH);
            } catch (Exception e) {
                logger.error("数据库连接失败", e);
                throw new SQLException("无法建立数据库连接", e);
            }
        }
        return connection;
    }

    private static void initializeDatabase() throws SQLException {
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            // 书籍表
                stmt.execute("""
                CREATE TABLE IF NOT EXISTS collections (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    title TEXT NOT NULL UNIQUE,
                    author TEXT,
                    file_path TEXT UNIQUE NOT NULL,
                    file_type TEXT NOT NULL,
                    file_size INTEGER,
                    cover_image BLOB,
                    added_date DATETIME DEFAULT CURRENT_TIMESTAMP,
                    total_pages INTEGER DEFAULT 0,
                    current_page INTEGER DEFAULT 0,
                    reading_progress REAL DEFAULT 0.0,
                    is_favorite BOOLEAN DEFAULT FALSE,
                   \s
                    -- 阶段四新增字段：书籍元数据
                    publisher TEXT,
                    isbn TEXT,
                    language TEXT DEFAULT 'zh-CN',
                    description TEXT,
                    publish_date TEXT,
                    genre TEXT,
                    keywords TEXT,
                    source TEXT,
                    rights TEXT,
                    identifier TEXT,
                   \s
                    -- 阶段四新增字段：文件技术信息
                    file_format TEXT,
                    compression TEXT,
                    encryption TEXT,
                    character_set TEXT DEFAULT 'UTF-8',
                   \s
                    -- 阶段四新增字段：阅读统计
                    total_reading_time INTEGER DEFAULT 0,
                    read_count INTEGER DEFAULT 0,
                    first_read_date DATETIME,
                    last_read_date DATETIME,
                   \s
                    -- 阶段四新增字段：物理书信息
                    original_page_count INTEGER DEFAULT 0,
                    paper_size TEXT,
                    print_quality TEXT,
                   \s
                    -- 分类信息
                    category TEXT DEFAULT 'comic'
                )
           \s""");

            // 阅读记录表
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS reading_history (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    book_id INTEGER NOT NULL,
                    read_date DATETIME DEFAULT CURRENT_TIMESTAMP,
                    page_number INTEGER NOT NULL,
                    read_duration INTEGER DEFAULT 0,
                    FOREIGN KEY (book_id) REFERENCES collections (id) ON DELETE CASCADE
                )
            """);

            // 收藏表（支持图片、小说、漫画）
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS favorites (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    item_type TEXT NOT NULL, -- 'collection', 'image', 'comic'
                    item_id INTEGER NOT NULL,
                    title TEXT NOT NULL,
                    file_path TEXT NOT NULL,
                    thumbnail BLOB,
                    added_date DATETIME DEFAULT CURRENT_TIMESTAMP,
                    tags TEXT,
                    notes TEXT
                )
            """);

            // 阶段四新增：扩展元数据表（键值对存储）
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS extended_metadata (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    collection_id INTEGER NOT NULL,
                    metadata_key TEXT NOT NULL,
                    metadata_value TEXT,
                    created_date DATETIME DEFAULT CURRENT_TIMESTAMP,
                    FOREIGN KEY (collection_id) REFERENCES collections (id) ON DELETE CASCADE,
                    UNIQUE(collection_id, metadata_key)
                )
            """);

            logger.info("数据库表初始化完成");
        }
    }

    private static void checkAndAddMissingColumns(Connection conn) {
        String[] newColumns = {
                "publisher", "isbn", "language", "description", "publish_date",
                "genre", "keywords", "source", "rights", "identifier",
                "file_format", "compression", "encryption", "character_set",
                "total_reading_time", "read_count", "first_read_date", "last_read_date",
                "original_page_count", "paper_size", "print_quality"
        };

        try {
            DatabaseMetaData metaData = conn.getMetaData();
            ResultSet columns = metaData.getColumns(null, null, "collections", null);

            Set<String> existingColumns = new HashSet<>();
            while (columns.next()) {
                existingColumns.add(columns.getString("COLUMN_NAME").toLowerCase());
            }

            for (String column : newColumns) {
                if (!existingColumns.contains(column.toLowerCase())) {
                    String sql = String.format("ALTER TABLE collections ADD COLUMN %s TEXT", column);
                    if (column.equals("total_reading_time") || column.equals("read_count") ||
                            column.equals("original_page_count")) {
                        sql = String.format("ALTER TABLE collections ADD COLUMN %s INTEGER DEFAULT 0", column);
                    }

                    try (Statement stmt = conn.createStatement()) {
                        stmt.execute(sql);
                        logger.info("添加缺失的列: {}", column);
                    }
                }
            }

            // 检查扩展元数据表是否存在
            ResultSet tables = metaData.getTables(null, null, "extended_metadata", null);
            if (!tables.next()) {
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("""
                    CREATE TABLE extended_metadata (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        collection_id INTEGER NOT NULL,
                        metadata_key TEXT NOT NULL,
                        metadata_value TEXT,
                        created_date DATETIME DEFAULT CURRENT_TIMESTAMP,
                        FOREIGN KEY (collection_id) REFERENCES collections (id) ON DELETE CASCADE,
                        UNIQUE(collection_id, metadata_key)
                    )
                """);
                    logger.info("创建扩展元数据表");
                }
            }

        } catch (SQLException e) {
            logger.error("检查数据库列失败", e);
        }
    }

    public static void closeConnection() {
        if (connection != null) {
            try {
                connection.close();
                logger.info("数据库连接已关闭");
            } catch (SQLException e) {
                logger.error("关闭数据库连接时出错", e);
            }
        }
    }
}
