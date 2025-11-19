package com.example.workshoplibrary.factory;

import com.example.workshoplibrary.reader.BookReader;
import com.example.workshoplibrary.reader.impl.PdfBookReader;
import com.example.workshoplibrary.reader.impl.TextBookReader;
import com.example.workshoplibrary.reader.impl.UnifiedEpubReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.Map;

/**
 * 阅读器工厂 - 根据文件类型创建相应的阅读器[9](@ref)
 */
public class ReaderFactory {
    private static final Logger logger = LoggerFactory.getLogger(ReaderFactory.class);

    private static final Map<String, Class<? extends BookReader>> readerRegistry = new HashMap<>();

    static {
        // 注册支持的文件类型
        registerReader("pdf", PdfBookReader.class);
        registerReader("txt", TextBookReader.class);
        registerReader("java", TextBookReader.class);
        registerReader("xml", TextBookReader.class);
        registerReader("json", TextBookReader.class);
        registerReader("epub", UnifiedEpubReader.class);
    }

    public static void registerReader(String fileExtension, Class<? extends BookReader> readerClass) {
        readerRegistry.put(fileExtension.toLowerCase(), readerClass);
    }

    public static BookReader createReader(File file) {
        if (file == null || !file.exists() || !file.isFile()) {
            throw new IllegalArgumentException("文件不存在或不是有效文件: " + file);
        }

        String extension = getFileExtension(file.getName());
        Class<? extends BookReader> readerClass = readerRegistry.get(extension.toLowerCase());

        if (readerClass == null) {
            throw new UnsupportedOperationException("不支持的文件格式: " + extension);
        }

        try {
            BookReader reader = readerClass.getDeclaredConstructor().newInstance();
            logger.info("创建阅读器: {} for {}", readerClass.getSimpleName(), file.getName());
            return reader;
        } catch (InstantiationException | IllegalAccessException e) {
            logger.error("创建阅读器失败: {}", readerClass.getSimpleName(), e);
            throw new RuntimeException("无法创建阅读器实例", e);
        } catch (InvocationTargetException | NoSuchMethodException e) {
            throw new RuntimeException(e);
        }
    }

    public static boolean isFormatSupported(String filename) {
        String extension = getFileExtension(filename);
        return readerRegistry.containsKey(extension.toLowerCase());
    }

    public static String getFileExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        if (lastDot > 0 && lastDot < filename.length() - 1) {
            return filename.substring(lastDot + 1);
        }
        return "";
    }

    /**
     * 检查文件是否为有效的EPUB文件
     */
    public static boolean isValidEpub(File file) {
        if (!file.getName().toLowerCase().endsWith(".epub")) {
            return false;
        }

        try (java.util.zip.ZipFile zipFile = new java.util.zip.ZipFile(file)) {
            // 检查是否包含必要的EPUB文件
            return zipFile.getEntry("mimetype") != null &&
                    zipFile.getEntry("META-INF/container.xml") != null;
        } catch (Exception e) {
            logger.warn("文件不是有效的EPUB格式: {}", file.getName());
            return false;
        }
    }

    public static String[] getSupportedFormats() {
        return readerRegistry.keySet().toArray(new String[0]);
    }
}
