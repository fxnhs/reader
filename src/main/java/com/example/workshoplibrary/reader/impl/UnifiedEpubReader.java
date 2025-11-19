package com.example.workshoplibrary.reader.impl;

import com.example.workshoplibrary.component.ThreadServiceRegistry;
import com.example.workshoplibrary.model.Collection;
import com.example.workshoplibrary.reader.BookReader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.text.*;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import nl.siegmann.epublib.domain.*;
import nl.siegmann.epublib.epub.EpubReader;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 统一EPUB阅读器 - 基于JavaFX原生组件的分阶段实现
 * 第一阶段：基础解析和顺序布局
 * 第二阶段：智能浮动布局（图片文字混合）
 * 第三阶段：高级分页和性能优化
 */
public class UnifiedEpubReader implements BookReader {
    private static final Logger logger = LoggerFactory.getLogger(UnifiedEpubReader.class);

    private Book epubBook;
    private Collection collection;
    private ZipFile epubZipFile; // 用于直接访问ZIP内容
    private List<ProcessedPage> pages;
    private int currentPage = 0;
    private double currentScale = 1.0;
    private double currentFontSize = 14.0;
    private String currentFontFamily = "Microsoft YaHei, sans-serif";
    private boolean isComic = false;

    // 布局配置
    private static final double PAGE_WIDTH = 1200;
    private static final double PAGE_HEIGHT = 800;
    private static final double PAGE_PADDING = 20;
    private static final double IMAGE_MAX_WIDTH = 600;
    private static final double IMAGE_FLOAT_SCALE = 0.6;

    // 内容识别阈值
    private static final double COMIC_IMAGE_RATIO_THRESHOLD = 0.7;
    private static final int MIN_IMAGES_FOR_COMIC = 3;
    private static final int DETECTION_DEPTH = 3; // 深度探测：只检查前3个HTML文件
    private static final int MAX_ELEMENTS_FOR_DETECTION = 50; // 最多检查50个元素进行类型判断

    // 多线程配置
    private static final int PARSING_THREADS = 3;
    private final ExecutorService parsingExecutor = Executors.newFixedThreadPool(PARSING_THREADS);

    // 添加目录级资源缓存
    private final Map<String, Map<String, Resource>> directoryCache = new ConcurrentHashMap<>();

    // 资源缓存
    private final Map<String, Image> imageCache = new ConcurrentHashMap<>();
    private final Map<String, Resource> supplementalResources = new ConcurrentHashMap<>();
    private final Set<String> missingImagePaths = Collections.synchronizedSet(new HashSet<>());

    // 分页配置
    private static final int MAX_ELEMENTS_PER_PAGE = 20;
    private static final int MAX_TEXT_LENGTH_PER_PAGE = 8000;

    public UnifiedEpubReader() {
        ThreadServiceRegistry.registerService(parsingExecutor);
    }

    @Override
    public boolean openBook(File file) throws IOException {
        try (FileInputStream epubFile = new FileInputStream(file)) {
            EpubReader epubReader = new EpubReader();
            epubBook = epubReader.readEpub(epubFile);

            this.collection = new Collection();

            // 提取元数据
            extractMetadata(file, this.collection);

            // 增强的内容解析
            parseContentWithEnhancedDetection();

            logger.info("成功打开EPUB文件: {}, 总页数: {}, 类型: {}",
                    file.getName(), getTotalPages(), isComic ? "漫画" : "小说");
            return true;

        } catch (Exception e) {
            logger.error("打开EPUB文件失败: {}", file.getAbsolutePath(), e);
            throw new IOException("EPUB文件解析失败", e);
        }
    }

    /**
     * 增强的内容解析方法 - 修复图片缺失和深度探测问题
     */
    private void parseContentWithEnhancedDetection() {
        pages = Collections.synchronizedList(new ArrayList<>());
        try {
            // 第一阶段：深度受限的内容类型探测
            boolean typeDetected = detectContentTypeWithDepth();

            // 第二阶段：根据类型进行完整解析
            if (isComic) {
                parseComicContent();
            } else {
                parseNovelContentWithImageRecovery();
            }

            if (pages.isEmpty()) {
                pages.add(createErrorPage("无法解析EPUB内容"));
            }

            logger.info("内容解析完成，总页数: {}, 类型: {}", pages.size(), isComic ? "漫画" : "小说");

        } catch (Exception e) {
            logger.error("内容解析失败", e);
            pages.add(createErrorPage("解析错误: " + e.getMessage()));
        }
    }

    /**
     * 深度受限的内容类型探测 - 只分析前几页内容
     */
    private boolean detectContentTypeWithDepth() {
        Spine spine = epubBook.getSpine();
        List<SpineReference> spineReferences = spine.getSpineReferences();

        int processedCount = 0;
        int totalElements = 0;
        int imageElements = 0;
        int textElements = 0;

        // 只分析前DETECTION_DEPTH个HTML资源
        for (SpineReference spineRef : spineReferences) {
            if (processedCount >= DETECTION_DEPTH) break;

            Resource resource = spineRef.getResource();
            if (!isHtmlResource(resource)) continue;

            try {
                List<PageElement> elements = parseHtmlResourceWithImageCheck(resource);

                for (PageElement element : elements) {
                    if (totalElements >= MAX_ELEMENTS_FOR_DETECTION) break;

                    if (element instanceof ImageElement) {
                        imageElements++;
                    } else if (element instanceof TextElement) {
                        textElements++;
                    }
                    totalElements++;
                }
                processedCount++;

            } catch (Exception e) {
                logger.debug("探测内容类型时解析资源失败: {}", resource.getHref(), e);
            }
        }

        // 基于有限样本进行类型判断
        double imageRatio = totalElements > 0 ? (double) imageElements / totalElements : 0;
        isComic = (imageRatio > COMIC_IMAGE_RATIO_THRESHOLD && imageElements >= MIN_IMAGES_FOR_COMIC);

        logger.info("深度探测完成: 分析{}个资源, {}个元素, 图片{}/文本{}, 判定为: {}",
                processedCount, totalElements, imageElements, textElements,
                isComic ? "漫画" : "小说");

        return processedCount > 0;
    }

