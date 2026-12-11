package com.smartmeal.service;

import com.smartmeal.exception.AuthenticationException;
import com.smartmeal.exception.DuplicateUserException;
import com.smartmeal.exception.MealManagerException;
import com.smartmeal.exception.UserNotFoundException;
import com.smartmeal.interfaces.Notifiable;
import com.smartmeal.model.Admin;
import com.smartmeal.model.Manager;
import com.smartmeal.model.Member;
import com.smartmeal.model.Staff;
import com.smartmeal.model.User;
import com.smartmeal.util.PasswordHasher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * In-memory user directory + login logic.
 *
 * <p>
 * SYLLABUS ----- Generalization in action: the methods take and return
 * {@link User} (the abstract parent) while the list actually holds
 * {@code Admin}, {@code Manager}, {@code Member} and {@code Staff} objects.
 * {@link #printAllRoles()} shows <em>polymorphic behaviour</em>: one call to
 * {@code getRoleName()} produces four different results.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Exception handling: {@link #addUser(User)} declares
 * {@code throws DuplicateUserException}; the login method declares
 * {@code throws AuthenticationException}. Callers (the REST controller, the
 * web UI) must deal with them.
 * </p>
 */
public class UserService {

    /**
     * Users are stored in a List on purpose - we want an ordered, array-like
     * structure.
     */
    private final List<User> users = new ArrayList<>();

    private long nextId = 1;

    public UserService() {
        // nothing to do - users can be seeded by config.DataSeeder
    }

    /**
     * Registers a new user.
     *
     * @throws DuplicateUserException when the username already exists
     */
    public User addUser(User user) throws DuplicateUserException {
        if (user == null) {
            throw new IllegalArgumentException("user must not be null");
        }
        if (findByUsername(user.getUsername()).isPresent()) {
            throw new DuplicateUserException(user.getUsername()); // throw keyword
        }
        user.setId(nextId++);
        users.add(user);
        return user;
    }

    /** Removes a user, returning true when something was removed. */
    public boolean removeUser(Long id) {
        return users.removeIf(u -> Objects.equals(u.getId(), id));
    }

    public Optional<User> findById(Long id) {
        return users.stream().filter(u -> Objects.equals(u.getId(), id)).findFirst();
    }

    public Optional<User> findByUsername(String username) {
        return users.stream()
                .filter(u -> u.getUsername().equalsIgnoreCase(username))
                .findFirst();
    }

    /**
     * @throws UserNotFoundException if the user does not exist
     */
    public User requireUser(Long id) throws UserNotFoundException {
        return findById(id).orElseThrow(() -> new UserNotFoundException("No user found with id " + id));
    }

    /**
     * Login check. The password is hashed before comparison - the raw password
     * is never stored.
     *
     * @throws AuthenticationException when the username or the password is wrong
     */
    public User login(String username, String rawPassword) throws AuthenticationException {
        User user = findByUsername(username)
                .orElseThrow(() -> new AuthenticationException("No account found for username '" + username + "'"));
        if (!user.passwordMatches(rawPassword)) {
            throw new AuthenticationException("Wrong password for '" + username + "'");
        }
        return user;
    }

    /** Changes a password; the member must confirm the old one. */
    public void changePassword(Long userId, String oldPassword, String newPassword)
            throws UserNotFoundException, AuthenticationException {
        User user = requireUser(userId);
        if (!user.passwordMatches(oldPassword)) {
            throw new AuthenticationException("Current password is incorrect");
        }
        user.changePassword(newPassword);
    }

    public List<User> allUsers() {
        return Collections.unmodifiableList(users);
    }

    /** Only members (used for the member list screen and report). */
    public List<Member> allMembers() {
        List<Member> result = new ArrayList<>();
        for (User u : users) {
            if (u instanceof Member m) { // pattern matching for instanceof (Java 16+)
                result.add(m);
            }
        }
        return result;
    }

    public List<Admin> allAdmins() {
        List<Admin> result = new ArrayList<>();
        for (User u : users) {
            if (u instanceof Admin a) {
                result.add(a);
            }
        }
        return result;
    }

    public int userCount() {
        return users.size();
    }

    // ------------------------------------------------------------------
    // Demos for the viva (Phase 1)
    // ------------------------------------------------------------------
    /**
     * Calls a method that exists ONLY in the abstract parent, on a list of
     * objects of four different concrete classes. This is runtime
     * polymorphism (dynamic method dispatch) at work.
     */
    public List<String> printAllRoles() {
        List<String> lines = new ArrayList<>();
        for (User u : users) {
            lines.add(u.getRoleName() + " -> " + u.getDashboardTitle());
        }
        return lines;
    }

    /**
     * Broadcasts a message to every user that implements {@link Notifiable}.
     * Admin, Manager and Member implement it; Staff does not.
     */
    public int broadcast(String message) throws MealManagerException {
        int sent = 0;
        for (User u : users) {
            if (u instanceof Notifiable n) {
                n.notify(message);
                sent++;
            }
        }
        return sent;
    }

    /** Convenience factory: creates a member with a hashed password. */
    public static Member newMember(String username, String password, String fullName,
            String phone, String roomNo) {
        return new Member(username, PasswordHasher.hash(password), fullName, phone, roomNo);
    }

    public static Admin newAdmin(String username, String password, String fullName,
            String phone, String messName) {
        return new Admin(username, PasswordHasher.hash(password), fullName, phone, messName);
    }

    public static Manager newManager(String username, String password, String fullName,
            String phone, String roomNo) {
        return new Manager(username, PasswordHasher.hash(password), fullName, phone, roomNo);
    }

    public static Staff newStaff(String username, String password, String fullName,
            String phone, String jobTitle) {
        return new Staff(username, PasswordHasher.hash(password), fullName, phone, jobTitle);
    }
}
