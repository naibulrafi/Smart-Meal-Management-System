package com.smartmeal.networking;

import com.smartmeal.service.DemoDataFactory;
import com.smartmeal.service.MessAccount;
import com.smartmeal.service.UserService;

/**
 * Runs the socket SERVER on its own (the "server" side of the client-server
 * architecture).
 *
 * <pre>
 *   mvn -q compile exec:java "-Dexec.mainClass=com.smartmeal.networking.SocketServerMain"
 * </pre>
 *
 * Then, in a second terminal, run {@code SocketClientMain} or type commands by
 * hand with telnet:
 * 
 * <pre>
 *   telnet localhost 9090
 *   PING
 *   MEALRATE 2026-11
 *   QUIT
 * </pre>
 */
public final class SocketServerMain {

    private SocketServerMain() {
    }

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : Protocol.DEFAULT_PORT;

        UserService users = new UserService();
        MessAccount account = new MessAccount(users);
        DemoDataFactory.seed(users, account);

        MealSocketServer server = new MealSocketServer(port, account);
        server.start();
        System.out.println("Meal socket server running on port " + port + ". Press Ctrl+C to stop.");
        System.out.println("Demo members: " + DemoDataFactory.describeDemoLogins());

        // keep the JVM alive: the accept loop is a daemon thread
        Runtime.getRuntime().addShutdownHook(new Thread(server::close, "server-shutdown"));
        Thread.currentThread().join();
    }
}
