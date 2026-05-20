module com.example.policeapp {
    requires javafx.controls;
    requires javafx.fxml;


    opens com.example.policeapp to javafx.fxml;
    exports com.example.policeapp;
}