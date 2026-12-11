package com.smartmeal.model;

import com.smartmeal.exception.DuplicateUserException;
import com.smartmeal.interfaces.Notifiable;
import com.smartmeal.interfaces.Payable;
import com.smartmeal.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests that cover the OOP syllabus: abstraction, inheritance, overriding,
 * constructor chaining, polymorphism, interfaces, equals/hashCode.
 */
class UserHierarchyTest {

    private UserService users;

    @BeforeEach
    void setUp() {
        users = new UserService();
    }

    @Test
    @DisplayName("User is abstract - it cannot be instantiated")
    void userIsAbstract() throws Exception {
        int modifiers = User.class.getModifiers();
        assertTrue(java.lang.reflect.Modifier.isAbstract(modifiers));
        // proof at the language level:
        // new User("a", "b", "c", "d"); // <- does not compile
    }

    @Test
    @DisplayName("all four roles extend User (generalization / IS-A)")
    void generalization() {
        assertTrue(User.class.isAssignableFrom(Admin.class));
        assertTrue(User.class.isAssignableFrom(Member.class));
        assertTrue(User.class.isAssignableFrom(Manager.class));
        assertTrue(User.class.isAssignableFrom(Staff.class));
        // multilevel: Manager -> Member -> User
        assertTrue(Member.class.isAssignableFrom(Manager.class));
    }

    @Test
    @DisplayName("runtime polymorphism: one array, four different role names")
    void polymorphicArray() {
        User[] people = {
                UserService.newAdmin("a", "p", "Admin One", "1", "Mess"),
                UserService.newManager("m", "p", "Manager One", "2", "A-1"),
                UserService.newMember("s", "p", "Member One", "3", "A-2"),
                UserService.newStaff("k", "p", "Staff One", "4", "Cook")
        };
        String[] expected = { "ADMIN", "MANAGER", "MEMBER", "STAFF" };
        for (int i = 0; i < people.length; i++) {
            assertEquals(expected[i], people[i].getRoleName());
        }
    }

    @Test
    @DisplayName("overridden permission methods differ per role")
    void overriddenPermissions() {
        User admin = UserService.newAdmin("a", "p", "A", "1", "Mess");
        User manager = UserService.newManager("m", "p", "M", "2", "A-1");
        User member = UserService.newMember("s", "p", "S", "3", "A-2");
        User staff = UserService.newStaff("k", "p", "K", "4", "Cook");

        assertTrue(admin.canManageMeals());
        assertTrue(admin.canManageMembers());
        assertTrue(manager.canManageMeals());
        assertFalse(manager.canManageMembers()); // managers cannot delete members
        assertFalse(member.canManageMeals());
        assertFalse(staff.canManageMeals());
    }

    @Test
    @DisplayName("interfaces: Member is Payable and Notifiable, Staff is neither")
    void interfaces() {
        Member member = UserService.newMember("s", "p", "S", "3", "A-2");
        assertTrue(member instanceof Payable);
        assertTrue(member instanceof Notifiable);
        assertTrue(UserService.newAdmin("a", "p", "A", "1", "M") instanceof Notifiable);
        assertFalse(UserService.newStaff("k", "p", "K", "4", "Cook") instanceof Payable);
    }

    @Test
    @DisplayName("Payable contract: due amount and payment summary")
    void payableContract() {
        Member member = UserService.newMember("s", "p", "S", "3", "A-2");
        member.getBalance().addMeals(40);
        member.getBalance().setMealRate(Money.of("25.00"));
        member.pay(Money.of(700));
        assertEquals(Money.of(300), member.getDueAmount());
        assertFalse(member.isSettled());
        assertTrue(member.getPaymentSummary().contains("due 300.00"));
    }

