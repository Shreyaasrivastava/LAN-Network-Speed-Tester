import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.*;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;

// Client side of the LAN speed tester (the GUI).
// It connects to the Server, sends / receives data and works out the speed.
public class Client extends JFrame {

    static final String HISTORY_FILE = "history.csv";

    JTextField hostField = new JTextField("localhost", 10);
    JTextField portField = new JTextField("5000", 4);
    JComboBox<String> sizeBox = new JComboBox<String>(new String[]{"1", "5", "10", "50", "100"});

    JButton uploadBtn = new JButton("Upload Test");
    JButton downloadBtn = new JButton("Download Test");
    JButton reportBtn = new JButton("Save Report");
    JButton clearBtn = new JButton("Clear History");

    JLabel statusLabel = new JLabel("Ready");
    JLabel resultLabel = new JLabel("Speed: -");

    DefaultTableModel tableModel;
    GraphPanel graph = new GraphPanel();
    ArrayList<TestResult> history = new ArrayList<TestResult>();

    public Client() {
        super("LAN Network Speed Tester");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout(5, 5));

        // ---- top panel: settings and buttons ----
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Server IP:"));
        top.add(hostField);
        top.add(new JLabel("Port:"));
        top.add(portField);
        top.add(new JLabel("Data size (MB):"));
        top.add(sizeBox);
        top.add(uploadBtn);
        top.add(downloadBtn);
        add(top, BorderLayout.NORTH);

        // ---- middle: result label and graph ----
        resultLabel.setFont(new Font("Arial", Font.BOLD, 18));
        JPanel middle = new JPanel(new BorderLayout());
        middle.add(resultLabel, BorderLayout.NORTH);
        middle.add(graph, BorderLayout.CENTER);
        add(middle, BorderLayout.CENTER);

