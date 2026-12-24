package com.apphouse.support;

import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

/**
 * Servidor SMTP local simulado con {@link ServerSocket} y puerto dinámico para pruebas. Implementa
 * el diálogo mínimo que usa {@code JavaMailSender} (saludo, EHLO/HELO, MAIL FROM, RCPT TO, DATA y
 * QUIT) y captura remitente, destinatarios y mensaje. Sin dependencias adicionales.
 */
public final class FakeSmtpServer implements AutoCloseable {

    private final ServerSocket serverSocket;
    private final Thread acceptThread;
    private final List<Message> messages = Collections.synchronizedList(new ArrayList<>());
    private volatile boolean running = true;

    public FakeSmtpServer() throws IOException {
        serverSocket = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        acceptThread = new Thread(this::acceptLoop, "fake-smtp-server");
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    public int port() {
        return serverSocket.getLocalPort();
    }

    public List<Message> messages() {
        synchronized (messages) {
            return List.copyOf(messages);
        }
    }

    public void clear() {
        synchronized (messages) {
            messages.clear();
        }
    }

    public List<Message> awaitMessages(int count, long timeoutMillis)
            throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        synchronized (messages) {
            while (messages.size() < count) {
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) {
                    break;
                }
                TimeUnit.NANOSECONDS.timedWait(messages, remaining);
            }
            return List.copyOf(messages);
        }
    }

    private void acceptLoop() {
        while (running) {
            try (Socket socket = serverSocket.accept()) {
                handle(socket);
            } catch (IOException ex) {
                if (running) {
                    // Se reintenta aceptar la siguiente conexión mientras el servidor siga activo.
                    continue;
                }
            }
        }
    }

    private void handle(Socket socket) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(
                socket.getInputStream(), StandardCharsets.ISO_8859_1));
        PrintWriter out = new PrintWriter(new OutputStreamWriter(
                socket.getOutputStream(), StandardCharsets.ISO_8859_1), true);
        respond(out, "220 localhost ESMTP FakeSmtpServer");
        String from = null;
        List<String> recipients = new ArrayList<>();
        String line;
        while ((line = in.readLine()) != null) {
            String upper = line.toUpperCase(Locale.ROOT);
            if (upper.startsWith("EHLO")) {
                out.print("250-localhost\r\n250 8BITMIME\r\n");
                out.flush();
            } else if (upper.startsWith("HELO")) {
                respond(out, "250 OK");
            } else if (upper.startsWith("MAIL FROM:")) {
                from = extractAddress(line.substring("MAIL FROM:".length()));
                recipients = new ArrayList<>();
                respond(out, "250 OK");
            } else if (upper.startsWith("RCPT TO:")) {
                recipients.add(extractAddress(line.substring("RCPT TO:".length())));
                respond(out, "250 OK");
            } else if (upper.equals("DATA")) {
                respond(out, "354 End data with <CR><LF>.<CR><LF>");
                StringBuilder data = new StringBuilder();
                String dataLine;
                while ((dataLine = in.readLine()) != null && !dataLine.equals(".")) {
                    if (dataLine.startsWith("..")) {
                        dataLine = dataLine.substring(1);
                    }
                    data.append(dataLine).append("\r\n");
                }
                Message message = new Message(from, List.copyOf(recipients), data.toString());
                synchronized (messages) {
                    messages.add(message);
                    messages.notifyAll();
                }
                respond(out, "250 OK");
            } else if (upper.startsWith("QUIT")) {
                respond(out, "221 Bye");
                break;
            } else {
                respond(out, "250 OK");
            }
        }
    }

    private static void respond(PrintWriter out, String response) {
        out.print(response + "\r\n");
        out.flush();
    }

    private static String extractAddress(String raw) {
        String value = raw.trim();
        int start = value.indexOf('<');
        int end = value.indexOf('>');
        if (start >= 0 && end > start) {
            value = value.substring(start + 1, end);
        }
        int space = value.indexOf(' ');
        if (space >= 0) {
            value = value.substring(0, space);
        }
        return value.trim();
    }

    @Override
    public void close() {
        running = false;
        try {
            serverSocket.close();
        } catch (IOException ignored) {
            // Cierre de prueba
        }
        try {
            acceptThread.join(1000);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Mensaje SMTP capturado con el remitente, destinatarios de sobre y datos MIME.
     */
    public record Message(String from, List<String> recipients, String rawData) {

        public String subject() {
            try {
                return mime().getSubject();
            } catch (MessagingException ex) {
                throw new IllegalStateException("Cannot parse captured message", ex);
            }
        }

        public String body() {
            try {
                Object content = mime().getContent();
                return content == null ? "" : content.toString();
            } catch (MessagingException | IOException ex) {
                throw new IllegalStateException("Cannot parse captured message", ex);
            }
        }

        private MimeMessage mime() throws MessagingException {
            Session session = Session.getInstance(new Properties());
            return new MimeMessage(session, new ByteArrayInputStream(
                    rawData.getBytes(StandardCharsets.ISO_8859_1)));
        }
    }
}
