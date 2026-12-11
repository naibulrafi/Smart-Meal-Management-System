package com.smartmeal.networking;

/**
 * The text protocol spoken between {@link MealSocketServer} and
 * {@link MealSocketClient}.
 *
 * <p>
 * Why a text protocol? You can test it by hand with <em>telnet</em> and it
 * is easy to read in a log. The format is one command per line:
 * </p>
 * 
 * <pre>
 *   PING                                  -> OK PONG
 *   MEALRATE &lt;yyyy-MM&gt;                    -> OK &lt;rate&gt; &lt;totalMeals&gt; &lt;totalExpense&gt;
 *   BALANCE &lt;username&gt; &lt;yyyy-MM&gt;          -> OK &lt;deposits&gt; &lt;meals&gt; &lt;due&gt;
 *   REPORT &lt;yyyy-MM&gt;                      -> OK &lt;one-line summary&gt;
 *   QUIT                                  -> BYE
 * </pre>
 *
 * <p>
 * Every reply starts with {@code OK} or {@code ERR} so the client can tell
 * success from failure without parsing the message body.
 * </p>
 */
public final class Protocol {

    public static final int DEFAULT_PORT = 9090;

    public static final String PING = "PING";
    public static final String MEALRATE = "MEALRATE";
    public static final String BALANCE = "BALANCE";
    public static final String REPORT = "REPORT";
    public static final String QUIT = "QUIT";

    public static final String OK = "OK";
    public static final String ERR = "ERR";
    public static final String BYE = "BYE";

    private Protocol() {
    }

    public static String ok(String body) {
        return OK + " " + body;
    }

    public static String error(String message) {
        return ERR + " " + message;
    }

    public static boolean isOk(String reply) {
        return reply != null && reply.startsWith(OK);
    }

    /** Splits "MEALRATE 2026-11" into ["MEALRATE", "2026-11"]. */
    public static String[] tokenize(String line) {
        return line == null ? new String[0] : line.trim().split("\\s+");
    }
}
