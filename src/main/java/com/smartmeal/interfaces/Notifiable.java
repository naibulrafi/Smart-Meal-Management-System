package com.smartmeal.interfaces;

/**
 * Anything that can push a message to a person.
 *
 * <p>
 * SYLLABUS ----- Interfaces (Final). Two completely different classes
 * ({@code Admin} and {@code Member}) implement this interface, which lets a
 * service call {@code notify(...)} without knowing the concrete type - that is
 * <em>programming to an interface</em>.
 * </p>
 */
public interface Notifiable {

    /** Human readable name of the channel used for notifications. */
    String getNotificationChannel();

    /** Send a message to this object's owner. */
    void notify(String message);
}
