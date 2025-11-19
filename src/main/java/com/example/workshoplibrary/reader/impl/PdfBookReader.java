package com.example.workshoplibrary.reader.impl;

import com.example.workshoplibrary.model.Collection;
import com.example.workshoplibrary.reader.BookReader;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.Screen;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * PDF阅读器实现 - 使用Apache PDFBox[6,7](@ref)
 */
public class PdfBookReader implements BookReader {
    private static final Logger logger = LoggerFactory.getLogger(PdfBookReader.class);

    private PDDocument document;
    private PDFRenderer pdfRenderer;
    private Collection collection;
    private Image currentImage;
    private int currentPage = 0;
    private double zoomFactor = 1.0;

    // 添加页面缓存
    private final Map<Integer, ImageView> pageViewCache = new HashMap<>();

    @Override
    public boolean openBook(File file) throws IOException {
        try {
            // 加载PDF文档
            document = Loader.loadPDF(file);
            pdfRenderer = new PDFRenderer(document);

            // 提取PDF元数据
            PDDocumentInformation info = document.getDocumentInformation();

            if(this.collection == null) this.collection = new Collection();

            getMetadata(info, file, this.collection);

            logger.info("成功打开PDF文件: {}, 总页数: {}", file.getName(), getTotalPages());
            return true;

        } catch (IOException e) {
            logger.error("打开PDF文件失败: {}", file.getAbsolutePath(), e);
            throw e;
        }
    }

    private void getMetadata(PDDocumentInformation info, File file, Collection collection) throws IOException {
        // 将 BufferedImage 转换为 byte[]
        byte[] coverImageBytes = null;
        try (ByteArrayOutputStream bAos = new ByteArrayOutputStream()) {
            BufferedImage coverImage = pdfRenderer.renderImageWithDPI(0, 300);
            // 关键步骤：将图像写入字节数组输出流
            // 参数说明：coverImage-图像对象, "PNG"-图像格式（也可用"JPEG"）, bAos-输出流
            ImageIO.write(coverImage, "PNG", bAos);
            bAos.flush(); // 确保数据完全写入
            coverImageBytes = bAos.toByteArray(); // 获取字节数组
        } catch (IOException e) {
            // 处理异常，例如记录日志或设置默认封面
            System.err.println("封面图像转换失败: " + e.getMessage());
//             可以选择抛出新异常或返回默认值
             throw new RuntimeException("封面处理错误", e);
        }

        collection.setTitle(info.getTitle() != null ? info.getTitle() :
                file.getName().replaceFirst("[.][^.]+$", ""));
        collection.setAuthor(info.getAuthor());
        collection.setFilePath(file.getAbsolutePath());
        collection.setFileType("PDF");
        collection.setFileSize(file.length());
        collection.setTotalPages(document.getNumberOfPages());
        collection.setCoverImage(coverImageBytes);
        collection.setDescription(info.getSubject());

        // === 新增：提取更多标准元数据 ===
        collection.setPublisher(info.getProducer());
        collection.setKeywords(info.getKeywords());

        // 处理ISBN/标识符
        String isbn = extractISBN(info);
        collection.setIsbn(isbn);

        // 设置唯一标识符（优先使用ISBN，否则使用文件哈希）
        collection.setIdentifier(isbn != null ? isbn :
                generateFileHash(file));

        // === 处理日期信息 ===
        processDocumentDates(info, collection);

        // === 提取技术信息 ===
        extractTechnicalMetadata(document, collection);

        // === 提取自定义元数据 ===
        extractCustomMetadata(info, collection);

        // === 设置默认值和计算字段 ===
        setDefaultValues(collection);
    }

    private String extractISBN(PDDocumentInformation info) {
        // 尝试从不同字段提取ISBN
        String[] possibleISBNFields = {
                info.getKeywords(),
                info.getSubject(),
                info.getCustomMetadataValue("ISBN"),
                info.getCustomMetadataValue("isbn"),
                info.getCustomMetadataValue("ISBN-13"),
                info.getCustomMetadataValue("ISBN-10")
        };

        for (String field : possibleISBNFields) {
            if (field != null) {
                // 使用正则表达式匹配ISBN格式
                String isbn = extractISBNFromText(field);
                if (isbn != null) {
                    return isbn;
                }
            }
        }
        return null;
    }

    private String extractISBNFromText(String text) {
        // ISBN正则表达式匹配（匹配10位或13位ISBN）
        String isbnPattern = "\\b(?:ISBN(?:-13)?:?\\s*)?(97[89][-\\s]?)?\\d{1,5}[-\\s]?\\d{1,7}[-\\s]?\\d{1,6}[-\\s]?\\d\\b";
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(isbnPattern);
        java.util.regex.Matcher matcher = pattern.matcher(text);

        if (matcher.find()) {
            return matcher.group().replaceAll("[^\\dX]", ""); // 清理格式，只保留数字和X
        }
        return null;
    }

