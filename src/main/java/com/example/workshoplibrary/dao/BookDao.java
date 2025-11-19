package com.example.workshoplibrary.dao;

import com.example.workshoplibrary.model.Collection;

import java.util.List;
import java.util.Optional;

public interface BookDao {
    boolean addBook(Collection collection);
    boolean updateBook(Collection collection);
    boolean deleteBook(Integer bookId);
    Optional<Collection> getBookById(Integer bookId);
    Optional<Collection> getBookByPath(String filePath);
    List<Collection> getAllBooks();
    List<Collection> getFavoriteBooks();
    List<Collection> getRecentBooks(int limit);
    boolean updateReadingProgress(Integer bookId, Integer currentPage, Double progress);
    boolean setFavorite(Integer bookId, boolean isFavorite);
    List<Collection> searchBooks(String keyword);
}
