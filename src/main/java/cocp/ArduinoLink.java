package cocp;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

import javax.swing.JOptionPane;

final class ArduinoLink implements AutoCloseable {
    private final Process process;
    private final BufferedReader reader;
    private final PrintWriter writer;
    private final ExecutorService reads =
            Executors.newSingleThreadExecutor(
                    r -> {
                        Thread t = new Thread(r, "arduino-read");
                        t.setDaemon(true);
                        return t;
                    });
    private boolean connected, closed;

    private static final String PORT_SCAN =
            "$ports=[System.IO.Ports.SerialPort]::GetPortNames(); "
                    + "$uno=@(); try { "
                    + "$r=[Microsoft.Win32.Registry]::LocalMachine.OpenSubKey("
                    + "'SYSTEM\\CurrentControlSet\\Enum\\USB'); "
                    + "if ($r) { foreach ($v in $r.GetSubKeyNames()) { "
                    + "$k=$r.OpenSubKey($v); if (!$k) { continue }; "
                    + "foreach ($i in $k.GetSubKeyNames()) { "
                    + "$d=$k.OpenSubKey($i); if (!$d) { continue }; "
                    + "$n=$d.GetValue('FriendlyName'); "
                    + "if ($n -match 'Arduino +Uno.*[(](COM[0-9]+)[)]') { $uno += $Matches[1] }; "
                    + "$d.Close() }; $k.Close() }; $r.Close() } "
                    + "} catch { $uno=@() }; "
                    + "foreach ($p in $ports) { if ($uno -contains $p) { "
                    + "Write-Output ($p + '|UNO') } else { Write-Output $p } }";

    static ArduinoLink open() throws Exception {
        String port = System.getProperty("cocp.arduino.port");
        if (port == null || port.isBlank()) {
            Process scan =
                    new ProcessBuilder(
                                    "powershell.exe",
                                    "-NoProfile",
                                    "-NonInteractive",
                                    "-Command",
                                    PORT_SCAN)
                            .start();
            if (!scan.waitFor(60, TimeUnit.SECONDS)) {
                scan.destroyForcibly();
                throw new IOException("Windows port detection timed out.");
            }
            List<String> scanned =
                    new BufferedReader(
                                    new InputStreamReader(
                                            scan.getInputStream(), StandardCharsets.UTF_8))
                            .lines()
                            .map(String::trim)
                            .toList();
            List<String> ports =
                    scanned.stream()
                            .map(p -> p.replace("|UNO", ""))
                            .filter(p -> p.matches("(?i)COM[1-9][0-9]*"))
                            .distinct()
                            .sorted()
                            .toList();
            List<String> unoPorts =
                    scanned.stream()
                            .filter(p -> p.endsWith("|UNO"))
                            .map(p -> p.substring(0, p.length() - 4))
                            .filter(ports::contains)
                            .distinct()
                            .toList();
            if (ports.isEmpty())
                throw new IOException("No COM port found. Connect the UNO by USB and try again.");
            if (ports.size() == 1) port = ports.get(0);
            else if (unoPorts.size() == 1) port = unoPorts.get(0);
            else
                port =
                        (String)
                                JOptionPane.showInputDialog(
                                        null,
                                        "Select the Arduino UNO port.",
                                        "Arduino connection",
                                        JOptionPane.QUESTION_MESSAGE,
                                        null,
                                        ports.toArray(),
                                        ports.get(0));
        }
        if (port == null || !port.matches("(?i)COM[1-9][0-9]*"))
            throw new IOException("No valid Arduino COM port selected.");
        return new ArduinoLink(port);
    }

    private ArduinoLink(String port) throws Exception {
        Path helper = Files.createTempFile("cocp-serial-", ".ps1");
        helper.toFile().deleteOnExit();
        try (InputStream in = ArduinoLink.class.getResourceAsStream("/cocp/arduino-serial.ps1")) {
            if (in == null) throw new IOException("Missing serial helper resource.");
            Files.copy(in, helper, StandardCopyOption.REPLACE_EXISTING);
        }
        process =
                new ProcessBuilder(
                                "powershell.exe",
                                "-NoLogo",
                                "-NoProfile",
                                "-ExecutionPolicy",
                                "Bypass",
                                "-File",
                                helper.toString(),
                                "-PortName",
                                port)
                        .redirectError(ProcessBuilder.Redirect.INHERIT)
                        .start();
        reader =
                new BufferedReader(
                        new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
        writer =
                new PrintWriter(
                        new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8),
                        true);
        try {
            String ready = readLine(60);
            if (!"READY".equals(ready))
                throw new IOException(
                        "Arduino connection failed. Close Serial Monitor and check the COM port. "
                                + ready);
            if (!evaluate("111101"))
                throw new IOException(
                        "Breadboard ON test returned LOW. Check the D2-D10 wiring and power.");
            Thread.sleep(750);
            if (evaluate("000000"))
                throw new IOException(
                        "Breadboard OFF test returned HIGH. Check the output wiring.");
            Thread.sleep(750);
            connected = true;
            Runtime.getRuntime().addShutdownHook(new Thread(this::close, "arduino-shutdown"));
        } catch (Exception e) {
            close();
            throw e;
        }
    }

    private String readLine(int seconds) throws Exception {
        Future<String> result = reads.submit(() -> reader.readLine());
        try {
            return result.get(seconds, TimeUnit.SECONDS);
        } catch (Exception e) {
            process.destroyForcibly();
            result.cancel(true);
            throw new IOException("Arduino helper timed out or closed.", e);
        }
    }

    synchronized boolean evaluate(String evidence) {
        if (evidence == null || !evidence.matches("[01]{6}"))
            throw new IllegalArgumentException("Expected six evidence bits.");
        // Game order F W X Y R S; physical order C G F M U S W R.
        String bits =
                ""
                        + evidence.charAt(2)
                        + evidence.charAt(3)
                        + evidence.charAt(0)
                        + evidence.charAt(1)
                        + evidence.charAt(2)
                        + evidence.charAt(3)
                        + evidence.charAt(5)
                        + evidence.charAt(4);
        try {
            writer.println("SET " + bits);
            if (writer.checkError()) throw new IOException("Serial helper stopped.");
            String reply = readLine(20);
            if (reply == null || !reply.matches("RESULT [01]"))
                throw new IOException("Unexpected Arduino reply: " + reply);
            return reply.charAt(7) == '1';
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Arduino connection failed. Check USB and restart the game.", e);
        }
    }

    @Override
    public synchronized void close() {
        if (closed) return;
        closed = true;
        try {
            if (connected && process.isAlive()) {
                writer.println("SET 00000000");
                if (!writer.checkError()) readLine(3);
            }
        } catch (Exception ignored) {
        } finally {
            writer.close();
            process.destroy();
            reads.shutdownNow();
        }
    }
}