        // ---- bottom: history table ----
        String[] cols = {"#", "Time", "Type", "Size (MB)", "Time (s)", "Speed (Mbps)"};
        tableModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        JTable table = new JTable(tableModel);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(600, 150));

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(scroll, BorderLayout.CENTER);
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        btnRow.add(reportBtn);
        btnRow.add(clearBtn);
        btnRow.add(statusLabel);
        bottom.add(btnRow, BorderLayout.SOUTH);
        add(bottom, BorderLayout.SOUTH);

        // ---- button actions (anonymous classes) ----
        uploadBtn.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                startTest("Upload");
            }
        });
        downloadBtn.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                startTest("Download");
            }
        });
        reportBtn.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                saveReport();
            }
        });
        clearBtn.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                clearHistory();
            }
        });

        loadHistory();

        pack();
        setLocationRelativeTo(null);
        setVisible(true);
    }

    // runs the test in another thread so the window does not freeze
    void startTest(final String type) {
        final String host = hostField.getText().trim();
        final int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Port must be a number");
            return;
        }
        final int mb = Integer.parseInt((String) sizeBox.getSelectedItem());

        setButtons(false);
        statusLabel.setText("Running " + type.toLowerCase() + " test...");

        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    double seconds;
                    if (type.equals("Upload")) {
                        seconds = doUpload(host, port, mb);
                    } else {
                        seconds = doDownload(host, port, mb);
                    }

                    // speed in megabits per second
                    double mbps = (mb * 8.0) / seconds;
                    String now = new SimpleDateFormat("dd-MM-yyyy HH:mm:ss").format(new Date());
                    TestResult r = new TestResult(type, mb, seconds, mbps, now);

                    addResult(r);
                    resultLabel.setText(String.format("%s: %.2f Mbps  (%d MB in %.2f s)",
                            type, mbps, mb, seconds));
                    statusLabel.setText("Done");

                } catch (IOException ex) {
                    statusLabel.setText("Failed");
                    JOptionPane.showMessageDialog(Client.this,
                            "Could not complete test:\n" + ex.getMessage());
                }
                setButtons(true);
            }
        });
        t.start();
    }

    // sends mb megabytes to the server, returns the time taken in seconds
    double doUpload(String host, int port, int mb) throws IOException {
        Socket s = new Socket(host, port);
        try {
            DataOutputStream out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));

            out.writeUTF("UPLOAD");
            out.writeInt(mb);
            out.flush();

            byte[] buffer = new byte[8192];
            long total = (long) mb * 1024 * 1024;
            long sent = 0;

            long start = System.nanoTime();
            while (sent < total) {
                int n = (int) Math.min(buffer.length, total - sent);
                out.write(buffer, 0, n);
                sent += n;
            }
            out.flush();
            in.readUTF();   // wait until the server says DONE
            long end = System.nanoTime();

            return (end - start) / 1000000000.0;
        } finally {
            s.close();
        }
    }

    // asks the server for mb megabytes, returns the time taken in seconds
    double doDownload(String host, int port, int mb) throws IOException {
        Socket s = new Socket(host, port);
        try {
            DataOutputStream out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));

            out.writeUTF("DOWNLOAD");
            out.writeInt(mb);
            out.flush();

            byte[] buffer = new byte[8192];
            long total = (long) mb * 1024 * 1024;
            long received = 0;

            long start = System.nanoTime();
            while (received < total) {
                int n = in.read(buffer);
                if (n == -1) {
                    throw new IOException("Server closed connection early");
                }
                received += n;
            }
            long end = System.nanoTime();

            return (end - start) / 1000000000.0;
        } finally {
            s.close();
        }
    }

    void setButtons(boolean enabled) {
        uploadBtn.setEnabled(enabled);
        downloadBtn.setEnabled(enabled);
    }

    // ---------- history ----------

    void addResult(TestResult r) {
        history.add(r);
        addRow(r, history.size());
        graph.setData(history);
        saveHistory();
    }

    void addRow(TestResult r, int number) {
        tableModel.addRow(new Object[]{
                number, r.time, r.type, r.sizeMB,
                String.format("%.2f", r.seconds), String.format("%.2f", r.mbps)});
    }

    void saveHistory() {
        PrintWriter pw = null;
        try {
            pw = new PrintWriter(new FileWriter(HISTORY_FILE));
            for (TestResult r : history) {
                pw.println(r.toCsv());
            }
        } catch (IOException e) {
            statusLabel.setText("Could not save history");
        } finally {
            if (pw != null) {
                pw.close();
            }
        }
    }

    void loadHistory() {
        File f = new File(HISTORY_FILE);
        if (!f.exists()) {
            return;
        }
        BufferedReader br = null;
        try {
            br = new BufferedReader(new FileReader(f));
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                try {
                    TestResult r = TestResult.fromCsv(line);
                    history.add(r);
                    addRow(r, history.size());
                } catch (Exception bad) {
                    // skip broken lines
                }
            }
        } catch (IOException e) {
            statusLabel.setText("Could not read history");
        } finally {
            try {
                if (br != null) {
                    br.close();
                }
            } catch (IOException e) {
                // nothing to do
            }
        }
        graph.setData(history);
    }

    void clearHistory() {
        int ok = JOptionPane.showConfirmDialog(this, "Delete all history?", "Confirm",
                JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) {
            return;
        }
        history.clear();
        tableModel.setRowCount(0);
        graph.setData(history);
        new File(HISTORY_FILE).delete();
        resultLabel.setText("Speed: -");
    }

    // ---------- report ----------

    void saveReport() {
        if (history.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No tests to report yet");
            return;
        }

        double upSum = 0, downSum = 0, max = 0, min = Double.MAX_VALUE;
        int upCount = 0, downCount = 0;
        for (TestResult r : history) {
            if (r.type.equals("Upload")) {
                upSum += r.mbps;
                upCount++;
            } else {
                downSum += r.mbps;
                downCount++;
            }
            if (r.mbps > max) max = r.mbps;
            if (r.mbps < min) min = r.mbps;
        }

        PrintWriter pw = null;
        try {
            pw = new PrintWriter(new FileWriter("report.txt"));
            pw.println("LAN SPEED TEST REPORT");
            pw.println("Created: " + new SimpleDateFormat("dd-MM-yyyy HH:mm").format(new Date()));
            pw.println("Server: " + hostField.getText() + ":" + portField.getText());
            pw.println("----------------------------------------");
            pw.println("Total tests   : " + history.size());
            if (upCount > 0) {
                pw.println(String.format("Upload tests  : %d  (avg %.2f Mbps)", upCount, upSum / upCount));
            } else {
                pw.println("Upload tests  : 0");
            }
            if (downCount > 0) {
                pw.println(String.format("Download tests: %d  (avg %.2f Mbps)", downCount, downSum / downCount));
            } else {
                pw.println("Download tests: 0");
            }
            pw.println(String.format("Fastest: %.2f Mbps", max));
            pw.println(String.format("Slowest: %.2f Mbps", min));
            pw.println("----------------------------------------");
            pw.println("All tests:");
            int i = 1;
            for (TestResult r : history) {
                pw.println(String.format("%d. %s | %-8s | %3d MB | %.2f s | %.2f Mbps",
                        i, r.time, r.type, r.sizeMB, r.seconds, r.mbps));
                i++;
            }
            JOptionPane.showMessageDialog(this, "Report saved to report.txt");
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Could not save report: " + e.getMessage());
        } finally {
            if (pw != null) {
                pw.close();
            }
        }
    }

    public static void main(String[] args) {
        new Client();
    }
}