    /**
     * 轻量级HTML资源解析 - 专用于内容类型探测
     * 这是新增的方法，替代原来未实现的parseHtmlResourceWithImageCheck
     */
    private List<PageElement> parseHtmlResourceWithImageCheck(Resource resource) {
        List<PageElement> elements = new ArrayList<>();
        try {
            String htmlContent = new String(resource.getData());
            String baseHref = resource.getHref();

            Document doc = Jsoup.parse(htmlContent);
            doc.select("script, style, nav, header, footer").remove();

            // 轻量级解析：只提取基本元素信息，不进行资源恢复
            Elements bodyElements = doc.body().children();
            for (Element element : bodyElements) {
                elements.addAll(extractElementsForDetection(element, baseHref));
            }

            logger.debug("探测解析资源完成: {}, 提取 {} 个元素", baseHref, elements.size());

        } catch (Exception e) {
            logger.warn("探测解析HTML资源失败: {}", resource.getHref(), e);
        }
        return elements;
    }

    /**
     * 为内容探测提取元素 - 简化版元素提取
     */
    private List<PageElement> extractElementsForDetection(Element element, String baseHref) {
        List<PageElement> elements = new ArrayList<>();
        if (element == null) return elements;

        String tagName = element.tagName().toLowerCase();
        String textContent = element.text().trim();

        try {
            switch (tagName) {
                case "img":
                    // 简化图片元素创建，只记录存在性，不实际加载图片
                    String src = element.attr("src");
                    if (!src.isEmpty()) {
                        // 创建占位图片元素用于统计
                        ImageElement imgElement = new ImageElement(null, element.attr("alt"));
                        elements.add(imgElement);
                    }
                    break;

                case "p":
                case "div":
                case "span":
                case "h1": case "h2": case "h3": case "h4": case "h5": case "h6":
                    if (!textContent.isEmpty()) {
                        // 创建文本元素用于统计
                        TextElement textElem = new TextElement(textContent, tagName);
                        elements.add(textElem);
                    }
                    // 递归处理子元素（限制深度）
                    // 防止过深递归
                    for (Element child : element.children()) {
                        elements.addAll(extractElementsForDetection(child, baseHref));
                    }
                    break;

                default:
                    // 对其他元素进行有限递归处理
                    for (Element child : element.children()) {
                        elements.addAll(extractElementsForDetection(child, baseHref));
                    }
                    break;
            }
        } catch (Exception e) {
            logger.debug("探测提取元素失败: {}", tagName, e);
        }

        return elements;
    }

    /**
     * 解析小说内容 - 包含图片资源恢复机制
     */
    private void parseNovelContentWithImageRecovery() {
        List<PageElement> allElements = Collections.synchronizedList(new ArrayList<>());
        Spine spine = epubBook.getSpine();
        List<SpineReference> spineReferences = spine.getSpineReferences();

        List<Future<List<PageElement>>> futures = new ArrayList<>();

        for (SpineReference spineRef : spineReferences) {
            Resource resource = spineRef.getResource();
            if (!isHtmlResource(resource)) continue;

            futures.add(parsingExecutor.submit(() ->
                    parseHtmlResourceWithImageRecovery(resource)));
        }

        // 收集结果
        for (Future<List<PageElement>> future : futures) {
            try {
                allElements.addAll(future.get());
            } catch (Exception e) {
                logger.error("解析HTML资源失败", e);
            }
        }

        // 智能分页
        pages = createNovelPages(allElements);
    }

    /**
     * 增强的HTML资源解析 - 包含图片恢复机制
     */
    private List<PageElement> parseHtmlResourceWithImageRecovery(Resource resource) {
        List<PageElement> elements = new ArrayList<>();
        try {
            String htmlContent = new String(resource.getData());
            String baseHref = resource.getHref();

            Document doc = Jsoup.parse(htmlContent);
            doc.select("script, style, nav, header, footer").remove();

            // 扫描HTML中的图片引用
            Elements imgElements = doc.select("img");
            Set<String> referencedImages = new HashSet<>();

            for (Element img : imgElements) {
                String src = img.attr("src");
                if (!src.isEmpty()) {
                    String absolutePath = resolveResourcePath(baseHref, src);
                    referencedImages.add(absolutePath);
                }
            }

            // 检查并恢复缺失的图片资源（仅在完整解析时执行）
            recoverMissingImages(referencedImages, resource);

            // 完整解析内容元素
            Elements bodyElements = doc.body().children();
            for (Element element : bodyElements) {
                elements.addAll(extractElementsRecursively(element, baseHref));
            }

            logger.debug("完整解析资源完成: {}, 图片引用: {}个, 总元素: {}个",
                    baseHref, referencedImages.size(), elements.size());

        } catch (Exception e) {
            logger.warn("解析HTML资源失败: {}", resource.getHref(), e);
        }
        return elements;
    }

    /**
     * 恢复缺失的图片资源
     */
    private void recoverMissingImages(Set<String> imagePaths, Resource sourceResource) {
        Set<String> processedDirectories = new HashSet<>();

        for (String imagePath : imagePaths) {
            try {
                // 首先尝试通过epublib获取
                Resource imageResource = findResourceByHref(imagePath);

                if (imageResource == null) {
                    if (epubZipFile == null) {
                        epubZipFile = new ZipFile(this.collection.getFilePath());
                    }

                    // 记录缺失的图片路径
                    missingImagePaths.add(imagePath);
                    logger.debug("图片资源未在OPF清单中找到: {}", imagePath);

                    // 检查是否已处理过该目录
                    String dirPath = getDirectoryPath(imagePath);
                    if (!processedDirectories.contains(dirPath)) {
                        // 尝试从ZIP包加载该资源（会自动缓存整个目录）
                        Resource supplementalResource = loadResourceFromZip(imagePath);
                        if (supplementalResource != null) {
                            supplementalResources.put(imagePath, supplementalResource);
                            logger.info("恢复图片资源并缓存目录: {}", imagePath);
                        } else {
                            logger.warn("无法恢复图片资源: {}", imagePath);
                        }
                        processedDirectories.add(dirPath);
                    } else {
                        logger.debug("跳过已处理目录的资源: {}", imagePath);
                    }
                }
            } catch (Exception e) {
                logger.debug("恢复图片资源失败: {}", imagePath, e);
            }
        }
    }

