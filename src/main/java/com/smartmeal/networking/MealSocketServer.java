package com.smartmeal.networking;

import com.smartmeal.model.Member;
import com.smartmeal.model.MonthlyReport;
import com.smartmeal.service.MessAccount;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A small TCP server that answers meal questions over a raw socket.
 *
 * <p>
 * SYLLABUS ----- Java Networking (Final): {@link ServerSocket} listens on a
 * port, {@link Socket} represents one connected client, and the server talks to
 * the client by reading/writing lines.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Multithreading: each accepted client is handed to a thread
 * pool ({@link ExecutorService}), so many clients can be served at the same
 * time. The main thread keeps looping in {@code accept()} - it is never
 * blocked by a slow client.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Synchronization: several client threads read the shared
 * {@link MessAccount} concurrently. {@code calculateBalance()} takes the
 * account's monitor with a {@code synchronized} block so a report cannot be
 * computed while the data is being changed.
 * </p>
 *
 * <p>
 * This module is a <em>separate</em> demonstration from the REST API. It
 * shows that you understand sockets, which REST does not cover.
 * </p>
 */
public class MealSocketServer implements AutoCloseable {

    private final int port;
    private final MessAccount account;

    private ServerSocket serverSocket;
    private ExecutorService clientPool;
    private Thread acceptThread;
    private volatile boolean running;

    private final AtomicInteger servedClients = new AtomicInteger();
    private final List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();

    public MealSocketServer(int port, MessAccount account) {
        this.port = port;
        this.account = account;
    }

    /**
     * Starts listening. The method returns immediately: the accept loop runs in
     * a background thread created with {@link Thread} + {@link Runnable}.
     *
     * @throws IOException when the port is already in use
     */
    public synchronized void start() throws IOException {
        if (running) {
            return;
        }
        serverSocket = new ServerSocket(port);
        // a fixed pool of 8 worker threads: enough for a mess-sized load
        clientPool = Executors.newFixedThreadPool(8);

        Runnable acceptLoop = () -> {
            log.add("listening on port " + port);
            while (running) {
                try {
                    Socket client = serverSocket.accept(); // BLOCKS until a client connects
                    servedClients.incrementAndGet();
                    clientPool.submit(() -> handleClient(client));
                } catch (IOException e) {
                    if (running) {
                        log.add("accept failed: " + e.getMessage());
                    }
                    // when the socket is closed by stop(), accept() throws and we exit
                }
            }
        };

        running = true;
        acceptThread = new Thread(acceptLoop, "meal-socket-acceptor");
        acceptThread.setDaemon(true); // do not keep the JVM alive
        acceptThread.start();
    }

    /** Serves ONE connected client until it sends QUIT or disconnects. */
    private void handleClient(Socket socket) {
        String clientName = socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
        log.add("client connected " + clientName);
        try (Socket client = socket;
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter out = new PrintWriter(client.getOutputStream(), true, StandardCharsets.UTF_8)) {

            out.println(Protocol.ok("SMART MEAL SERVER READY. Commands: PING, MEALRATE <yyyy-MM>, "
                    + "BALANCE <user> <yyyy-MM>, REPORT <yyyy-MM>, QUIT"));

            String line;
            while ((line = in.readLine()) != null) {
                String reply = process(line);
                out.println(reply);
                if (reply.equals(Protocol.BYE)) {
                    break;
                }
            }
        } catch (IOException e) {
            log.add("client error " + clientName + ": " + e.getMessage());
        } finally {
            log.add("client disconnected " + clientName);
        }
    }

    /** Turns one request line into one reply line. */
    String process(String line) {
        String[] tokens = Protocol.tokenize(line);
        if (tokens.length == 0) {
            return Protocol.error("empty command");
        }
        String command = tokens[0].toUpperCase();
        try {
            switch (command) {
                case Protocol.PING:
                    return Protocol.ok("PONG");

                case Protocol.QUIT:
                    return Protocol.BYE;

                case Protocol.MEALRATE: {
                    YearMonth month = parseMonth(tokens, 1);
                    MonthlyReport report = synchronizedReport(month);
                    return Protocol.ok(report.getMealRate().getAmount().toPlainString()
                            + " " + report.getTotalMeals()
                            + " " + report.getTotalExpense().getAmount().toPlainString());
                }

                case Protocol.BALANCE: {
                    if (tokens.length < 3) {
                        return Protocol.error("usage: BALANCE <username> <yyyy-MM>");
                    }
                    YearMonth month = parseMonth(tokens, 2);
                    Member member = account.getMembers().stream()
                            .filter(m -> m.getUsername().equalsIgnoreCase(tokens[1]))
                            .findFirst()
                            .orElse(null);
                    if (member == null) {
                        return Protocol.error("no member named " + tokens[1]);
                    }
                    // SYNCHRONIZED: read the report and the member's numbers consistently
                    synchronized (account) {
                        MonthlyReport report = account.generateMonthlyReport(month.getYear(), month.getMonthValue());
                        return Protocol.ok(report.getTotalDeposit().getAmount().toPlainString()
                                + " " + member.getBalance().getTotalMeals()
                                + " " + member.getDueAmount().getAmount().toPlainString());
                    }
                }

                case Protocol.REPORT: {
                    YearMonth month = parseMonth(tokens, 1);
                    return Protocol.ok(synchronizedReport(month).toSummaryLine());
                }

                default:
                    return Protocol.error("unknown command '" + tokens[0] + "'");
            }
        } catch (IllegalArgumentException e) {
            return Protocol.error(e.getMessage());
        } catch (RuntimeException e) {
            return Protocol.error("server error: " + e.getClass().getSimpleName() + " - " + e.getMessage());
        }
    }

    /** Synchronization demo: only one thread at a time recalculates a report. */
    private MonthlyReport synchronizedReport(YearMonth month) {
        synchronized (account) {
            return account.generateMonthlyReport(month.getYear(), month.getMonthValue());
        }
    }

    private YearMonth parseMonth(String[] tokens, int index) {
        if (tokens.length <= index) {
            return YearMonth.now();
        }
        String value = tokens[index];
        if (!value.matches("\\d{4}-\\d{2}")) {
            throw new IllegalArgumentException("month must look like 2026-11 (got '" + value + "')");
        }
        return YearMonth.parse(value);
    }

    /** Stops the server and shuts down the thread pool. */
    @Override
    public synchronized void close() {
        running = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException ignored) {
            // closing a socket that is already gone is fine
        }
        if (clientPool != null) {
            clientPool.shutdownNow();
        }
        if (acceptThread != null) {
            acceptThread.interrupt();
        }
        log.add("server stopped");
    }

    public int getPort() {
        return port;
    }

    public boolean isRunning() {
        return running;
    }

    public int getServedClients() {
        return servedClients.get();
    }

    public List<String> getLog() {
        return List.copyOf(log);
    }
}
