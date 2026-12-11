package com.smartmeal.dto;

/** Generic API envelope: a message plus a count, used by simple actions. */
public record ActionResult(String message, int affected) {

    public static ActionResult done(String message, int affected) {
        return new ActionResult(message, affected);
    }
}