    /**
     * 从ZIP包直接加载资源
     */
    private Resource loadResourceFromZip(String resourcePath) {
        try {
            String normalizedPath = normalizeResourcePath(resourcePath);

            // 首先检查是否已缓存该资源
            Resource cachedResource = findInDirectoryCache(resourcePath);
            if (cachedResource != null) {
                logger.debug("从目录缓存找到资源: {}", resourcePath);
                return cachedResource;
            }

            // 查找ZIP条目
            ZipEntry entry = findZipEntry(normalizedPath);
            if (entry != null) {
                // 找到资源后，缓存整个目录
                cacheResourceDirectory(entry.getName(), resourcePath);
                return loadZipEntryAsResource(entry, resourcePath);
            }

            logger.warn("在ZIP包中未找到资源: {}", normalizedPath);

        } catch (Exception e) {
            logger.debug("从ZIP包加载资源失败: {}", resourcePath, e);
        }
        return null;
    }

    /**
     * 在目录缓存中查找资源
     */
    private Resource findInDirectoryCache(String resourcePath) {
        String dirPath = getDirectoryPath(resourcePath);
        Map<String, Resource> dirResources = directoryCache.get(dirPath);
        if (dirResources != null) {
            return dirResources.get(resourcePath);
        }
        return null;
    }

    /**
     * 缓存资源所在目录的所有图片资源
     */
    private void cacheResourceDirectory(String entryName, String originalResourcePath) {
        try {
            String dirPath = getDirectoryPath(entryName);
            if (directoryCache.containsKey(dirPath)) {
                return; // 目录已缓存，跳过
            }

            logger.debug("开始缓存目录资源: {}", dirPath);
            Map<String, Resource> dirResources = new ConcurrentHashMap<>();
            int loadedCount = 0;

            Enumeration<? extends ZipEntry> entries = epubZipFile.entries();
            while (entries.hasMoreElements()) {
                ZipEntry currentEntry = entries.nextElement();
                if (currentEntry.isDirectory()) continue;

                String currentEntryName = currentEntry.getName().replace('\\', '/');
                String currentDirPath = getDirectoryPath(currentEntryName);

                // 检查是否属于同一目录且是图片资源
                if (currentDirPath.equals(dirPath) && isImageFile(currentEntryName)) {
                    try {
                        String parentDir = getDirectoryPath(originalResourcePath);
                        String relativePath = currentEntryName.substring(currentEntryName.lastIndexOf(parentDir));
                        Resource resource = loadZipEntryAsResource(currentEntry, relativePath);
                        if (resource != null) {
                            dirResources.put(relativePath, resource);
                            // 同时添加到补充资源映射，确保后续查找能命中
                            supplementalResources.put(relativePath, resource);
                            loadedCount++;
                        }
                    } catch (Exception e) {
                        logger.debug("缓存目录资源失败: {}", currentEntryName, e);
                    }
                }
            }

            directoryCache.put(dirPath, dirResources);
            logger.info("成功缓存目录 {} 下的 {} 个图片资源", dirPath, loadedCount);

        } catch (Exception e) {
            logger.debug("缓存资源目录失败: {}", entryName, e);
        }
    }

    /**
     * 获取资源所在的目录路径
     */
    private String getDirectoryPath(String path) {
        if (path == null || path.isEmpty()) return "";

        path = path.replace('\\', '/');
        int lastSlashIndex = path.lastIndexOf('/');

        if (lastSlashIndex > 0) {
            return path.substring(0, lastSlashIndex);
        }
        return ""; // 根目录
    }

    /**
     * 增强的ZIP条目查找方法
     */
    private ZipEntry findZipEntry(String normalizedPath) {
        // 1. 直接查找
        ZipEntry entry = epubZipFile.getEntry(normalizedPath);
        if (entry != null) {
            return entry;
        }

        // 2. 宽松匹配：查找以目标路径结尾的条目
        Enumeration<? extends ZipEntry> entries = epubZipFile.entries();
        while (entries.hasMoreElements()) {
            ZipEntry currentEntry = entries.nextElement();
            if (currentEntry.isDirectory()) continue;

            String entryName = currentEntry.getName().replace('\\', '/');

            // 检查条目名称是否以目标路径结尾
            if (entryName.endsWith("/" + normalizedPath)) {
                logger.debug("找到路径匹配的ZIP条目: {} -> {}", entryName, normalizedPath);
                return currentEntry;
            }

            // 检查条目名称是否包含目标路径
            if (entryName.contains(normalizedPath)) {
                logger.debug("找到包含路径的ZIP条目: {} -> {}", entryName, normalizedPath);
                return currentEntry;
            }
        }

        return null;
    }

    /**
     * 加载ZIP条目并创建Resource对象
     */
    private Resource loadZipEntryAsResource(ZipEntry entry, String originalPath) {
        try (InputStream is = epubZipFile.getInputStream(entry)) {
            byte[] data = is.readAllBytes();

            // 创建补充资源，使用原始路径保持一致性
            Resource resource = new Resource(data, originalPath);
            setResourceMediaType(resource, originalPath);

            logger.debug("成功从ZIP包加载资源: {} (大小: {} 字节)",
                    entry.getName(), data.length);
            return resource;

        } catch (Exception e) {
            logger.warn("加载ZIP条目失败: {}", entry.getName(), e);
            return null;
        }
    }

