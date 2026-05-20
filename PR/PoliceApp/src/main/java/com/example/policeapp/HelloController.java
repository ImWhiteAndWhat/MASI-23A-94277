package com.example.policeapp;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.io.*;
import java.net.Socket;

public class HelloController {

    @FXML private VBox loginPane, buttonsBox, reportBox, contentBox, messagingBox, problemReportBox, managementBox, policemanActionsBox;
    @FXML private TextField usernameField, licensePlateField, checkUserField, newUserField, fineAmountField, reasonField, driverIdField, penaltyPointsField, checkDriverIdField;
    @FXML private PasswordField passwordField, newPasswordField;
    @FXML private Label statusLabel;
    @FXML private Button logoutButton;
    @FXML private TextArea reportTextArea, messageTextArea, problemReportTextArea;
    @FXML private ComboBox<String> recipientComboBox, newRoleField;
    @FXML private ListView<String> messagesListView;

    private String currentUser;

    @FXML protected void onLoginClicked() {
        String user = usernameField.getText(), pass = passwordField.getText();
        String response = sendCommand("LOGIN " + user + " " + pass);

        if (response.startsWith("SUCCESS:")) {
            String role = response.split(":")[1];
            currentUser = user;
            statusLabel.setText("Zalogowany jako: " + role);
            loginPane.setVisible(false);
            contentBox.setVisible(true);
            messagingBox.setVisible(true);
            loadRecipients();
            setupUIForRole(role);
            loadMessages();
        } else statusLabel.setText(response);
    }

    @FXML protected void onLogoutClicked() {
        statusLabel.setText(sendCommand("LOGOUT " + currentUser));
        loginPane.setVisible(true);
        contentBox.setVisible(false);
        clearAllFields();
    }

    @FXML protected void onSaveReportClicked() {
        if (!isValid("Raport nie może być pusty!", reportTextArea.getText())) return;
        statusLabel.setText(sendCommand("SAVE_REPORT " + currentUser + " " + reportTextArea.getText().replace(" ", "_")));
        reportTextArea.clear();
    }

    @FXML protected void addUser() {
        if (newRoleField.getItems().isEmpty()) newRoleField.getItems().addAll("man", "chief");
        String role = newRoleField.getValue();
        if (!isValid("Uzupełnij wszystkie pola!", newUserField.getText(), newPasswordField.getText(), role)) return;
        statusLabel.setText(sendCommand("ADD_USER " + currentUser + " " + newUserField.getText() + " " + newPasswordField.getText() + " " + role));
        clearAllFields();
    }

    @FXML protected void removeUser() {
        if (!isValid("Wpisz nazwę użytkownika!", newUserField.getText())) return;
        statusLabel.setText(sendCommand("REMOVE_USER " + currentUser + " " + newUserField.getText()));
        clearAllFields();
    }

    @FXML void issuePenaltyTicket() {
        if (!isValid("Uzupełnij wszystkie pola!", driverIdField.getText(), penaltyPointsField.getText(), fineAmountField.getText(), reasonField.getText())) return;
        statusLabel.setText(sendCommand("ISSUE_TICKET " + currentUser + " " + driverIdField.getText() + " " + penaltyPointsField.getText() + " " + fineAmountField.getText() + " " + reasonField.getText().replace(" ", "_")));
        clearAllFields();
    }

    @FXML protected void onCheckDriverClicked() {
        if (!isValid("Wprowadź ID kierowcy!", checkDriverIdField.getText())) return;
        statusLabel.setText(sendCommand("CHECK_DRIVER " + currentUser + " " + checkDriverIdField.getText()));
        checkDriverIdField.clear();
    }

    @FXML protected void onSendMessageClicked() {
        String recipient = recipientComboBox.getValue();
        if (!isValid("Uzupełnij odbiorcę i wiadomość!", recipient, messageTextArea.getText())) return;
        statusLabel.setText(sendCommand("SEND_MSG " + currentUser + " " + recipient + " " + messageTextArea.getText().replace(" ", "_")));
        messageTextArea.clear();
        loadMessages();
    }

    @FXML protected void onCheckLicensePlateClicked() {
        if (!isValid("Wprowadź numer!", licensePlateField.getText())) return;
        statusLabel.setText(sendCommand("CHECK_PLATE " + currentUser + " " + licensePlateField.getText()));
        licensePlateField.clear();
    }

    @FXML protected void onCheckUserClicked() {
        if (!isValid("Wprowadź nazwę użytkownika!", checkUserField.getText())) return;
        statusLabel.setText(sendCommand("CHECK_USER " + currentUser + " " + checkUserField.getText()));
        checkUserField.clear();
    }

    @FXML protected void onRefreshMessagesClicked() {
        loadMessages();
        statusLabel.setText("Wiadomości odświeżone");
    }

    @FXML protected void onReportProblemClicked() {
        if (!isValid("Opis nie może być pusty!", problemReportTextArea.getText())) return;
        statusLabel.setText(sendCommand("REPORT_PROBLEM " + currentUser + " " + problemReportTextArea.getText().replace(" ", "_")));
        problemReportTextArea.clear();
    }

    private String sendCommand(String cmd) {
        try (Socket s = new Socket("localhost", 5556);
             PrintWriter out = new PrintWriter(s.getOutputStream(), true);
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()))) {
            out.println(cmd);
            String response = in.readLine();
            return response != null ? response : "ERROR: Serwer nie przysłał odpowiedzi.";
        } catch (IOException e) { return "ERROR: Błąd połączenia z serwerem."; }
    }

    private void setupUIForRole(String role) {
        problemReportBox.setVisible(true);
        boolean isChief = "chief".equals(role);
        managementBox.setVisible(isChief);
        policemanActionsBox.setVisible(true);
        reportBox.setVisible(true);
        logoutButton.setVisible(true);
    }

    private void loadRecipients() {
        String res = sendCommand("GET_USERS " + currentUser);
        if (res.startsWith("SUCCESS:")) {
            recipientComboBox.getItems().setAll(res.substring(8).split(","));
        }
    }

    private void loadMessages() {
        String res = sendCommand("GET_MSGS " + currentUser);
        if (res.startsWith("SUCCESS:") && res.length() > 8) {
            messagesListView.getItems().setAll(res.substring(8).split(";;"));
        } else messagesListView.getItems().clear();
    }

    private void clearAllFields() {
        newUserField.clear(); newPasswordField.clear(); newRoleField.getSelectionModel().clearSelection();
        driverIdField.clear(); penaltyPointsField.clear(); fineAmountField.clear(); reasonField.clear();
        usernameField.clear(); passwordField.clear(); reportTextArea.clear(); messageTextArea.clear();
    }

    private boolean isValid(String errorMsg, String... fields) {
        for (String f : fields) if (f == null || f.trim().isEmpty()) {
            statusLabel.setText(errorMsg); return false;
        }
        return true;
    }
}