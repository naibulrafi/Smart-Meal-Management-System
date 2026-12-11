package com.smartmeal.networking;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Client half of the socket demonstration.
 *
 * <p>
 * SYLLABUS ----- Java Networking: {@code new Socket(host, port)} performs the
 * TCP handshake with the server; after that we simply write request lines and
 * read reply lines.
 * </p>
 *
 * <p>
 * Usage:
 * </p>
 * 
 * <pre>
 * try (MealSocketClient client = new MealSocketClient("localhost", 9090)) {
 *     System.out.println(client.ping());
 *     System.out.println(client.mealRate("2026-11"));
 * }
 * </pre>
 */
public class MealSocketClient implements AutoCloseable {

    private final Socket socket;
    private final BufferedReader in;
    private final PrintWriter out;

    public MealSocketClient(String host, int port) throws IOException {
        this.socket = new Socket(host, port);
        this.socket.setSoTimeout(5000); // never hang forever in a demo
        this.in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        this.out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
        this.in.readLine(); // consume the welcome line
    }

    /** Sends one command and returns the server's reply. */
    public String send(String command) throws IOException {
        out.println(command);
        String reply = in.readLine();
        if (reply == null) {
            throw new IOException("Server closed the connection");
        }
        return reply;
    }

    public String ping() throws IOException {
        return send(Protocol.PING);
    }

    public String mealRate(String yearMonth) throws IOException {
        return send(Protocol.MEALRATE + " " + yearMonth);
    }

    public String balance(String username, String yearMonth) throws IOException {
        return send(Protocol.BALANCE + " " + username + " " + yearMonth);
    }

    public String report(String yearMonth) throws IOException {
        return send(Protocol.REPORT + " " + yearMonth);
    }

    @Override
    public void close() throws IOException {
        try {
            out.println(Protocol.QUIT);
        } catch (RuntimeException ignored) {
            // server may already be gone
        }
        socket.close();
    }
}
