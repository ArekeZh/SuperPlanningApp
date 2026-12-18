module com.example.superplanningapp {
    requires javafx.controls;
    requires javafx.media;
    requires java.net.http;
    requires java.prefs;
    requires java.sql;

    requires com.zaxxer.hikari;
    requires io.github.cdimascio.dotenv.java;
    requires jbcrypt;
    requires org.json;
    requires org.postgresql.jdbc;

    exports com.example.superplanningapp to javafx.graphics;
}
