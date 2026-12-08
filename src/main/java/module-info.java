module org.example.javamessenger {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires mysql.connector.j;


    opens org.example.javamessenger to javafx.fxml;
    opens org.example.javamessenger.controllers to javafx.fxml;
    exports org.example.javamessenger;
    exports org.example.javamessenger.controllers;
    exports org.example.javamessenger.utils;
    opens org.example.javamessenger.utils to javafx.fxml;
    exports org.example.javamessenger.database;
    opens org.example.javamessenger.database to javafx.fxml;
    exports org.example.javamessenger.dao;
    exports org.example.javamessenger.model;
    exports org.example.javamessenger.auth;
    exports org.example.javamessenger.server;
    exports org.example.javamessenger.client;
}
