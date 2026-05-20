package com.example.policeapp;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class SimpleAuthServer {
    public static void main(String[] args) { new AuthServer().start(); }
}

class AuthServer {
    private final UserManager userManager = new UserManager();
    private final DriverManager driverManager = new DriverManager();
    private final MessageManager messageManager = new MessageManager();
    private final LicensePlateManager plateManager = new LicensePlateManager();

    public void start() {
        userManager.loadAccounts(); messageManager.loadMessages();
        driverManager.loadDrivers(); plateManager.loadLicensePlates();

        try (ServerSocket serverSocket = new ServerSocket(5556)) {
            System.out.println("Serwer uruchomiony na porcie 5556");
            while (true) {
                Socket socket = serverSocket.accept();
                new Thread(() -> handleClient(socket)).start();
            }
        } catch (IOException e) { e.printStackTrace(); }
    }

    private void handleClient(Socket socket) {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true)) {

            String request = in.readLine();
            if (request == null || request.isEmpty()) { out.println("ERROR:Pusta komenda"); return; }

            String[] t = request.split("\\s+");
            switch (t[0].toUpperCase()) {
                case "LOGIN" -> userManager.login(t, out);
                case "LOGOUT" -> userManager.logout(t, out);
                case "ADD_USER" -> userManager.addUser(t, out);
                case "REMOVE_USER" -> userManager.removeUser(t, out);
                case "CHECK_USER" -> userManager.checkUser(t, out);
                case "GET_USERS" -> messageManager.getUsers(t, out, userManager);
                case "SEND_MSG" -> messageManager.sendMessage(t, out, userManager);
                case "GET_MSGS" -> messageManager.getMessages(t, out);
                case "CHECK_DRIVER" -> driverManager.checkDriver(t, out, userManager);
                case "CHECK_PLATE" -> plateManager.checkLicensePlate(t, out, userManager);
                case "ISSUE_TICKET" -> new TicketManager(driverManager).issueTicket(t, out, userManager);
                case "SAVE_REPORT" -> new ReportManager().saveReport(t, out, userManager);
                case "REPORT_PROBLEM" -> new ProblemManager().reportProblem(t, out, userManager);
                default -> out.println("ERROR:Nieznane polecenie");
            }
        } catch (Exception e) { e.printStackTrace(); }
    }
}

class FileUtil {
    static void writeOrAppend(String file, String data, boolean append) {
        try {
            Files.writeString(Paths.get(System.getProperty("user.dir"), file), data + "\n",
                    StandardOpenOption.CREATE, append ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) { System.out.println("Błąd zapisu do: " + file); }
    }
    static List<String> readLines(String file) {
        Path p = Paths.get(System.getProperty("user.dir"), file);
        try { return Files.exists(p) ? Files.readAllLines(p) : new ArrayList<>(); }
        catch (IOException e) { return new ArrayList<>(); }
    }
}

class UserManager {
    private final Map<String, String> passwords = new ConcurrentHashMap<>();
    private final Map<String, String> roles = new ConcurrentHashMap<>();
    private final Map<String, Boolean> loggedIn = new ConcurrentHashMap<>();

    public void loadAccounts() {
        List<String> lines = FileUtil.readLines("accounts.txt");
        if (lines.isEmpty()) {
            FileUtil.writeOrAppend("accounts.txt", "police_man,password123,man\npolice_chief,chiefpassword,chief", false);
            lines = FileUtil.readLines("accounts.txt");
        }
        for (String line : lines) {
            String[] p = line.split(",");
            if (p.length == 3) { passwords.put(p[0], p[1]); roles.put(p[0], p[2]); loggedIn.put(p[0], false); }
        }
    }

    public boolean auth(String u, PrintWriter out) {
        if (!loggedIn.getOrDefault(u, false)) { out.println("ERROR:Niezalogowany"); return false; }
        return true;
    }

    public boolean authChief(String[] t, PrintWriter out) {
        if (t.length < 3 || !auth(t[1], out)) {
            if (t.length < 3) out.println("ERROR:Zły format żądania");
            return false;
        }
        if (!"chief".equals(roles.get(t[1]))) { out.println("ERROR:Brak uprawnień"); return false; }
        return true;
    }

    public void login(String[] t, PrintWriter out) {
        if (t.length == 3 && t[2].equals(passwords.get(t[1]))) {
            loggedIn.put(t[1], true); out.println("SUCCESS:" + roles.get(t[1]));
        } else out.println("ERROR:Błędne dane");
    }

