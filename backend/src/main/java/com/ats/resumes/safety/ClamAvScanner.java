package com.ats.resumes.safety;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Uses ClamAV, the free scanner that is common on Linux servers. Talks to its service (clamd). */
@Component
@ConditionalOnProperty(name = "app.file-scan.provider", havingValue = "CLAMAV")
public class ClamAvScanner implements VirusScanner {

    private static final int PART = 64 * 1024;

    private final String host;
    private final int port;

    public ClamAvScanner(@Value("${app.file-scan.clamav-host}") String host,
                         @Value("${app.file-scan.clamav-port}") int port) {
        this.host = host;
        this.port = port;
    }

    @Override
    public boolean isClean(byte[] file) throws ScanFailedException {
        String answer;
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 3000);
            socket.setSoTimeout(30_000);
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            out.write("zINSTREAM\0".getBytes(StandardCharsets.US_ASCII));
            for (int from = 0; from < file.length; from += PART) {
                int length = Math.min(PART, file.length - from);
                out.writeInt(length);
                out.write(file, from, length);
            }
            out.writeInt(0);
            out.flush();
            answer = new String(socket.getInputStream().readNBytes(4096), StandardCharsets.UTF_8).replace("\0", "").trim();
        } catch (IOException ex) {
            throw new ScanFailedException("ClamAV could not be reached", ex);
        }
        if (answer.endsWith("FOUND")) {
            return false;
        }
        if (answer.endsWith("OK")) {
            return true;
        }
        throw new ScanFailedException("ClamAV answered: " + answer, null);
    }
}
