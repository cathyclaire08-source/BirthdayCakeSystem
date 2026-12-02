




package com.scc.ui;

import com.scc.dao.UserDao;
import com.scc.dao.ActivityLogDao;
import com.scc.model.User;
import com.scc.model.ActivityLog;

import java.util.List;
import java.util.Scanner;

public class AdminMenu {

    private final UserDao userDao;
    private final ActivityLogDao activityLogDao;
    private final Scanner scanner;
    private final int currentAdminId;
    private final String adminUsername;

    public AdminMenu(
            UserDao userDao,
            Scanner scanner,
            int currentAdminId,
            String adminUsername) {

        this.userDao = userDao;
        this.activityLogDao = new ActivityLogDao();
        this.scanner = scanner;
        this.currentAdminId = currentAdminId;
        this.adminUsername = adminUsername;
    }

    // ==========================================
    // 1. ADMIN DASHBOARD
    // ==========================================
    public void start() {

        boolean running = true;

        while (running) {

            System.out.println("\n================================");
            System.out.println("        ADMIN DASHBOARD");
            System.out.println("================================");
            System.out.println("Logged in as: " + adminUsername);
            System.out.println("Admin ID: " + currentAdminId);
            System.out.println("--------------------------------");
            System.out.println("1. View All Users");
            System.out.println("2. View Pending Accounts");
            System.out.println("3. Approve User Account");
            System.out.println("4. Update User Role and Status");
            System.out.println("5. View System Audit Logs");
            System.out.println("6. Logout");
            System.out.println("================================");

            int choice = readIntInput("Choose an option: ");

            switch (choice) {

                case 1 -> viewAllUsers();

                case 2 -> viewPendingUsers();

                case 3 -> approveUser();

                case 4 -> updateUser();

                case 5 -> auditLogMenu();

                case 6 -> {
                    System.out.println(
                            "Admin " + adminUsername + " logged out."
                    );

                    // Authentication.java records logout.
                    // Avoid duplicate logout entries.
                    running = false;
                }

                default -> System.out.println(
                        "Invalid option. Choose 1 to 6."
                );
            }
        }
    }

    // ==========================================
    // 2. VIEW ALL USERS
    // ==========================================
    private void viewAllUsers() {

        System.out.println("\n========== ALL USERS ==========");

        displayUsers(userDao.getAllUsers());
    }

    // ==========================================
    // 3. VIEW PENDING USERS
    // ==========================================
    private void viewPendingUsers() {

        System.out.println("\n======= PENDING ACCOUNTS =======");

        displayUsers(userDao.getPendingUsers());
    }

    // ==========================================
    // 4. APPROVE USER ACCOUNT
    // ==========================================
    private void approveUser() {

        System.out.println("\n======= APPROVE ACCOUNT =======");
        System.out.println("Approving Administrator: " + adminUsername);
        System.out.println("Administrator ID: " + currentAdminId);
        System.out.println("--------------------------------");

        List<User> pendingUsers = userDao.getPendingUsers();

        if (pendingUsers.isEmpty()) {
            System.out.println("No pending accounts available.");
            return;
        }

        displayUsers(pendingUsers);

        int userId = readIntInput(
                "Enter User ID to approve (0 to cancel): "
        );

        if (userId <= 0) {
            System.out.println("Approval cancelled.");
            return;
        }

        User selectedUser = null;

        for (User user : pendingUsers) {
            if (user.id() == userId) {
                selectedUser = user;
                break;
            }
        }

        if (selectedUser == null) {
            System.out.println(
                    "Invalid User ID or account is not pending."
            );
            return;
        }

        System.out.println("\n========== APPROVAL SUMMARY ==========");
        System.out.println("Target User ID: " + selectedUser.id());
        System.out.println("Username: " + selectedUser.username());
        System.out.println("Full Name: " + selectedUser.fullName());
        System.out.println("Approved By: " + adminUsername);
        System.out.println("Administrator ID: " + currentAdminId);
        System.out.println("Approval Method: ADMIN_APPROVAL");
        System.out.println("======================================");

        System.out.print("Confirm approval? (Y/N): ");

        String confirmation = scanner.nextLine().trim();

        if (!confirmation.equalsIgnoreCase("Y")) {
            System.out.println("Approval cancelled.");
            return;
        }

        boolean success = userDao.approveUser(
                userId,
                currentAdminId
        );

        if (success) {

            System.out.println("\n================================");
            System.out.println("ACCOUNT APPROVED SUCCESSFULLY!");
            System.out.println("================================");
            System.out.println("User ID: " + userId);
            System.out.println("Approved By: " + adminUsername);
            System.out.println("Admin ID: " + currentAdminId);
            System.out.println("Approval Method: ADMIN_APPROVAL");
            System.out.println("Approval Timestamp: Recorded by database.");
            System.out.println("--------------------------------");
            System.out.println("Approval recorded in Activity Logs.");

        } else {

            System.out.println(
                    "Approval failed. Check administrator authorization, "
                            + "User ID, and account status."
            );
        }
    }