    @Test
    @DisplayName("equals/hashCode use the username, not the object identity")
    void objectClassContract() throws DuplicateUserException {
        Member a = UserService.newMember("rafi", "p", "Rafi", "1", "A-1");
        users.addUser(a);
        User loaded = users.findByUsername("RAFI").orElseThrow();
        assertEquals(a, loaded);
        assertEquals(a.hashCode(), loaded.hashCode());
        // an Admin with the same username is a different class -> not equal
        Admin admin = UserService.newAdmin("rafi", "p", "Rafi", "1", "M");
        assertNotEquals(a, admin);
    }

    @Test
    @DisplayName("duplicate usernames are rejected with a custom exception")
    void duplicateUser() throws Exception {
        users.addUser(UserService.newMember("rafi", "p", "Rafi", "1", "A-1"));
        assertThrows(DuplicateUserException.class,
                () -> users.addUser(UserService.newMember("RAFI", "p", "Other", "2", "A-2")));
    }

    @Test
    @DisplayName("login hashes the password; wrong password fails")
    void login() throws Exception {
        users.addUser(UserService.newMember("rafi", "secret", "Rafi", "1", "A-1"));
        assertNotNull(users.login("rafi", "secret"));
        assertThrows(com.smartmeal.exception.AuthenticationException.class,
                () -> users.login("rafi", "wrong"));
        assertThrows(com.smartmeal.exception.AuthenticationException.class,
                () -> users.login("ghost", "secret"));
    }

    @Test
    @DisplayName("aggregation: a member references a manager that lives independently")
    void aggregation() {
        Manager manager = UserService.newManager("m", "p", "M", "2", "A-1");
        Member member = UserService.newMember("s", "p", "S", "3", "A-2");
        member.setSupervisor(manager);
        assertEquals(manager, member.getSupervisor());
        // the manager still exists after the member is dropped
        member = null;
        assertNotNull(manager);
        assertEquals("MANAGER", manager.getRoleName());
    }

    @Test
    @DisplayName("composition: each member owns its own balance object")
    void composition() {
        Member a = UserService.newMember("a", "p", "A", "1", "A-1");
        Member b = UserService.newMember("b", "p", "B", "2", "A-2");
        assertNotNull(a.getBalance());
        assertNotSame(a.getBalance(), b.getBalance());
        a.getBalance().addDeposit(Money.of(100));
        assertEquals(Money.zero(), b.getBalance().getTotalDeposit()); // no shared state
    }

    @Test
    @DisplayName("multilevel constructor chain runs top-down (User -> Member -> Manager)")
    void constructorChaining() {
        Manager manager = UserService.newManager("m", "p", "Tanvir", "017", "A-1");
        // fields set by the User constructor
        assertEquals("m", manager.getUsername());
        assertEquals("Tanvir", manager.getFullName());
        assertNotNull(manager.getCreatedAt());
        // field set by the Member constructor
        assertEquals("A-1", manager.getRoomNo());
        // field set by the Manager class itself
        assertEquals("MANAGER", manager.getRoleName());
    }

    @Test
    @DisplayName("notifications go through the Notifiable interface only")
    void notifications() throws Exception {
        users.addUser(UserService.newAdmin("a", "p", "A", "1", "M"));
        users.addUser(UserService.newMember("s", "p", "S", "3", "A-2"));
        users.addUser(UserService.newStaff("k", "p", "K", "4", "Cook"));
        // 2 of the 3 users are Notifiable
        assertEquals(2, users.broadcast("Meal rate published"));
    }

    @Test
    @DisplayName("printAllRoles demonstrates dynamic method dispatch")
    void dynamicDispatch() throws Exception {
        users.addUser(UserService.newAdmin("a", "p", "A", "1", "M"));
        users.addUser(UserService.newMember("s", "p", "S", "3", "A-2"));
        List<String> lines = users.printAllRoles();
        assertEquals(2, lines.size());
        assertTrue(lines.get(0).startsWith("ADMIN"));
        assertTrue(lines.get(1).startsWith("MEMBER"));
    }
}