    private String resolveResourcePath(String baseHref, String relativePath) {
        // 简化的路径解析逻辑
        if (relativePath.startsWith("/")) {
            return relativePath.substring(1);
        }
        if (relativePath.startsWith("../") || relativePath.startsWith("./")) {
            // 简单的相对路径解析
            return normalizeResourcePath(baseHref + "/../" + relativePath);
        }
        return relativePath;
    }

    @Override
    public void close() throws IOException {
        if (!parsingExecutor.isShutdown()) {
            ThreadServiceRegistry.unregisterService(parsingExecutor);
            parsingExecutor.shutdownNow();
        }
        if (epubZipFile != null) {
            epubZipFile.close();
        }
        imageCache.clear();
        supplementalResources.clear();
        missingImagePaths.clear();
        pages = null;
        epubBook = null;
    }

    /**
     * 标准化资源路径
     */
    private String normalizeResourcePath(String path) {
        if (path == null || path.isEmpty()) return path;

        String normalized = path;

        // 处理上级目录引用
        while (normalized.startsWith("../")) {
            normalized = normalized.substring(3);
        }

        // 处理当前目录引用
        while (normalized.startsWith("./")) {
            normalized = normalized.substring(2);
        }

        // 处理路径中的多个斜杠
        normalized = normalized.replace("//", "/");

        // 确保不以/开头
        if (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }

        // 如果路径仍然包含上级目录引用，进行更复杂的处理
        if (normalized.contains("../")) {
            String[] parts = normalized.split("/");
            List<String> resultParts = new ArrayList<>();

            for (String part : parts) {
                if (part.equals("..")) {
                    if (!resultParts.isEmpty()) {
                        resultParts.remove(resultParts.size() - 1);
                    }
                } else if (!part.equals(".") && !part.isEmpty()) {
                    resultParts.add(part);
                }
            }

            normalized = String.join("/", resultParts);
        }

        return normalized;
    }

    /**
     * 设置资源媒体类型
     */
    private void setResourceMediaType(Resource resource, String path) {
        String lowerPath = path.toLowerCase();
        if (lowerPath.endsWith(".jpg") || lowerPath.endsWith(".jpeg")) {
            resource.setMediaType(new MediaType("image/jpeg", ""));
        } else if (lowerPath.endsWith(".png")) {
            resource.setMediaType(new MediaType("image/png", ""));
        } else if (lowerPath.endsWith(".gif")) {
            resource.setMediaType(new MediaType("image/gif", ""));
        } else if (lowerPath.endsWith(".webp")) {
            resource.setMediaType(new MediaType("image/webp", ""));
        }
        // 可以继续添加其他格式
    }

    /**
     * 增强的资源查找方法 - 同时检查正式资源和补充资源
     */
    private Resource findResourceByHref(String href) {
        if (epubBook == null) return null;

        // 1. 检查正式资源
        Resource resource = epubBook.getResources().getByHref(href);
        if (resource != null) {
            logger.debug("从正式资源找到: {}", href);
            return resource;
        }

        // 2. 检查补充资源（已加载的）
        Resource supplementalResource = supplementalResources.get(href);
        if (supplementalResource != null) {
            logger.debug("从补充资源找到: {}", href);
            return supplementalResource;
        }

        // 3. 检查目录缓存
        Resource cachedResource = findInDirectoryCache(href);
        if (cachedResource != null) {
            logger.debug("从目录缓存找到: {}", href);
            return cachedResource;
        }

        // 4. 惰性加载：在ZIP包中实时查找
        try {
            if (epubZipFile != null) {
                Resource newResource = loadResourceFromZip(href);
                if (newResource != null) {
                    supplementalResources.put(href, newResource);
                    logger.info("惰性加载并缓存资源: {}", href);
                    return newResource;
                }
            }
        } catch (Exception e) {
            logger.debug("惰性加载资源失败: {}", href, e);
        }

        logger.debug("未找到资源: {}", href);
        return null;
    }

    /**
     * 解析漫画内容（相对简单，主要处理图片）
     */
    private void parseComicContent() {
        List<PageElement> allElements = Collections.synchronizedList(new ArrayList<>());

        // 优先从OPF清单获取图片资源
        List<Resource> imageResources = getAllImageResources();

        // 补充ZIP包中的图片资源
        if (imageResources.isEmpty()) {
            imageResources.addAll(findImagesInZip());
        }

        // 创建图片元素
        for (Resource resource : imageResources) {
            try {
                Image image = new Image(new ByteArrayInputStream(resource.getData()));
                ImageElement imageElement = new ImageElement(image, "");
                allElements.add(imageElement);
            } catch (Exception e) {
                logger.warn("创建漫画图片元素失败: {}", resource.getHref(), e);
            }
        }

        pages = createComicPages(allElements);
    }

    /**
     * 获取所有图片资源
     */
    private List<Resource> getAllImageResources() {
        List<Resource> images = Collections.synchronizedList(new ArrayList<>());
        Map<String, Resource> allResourcesMap = new HashMap<>();
        if (epubBook == null) return images;

        // 构建资源映射表，便于快速查找
        for (Resource resource : epubBook.getResources().getAll()) {
            allResourcesMap.put(resource.getHref(), resource);
        }

        List<SpineReference> refs = epubBook.getSpine().getSpineReferences();

        for (SpineReference ref : refs) {
            extractImagesFromHtml(ref.getResource(), allResourcesMap, images);
        }

        return images;
    }