    // ==========================================
    // 5. UPDATE USER ROLE AND STATUS
    // ==========================================
    private void updateUser() {

        System.out.println("\n======= UPDATE USER =======");

        List<User> users = userDao.getAllUsers();

        if (users.isEmpty()) {
            System.out.println("No users found.");
            return;
        }

        displayUsers(users);

        int targetUserId = readIntInput(
                "Enter target User ID (0 to cancel): "
        );

        if (targetUserId <= 0) {
            System.out.println("Update cancelled.");
            return;
        }

        User targetUser = null;

        for (User user : users) {
            if (user.id() == targetUserId) {
                targetUser = user;
                break;
            }
        }

        if (targetUser == null) {
            System.out.println("User ID not found.");
            return;
        }

        // Prevent modifying the currently logged-in administrator.
        if (targetUserId == currentAdminId) {

            System.out.println(
                    "WARNING: Modifying the currently active admin "
                            + "account is restricted."
            );

            return;
        }

        // Additional protection for the first system administrator.
        if ("SYSTEM_BOOTSTRAP".equalsIgnoreCase(
                targetUser.approvalMethod())) {

            System.out.println(
                    "This is the original system administrator account."
            );

            System.out.println(
                    "Its role and account status are protected."
            );

            return;
        }

        System.out.println("\nSelected User: " + targetUser.username());
        System.out.println("Current Role: " + targetUser.role());
        System.out.println("Current Status: " + targetUser.accountStatus());

        String newRole = readValidRole();

        if (newRole == null) {
            System.out.println("Update cancelled.");
            return;
        }

        String newStatus = readValidStatus();

        if (newStatus == null) {
            System.out.println("Update cancelled.");
            return;
        }

        System.out.println("\n========== UPDATE SUMMARY ==========");
        System.out.println("User ID: " + targetUser.id());
        System.out.println("Username: " + targetUser.username());
        System.out.println("Old Role: " + targetUser.role());
        System.out.println("New Role: " + newRole);
        System.out.println("Old Status: " + targetUser.accountStatus());
        System.out.println("New Status: " + newStatus);
        System.out.println("Updated By: " + adminUsername);
        System.out.println("Administrator ID: " + currentAdminId);
        System.out.println("====================================");

        String confirmation;

        while (true) {

            System.out.print("Save changes? (Y/N): ");

            confirmation = scanner.nextLine().trim();

            if (confirmation.equalsIgnoreCase("Y")
                    || confirmation.equalsIgnoreCase("N")) {
                break;
            }

            if (confirmation.equals("0")) {
                System.out.println("Update cancelled.");
                return;
            }

            System.out.println(
                    "Invalid input. Enter Y, N, or 0 to cancel."
            );
        }

        if (confirmation.equalsIgnoreCase("N")) {
            System.out.println("Update cancelled.");
            return;
        }

        boolean success = userDao.updateUserRoleAndStatus(
                targetUserId,
                newRole,
                newStatus,
                currentAdminId
        );

        if (success) {

            System.out.println(
                    "\nUser role and account status updated successfully!"
            );

            System.out.println("Updated By: " + adminUsername);
            System.out.println("Administrator ID: " + currentAdminId);
            System.out.println("Activity recorded in audit logs.");

        } else {

            System.out.println(
                    "Update failed. The DAO may have rejected the "
                            + "requested role or status change."
            );
        }
    }

