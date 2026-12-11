package com.smartmeal.networking;

import com.smartmeal.service.DemoDataFactory;
import com.smartmeal.service.MessAccount;
import com.smartmeal.service.UserService;

import java.time.YearMonth;

/**
 * Run this program to see an ACTUAL client-server conversation.
 *
 * <p>
 * It starts a {@link MealSocketServer} in the background, then connects with
 * {@link MealSocketClient} - the same steps a real deployment would use, only
 * on a single machine.
 * </p>
 *
 * <pre>
 *   mvn -q compile exec:java "-Dexec.mainClass=com.smartmeal.networking.SocketDemoMain"
 * </pre>
 */
public final class SocketDemoMain {

    private SocketDemoMain() {
    }

    public static void main(String[] args) throws Exception {
        UserService users = new UserService();
        MessAccount account = new MessAccount(users);
        DemoDataFactory.seed(users, account);

        int port = 9191; // a private port so a running server does not conflict
        MealSocketServer server = new MealSocketServer(port, account);
        server.start();
        System.out.println("=== SOCKET CLIENT-SERVER DEMO on port " + port + " ===");
        System.out.println("server started: " + server.isRunning());

        String month = YearMonth.now().minusMonths(1).toString();

        try (MealSocketClient client = new MealSocketClient("localhost", port)) {
            System.out.println("client -> PING                          | server -> " + client.ping());
            System.out.println("client -> MEALRATE " + month + "                | server -> " + client.mealRate(month));
            System.out.println(
                    "client -> BALANCE rafi " + month + "            | server -> " + client.balance("rafi", month));
            System.out.println(
                    "client -> BALANCE ghost " + month + "           | server -> " + client.balance("ghost", month));
            System.out.println("client -> REPORT " + month + "                 | server -> " + client.report(month));
            System.out.println("client -> BOGUS (unknown command)        | server -> " + client.send("BOGUS"));
        }

        System.out.println("clients served: " + server.getServedClients());
        System.out.println("server log:");
        server.getLog().forEach(line -> System.out.println("   " + line));
        server.close();
        System.out.println("server stopped: " + !server.isRunning());
    }
}
