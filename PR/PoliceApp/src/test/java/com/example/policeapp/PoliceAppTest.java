package com.example.policeapp;

import org.junit.jupiter.api.*;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PoliceAppTest {
    private UserManager userManager;
    private DriverManager driverManager;
    private MessageManager messageManager;
    private final PrintStream originalOut = System.out;
    private ByteArrayOutputStream outputStream;

    @BeforeEach
    void setUp() throws Exception {
        userManager = new UserManager();
        driverManager = new DriverManager();
        messageManager = new MessageManager();

        //tymczasowe pliki testowe
        Files.write(Paths.get("accounts.txt"),
                List.of("test_user,test_pass,man", "test_chief,chief_pass,chief"));
        Files.write(Paths.get("drivers.txt"),
                List.of("123,Test,Driver,no,0"));

        outputStream = new ByteArrayOutputStream();
        System.setOut(new PrintStream(outputStream));

        userManager.loadAccounts();
        driverManager.loadDrivers();
        messageManager.loadMessages();
    }

    @AfterEach
    void tearDown() throws Exception {
        System.setOut(originalOut);
        // Usuń
        Files.deleteIfExists(Paths.get("accounts.txt"));
        Files.deleteIfExists(Paths.get("drivers.txt"));
        Files.deleteIfExists(Paths.get("messages.txt"));
    }

    // Test singleton
    @Test
    void testSingletonLikeBehavior() {
        UserManager anotherInstance = new UserManager();
        assertNotSame(userManager, anotherInstance, "Nie jest to prawdziwy Singleton, ale menedżer tworzony tylko raz w AuthServer");
    }

    // Test Command
    @Test
    void testCommandPatternInLogin() {
        PrintWriterMock output = new PrintWriterMock();
        userManager.login(new String[]{"LOGIN", "test_user", "test_pass"}, output);
        assertEquals("SUCCESS:man", output.getLastResponse(), "Komenda LOGIN powinna zwrócić sukces");
    }

    // Test Facade
    @Test
    void testFacadePattern() {
        AuthServer server = new AuthServer();
        assertNotNull(server, "AuthServer działa jako fasad dla złożonego systemu");
        assertTrue(outputStream.toString().contains("Kierowcy załadowani"), "Powinien logować inicjalizację");
    }

    // Testy UserManager
    @Test
    void testUserLoginSuccess() {
        PrintWriterMock output = new PrintWriterMock();
        userManager.login(new String[]{"LOGIN", "test_user", "test_pass"}, output);
        assertTrue(userManager.isUserLoggedIn("test_user"), "Użytkownik powinien być zalogowany");
    }

    @Test
    void testUserLoginFailure() {
        PrintWriterMock output = new PrintWriterMock();
        userManager.login(new String[]{"LOGIN", "test_user", "wrong_pass"}, output);
        assertEquals("ERROR:Niepoprawne dane logowania", output.getLastResponse());
    }

    // Testy DriverManager
    @Test
    void testCheckDriverWithWarrant() throws Exception {
        // robimy jakiegos testowego kierowce z nakazem
        Files.write(Paths.get("drivers.txt"),
                List.of("456,poszukiwany,gangus,yes,99"));
        driverManager.loadDrivers();

        // logujemy sie jako glina
        PrintWriterMock loginOutput = new PrintWriterMock();
        userManager.login(new String[]{"LOGIN", "test_user", "test_pass"}, loginOutput);
        assertEquals("SUCCESS:man", loginOutput.getLastResponse());

        // sprawdzamy dziada
        PrintWriterMock output = new PrintWriterMock();
        driverManager.checkDriver(new String[]{"CHECK_DRIVER", "test_user", "456"}, output, userManager);

        // patrzymy co jest
        String response = output.getLastResponse();
        assertTrue(response.contains("OSTRZEŻENIE") || response.contains("nakaz aresztowania"),
                "Powinien zwrócić ostrzeżenie o nakazie. Otrzymano: " + response);
    }

    // Testy MessageManager
    @Test
    void testMessageSending() {
        // Logowanie użytkownika - bo inaczej nie wyslemy
        PrintWriterMock loginOutput = new PrintWriterMock();
        userManager.login(new String[]{"LOGIN", "test_user", "test_pass"}, loginOutput);

        // Wysłanie wiadomości - sprawdzamy czy nie ma wyjatku
        PrintWriterMock output = new PrintWriterMock();
        assertDoesNotThrow(() -> {
            messageManager.sendMessage(new String[]{"SEND_MSG", "test_user", "test_chief", "Test_message"},
                    output, userManager);
        }, "Wysłanie wiadomości nie powinno rzucać wyjątku");

        // sprawdzenie czy jest powodzenie całej tajnej operacji
        assertTrue(output.getLastResponse().startsWith("SUCCESS"),
                "Odpowiedź powinna zaczynać się od SUCCESS");
    }

    // szablon dla print writera
    static class PrintWriterMock extends PrintWriter {
        private String lastResponse;

        public PrintWriterMock() {
            super(new ByteArrayOutputStream());
        }

        @Override
        public void println(String x) {
            lastResponse = x;
        }

        public String getLastResponse() {
            return lastResponse;
        }
    }
}