    // ==========================================
    // 6. SYSTEM AUDIT LOG MENU
    // ==========================================
    private void auditLogMenu() {

        boolean running = true;

        while (running) {

            System.out.println("\n======================================");
            System.out.println("          SYSTEM AUDIT LOGS");
            System.out.println("======================================");
            System.out.println("1. View All System Logs");
            System.out.println("2. Filter Logs by User ID");
            System.out.println("3. Clear Historical Logs");
            System.out.println("4. Back to Admin Dashboard");
            System.out.println("======================================");

            int choice = readIntInput("Choose an option: ");

            switch (choice) {

                case 1 -> viewAllAuditLogs();

                case 2 -> filterLogsByUserId();

                case 3 -> clearHistoricalLogs();

                case 4 -> running = false;

                default -> System.out.println(
                        "Invalid option. Choose 1 to 4."
                );
            }
        }
    }

    // ==========================================
    // 7. VIEW ALL AUDIT LOGS
    // ==========================================
    private void viewAllAuditLogs() {

        System.out.println(
                "\n========== ALL SYSTEM AUDIT LOGS =========="
        );

        List<ActivityLog> logs = activityLogDao.getAllLogs();

        displayAuditLogs(logs);
    }

    // ==========================================
    // 8. FILTER AUDIT LOGS BY USER ID
    // ==========================================
    private void filterLogsByUserId() {

        System.out.println("\n======= FILTER AUDIT LOGS =======");

        int userId = readIntInput(
                "Enter User ID to search (0 to cancel): "
        );

        if (userId <= 0) {
            System.out.println("Search cancelled.");
            return;
        }

        List<ActivityLog> logs =
                activityLogDao.getLogsByUserId(userId);

        System.out.println(
                "\nAudit logs for User ID: " + userId
        );

        displayAuditLogs(logs);
    }

    // ==========================================
    // 9. CLEAR HISTORICAL AUDIT LOGS
    // ==========================================
    private void clearHistoricalLogs() {

        System.out.println("\n======= CLEAR HISTORICAL LOGS =======");

        List<ActivityLog> logs = activityLogDao.getAllLogs();

        if (logs.isEmpty()) {
            System.out.println("No historical logs to clear.");
            return;
        }

        System.out.println("Total logs found: " + logs.size());

        System.out.println(
                "WARNING: This operation will permanently delete "
                        + "existing audit records."
        );

        System.out.print(
                "Type CLEAR to confirm, or anything else to cancel: "
        );

        String confirmation = scanner.nextLine().trim();

        if (!confirmation.equals("CLEAR")) {
            System.out.println("Clear operation cancelled.");
            return;
        }

        boolean success = activityLogDao.clearAllLogs();

        if (success) {

            // Record the clearing action after deleting old records.
            activityLogDao.logAction(
                    currentAdminId,
                    "AUDIT_LOGS_CLEARED",
                    "Admin ID " + currentAdminId
                            + " cleared " + logs.size()
                            + " historical audit log entries."
            );

            System.out.println(
                    "Historical logs cleared successfully."
            );

            System.out.println(
                    "A new audit entry was created to record this action."
            );

        } else {

            System.out.println(
                    "Failed to clear historical logs."
            );
        }
    }

    // ==========================================
    // 10. DISPLAY AUDIT LOGS
    // ==========================================
    private void displayAuditLogs(List<ActivityLog> logs) {

        if (logs.isEmpty()) {
            System.out.println("No audit logs found.");
            return;
        }

        System.out.printf(
                "%-5s | %-8s | %-20s | %-35s | %-20s%n",
                "ID",
                "USER ID",
                "ACTION TYPE",
                "DESCRIPTION",
                "TIMESTAMP"
        );

        System.out.println(
                "---------------------------------------------------------------------------------------------------------------"
        );

        for (ActivityLog log : logs) {

            System.out.printf(
                    "%-5d | %-8s | %-20s | %-35s | %-20s%n",
                    log.getId(),
                    log.getUserId() == 0
                            ? "SYSTEM"
                            : String.valueOf(log.getUserId()),
                    truncate(log.getActionType(), 20),
                    truncate(log.getDescription(), 35),
                    truncate(log.getTimestamp(), 20)
            );
        }

        System.out.println(
                "---------------------------------------------------------------------------------------------------------------"
        );

        System.out.println("Total records: " + logs.size());
    }

