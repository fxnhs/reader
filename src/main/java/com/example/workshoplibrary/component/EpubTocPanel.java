package com.example.workshoplibrary.component;

import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import lombok.Setter;
import nl.siegmann.epublib.domain.TOCReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * EPUB目录导航组件
 */
@Setter
public class EpubTocPanel extends TreeView<String> {
    private static final Logger logger = LoggerFactory.getLogger(EpubTocPanel.class);
    private TocSelectionListener selectionListener;

    public EpubTocPanel() {
        setPrefWidth(300);
        setStyle("-fx-background-color: #f5f5f5;");

        // 处理目录项选择事件
        getSelectionModel().selectedItemProperty().addListener(
                (observable, oldValue, newValue) -> {
                    if (newValue != null && selectionListener != null) {
                        selectionListener.onChapterSelected(newValue.getValue());
                    }
                }
        );
    }

    /**
     * 加载目录结构
     */
    public void loadTableOfContents(List<TOCReference> tocReferences) {
        TreeItem<String> rootItem = new TreeItem<>("目录");
        rootItem.setExpanded(true);

        for (TOCReference tocRef : tocReferences) {
            TreeItem<String> chapterItem = createTocItem(tocRef);
            rootItem.getChildren().add(chapterItem);
        }

        setRoot(rootItem);
        setShowRoot(false);
        logger.info("目录加载完成，共 {} 个章节", tocReferences.size());
    }

    private TreeItem<String> createTocItem(TOCReference tocRef) {
        TreeItem<String> item = new TreeItem<>(tocRef.getTitle());

        // 递归处理子章节
        for (TOCReference childRef : tocRef.getChildren()) {
            item.getChildren().add(createTocItem(childRef));
        }

        return item;
    }

    public interface TocSelectionListener {
        void onChapterSelected(String chapterTitle);
    }
}