    public void logout(String[] t, PrintWriter out) {
        if (t.length > 1 && loggedIn.getOrDefault(t[1], false)) {
            loggedIn.put(t[1], false); out.println("SUCCESS:Wylogowano");
        } else out.println("ERROR:Niezalogowany");
    }

    public void addUser(String[] t, PrintWriter out) {
        if (!authChief(t, out)) return;
        if (t.length < 5) { out.println("ERROR:Uzupełnij dane"); return; }
        if (passwords.containsKey(t[2])) { out.println("ERROR:Użytkownik istnieje"); return; }
        passwords.put(t[2], t[3]); roles.put(t[2], t[4]); loggedIn.put(t[2], false);
        saveAccounts(); out.println("SUCCESS:Dodano " + t[2]);
    }

    public void removeUser(String[] t, PrintWriter out) {
        if (!authChief(t, out)) return;
        if (t.length < 3 || !passwords.containsKey(t[2])) { out.println("ERROR:Błąd operacji"); return; }
        passwords.remove(t[2]); roles.remove(t[2]); loggedIn.remove(t[2]);
        saveAccounts(); out.println("SUCCESS:Usunięto " + t[2]);
    }

    public void checkUser(String[] t, PrintWriter out) {
        if (!authChief(t, out)) return;
        if (t.length < 3 || !passwords.containsKey(t[2])) { out.println("ERROR:Błąd operacji"); return; }
        out.println("SUCCESS:Użytkownik: " + t[2] + ", Rola: " + roles.get(t[2]) + ", Status: " + (loggedIn.get(t[2]) ? "zalogowany" : "wylogowany"));
    }

    private void saveAccounts() {
        StringBuilder sb = new StringBuilder();
        passwords.forEach((u, p) -> sb.append(u).append(",").append(p).append(",").append(roles.get(u)).append("\n"));
        FileUtil.writeOrAppend("accounts.txt", sb.toString().trim(), false);
    }

    public Set<String> getAllUsernames() { return passwords.keySet(); }
    public boolean userExists(String u) { return passwords.containsKey(u); }
    public String getRole(String u) { return roles.get(u); }
}

record Driver(String id, String name, String surname, boolean hasWarrant, int points) {}

class DriverManager {
    private final Map<String, Driver> drivers = new ConcurrentHashMap<>();

    public void loadDrivers() {
        List<String> lines = FileUtil.readLines("drivers.txt");
        if (lines.isEmpty()) {
            FileUtil.writeOrAppend("drivers.txt", "123456789,Jan,Kowalski,no,0\n987654321,Aleksandra,Nowak,yes,12", false);
            lines = FileUtil.readLines("drivers.txt");
        }
        for (String l : lines) {
            String[] p = l.split(",");
            if (p.length == 5) drivers.put(p[0], new Driver(p[0], p[1], p[2], p[3].equals("yes"), Integer.parseInt(p[4])));
        }
    }

    public void checkDriver(String[] t, PrintWriter out, UserManager um) {
        if (t.length != 3 || !um.auth(t[1], out)) {
            if (t.length != 3) out.println("ERROR:Zły format");
            return;
        }
        Driver d = drivers.get(t[2]);
        if (d == null) { out.println("ERROR:Brak kierowcy"); return; }
        out.println("SUCCESS:" + (d.hasWarrant() ? "OSTRZEŻENIE: Nakaz aresztowania dla " : "Czysty: ") + d.name() + " " + d.surname());
    }

    public Driver getDriver(String id) { return drivers.get(id); }
    public void updateDriverPoints(String id, int pts) {
        Driver old = drivers.get(id);
        if (old != null) {
            drivers.put(id, new Driver(old.id(), old.name(), old.surname(), old.hasWarrant(), pts));
            StringBuilder sb = new StringBuilder();
            drivers.values().forEach(d -> sb.append(d.id()).append(",").append(d.name()).append(",").append(d.surname()).append(",").append(d.hasWarrant()?"yes":"no").append(",").append(d.points()).append("\n"));
            FileUtil.writeOrAppend("drivers.txt", sb.toString().trim(), false);
        }
    }
}

class MessageManager {
    private final Map<String, List<String>> msgs = new ConcurrentHashMap<>();

    public void loadMessages() {
        msgs.clear();
        for (String l : FileUtil.readLines("messages.txt")) {
            String[] p = l.split(",", 4);
            if (p.length == 4) {
                msgs.computeIfAbsent(p[2], k -> new ArrayList<>()).add(p[1] + ": " + p[3].replace("_", " "));
            }
        }
    }