    /**
     * 处理文档的日期信息
     */
    private void processDocumentDates(PDDocumentInformation info, Collection collection) {
        // 出版日期（优先使用创建日期）
        if (info.getCreationDate() != null) {
            collection.setPublishDate(info.getCreationDate().toInstant()
                    .atZone(java.time.ZoneId.systemDefault())
                    .toLocalDateTime());
        }

        // 最后修改日期作为最后阅读日期参考
        if (info.getModificationDate() != null) {
            collection.setLastReadDate(info.getModificationDate().toInstant()
                    .atZone(java.time.ZoneId.systemDefault())
                    .toLocalDateTime());
        }

        // 设置添加日期为当前时间
        collection.setAddedDate(java.time.LocalDateTime.now());
    }

    /**
     * 提取PDF技术元数据
     */
    private void extractTechnicalMetadata(PDDocument document, Collection collection) {
        try {
            // 文件格式信息
            collection.setFileFormat("PDF " + (document.getVersion() != 0 ?
                    document.getVersion() : "1.4"));

            // 加密状态
            if (document.isEncrypted()) {
                collection.setEncryption("加密文档");
                // 可以进一步提取加密算法信息
                collection.addExtendedMetadata("加密算法",
                        document.getEncryption() != null ?
                                document.getEncryption().getClass().getSimpleName() : "未知");
            } else {
                collection.setEncryption("未加密");
            }

            // 文档压缩信息（示例）
            collection.setCompression("PDF内部压缩");

            // 字符编码（PDF通常使用PDFDocEncoding或Unicode）
            collection.setCharacterSet("PDFDocEncoding/UTF-8");

        } catch (Exception e) {
            logger.warn("提取技术元数据时发生错误: {}", e.getMessage());
        }
    }

    /**
     * 提取自定义元数据字段
     */
    private void extractCustomMetadata(PDDocumentInformation info, Collection collection) {
        try {
            // 获取所有自定义元数据键
            java.util.List<String> customKeys = info.getMetadataKeys().stream().toList();
            for (String key : customKeys) {
                String value = info.getCustomMetadataValue(key);
                if (value != null && !isStandardField(key)) {
                    // 将自定义字段添加到扩展元数据
                    collection.addExtendedMetadata(key.trim(), value.trim());

                    // 尝试识别常见自定义字段并映射到标准字段
                    mapCommonCustomFields(key, value, collection);
                }
            }
        } catch (Exception e) {
            logger.warn("提取自定义元数据时发生错误: {}", e.getMessage());
        }
    }

    /**
     * 识别并映射常见的自定义字段
     */
    private void mapCommonCustomFields(String key, String value, Collection collection) {
        String lowerKey = key.toLowerCase();

        if (lowerKey.contains("genre") || lowerKey.contains("category")) {
            collection.setGenre(value);
        } else if (lowerKey.contains("language")) {
            collection.setLanguage(value);
        } else if (lowerKey.contains("rights") || lowerKey.contains("copyright")) {
            collection.setRights(value);
        } else if (lowerKey.contains("source")) {
            collection.setSource(value);
        } else if (lowerKey.contains("publisher")) {
            collection.setPublisher(value);
        }
    }

    /**
     * 检查是否为标准字段（避免重复）
     */
    private boolean isStandardField(String key) {
        String[] standardFields = {"Title", "Author", "Subject", "Keywords",
                "Creator", "Producer", "CreationDate", "ModDate"};
        for (String field : standardFields) {
            if (key.equalsIgnoreCase(field)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 设置默认值
     */
    private void setDefaultValues(Collection collection) {
        if (collection.getLanguage() == null) {
            collection.setLanguage("zh-CN"); // 默认中文
        }

        if (collection.getAddedDate() == null) {
            collection.setAddedDate(java.time.LocalDateTime.now());
        }

        // 初始化阅读统计
        collection.setTotalReadingTime(0);
        collection.setReadCount(0);
        collection.setCurrentPage(0);
        collection.setReadingProgress(0.0);
        collection.setIsFavorite(false);
    }

    /**
     * 生成文件哈希作为备用标识符
     */
    private String generateFileHash(File file) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] fileBytes = java.nio.file.Files.readAllBytes(file.toPath());
            byte[] hashBytes = digest.digest(fileBytes);

            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.substring(0, 16); // 取前16位作为标识符
        } catch (Exception e) {
            return "file_" + file.getName().hashCode(); // 备用方案
        }
    }