    /**
     * 从HTML资源中提取图片
     */
    private void extractImagesFromHtml(Resource htmlResource, Map<String, Resource> allResourcesMap, List<Resource> images) {
        try {
            String htmlContent = new String(htmlResource.getData());
            Document doc = Jsoup.parse(htmlContent);

            // 查找所有图片标签
            Elements imgElements = doc.select("img");
            for (Element imgElement : imgElements) {
                String imgSrc = imgElement.attr("src");
                if (!imgSrc.isEmpty()) {
                    // 解析图片路径（处理相对路径）
                    String absoluteImgPath = resolveResourcePath(htmlResource.getHref(), imgSrc);

                    Resource imageResource = allResourcesMap.get(absoluteImgPath);
                    if (isImageResource(imageResource)) {
                        if (!images.contains(imageResource)) {
                            images.add(imageResource);
                            logger.debug("从HTML页面提取图片: {} -> {}", htmlResource.getHref(), absoluteImgPath);
                        }
                    } else {
                        logger.warn("未找到图片资源或资源不是图片: {}", absoluteImgPath);
                    }
                }
            }

            // 同时检查CSS背景图片等其他可能的图片引用方式
            Elements elementsWithBackground = doc.select("[style]");
            for (Element element : elementsWithBackground) {
                String style = element.attr("style");
                extractImagesFromCss(style, htmlResource.getHref(), allResourcesMap,  images);
            }

        } catch (Exception e) {
            logger.error("解析HTML资源失败: {}", htmlResource.getHref(), e);
        }
    }

    /**
     * 从CSS样式中提取图片URL
     */
    private void extractImagesFromCss(String cssContent, String baseHref, Map<String, Resource> allResourcesMap,  List<Resource> images) {
        try {
            // 简单的URL提取正则表达式
            Pattern urlPattern = Pattern.compile("url\\(['\"]?([^'\")]+)['\"]?\\)");
            Matcher matcher = urlPattern.matcher(cssContent);

            while (matcher.find()) {
                String imgUrl = matcher.group(1);
                String absolutePath = resolveResourcePath(baseHref, imgUrl);

                Resource imageResource = allResourcesMap.get(absolutePath);
                if (isImageResource(imageResource)) {
                    if (!images.contains(imageResource)) {
                        images.add(imageResource);
                    }
                }
            }
        } catch (Exception e) {
            logger.warn("CSS图片提取失败: {}", cssContent, e);
        }
    }

