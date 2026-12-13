import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.*;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class CleanSpaceDashboard extends JFrame {

    private static final Path LOG_FILE = Paths.get("cleanspace_log.csv");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd,HH:mm:ss");

    private final JLabel statusLabel = new JLabel("CONNECTING...", SwingConstants.CENTER);
    private final JLabel motionLabel = new JLabel("Motion right now: -");
    private final JLabel occupiedTimeLabel = new JLabel("Occupied time today: 0:00:00");
    private final JLabel timesLabel = new JLabel("Times occupied today: 0");
    private final JLabel lastUsedLabel = new JLabel("Last used: -");
    private final JLabel updatedLabel = new JLabel("Last update: -");
    private final JPanel statusPanel = new JPanel(new BorderLayout());

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2)).build();
    private final HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://192.168.4.1/status"))
            .timeout(Duration.ofSeconds(2)).build();

    private Boolean lastOccupied = null;
    private long occupiedSeconds = 0;
    private int timesOccupied = 0;
    private String lastUsed = "-";
    private LocalDate today = LocalDate.now();

    public CleanSpaceDashboard() {
        setTitle("CleanSpace AI - Classroom Monitor");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(520, 470);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        JLabel title = new JLabel("CleanSpace AI  |  Classroom 1", SwingConstants.CENTER);
        title.setFont(new Font("SansSerif", Font.BOLD, 20));
        title.setBorder(BorderFactory.createEmptyBorder(12, 0, 12, 0));
        add(title, BorderLayout.NORTH);

        statusLabel.setFont(new Font("SansSerif", Font.BOLD, 48));
        statusLabel.setForeground(Color.WHITE);
        statusPanel.setBackground(Color.GRAY);
        statusPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        statusPanel.add(statusLabel, BorderLayout.CENTER);
        add(statusPanel, BorderLayout.CENTER);

        JPanel info = new JPanel(new GridLayout(5, 1, 0, 4));
        info.setBorder(BorderFactory.createEmptyBorder(12, 20, 16, 20));
        Font f = new Font("SansSerif", Font.PLAIN, 16);
        for (JLabel l : new JLabel[] { motionLabel, occupiedTimeLabel, timesLabel,
                lastUsedLabel, updatedLabel }) {
            l.setFont(f);
            info.add(l);
        }
        add(info, BorderLayout.SOUTH);

        Thread poller = new Thread(this::pollLoop);
        poller.setDaemon(true);
        poller.start();
    }

    private void pollLoop() {
        while (true) {
            try {
                String body = client.send(request,
                        HttpResponse.BodyHandlers.ofString()).body();
                boolean occupied = body.contains("\"occupied\":true");
                boolean motion = body.contains("\"motion\":1");
                SwingUtilities.invokeLater(() -> showStatus(occupied, motion));
            } catch (Exception e) {
                SwingUtilities.invokeLater(this::showOffline);
            }
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ie) {
                return;
            }
        }
    }

    private void showStatus(boolean occupied, boolean motion) {
        LocalDate now = LocalDate.now();
        if (!now.equals(today)) {
            today = now;
            occupiedSeconds = 0;
            timesOccupied = 0;
        }

        if (lastOccupied == null || lastOccupied != occupied) {
            if (occupied) {
                timesOccupied++;
            } else if (lastOccupied != null) {
                lastUsed = LocalTime.now().format(TIME);
            }
            logEvent(occupied ? "OCCUPIED" : "EMPTY");
            lastOccupied = occupied;
        }

        if (occupied) {
            occupiedSeconds++;
            statusPanel.setBackground(new Color(200, 50, 50));
            statusLabel.setText("OCCUPIED");
        } else {
            statusPanel.setBackground(new Color(40, 150, 80));
            statusLabel.setText("EMPTY");
        }

        motionLabel.setText("Motion right now: " + (motion ? "YES" : "no"));
        occupiedTimeLabel.setText("Occupied time today: " + String.format("%d:%02d:%02d",
                occupiedSeconds / 3600, (occupiedSeconds % 3600) / 60, occupiedSeconds % 60));
        timesLabel.setText("Times occupied today: " + timesOccupied);
        lastUsedLabel.setText("Last used: " + (occupied ? "in use now" : lastUsed));
        updatedLabel.setText("Last update: " + LocalTime.now().format(TIME));
    }

    private void showOffline() {
        statusPanel.setBackground(Color.GRAY);
        statusLabel.setText("NO SIGNAL");
        motionLabel.setText("Motion right now: -");
    }

    private void logEvent(String state) {
        try {
            if (!Files.exists(LOG_FILE)) {
                Files.writeString(LOG_FILE, "date,time,state\n");
            }
            Files.writeString(LOG_FILE,
                    LocalDateTime.now().format(STAMP) + "," + state + "\n",
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.out.println("Log error: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new CleanSpaceDashboard().setVisible(true));
    }
}