    @Override
    public Node renderPage(int pageNumber) throws IOException {
        if (document == null || pdfRenderer == null) {
            throw new IllegalStateException("阅读器未初始化，请先调用openBook方法");
        }

        if (pageNumber < 0 || pageNumber >= getTotalPages()) {
            throw new IllegalArgumentException("页码超出范围: " + pageNumber);
        }

        try {
            ImageView imageView;

            // 检查缓存
            if (pageViewCache.containsKey(pageNumber)) {
                imageView = pageViewCache.get(pageNumber);
                updateCachedImageView(imageView,  pageNumber);
            }else {

                Screen primaryScreen = Screen.getPrimary();
                // 使用300 DPI渲染PDF页面以获得高质量图像[6](@ref)
                BufferedImage bufferedImage = pdfRenderer.renderImageWithDPI(pageNumber, (float) primaryScreen.getDpi());

                // 将BufferedImage转换为JavaFX Image
                currentImage = SwingFXUtils.toFXImage(bufferedImage, null);

                imageView = createAdaptiveImageView(currentImage);

                pageViewCache.put(pageNumber, imageView);
            }

            ScrollPane scrollPane = new ScrollPane();
            scrollPane.setContent(imageView);
            scrollPane.setFitToWidth(true);
            scrollPane.setFitToHeight(true);

            // 添加滚动条策略
            scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
            scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

            currentPage = pageNumber;
            updateBookProgress();

            return scrollPane;
        } catch (IOException e) {
            logger.error("渲染PDF页面失败: {}", pageNumber, e);
            throw e;
        }
    }

    private void updateCachedImageView(ImageView imageView, int pageNumber) {
        if (imageView != null) {
            double imageWidth = currentImage.getWidth();
            double imageHeight = currentImage.getHeight();

            imageView.setFitWidth(imageWidth * zoomFactor);
            imageView.setFitHeight(imageHeight * zoomFactor);
        }
    }

    @Override
    public void goToPage(int pageNumber) throws IOException {
        if (pageNumber >= 0 && pageNumber < getTotalPages()) {
            currentPage = pageNumber;
        }
    }

    @Override
    public boolean nextPage() throws IOException {
        if (currentPage < getTotalPages() - 1) {
            currentPage++;
            return true;
        }
        return false;
    }

    @Override
    public boolean previousPage() throws IOException {
        if (currentPage > 0) {
            currentPage--;
            return true;
        }
        return false;
    }

    @Override
    public int getTotalPages() {
        return document != null ? document.getNumberOfPages() : 0;
    }

    @Override
    public int getCurrentPage() {
        return currentPage;
    }

    @Override
    public Collection getBookInfo() {
        return collection;
    }

    @Override
    public void getBookInfo(File file, Collection collection) throws IOException {
        // 加载PDF文档
        document = Loader.loadPDF(file);
        pdfRenderer = new PDFRenderer(document);

        // 提取PDF元数据
        PDDocumentInformation info = document.getDocumentInformation();

        getMetadata(info, file, collection);

        close();
    }

    @Override
    public double getProgress() {
        if (getTotalPages() == 0) return 0.0;
        return (double) (currentPage + 1) / getTotalPages();
    }

    private void updateBookProgress() {
        if (collection != null) {
            collection.setCurrentPage(currentPage);
            collection.setReadingProgress(getProgress());
        }
    }

    // 缩放功能
    public void setZoom(double zoom) {
        this.zoomFactor = Math.max(0.1, Math.min(3.0, zoom));
    }

    public double getZoom() {
        return zoomFactor;
    }

    @Override
    public void fitToSize(double containerWidth, double containerHeight) {
        try {
            if (currentImage != null && currentPage >= 0) {
                double imageWidth = currentImage.getWidth();
                double imageHeight = currentImage.getHeight();

                // 计算可用区域（减去滚动条和边距）
                double availableWidth = Math.max(100, containerWidth); // 滚动条宽度
                double availableHeight = Math.max(100, containerHeight);

                // 计算适合窗口的缩放比例，确保图片不超出边界
                double scaleY = availableHeight / imageHeight;

                setZoom(scaleY);

                logger.debug("PDF适配计算: 页面{}x{}, 容器{}x{}, 缩放: {}",
                        imageWidth, imageHeight, availableWidth, availableHeight, scaleY);
            }
        } catch (Exception e) {
            logger.error("PDF适应尺寸失败", e);
        }
    }

    @Override
    public void resetZoom() {
        setZoom(1.0);
    }

    @Override
    public void setFontSize(double fontSize) {
        throw new RuntimeException("不支持字体大小更改");
    }

    @Override
    public void setFontFamily(String fontFamily) {
        throw new RuntimeException("不支持字体更改");
    }

    private ImageView createAdaptiveImageView(Image fxImage) {
        ImageView imageView = new ImageView(fxImage);
        imageView.setPreserveRatio(true);

        double imageWidth = fxImage.getWidth();
        double imageHeight = fxImage.getHeight();

        // 基于当前缩放因子设置尺寸
        double scaledWidth = imageWidth * zoomFactor;
        double scaledHeight = imageHeight * zoomFactor;

        imageView.setFitWidth(scaledWidth);
        imageView.setFitHeight(scaledHeight);

        return imageView;
    }

    @Override
    public void close() throws IOException {
        pageViewCache.clear();
        if (document != null) {
            document.close();
        }
        logger.info("PDF阅读器已关闭，缓存已清理");
    }
}
