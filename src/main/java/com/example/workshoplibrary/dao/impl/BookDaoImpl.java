package com.example.workshoplibrary.dao.impl;

import com.example.workshoplibrary.dao.BookDao;
import com.example.workshoplibrary.model.Collection;
import com.example.workshoplibrary.database.DatabaseManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class BookDaoImpl implements BookDao {
    private static final Logger logger = LoggerFactory.getLogger(BookDaoImpl.class);

    @Override
    public boolean addBook(Collection collection) {
        String sql = """
            INSERT INTO collections (
                title, author, file_path, file_type, file_size, cover_image,\s
                total_pages, current_page, reading_progress, is_favorite,
                publisher, isbn, language, description, publish_date, genre,\s
                keywords, source, rights, identifier, file_format, compression,\s
                encryption, character_set, total_reading_time, read_count,\s
                first_read_date, last_read_date, original_page_count,\s
                paper_size, print_quality, category
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       \s""";

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pStmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            // 基本字段
            setBasicCollectionParameters(pStmt, collection);

            // 阶段四新增字段
            setExtendedMetadataParameters(pStmt, collection);

            int affectedRows = pStmt.executeUpdate();
            if (affectedRows > 0) {
                try (ResultSet rs = pStmt.getGeneratedKeys()) {
                    if (rs.next()) {
                        collection.setId(rs.getInt(1));
                    }
                }

                // 保存扩展元数据
                saveExtendedMetadata(collection);

                logger.info("添加书籍成功: {}", collection.getTitle());
                return true;
            }
        } catch (SQLException e) {
            logger.error("添加书籍失败: {}", collection.getTitle(), e);
        }
        return false;
    }

    @Override
    public boolean updateBook(Collection collection) {
        String sql = """
            UPDATE collections SET\s
                title=?, author=?, file_path=?, file_type=?, file_size=?,
                cover_image=?, total_pages=?, current_page=?, reading_progress=?,\s
                is_favorite=?,
                publisher=?, isbn=?, language=?, description=?, publish_date=?,\s
                genre=?, keywords=?, source=?, rights=?, identifier=?,\s
                file_format=?, compression=?, encryption=?, character_set=?,
                total_reading_time=?, read_count=?, first_read_date=?, last_read_date=?,
                original_page_count=?, paper_size=?, print_quality=?, category=?
            WHERE id=?
       \s""";

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pStmt = conn.prepareStatement(sql)) {

            // 基本字段
            setBasicCollectionParameters(pStmt, collection);

            // 阶段四新增字段
            setExtendedMetadataParameters(pStmt, collection);

            pStmt.setInt(33, collection.getId());

            int affectedRows = pStmt.executeUpdate();
            if (affectedRows > 0) {
                // 更新扩展元数据
                saveExtendedMetadata(collection);

                logger.info("更新书籍成功: {}", collection.getTitle());
                return true;
            }
        } catch (SQLException e) {
            logger.error("更新书籍失败: {}", collection.getTitle(), e);
        }
        return false;
    }

    @Override
    public List<Collection> getAllBooks() {
        List<Collection> collections = new ArrayList<>();
        String sql = "SELECT * FROM collections ORDER BY last_read_date DESC, added_date DESC";

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pStmt = conn.prepareStatement(sql);
             ResultSet rs = pStmt.executeQuery()) {

            while (rs.next()) {
                Collection collection = mapResultSetToCollection(rs);
                collections.add(collection);
            }

            // 批量加载扩展元数据（优化性能）
            loadExtendedMetadataForCollections(collections);

        } catch (SQLException e) {
            logger.error("获取所有书籍失败", e);
        }
        return collections;
    }

    /**
     * 设置基本集合参数
     */
    private void setBasicCollectionParameters(PreparedStatement pStmt, Collection collection) throws SQLException {
        pStmt.setString(1, collection.getTitle());
        pStmt.setString(2, collection.getAuthor());
        pStmt.setString(3, collection.getFilePath());
        pStmt.setString(4, collection.getFileType());
        pStmt.setObject(5, collection.getFileSize());
        pStmt.setBytes(6, collection.getCoverImage());
        pStmt.setInt(7, collection.getTotalPages() != null ? collection.getTotalPages() : 0);
        pStmt.setInt(8, collection.getCurrentPage() != null ? collection.getCurrentPage() : 0);
        pStmt.setDouble(9, collection.getReadingProgress() != null ? collection.getReadingProgress() : 0.0);
        pStmt.setBoolean(10, collection.getIsFavorite() != null ? collection.getIsFavorite() : false);
    }

    /**
     * 设置阶段四新增的元数据参数
     */
    private void setExtendedMetadataParameters(PreparedStatement pStmt, Collection collection) throws SQLException {
        // 书籍元数据
        pStmt.setString(11, collection.getPublisher());
        pStmt.setString(12, collection.getIsbn());
        pStmt.setString(13, collection.getLanguage());
        pStmt.setString(14, collection.getDescription());
        pStmt.setString(15, collection.getPublishDate() != null ?
                collection.getPublishDate().format(DateTimeFormatter.ISO_LOCAL_DATE) : null);
        pStmt.setString(16, collection.getGenre());
        pStmt.setString(17, collection.getKeywords());
        pStmt.setString(18, collection.getSource());
        pStmt.setString(19, collection.getRights());
        pStmt.setString(20, collection.getIdentifier());

        // 文件技术信息
        pStmt.setString(21, collection.getFileFormat());
        pStmt.setString(22, collection.getCompression());
        pStmt.setString(23, collection.getEncryption());
        pStmt.setString(24, collection.getCharacterSet());

        // 阅读统计
        pStmt.setInt(25, collection.getTotalReadingTime());
        pStmt.setInt(26, collection.getReadCount());
        pStmt.setTimestamp(27, collection.getFirstReadDate() != null ?
                Timestamp.valueOf(collection.getFirstReadDate()) : null);
        pStmt.setTimestamp(28, collection.getLastReadDate() != null ?
                Timestamp.valueOf(collection.getLastReadDate()) : Timestamp.valueOf(LocalDateTime.now()));

        // 物理书信息
        pStmt.setInt(29, collection.getOriginalPageCount());
        pStmt.setString(30, collection.getPaperSize());
        pStmt.setString(31, collection.getPrintQuality());
        pStmt.setString(32, collection.getCategory());
    }

    /**
     * 从ResultSet映射到Collection对象（增强版）
     */
    private Collection mapResultSetToCollection(ResultSet rs) throws SQLException {
        Collection collection = new Collection();

        // 基本字段
        collection.setId(rs.getInt("id"));
        collection.setTitle(rs.getString("title"));
        collection.setAuthor(rs.getString("author"));
        collection.setFilePath(rs.getString("file_path"));
        collection.setFileType(rs.getString("file_type"));
        collection.setFileSize(rs.getLong("file_size"));
        collection.setCoverImage(rs.getBytes("cover_image"));

        Timestamp addedTimestamp = rs.getTimestamp("added_date");
        if (addedTimestamp != null) {
            collection.setAddedDate(addedTimestamp.toLocalDateTime());
        }

        Timestamp readTimestamp = rs.getTimestamp("last_read_date");
        if (readTimestamp != null) {
            collection.setLastReadDate(readTimestamp.toLocalDateTime());
        }

        collection.setTotalPages(rs.getInt("total_pages"));
        collection.setCurrentPage(rs.getInt("current_page"));
        collection.setReadingProgress(rs.getDouble("reading_progress"));
        collection.setIsFavorite(rs.getBoolean("is_favorite"));

        // 阶段四新增字段
        collection.setPublisher(rs.getString("publisher"));
        collection.setIsbn(rs.getString("isbn"));
        collection.setLanguage(rs.getString("language"));
        collection.setDescription(rs.getString("description"));

        String publishDateStr = rs.getString("publish_date");
        if (publishDateStr != null && !publishDateStr.isEmpty()) {
            try {
                collection.setPublishDate(LocalDateTime.parse(publishDateStr + "T00:00:00"));
            } catch (Exception e) {
                logger.warn("解析出版日期失败: {}", publishDateStr);
            }
        }

        collection.setGenre(rs.getString("genre"));
        collection.setKeywords(rs.getString("keywords"));
        collection.setSource(rs.getString("source"));
        collection.setRights(rs.getString("rights"));
        collection.setIdentifier(rs.getString("identifier"));

        collection.setFileFormat(rs.getString("file_format"));
        collection.setCompression(rs.getString("compression"));
        collection.setEncryption(rs.getString("encryption"));
        collection.setCharacterSet(rs.getString("character_set"));

        collection.setTotalReadingTime(rs.getInt("total_reading_time"));
        collection.setReadCount(rs.getInt("read_count"));

        Timestamp firstRead = rs.getTimestamp("first_read_date");
        if (firstRead != null) {
            collection.setFirstReadDate(firstRead.toLocalDateTime());
        }

        Timestamp lastRead = rs.getTimestamp("last_read_date");
        if (lastRead != null) {
            collection.setLastReadDate(lastRead.toLocalDateTime());
        }

        collection.setOriginalPageCount(rs.getInt("original_page_count"));
        collection.setPaperSize(rs.getString("paper_size"));
        collection.setPrintQuality(rs.getString("print_quality"));

        collection.setCategory(rs.getString("category"));

        return collection;
    }

    /**
     * 保存扩展元数据
     */
    private void saveExtendedMetadata(Collection collection) {
        if (collection.getId() == null || collection.getExtendedMetadata().isEmpty()) {
            return;
        }

        String deleteSql = "DELETE FROM extended_metadata WHERE collection_id = ?";
        String insertSql = "INSERT INTO extended_metadata (collection_id, metadata_key, metadata_value) VALUES (?, ?, ?)";

        try (Connection conn = DatabaseManager.getConnection()) {
            // 删除旧的扩展元数据
            try (PreparedStatement deleteStmt = conn.prepareStatement(deleteSql)) {
                deleteStmt.setInt(1, collection.getId());
                deleteStmt.executeUpdate();
            }

            // 插入新的扩展元数据
            try (PreparedStatement insertStmt = conn.prepareStatement(insertSql)) {
                for (Map.Entry<String, String> entry : collection.getExtendedMetadata().entrySet()) {
                    insertStmt.setInt(1, collection.getId());
                    insertStmt.setString(2, entry.getKey());
                    insertStmt.setString(3, entry.getValue());
                    insertStmt.addBatch();
                }
                insertStmt.executeBatch();
            }

            logger.debug("保存扩展元数据: {}个字段", collection.getExtendedMetadata().size());

        } catch (SQLException e) {
            logger.error("保存扩展元数据失败", e);
        }
    }

    /**
     * 加载扩展元数据
     */
    private void loadExtendedMetadata(Collection collection) {
        if (collection.getId() == null) return;

        String sql = "SELECT metadata_key, metadata_value FROM extended_metadata WHERE collection_id = ?";

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pStmt = conn.prepareStatement(sql)) {

            pStmt.setInt(1, collection.getId());
            try (ResultSet rs = pStmt.executeQuery()) {
                while (rs.next()) {
                    collection.addExtendedMetadata(
                            rs.getString("metadata_key"),
                            rs.getString("metadata_value")
                    );
                }
            }

        } catch (SQLException e) {
            logger.error("加载扩展元数据失败", e);
        }
    }


    /**
     * 批量加载扩展元数据（性能优化）
     */
    private void loadExtendedMetadataForCollections(List<Collection> collections) {
        if (collections.isEmpty()) return;

        // 收集所有ID
        List<Integer> ids = new ArrayList<>();
        Map<Integer, Collection> idToCollection = new HashMap<>();

        for (Collection collection : collections) {
            if (collection.getId() != null) {
                ids.add(collection.getId());
                idToCollection.put(collection.getId(), collection);
            }
        }

        if (ids.isEmpty()) return;

        // 构建IN查询
        String placeholders = String.join(",", Collections.nCopies(ids.size(), "?"));
        String sql = String.format(
                "SELECT collection_id, metadata_key, metadata_value FROM extended_metadata WHERE collection_id IN (%s)",
                placeholders
        );

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            for (int i = 0; i < ids.size(); i++) {
                pstmt.setInt(i + 1, ids.get(i));
            }

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    int collectionId = rs.getInt("collection_id");
                    Collection collection = idToCollection.get(collectionId);
                    if (collection != null) {
                        collection.addExtendedMetadata(
                                rs.getString("metadata_key"),
                                rs.getString("metadata_value")
                        );
                    }
                }
            }

            logger.debug("批量加载扩展元数据: {}个集合", collections.size());

        } catch (SQLException e) {
            logger.error("批量加载扩展元数据失败", e);
        }
    }

    @Override
    public boolean deleteBook(Integer bookId) {
        return false;
    }

    @Override
    public Optional<Collection> getBookById(Integer bookId) {
        return Optional.empty();
    }

    @Override
    public Optional<Collection> getBookByPath(String filePath) {
        return Optional.empty();
    }

    @Override
    public List<Collection> getFavoriteBooks() {
        return List.of();
    }

    @Override
    public List<Collection> getRecentBooks(int limit) {
        return List.of();
    }

    @Override
    public boolean updateReadingProgress(Integer bookId, Integer currentPage, Double progress) {
        return false;
    }

    @Override
    public boolean setFavorite(Integer bookId, boolean isFavorite) {
        return false;
    }

    @Override
    public List<Collection> searchBooks(String keyword) {
        List<Collection> results = new ArrayList<>();
        String sql = """
        SELECT * FROM collections\s
        WHERE title LIKE ? OR author LIKE ? OR publisher LIKE ?\s
           OR description LIKE ? OR keywords LIKE ?
        ORDER BY\s
            CASE\s
                WHEN title LIKE ? THEN 1\s
                WHEN author LIKE ? THEN 2\s
                ELSE 3\s
            END
   \s""";

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            String searchPattern = "%" + keyword + "%";
            for (int i = 1; i <= 5; i++) {
                pstmt.setString(i, searchPattern);
            }
            pstmt.setString(6, searchPattern); // 重复用于排序
            pstmt.setString(7, searchPattern);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    results.add(mapResultSetToCollection(rs));
                }
            }

            // 批量加载扩展元数据
            loadExtendedMetadataForCollections(results);

        } catch (SQLException e) {
            logger.error("搜索书籍失败: {}", keyword, e);
        }
        return results;
    }

    // 其他DAO方法的实现...
}