    /**
     * 在ZIP包中查找图片资源
     */
    private List<Resource> findImagesInZip() {
        List<Resource> images = new ArrayList<>();
        if (epubZipFile == null) return images;

        Enumeration<? extends ZipEntry> entries = epubZipFile.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (!entry.isDirectory() && isImageFile(entry.getName())) {
                try (InputStream is = epubZipFile.getInputStream(entry)) {
                    byte[] data = is.readAllBytes();
                    Resource resource = new Resource(data, entry.getName());
                    setResourceMediaType(resource, entry.getName());
                    images.add(resource);
                } catch (Exception e) {
                    logger.debug("从ZIP包加载图片失败: {}", entry.getName(), e);
                }
            }
        }
        return images;
    }

    /**
     * 检查是否为图片文件
     */
    private boolean isImageFile(String fileName) {
        String lowerName = fileName.toLowerCase();
        return lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") ||
                lowerName.endsWith(".png") || lowerName.endsWith(".gif") ||
                lowerName.endsWith(".webp") || lowerName.endsWith(".bmp");
    }

    /**
     * 递归提取元素
     */
    private List<PageElement> extractElementsRecursively(Element element, String baseHref) {
        List<PageElement> elements = new ArrayList<>();
        if (element == null) return elements;

        String tagName = element.tagName().toLowerCase();
        String textContent = element.ownText().trim();

        try {
            switch (tagName) {
                case "img":
                    PageElement imgElement = createImageElement(element, baseHref);
                    if (imgElement != null) {
                        elements.add(imgElement);
                    }
                    break;

                case "p":
                case "div":
                case "span":
                    if (!textContent.isEmpty()) {
                        elements.add(createTextElement(textContent, tagName, element));
                    }
                    // 递归处理子元素
                    for (Element child : element.children()) {
                        elements.addAll(extractElementsRecursively(child, baseHref));
                    }
                    break;

                case "h1": case "h2": case "h3": case "h4": case "h5": case "h6":
                    if (!textContent.isEmpty()) {
                        elements.add(createHeadingElement(textContent, tagName, element));
                    }
                    break;

                default:
                    // 递归处理所有子元素
                    for (Element child : element.children()) {
                        elements.addAll(extractElementsRecursively(child, baseHref));
                    }
                    break;
            }
        } catch (Exception e) {
            logger.debug("提取元素失败: {}", tagName, e);
        }

        return elements;
    }

    /**
     * 创建图片元素
     */
    private PageElement createImageElement(Element imgElement, String baseHref) {
        try {
            String src = imgElement.attr("src");
            String alt = imgElement.attr("alt");
            String style = imgElement.attr("style");

            // 解析图片路径
            String absolutePath = resolveImagePath(baseHref, src);
            Image image = loadImage(absolutePath);

            ImageElement imgElem = new ImageElement(image, alt);
            applyImageAttributes(imgElem, imgElement);
            return imgElem;
        } catch (Exception e) {
            logger.warn("创建图片元素失败: {}", imgElement.attr("src"), e);
        }
        return null;
    }

    /**
     * 应用图片属性
     */
    private void applyImageAttributes(ImageElement imgElem, Element imgElement) {
        try {
            // 设置尺寸属性
            String widthAttr = imgElement.attr("width");
            String heightAttr = imgElement.attr("height");

            if (!widthAttr.isEmpty()) {
                imgElem.setWidth(parseCssSize(widthAttr, imgElem.getImage().getWidth()));
            }
            if (!heightAttr.isEmpty()) {
                imgElem.setHeight(parseCssSize(heightAttr, imgElem.getImage().getHeight()));
            }

            // 解析样式
            Map<String, String> styleMap = parseStyleAttributes(imgElement.attr("style"));
            imgElem.setStyle(styleMap);

            // 检测浮动
            imgElem.setFloatPosition(detectFloatPosition(styleMap));

        } catch (Exception e) {
            logger.debug("应用图片属性失败", e);
        }
    }

    /**
     * 解析CSS尺寸
     */
    private double parseCssSize(String value, double defaultValue) {
        try {
            if (value.endsWith("px")) {
                return Double.parseDouble(value.replace("px", ""));
            } else if (value.endsWith("%")) {
                double percent = Double.parseDouble(value.replace("%", "")) / 100.0;
                return defaultValue * percent;
            } else {
                return Double.parseDouble(value);
            }
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * 创建文本元素
     */
    private PageElement createTextElement(String text, String tagName, Element element) {
        TextElement textElem = new TextElement(text, tagName);
        textElem.setStyle(parseStyleAttributes(element.attr("style")));
        return textElem;
    }

    /**
     * 创建标题元素
     */
    private PageElement createHeadingElement(String text, String tagName, Element element) {
        HeadingElement headingElem = new HeadingElement(text, tagName);
        headingElem.setStyle(parseStyleAttributes(element.attr("style")));
        return headingElem;
    }

    /**
     * 解析样式属性
     */
    private Map<String, String> parseStyleAttributes(String style) {
        Map<String, String> styleMap = new HashMap<>();
        if (style == null || style.trim().isEmpty()) return styleMap;

        String[] properties = style.split(";");
        for (String prop : properties) {
            String[] keyValue = prop.split(":");
            if (keyValue.length == 2) {
                styleMap.put(keyValue[0].trim(), keyValue[1].trim());
            }
        }
        return styleMap;
    }

    /**
     * 检测浮动位置
     */
    private FloatPosition detectFloatPosition(Map<String, String> styleMap) {
        String floatValue = styleMap.get("float");
        if ("left".equalsIgnoreCase(floatValue)) return FloatPosition.LEFT;
        return FloatPosition.RIGHT;
    }

    /**
     * 解析图片路径
     */
    private String resolveImagePath(String baseHref, String src) {
        if (src.startsWith("/")) {
            return src.substring(1);
        }

        try {
            java.net.URI baseUri = new java.net.URI(baseHref);
            java.net.URI resolvedUri = baseUri.resolve(src);
            return resolvedUri.getPath();
        } catch (Exception e) {
            return src;
        }
    }

    /**
     * 加载图片（带缓存）
     */
    private Image loadImage(String imagePath) {
        try {
            Resource imageResource = findResourceByHref(imagePath);;
            if (isImageResource(imageResource)) {
                Image image = new Image(new ByteArrayInputStream(imageResource.getData()));
                imageCache.put(imagePath, image);
                return image;
            }
        } catch (Exception e) {
            logger.warn("加载图片失败: {}", imagePath, e);
        }

        return createErrorImage();
    }

    /**
     * 检查是否为图片资源
     */
    private boolean isImageResource(Resource resource) {
        if (resource == null) return false;
        String mediaType = resource.getMediaType().toString().toLowerCase();
        return mediaType.startsWith("image/");
    }

    /**
     * 检查是否为HTML资源
     */
    private boolean isHtmlResource(Resource resource) {
        if (resource == null) return false;
        String mediaType = resource.getMediaType().toString().toLowerCase();
        return mediaType.contains("html") || mediaType.contains("xhtml");
    }

    /**
     * 创建漫画页面（一页一图或左右两页）
     */
    private List<ProcessedPage> createComicPages(List<PageElement> allElements) {
        List<ProcessedPage> comicPages = new ArrayList<>();
        List<PageElement> imageElements = new ArrayList<>();

        // 提取所有图片元素
        for (PageElement element : allElements) {
            if (element instanceof ImageElement) {
                imageElements.add(element);
            }
        }

        // 创建图片页面
        for (PageElement imageElement : imageElements) {
            List<PageElement> pageElements = new ArrayList<>();
            pageElements.add(imageElement);

            // 漫画模式：单页显示
            comicPages.add(new ProcessedPage(pageElements, comicPages.size(), PageType.IMAGE));
        }

        logger.info("创建漫画页面: {}页", comicPages.size());
        return comicPages;
    }

    /**
     * 创建小说页面（智能分页）
     */
    private List<ProcessedPage> createNovelPages(List<PageElement> allElements) {
        List<ProcessedPage> novelPages = new ArrayList<>();
        List<PageElement> currentPageElements = new ArrayList<>();
        int currentPageSize = 0;

        for (PageElement element : allElements) {
            int elementSize = estimateElementSize(element);

            // 分页条件：元素数量或大小超过限制
            if (!currentPageElements.isEmpty() &&
                    (currentPageElements.size() >= MAX_ELEMENTS_PER_PAGE ||
                            currentPageSize + elementSize > MAX_TEXT_LENGTH_PER_PAGE)) {

                novelPages.add(new ProcessedPage(new ArrayList<>(currentPageElements),
                        novelPages.size(), PageType.TEXT));
                currentPageElements.clear();
                currentPageSize = 0;
            }

            currentPageElements.add(element);
            currentPageSize += elementSize;
        }

        // 添加最后一页
        if (!currentPageElements.isEmpty()) {
            novelPages.add(new ProcessedPage(currentPageElements, novelPages.size(), PageType.TEXT));
        }

        logger.info("创建小说页面: {}页", novelPages.size());
        return novelPages;
    }

    /**
     * 估算元素大小
     */
    private int estimateElementSize(PageElement element) {
        if (element instanceof TextElement) {
            return ((TextElement) element).getText().length();
        } else if (element instanceof HeadingElement) {
            return ((HeadingElement) element).getText().length() * 2; // 标题权重更高
        } else if (element instanceof ImageElement) {
            return 1000; // 图片占用较大空间
        }
        return 100;
    }

    @Override
    public Node renderPage(int pageNumber) throws IOException {
        if (pages == null || pageNumber < 0 || pageNumber >= pages.size()) {
            throw new IllegalArgumentException("无效的页码: " + pageNumber);
        }

        currentPage = pageNumber;
        ProcessedPage page = pages.get(pageNumber);

        try {
            if (isComic) {
                return renderComicPage(page);
            } else {
                return renderNovelPage(page);
            }
        } catch (Exception e) {
            logger.error("渲染页面失败: {}", pageNumber, e);
            return createErrorNode("页面渲染错误: " + e.getMessage());
        }
    }

    /**
     * 渲染漫画页面
     */
    private Node renderComicPage(ProcessedPage page) {
        // 漫画页面通常只包含图片
        if (page.elements().isEmpty()) {
            return createErrorNode("空白页面");
        }

        PageElement firstElement = page.elements().get(0);
        if (firstElement instanceof ImageElement imgElem) {
            ImageView imageView = new ImageView(imgElem.getImage());
            imageView.setPreserveRatio(true);
            imageView.setFitHeight(PAGE_HEIGHT * currentScale);

            ScrollPane scrollPane = new ScrollPane(imageView);
            scrollPane.setFitToWidth(true);
            return createPageContainer(scrollPane, page.index());
        }

        return createErrorNode("不支持的页面内容");
    }

    /**
     * 渲染小说页面 - 增强居中布局和间距控制
     */
    private Node renderNovelPage(ProcessedPage page) {
        // 创建主容器，设置居中对齐
        VBox mainContainer = new VBox(10); // 设置元素间距为10像素
        mainContainer.setPadding(new Insets(PAGE_PADDING));
        mainContainer.setAlignment(Pos.TOP_CENTER);
        mainContainer.setMaxWidth(PAGE_WIDTH * currentScale - PAGE_PADDING * 2);

        // 应用缩放
        mainContainer.setScaleX(currentScale);
        mainContainer.setScaleY(currentScale);

        // 处理页面元素
        for (PageElement element : page.elements()) {
            Node node = renderPageElement(element);
            if (node != null) {
                // 特别处理标题元素，确保居中
                if (element instanceof HeadingElement) {
                    applyHeadingCentering(node);
                }
                // 特别处理文本元素，设置合适间距
                else if (element instanceof TextElement) {
                    applyTextSpacing(node);
                }
                mainContainer.getChildren().add(node);
            }
        }

        ScrollPane scrollPane = new ScrollPane(mainContainer);
        scrollPane.setFitToWidth(true);
        scrollPane.setStyle("-fx-background: white;");

        return createPageContainer(scrollPane, page.index());
    }

    /**
     * 应用标题居中样式
     */
    private void applyHeadingCentering(Node node) {
        if (node instanceof Label label) {
            label.setAlignment(Pos.CENTER);
            label.setStyle(label.getStyle() + "-fx-padding: 0 0 10px 0;"); // 底部间距10px
        } else if (node instanceof TextFlow textFlow) {
            textFlow.setTextAlignment(TextAlignment.CENTER);
            textFlow.setStyle("-fx-padding: 0 0 10px 0;");
        }
    }

    /**
     * 应用文本间距样式
     */
    private void applyTextSpacing(Node node) {
        if (node instanceof TextFlow textFlow) {
            textFlow.setStyle("-fx-line-spacing: 5px; -fx-padding: 0 0 5px 0;");
        } else if (node instanceof Label label) {
            label.setStyle("-fx-line-spacing: 5px; -fx-padding: 0 0 5px 0;");
        }
    }

    /**
     * 渲染单个页面元素
     */
    private Node renderPageElement(PageElement element) {
        if (element instanceof ImageElement) {
            return renderImageElement((ImageElement) element);
        } else if (element instanceof TextElement) {
            return renderTextElement((TextElement) element);
        } else if (element instanceof HeadingElement) {
            return renderHeadingElement((HeadingElement) element);
        }
        return null;
    }

    /**
     * 渲染图片元素
     */
    private Node renderImageElement(ImageElement imgElement) {
        try {
            ImageView imageView = new ImageView(imgElement.getImage());
            imageView.setPreserveRatio(true);

            // 根据浮动设置调整图片尺寸
            if (imgElement.getFloatPosition() != FloatPosition.NONE) {
                // 浮动图片使用较小尺寸
                imageView.setFitWidth(IMAGE_MAX_WIDTH * IMAGE_FLOAT_SCALE * currentScale);

                // 添加浮动样式
                imageView.setStyle("-fx-cursor: hand; -fx-border-color: #ddd; -fx-border-width: 1px;");
            } else {
                // 块级图片使用较大尺寸
                imageView.setFitWidth(IMAGE_MAX_WIDTH * currentScale);
            }

            // 设置图片质量
            imageView.setSmooth(true);
            imageView.setCache(true);

            return imageView;

        } catch (Exception e) {
            logger.warn("渲染图片元素失败", e);
            return createErrorNode("图片加载失败");
        }
    }

    /**
     * 渲染文本元素
     */
    private Node renderTextElement(TextElement textElement) {
        TextFlow textFlow = new TextFlow();
        textFlow.setLineSpacing(5); // 行间距5px

        Text text = new Text(textElement.getText());
        text.setFont(Font.font(currentFontFamily, currentFontSize));

        // 根据元素类型设置特定样式和对齐
        switch (textElement.getTagName()) {
            case "p":
                textFlow.setStyle("-fx-text-alignment: justify;");
                textFlow.setPadding(new Insets(0, 0, 10, 0)); // 底部间距10px
                break;
            case "div":
                textFlow.setStyle("-fx-text-alignment: left;");
                textFlow.setPadding(new Insets(0, 0, 10, 0));
                break;
            case "h1": case "h2": case "h3": case "h4": case "h5": case "h6":
                text.setStyle("-fx-font-weight: bold;");
                textFlow.setTextAlignment(TextAlignment.CENTER);
                textFlow.setPadding(new Insets(0, 0, 15, 0)); // 标题底部间距15px
                break;
        }

        textFlow.getChildren().add(text);
        textFlow.setMaxWidth(PAGE_WIDTH - PAGE_PADDING * 2);

        return textFlow;
    }

    /**
     * 渲染标题元素
     */
    private Node renderHeadingElement(HeadingElement headingElement) {
        Label label = new Label(headingElement.getText());

        // 根据标题级别设置样式
        int level = headingElement.getLevel();
        double fontSize = currentFontSize + (6 - level) * 2;

        label.setFont(Font.font(currentFontFamily, FontWeight.BOLD, fontSize));
        label.setStyle("-fx-padding: 10px 0 5px 0; -fx-text-fill: #2c3e50;");
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);

        return label;
    }

    /**
     * 创建页面容器
     */
    private Node createPageContainer(Node content, int pageIndex) {
        VBox container = new VBox();
        container.setStyle("-fx-background-color: white;");

        container.getChildren().addAll(content);
        VBox.setVgrow(content, Priority.ALWAYS);

        return container;
    }

    /**
     * 创建错误节点
     */
    private Node createErrorNode(String message) {
        Label errorLabel = new Label(message);
        errorLabel.setStyle("-fx-text-fill: red; -fx-padding: 20px;");
        return errorLabel;
    }

    /**
     * 创建错误图片
     */
    private Image createErrorImage() {
        // 创建简单的错误占位图
        return new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/error.png")));
    }

    /**
     * 创建错误页面
     */
    private ProcessedPage createErrorPage(String message) {
        List<PageElement> elements = new ArrayList<>();
        elements.add(new ErrorElement(message));
        return new ProcessedPage(elements, 0, PageType.TEXT);
    }

    // BookReader接口实现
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
        return pages != null ? pages.size() : 0;
    }

    @Override
    public int getCurrentPage() {
        return currentPage;
    }

    @Override
    public double getProgress() {
        if (getTotalPages() == 0) return 0.0;
        return (double) (currentPage + 1) / getTotalPages();
    }

    @Override
    public void setZoom(double zoom) {
        this.currentScale = Math.max(0.3, Math.min(3.0, zoom));
    }

    @Override
    public double getZoom() {
        return currentScale;
    }

    @Override
    public void fitToSize(double width, double height) {
        double scaleX = width / PAGE_WIDTH;
        double scaleY = height / PAGE_HEIGHT;
        setZoom(scaleY);
    }

    @Override
    public void resetZoom() {
        setZoom(1.0);
    }

    @Override
    public void setFontSize(double fontSize) {
        this.currentFontSize = Math.max(8.0, Math.min(72.0, fontSize));
    }

    @Override
    public void setFontFamily(String fontFamily) {
        this.currentFontFamily = fontFamily != null ? fontFamily : "Microsoft YaHei, sans-serif";
    }

    @Override
    public Collection getBookInfo() {
        return collection;
    }

    @Override
    public void getBookInfo(File file, Collection collection) throws IOException {
        try (FileInputStream epubFile = new FileInputStream(file)) {
            EpubReader epubReader = new EpubReader();
            epubBook = epubReader.readEpub(epubFile);

            extractMetadata(file, collection);

            boolean typeDetected = detectContentTypeWithDepth();

            if(!typeDetected) logger.debug("资源可能无效");

            if(isComic) collection.setCategory("comic");
            else collection.setCategory("novel");
        }
    }

    private void extractMetadata(File file, Collection collection) throws IOException {
        Metadata metadata = epubBook.getMetadata();
        collection.setTitle(getBookTitle(metadata));
        collection.setAuthor(getBookAuthor(metadata));
        collection.setFilePath(file.getAbsolutePath());
        collection.setFileType(metadata.getFormat());
        collection.setFileSize(file.length());
        collection.setDescription(metadata.getDescriptions().toString());
        collection.setLanguage(metadata.getLanguage());
        collection.setIdentifier(metadata.getIdentifiers().toString());
        collection.setPublisher(metadata.getPublishers().toString());
        collection.setCoverImage(epubBook.getCoverImage().getData());
    }

    private String getBookTitle(Metadata metadata) {
        return metadata.getTitles() != null && !metadata.getTitles().isEmpty() ?
                metadata.getFirstTitle() : "未知标题";
    }

    private String getBookAuthor(Metadata metadata) {
        if (metadata.getAuthors() != null && !metadata.getAuthors().isEmpty()) {
            StringBuilder authors = new StringBuilder();
            for (Author author : metadata.getAuthors()) {
                if (!authors.isEmpty()) authors.append(", ");
                authors.append(author.getFirstname()).append(" ").append(author.getLastname());
            }
            return authors.toString();
        }
        return "未知作者";
    }

    // 内部类和枚举
    private enum PageType { TEXT, IMAGE, MIXED }
    private enum FloatPosition { LEFT, RIGHT, NONE }

    private record ProcessedPage(List<PageElement> elements, int index, PageType pageType) { }

    @Data
    private abstract static class PageElement {
        protected Map<String, String> style;
        protected FloatPosition floatPosition = FloatPosition.NONE;
    }

    @Getter
    private static class ImageElement extends PageElement {
        private final Image image;
        private final String altText;
        @Setter
        private double width;
        @Setter
        private double height;

        public ImageElement(Image image, String altText) {
            this.image = image;
            this.altText = altText;
            if (image != null) {
                this.width = image.getWidth();
                this.height = image.getHeight();
            }
        }

    }

    @Getter
    private static class TextElement extends PageElement {
        private final String text;
        private final String tagName;

        public TextElement(String text, String tagName) {
            this.text = text;
            this.tagName = tagName;
        }

    }

    @Getter
    private static class HeadingElement extends TextElement {
        private final int level;

        public HeadingElement(String text, String tagName) {
            super(text, tagName);
            this.level = Integer.parseInt(tagName.substring(1));
        }

    }

    @Getter
    private static class ErrorElement extends PageElement {
        private final String errorMessage;

        public ErrorElement(String errorMessage) {
            this.errorMessage = errorMessage;
        }

    }
}