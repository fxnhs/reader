module com.example.workshoplibrary {
    requires javafx.controls;
    requires javafx.graphics;
    requires javafx.fxml;
    requires static lombok;
    requires java.sql;
    requires org.slf4j;
    requires org.apache.pdfbox;
    requires java.desktop;
    requires javafx.swing;
    requires epublib.core;
    requires org.jsoup;
    requires java.rmi;
    requires okhttp3;
    requires com.fasterxml.jackson.databind;
    requires annotations;
    requires com.google.zxing;
    requires java.prefs;
    requires com.fasterxml.jackson.datatype.jsr310;
    requires org.apache.commons.codec;
    requires org.kordamp.ikonli.javafx;

    requires com.google.zxing.javase;

    // 图标库
    requires org.kordamp.ikonli.core;
    requires org.kordamp.ikonli.fontawesome;
    requires javafx.web;

    opens com.example.workshoplibrary to javafx.fxml;
    opens com.example.workshoplibrary.controller to javafx.fxml;
    opens com.example.workshoplibrary.model to javafx.fxml;
    opens com.example.workshoplibrary.component to javafx.fxml;
    opens com.example.workshoplibrary.config to com.fasterxml.jackson.databind;
    opens com.example.workshoplibrary.dto to com.fasterxml.jackson.databind;
    opens com.example.workshoplibrary.common to com.fasterxml.jackson.databind;

    exports com.example.workshoplibrary;
    exports com.example.workshoplibrary.controller;
    exports com.example.workshoplibrary.model;
    exports com.example.workshoplibrary.factory;
    exports com.example.workshoplibrary.component;
    exports com.example.workshoplibrary.dto;
    exports  com.example.workshoplibrary.common;
    exports  com.example.workshoplibrary.model.type;
    exports com.example.workshoplibrary.config;
    exports com.example.workshoplibrary.service;
    exports com.example.workshoplibrary.reader;
}