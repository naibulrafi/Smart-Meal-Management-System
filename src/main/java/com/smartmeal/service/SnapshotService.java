package com.smartmeal.service;

import com.smartmeal.model.Money;
import com.smartmeal.model.Transaction;
import com.smartmeal.model.User;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Saves and loads objects with Java's native binary serialization.
 *
 * <p>
 * SYLLABUS ----- Object-Oriented I/O (Final):
 * </p>
 * <ul>
 * <li>{@link #saveSnapshot(Path, List)} uses
 * {@code ObjectOutputStream.writeObject}
 * -> <b>serialization</b>. Every class in the object graph must implement
 * {@code java.io.Serializable}. That is why {@code User}, {@link Transaction},
 * {@link Money} and {@code MemberBalance} implement it.</li>
 * <li>{@link #loadSnapshot(Path)} uses {@code ObjectInputStream.readObject}
 * -> <b>deserialization</b>. {@code readObject} throws the checked
 * {@code ClassNotFoundException}, which we declare with {@code throws}.</li>
 * </ul>
 *
 * <p>
 * Why a {@link Serializable} wrapper record and not an {@code ArrayList}
 * directly? A strongly typed container makes the file format explicit and lets
 * us add versioning later.
 * </p>
 */
public final class SnapshotService {

    private SnapshotService() {
    }

    /**
     * The content of one snapshot file.
     *
     * <p>
     * Records are a Java 16+ feature: immutable data carriers with
     * automatically generated equals/hashCode/toString.
     * </p>
     */
    public record MessSnapshot(String messName, List<User> users, List<Transaction> transactions)
            implements Serializable {
        private static final long serialVersionUID = 1L;
    }

    /** Serializes the snapshot into {@code file}. */
    public static void saveSnapshot(Path file, MessSnapshot snapshot) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        try (ObjectOutputStream out = new ObjectOutputStream(
                new BufferedOutputStream(Files.newOutputStream(file)))) {
            out.writeObject(snapshot);
            out.flush();
        }
    }

    /**
     * Deserializes a snapshot file.
     *
     * @throws IOException            when the file cannot be read
     * @throws ClassNotFoundException when the file contains a class that is no
     *                                longer on the classpath
     */
    public static MessSnapshot loadSnapshot(Path file) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(
                new BufferedInputStream(Files.newInputStream(file)))) {
            Object object = in.readObject();
            if (!(object instanceof MessSnapshot snapshot)) {
                throw new IOException("File is not a meal-manager snapshot");
            }
            return snapshot;
        } catch (InvalidClassException e) {
            // happens when a class changed after the file was written (serialVersionUID)
            throw new IOException("The snapshot file was created by an incompatible version: " + e.getMessage(), e);
        }
    }

    /** Reads any single object from a file - used to show raw readObject. */
    public static Object readAnyObject(Path file) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            return in.readObject();
        }
    }

    /** Builds the snapshot from the live in-memory services. */
    public static MessSnapshot fromServices(String messName, UserService users, MessAccount account) {
        return new MessSnapshot(messName, new ArrayList<>(users.allUsers()),
                new ArrayList<>(account.allTransactions()));
    }

    /** A short description used in the console and the UI. */
    public static String describe(MessSnapshot snapshot) {
        return "Snapshot[" + snapshot.messName() + ", users=" + snapshot.users().size()
                + ", transactions=" + snapshot.transactions().size() + "]";
    }
}