    // ==========================================
    // 11. DISPLAY USER APPROVAL INFORMATION
    // ==========================================
    private void displayUsers(List<User> users) {

        if (users.isEmpty()) {
            System.out.println("No users found.");
            return;
        }

        System.out.println("\n========== USER INFORMATION ==========");

        for (User user : users) {

            System.out.println("----------------------------------------");
            System.out.println("User ID: " + user.id());
            System.out.println("Full Name: " + safe(user.fullName()));
            System.out.println("Username: " + safe(user.username()));
            System.out.println("Role: " + safe(user.role()));
            System.out.println("Account Status: " + safe(user.accountStatus()));

            System.out.println("\nApproval Information:");

            if (user.approvedBy() == null) {

                if ("SYSTEM_BOOTSTRAP".equalsIgnoreCase(
                        user.approvalMethod())) {

                    System.out.println("Approved By: SYSTEM");
                    System.out.println("Approver ID: N/A");
                } else {

                    System.out.println("Approved By: Not yet approved");
                    System.out.println("Approver ID: N/A");
                }

            } else {

                System.out.println(
                        "Approved By: "
                                + safe(user.approvedByUsername())
                );

                System.out.println(
                        "Approver ID: " + user.approvedBy()
                );
            }

            System.out.println(
                    "Approval Date: " + safe(user.approvedAt())
            );

            System.out.println(
                    "Approval Method: " + safe(user.approvalMethod())
            );
        }

        System.out.println("----------------------------------------");
        System.out.println("Total users: " + users.size());
    }

    // ==========================================
    // 12. TRUNCATE LONG TEXT
    // ==========================================
    private String truncate(String value, int maxLength) {

        if (value == null) {
            return "";
        }

        if (value.length() <= maxLength) {
            return value;
        }

        return value.substring(0, maxLength - 3) + "...";
    }

    // ==========================================
    // 13. HANDLE NULL VALUES
    // ==========================================
    private String safe(String value) {

        if (value == null || value.isBlank()) {
            return "N/A";
        }

        return value;
    }

    // ==========================================
    // 14. READ INTEGER INPUT
    // ==========================================
    private int readIntInput(String prompt) {

        while (true) {

            System.out.print(prompt);

            String input = scanner.nextLine().trim();

            try {

                return Integer.parseInt(input);

            } catch (NumberFormatException e) {

                System.out.println(
                        "Invalid input. Please enter a whole number."
                );
            }
        }
    }

    // ==========================================
    // 15. VALIDATE USER ROLE
    // ADMIN IS NOT AVAILABLE FOR ASSIGNMENT
    // ==========================================
    private String readValidRole() {

        while (true) {

            System.out.println("\nAvailable roles:");
            System.out.println("1. CUSTOMER");
            System.out.println("2. BAKER");
            System.out.println("3. ORDER_CLERK");
            System.out.println("Enter 0 to cancel.");

            System.out.print("Enter new role: ");

            String role = scanner.nextLine()
                    .trim()
                    .toUpperCase();

            if (role.equals("0")) {
                return null;
            }

            switch (role) {

                case "1", "CUSTOMER" -> {
                    return "CUSTOMER";
                }

                case "2", "BAKER" -> {
                    return "BAKER";
                }

                case "3", "ORDER_CLERK" -> {
                    return "ORDER_CLERK";
                }

                default -> System.out.println(
                        "Invalid role. Choose CUSTOMER, BAKER, "
                                + "ORDER_CLERK, or 0 to cancel."
                );
            }
        }
    }

    // ==========================================
    // 16. VALIDATE ACCOUNT STATUS
    // ==========================================
    private String readValidStatus() {

        while (true) {

            System.out.println("\nAvailable statuses:");
            System.out.println("1. APPROVED");
            System.out.println("2. PENDING");
            System.out.println("Enter 0 to cancel.");

            System.out.print("Enter new status: ");

            String status = scanner.nextLine()
                    .trim()
                    .toUpperCase();

            if (status.equals("0")) {
                return null;
            }

            switch (status) {

                case "1", "APPROVED" -> {
                    return "APPROVED";
                }

                case "2", "PENDING" -> {
                    return "PENDING";
                }

                default -> System.out.println(
                        "Invalid status. Enter APPROVED, PENDING, "
                                + "or 0 to cancel."
                );
            }
        }
    }
}







