




package com.scc.ui;

import com.scc.dao.UserDao;
import com.scc.dao.ActivityLogDao;

import java.util.Scanner;

public class Authentication {

    private final UserDao userDao;
    private final Scanner scanner;
    private final MainMenu mainMenu;
    private final ActivityLogDao activityLogDao;

    public Authentication(UserDao userDao, Scanner scanner) {

        this.userDao = userDao;
        this.scanner = scanner;
        this.mainMenu = new MainMenu(scanner);
        this.activityLogDao = new ActivityLogDao();
    }

    // ==========================================
    // 1. MAIN AUTHENTICATION MENU
    // ==========================================

    public void start() {

        boolean running = true;

        while (running) {

            String choice = mainMenu.showMenu();

            switch (choice) {

                case "1" ->
                        registerUser();

                case "2" ->
                        loginUser();

                case "3" -> {

                    System.out.println(
                            "Thank you for using the Birthday Cake Ordering System!"
                    );

                    running = false;
                }

                default ->
                        System.out.println(
                                "Invalid option. Please try again."
                        );
            }
        }
    }


    // ==========================================
    // 2. USER REGISTRATION
    // ==========================================

    private void registerUser() {

        System.out.println("\n================================");
        System.out.println("         USER REGISTRATION");
        System.out.println("================================");

        System.out.print("Enter username: ");
        String username = scanner.nextLine().trim();

        System.out.print("Enter full name: ");
        String fullName = scanner.nextLine().trim();

        System.out.print("Enter password: ");
        String password = scanner.nextLine();

        System.out.println("\nAvailable Roles:");
        System.out.println("1. CUSTOMER");
        System.out.println("2. BAKER");
        System.out.println("3. ORDER_CLERK");

        System.out.print("Enter role: ");
        String role = scanner.nextLine().trim().toUpperCase();

        System.out.print("Enter contact number: ");
        String contactNumber = scanner.nextLine().trim();

        // REGISTER USER
        boolean registered = userDao.registerUser(
                username,
                fullName,
                password,
                role,
                contactNumber
        );

        if (!registered) {

            System.out.println(
                    "Registration unsuccessful. Please try again."
            );

            return;
        }

        System.out.println("\nRegistration process completed.");

        if (role.equals("ADMIN")) {

            System.out.println(
                    "ADMIN registration is controlled by the system."
            );

        } else {

            System.out.println(
                    "Your account is awaiting ADMIN approval."
            );
        }
    }


    // ==========================================
    // 3. USER LOGIN
    // ==========================================

    private void loginUser() {

        System.out.println("\n================================");
        System.out.println("             USER LOGIN");
        System.out.println("================================");

        System.out.print("Enter username: ");
        String username = scanner.nextLine().trim();

        System.out.print("Enter password: ");
        String password = scanner.nextLine();

        // VERIFY APPROVED USER ROLE
        String role = userDao.getApprovedUserRole(
                username,
                password
        );

        if (role == null) {

            System.out.println(
                    "Login unsuccessful. Please check your credentials "
                            + "or account status."
            );

            return;
        }

        // RETRIEVE USER ID
        int userId = userDao.getApprovedUserId(
                username,
                password
        );

        if (userId <= 0) {

            System.out.println(
                    "Unable to retrieve user account information."
            );

            return;
        }

        // NORMALIZE USER ROLE
        String normalizedRole = role.trim().toUpperCase();

        // VALIDATE USER ROLE
        if (!normalizedRole.equals("ADMIN")
                && !normalizedRole.equals("CUSTOMER")
                && !normalizedRole.equals("BAKER")
                && !normalizedRole.equals("ORDER_CLERK")) {

            System.out.println(
                    "No menu is available for this user role. "
                            + "Please contact the administrator."
            );

            return;
        }

        // LOGIN SUCCESS MESSAGE
        System.out.println("\nLogin successful!");
        System.out.println("Welcome, " + username + "!");
        System.out.println("User ID: " + userId);
        System.out.println("Role: " + normalizedRole);

        // RECORD LOGIN ACTIVITY
        activityLogDao.logAction(
                userId,
                "LOGIN",
                "User " + username
                        + " (ID: " + userId + ") logged in."
        );

        // OPEN USER MENU AND RECORD LOGOUT
        try {

            openUserMenu(
                    normalizedRole,
                    userId,
                    username
            );

        } finally {

            // RECORD LOGOUT AFTER USER EXITS MENU
            activityLogDao.logAction(
                    userId,
                    "LOGOUT",
                    "User " + username
                            + " (ID: " + userId + ") logged out."
            );

            System.out.println("\nYou have successfully logged out.");
        }
    }


    // ==========================================
    // 4. OPEN APPROPRIATE USER MENU
    // ==========================================

    private void openUserMenu(
            String role,
            int userId,
            String username) {

        switch (role) {

            case "ADMIN" -> {

                System.out.println("\nOpening ADMIN Menu...");

                new AdminMenu(
                        userDao,
                        scanner,
                        userId,
                        username
                ).start();
            }

            case "CUSTOMER" -> {

                System.out.println("\nOpening CUSTOMER Menu...");

                new CustomerMenu(
                        scanner,
                        userId,
                        username
                ).start();
            }

            case "BAKER" -> {

                System.out.println("\nOpening BAKER Menu...");

                new BakerMenu(
                        scanner,
                        userId,
                        username
                ).start();
            }

            case "ORDER_CLERK" -> {

                System.out.println("\nOpening ORDER CLERK Menu...");

                new OrderClerkMenu(
                        scanner,
                        userId,
                        username
                ).start();
            }

            default ->
                    System.out.println(
                            "Unable to open user menu."
                    );
        }
    }
}