    public void getUsers(String[] t, PrintWriter out, UserManager um) {
        if (t.length != 2 || !um.auth(t[1], out)) {
            if (t.length != 2) out.println("ERROR:Zły format");
            return;
        }
        List<String> users = new ArrayList<>(um.getAllUsernames()); users.remove(t[1]);
        out.println("SUCCESS:" + String.join(",", users));
    }

    public void sendMessage(String[] t, PrintWriter out, UserManager um) {
        if (t.length < 4 || !um.auth(t[1], out) || !um.userExists(t[2])) { out.println("ERROR:Błąd wysyłania lub nieznany użytkownik"); return; }
        String content = t[3];


        FileUtil.writeOrAppend("messages.txt", LocalDateTime.now() + "," + t[1] + "," + t[2] + "," + content, true);
        msgs.computeIfAbsent(t[2], k -> new ArrayList<>()).add(t[1] + ": " + content.replace("_", " "));
        out.println("SUCCESS:Wysłano");
    }

    public void getMessages(String[] t, PrintWriter out) {
        if (t.length != 2) { out.println("ERROR:Format żądania"); return; }
        out.println("SUCCESS:" + String.join(";;", msgs.getOrDefault(t[1], Collections.emptyList())));
    }
}

class LicensePlateManager {
    public void loadLicensePlates() {
        if (FileUtil.readLines("plates.txt").isEmpty()) {
            FileUtil.writeOrAppend("plates.txt", "ABC1234,yes,Skradziony W-wa\nXYZ9876,no,\nGDA5432,yes,Skradziony Gdańsk", false);
        }
    }

    public void checkLicensePlate(String[] t, PrintWriter out, UserManager um) {
        if (t.length != 3 || !um.auth(t[1], out)) {
            if (t.length != 3) out.println("ERROR:Zły format");
            return;
        }
        for (String plate : FileUtil.readLines("plates.txt")) {
            String[] p = plate.split(",", 3);
            if (p[0].equalsIgnoreCase(t[2])) {
                out.println("yes".equals(p[1]) ? "OSTRZEŻENIE: Skradziony! " + (p.length > 2 ? p[2] : "") : "SUCCESS:Czysty");
                return;
            }
        }
        out.println("SUCCESS:Czysty");
    }
}

class ReportManager {
    public void saveReport(String[] t, PrintWriter out, UserManager um) {
        if (t.length < 3 || !um.auth(t[1], out)) {
            out.println("ERROR:Brak danych raportu lub brak autoryzacji");
            return;
        }
        String content = t[2].replace("_", " ");
        Path dir = Paths.get(System.getProperty("user.dir"), "reports");
        try { Files.createDirectories(dir); } catch (IOException e) { out.println("ERROR:Błąd folderu"); return; }

        int i = 1; Path file;
        String dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy"));
        do {
            file = dir.resolve(dateStr + "-rep" + i++ + ".txt");
        } while (Files.exists(file));

        FileUtil.writeOrAppend("reports/" + file.getFileName(), "Autor: " + t[1] + "\nData: " + LocalDateTime.now() + "\n\n" + content, false);
        out.println("SUCCESS:Raport zapisany");
    }
}

class TicketManager {
    private final DriverManager dm;
    public TicketManager(DriverManager dm) { this.dm = dm; }

    public void issueTicket(String[] t, PrintWriter out, UserManager um) {
        if (t.length != 6 || !um.auth(t[1], out)) {
            if (t.length != 6) out.println("ERROR:Zły format mandatu");
            return;
        }
        try {
            int pts = Integer.parseInt(t[3]); double fine = Double.parseDouble(t[4]);
            Driver d = dm.getDriver(t[2]);
            if (d == null) { out.println("ERROR:Brak kierowcy"); return; }
            int newPts = Math.max(0, d.points() + pts);
            dm.updateDriverPoints(t[2], newPts);
            FileUtil.writeOrAppend("tickets.txt", LocalDateTime.now() + "," + t[1] + "," + t[2] + "," + pts + "," + fine + "," + t[5].replace("_", " "), true);
            out.println("SUCCESS:Wystawiono. Punkty: " + newPts);
        } catch (NumberFormatException e) { out.println("ERROR:Złe kwoty"); }
    }
}

class ProblemManager {
    public void reportProblem(String[] t, PrintWriter out, UserManager um) {
        if (t.length < 3 || !um.auth(t[1], out)) {
            out.println("ERROR:Zły format lub brak autoryzacji");
            return;
        }
        FileUtil.writeOrAppend("problems.txt", LocalDateTime.now() + "," + t[1] + "," + t[2].replace("_", " "), true);
        out.println("SUCCESS:Zgłoszono");
    }
}