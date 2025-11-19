package com.example.workshoplibrary.model;

import lombok.Data;

@Data
public class ReaderState {
    private double zoomLevel;
    private int currentPage;
    private boolean autoScrollEnabled;
    private double autoScrollSpeed;
    private boolean compactMode;
}
