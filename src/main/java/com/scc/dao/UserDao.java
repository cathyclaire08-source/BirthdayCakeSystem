




package com.scc.dao;

import com.scc.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class UserDao {

    // ==========================================
    // 1. REGISTER USER
    // FIRST USER AUTOMATICALLY BECOMES ADMIN
    // ==========================================
    public boolean registerUser(
            String username,
            String fullName,
            String password,
            String roles,
            String contactNumber) {

        if (username == null || username.isBlank()
                || fullName == null || fullName.isBlank()
                || password == null || password.isBlank()
                || roles == null || roles.isBlank()
                || contactNumber == null || contactNumber.isBlank()) {

            System.err.println("All required fields must be filled.");
            return false;
        }

        String requestedRole = roles.trim().toUpperCase();

        if (!requestedRole.equals("ADMIN")
                && !requestedRole.equals("CUSTOMER")
                && !requestedRole.equals("BAKER")
                && !requestedRole.equals("ORDER_CLERK")) {

            System.err.println("Invalid user role.");
            return false;
        }

        try (Connection conn = DatabaseConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {

                // ENSURE PERMANENT BOOTSTRAP RECORD EXISTS
                ensureBootstrapState(conn);

                // ONLY ONE REGISTRATION CAN CLAIM FIRST ADMIN
                boolean firstAdmin;

                try (PreparedStatement pstmt = conn.prepareStatement("""
                        UPDATE system_settings
                        SET setting_value = '1'
                        WHERE setting_key = 'FIRST_ADMIN_CREATED'
                          AND setting_value = '0'
                        """)) {

                    firstAdmin = pstmt.executeUpdate() == 1;
                }

                // PREVENT SUBSEQUENT ADMIN REGISTRATION
                if (!firstAdmin && requestedRole.equals("ADMIN")) {

                    conn.rollback();

                    System.err.println(
                            "ADMIN registration is restricted. "
                                    + "The first ADMIN has already been created."
                    );

                    return false;
                }

                String finalRole = firstAdmin
                        ? "ADMIN"
                        : requestedRole;

                String finalStatus = firstAdmin
                        ? "APPROVED"
                        : "PENDING";

                String approvalMethod = firstAdmin
                        ? "SYSTEM_BOOTSTRAP"
                        : "NONE";

                String insertSql = """
                    INSERT INTO users (
                        username,
                        full_name,
                        password,
                        roles,
                        contact_number,
                        account_status,
                        approved_by,
                        approved_at,
                        approval_method
                    )
                    VALUES (
                        ?, ?, ?, ?, ?, ?,
                        NULL,
                        CASE WHEN ? = 1
                            THEN CURRENT_TIMESTAMP
                            ELSE NULL
                        END,
                        ?
                    )
                    """;

                int newUserId;

                try (PreparedStatement pstmt =
                             conn.prepareStatement(insertSql)) {

                    pstmt.setString(1, username.trim());
                    pstmt.setString(2, fullName.trim());
                    pstmt.setString(3, password);
                    pstmt.setString(4, finalRole);
                    pstmt.setString(5, contactNumber.trim());
                    pstmt.setString(6, finalStatus);
                    pstmt.setInt(7, firstAdmin ? 1 : 0);
                    pstmt.setString(8, approvalMethod);

                    pstmt.executeUpdate();
                }

                try (PreparedStatement pstmt =
                             conn.prepareStatement(
                                     "SELECT last_insert_rowid()")) {

                    try (ResultSet rs = pstmt.executeQuery()) {

                        if (!rs.next()) {
                            throw new SQLException(
                                    "Unable to retrieve registered user ID."
                            );
                        }

                        newUserId = rs.getInt(1);
                    }
                }

                if (firstAdmin) {

                    insertActivityLog(
                            conn,
                            newUserId,
                            "FIRST_ADMIN_BOOTSTRAPPED",
                            "First administrator automatically registered "
                                    + "and approved by the system. "
                                    + "User ID: " + newUserId
                    );

                    System.out.println(
                            "First administrator registered successfully!"
                    );

                    System.out.println(
                            "ADMIN account automatically APPROVED."
                    );

                } else {

                    System.out.println(
                            "Registration successful! "
                                    + "Account is PENDING approval."
                    );
                }

                conn.commit();
                return true;

            } catch (SQLException e) {

                conn.rollback();
                throw e;
            }

        } catch (SQLException e) {

            System.err.println(
                    "Registration failed: " + e.getMessage()
            );

            return false;
        }
    }


    // ==========================================
    // 2. PERMANENT FIRST ADMIN BOOTSTRAP
    // ==========================================
    private void ensureBootstrapState(
            Connection conn
    ) throws SQLException {

        try (PreparedStatement pstmt = conn.prepareStatement("""
                CREATE TABLE IF NOT EXISTS system_settings (
                    setting_key TEXT PRIMARY KEY,
                    setting_value TEXT NOT NULL
                )
                """)) {

            pstmt.executeUpdate();
        }

        // Existing databases with users are treated as
        // already having completed the first ADMIN setup.

        try (PreparedStatement pstmt = conn.prepareStatement("""
                INSERT OR IGNORE INTO system_settings
                    (setting_key, setting_value)
                SELECT
                    'FIRST_ADMIN_CREATED',
                    CASE
                        WHEN EXISTS (SELECT 1 FROM users)
                        THEN '1'
                        ELSE '0'
                    END
                """)) {

            pstmt.executeUpdate();
        }
    }


    // ==========================================
    // 3. LOGIN USER
    // ==========================================
    public boolean loginUser(
            String username,
            String password) {

        String sql = """
            SELECT id
            FROM users
            WHERE username = ?
              AND password = ?
              AND account_status = 'APPROVED'
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, username);
            pstmt.setString(2, password);

            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException e) {

            System.err.println("Login failed: " + e.getMessage());
            return false;
        }
    }


    // ==========================================
    // 4. GET APPROVED USER ROLE
    // ==========================================
    public String getApprovedUserRole(
            String username,
            String password) {

        String sql = """
            SELECT roles
            FROM users
            WHERE username = ?
              AND password = ?
              AND account_status = 'APPROVED'
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, username);
            pstmt.setString(2, password);

            try (ResultSet rs = pstmt.executeQuery()) {

                if (rs.next()) {
                    return rs.getString("roles");
                }
            }

        } catch (SQLException e) {

            System.err.println(
                    "Unable to retrieve user role: " + e.getMessage()
            );
        }

        return null;
    }


    // ==========================================
    // 5. GET ALL USERS
    // INCLUDING APPROVAL INFORMATION
    // ==========================================
    public List<User> getAllUsers() {

        String sql = """
            SELECT
                u.id,
                u.full_name,
                u.username,
                u.roles,
                u.account_status,
                u.approved_by,
                u.approved_at,
                u.approval_method,
                a.username AS approved_by_username

            FROM users u

            LEFT JOIN users a
                ON u.approved_by = a.id

            ORDER BY u.id
            """;

        return fetchUsers(sql);
    }


    // ==========================================
    // 6. GET PENDING USERS
    // ==========================================
    public List<User> getPendingUsers() {

        String sql = """
            SELECT
                u.id,
                u.full_name,
                u.username,
                u.roles,
                u.account_status,
                u.approved_by,
                u.approved_at,
                u.approval_method,
                a.username AS approved_by_username

            FROM users u

            LEFT JOIN users a
                ON u.approved_by = a.id

            WHERE u.account_status = 'PENDING'

            ORDER BY u.id
            """;

        return fetchUsers(sql);
    }


    // ==========================================
    // 7. SHARED USER RETRIEVAL
    // ==========================================
    private List<User> fetchUsers(String sql) {

        List<User> users = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {

                int approvedByValue = rs.getInt("approved_by");

                Integer approvedBy = rs.wasNull()
                        ? null
                        : approvedByValue;

                users.add(new User(
                        rs.getInt("id"),
                        rs.getString("full_name"),
                        rs.getString("username"),
                        rs.getString("roles"),
                        rs.getString("account_status"),
                        approvedBy,
                        rs.getString("approved_at"),
                        rs.getString("approval_method"),
                        rs.getString("approved_by_username")
                ));
            }

        } catch (SQLException e) {

            System.err.println(
                    "Unable to retrieve users: " + e.getMessage()
            );
        }

        return users;
    }


    // ==========================================
    // 8. APPROVE USER
    // LEGACY METHOD - DISABLED
    // ==========================================
    public boolean approveUser(int userId) {

        System.err.println(
                "Approval requires the logged-in ADMIN user ID."
        );

        return false;
    }


    // ==========================================
    // 9. APPROVE USER WITH ADMIN AUDIT LOG
    // ==========================================
    public boolean approveUser(
            int userId,
            int adminId) {

        if (adminId <= 0) {
            System.err.println("Invalid administrator ID.");
            return false;
        }

        String updateSql = """
            UPDATE users
            SET account_status = 'APPROVED',
                approved_by = ?,
                approved_at = CURRENT_TIMESTAMP,
                approval_method = 'ADMIN_APPROVAL'
            WHERE id = ?
              AND account_status = 'PENDING'
            """;

        try (Connection conn = DatabaseConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {

                if (!isApprovedAdmin(conn, adminId)) {

                    conn.rollback();

                    System.err.println(
                            "Unauthorized approval attempt."
                    );

                    return false;
                }

                String approvedUsername;

                try (PreparedStatement select =
                             conn.prepareStatement("""
                                     SELECT username
                                     FROM users
                                     WHERE id = ?
                                     """)) {

                    select.setInt(1, userId);

                    try (ResultSet rs = select.executeQuery()) {

                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }

                        approvedUsername = rs.getString("username");
                    }
                }

                try (PreparedStatement pstmt =
                             conn.prepareStatement(updateSql)) {

                    pstmt.setInt(1, adminId);
                    pstmt.setInt(2, userId);

                    if (pstmt.executeUpdate() != 1) {
                        conn.rollback();
                        return false;
                    }
                }

                insertActivityLog(
                        conn,
                        adminId,
                        "USER_APPROVED",
                        "Admin ID " + adminId
                                + " approved User ID " + userId
                                + " (Username: " + approvedUsername + ")"
                );

                conn.commit();
                return true;

            } catch (SQLException e) {

                conn.rollback();
                throw e;
            }

        } catch (SQLException e) {

            System.err.println(
                    "Unable to approve user: " + e.getMessage()
            );

            return false;
        }
    }


    // ==========================================
    // 10. REJECT USER
    // ==========================================
    public boolean rejectUser(int userId) {

        String sql = """
            UPDATE users
            SET account_status = 'REJECTED'
            WHERE id = ?
              AND account_status = 'PENDING'
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, userId);

            return pstmt.executeUpdate() == 1;

        } catch (SQLException e) {

            System.err.println(
                    "Unable to reject user: " + e.getMessage()
            );

            return false;
        }
    }


    // ==========================================
    // 11. UPDATE USER ROLE AND STATUS
    // LEGACY METHOD - DISABLED
    // ==========================================
    public boolean updateUserRoleAndStatus(
            int userId,
            String newRole,
            String newStatus) {

        System.err.println(
                "Updating users requires the logged-in ADMIN user ID."
        );

        return false;
    }


    // ==========================================
    // 12. UPDATE ROLE AND STATUS WITH AUDIT LOG
    // ==========================================
    public boolean updateUserRoleAndStatus(
            int userId,
            String newRole,
            String newStatus,
            int adminId) {

        if (adminId <= 0
                || newRole == null || newRole.isBlank()
                || newStatus == null || newStatus.isBlank()) {

            return false;
        }

        newRole = newRole.trim().toUpperCase();
        newStatus = newStatus.trim().toUpperCase();

        if (!newRole.equals("ADMIN")
                && !newRole.equals("CUSTOMER")
                && !newRole.equals("BAKER")
                && !newRole.equals("ORDER_CLERK")) {

            return false;
        }

        if (!newStatus.equals("APPROVED")
                && !newStatus.equals("PENDING")) {

            return false;
        }

        String selectSql = """
            SELECT roles, account_status, approval_method
            FROM users
            WHERE id = ?
            """;

        String updateSql = """
            UPDATE users
            SET roles = ?,
                account_status = ?,

                approved_by = CASE
                    WHEN ? = 1 THEN ?
                    ELSE approved_by
                END,

                approved_at = CASE
                    WHEN ? = 1 THEN CURRENT_TIMESTAMP
                    ELSE approved_at
                END,

                approval_method = CASE
                    WHEN ? = 1 THEN 'ADMIN_APPROVAL'
                    ELSE approval_method
                END

            WHERE id = ?
            """;

        try (Connection conn = DatabaseConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {

                if (!isApprovedAdmin(conn, adminId)) {

                    conn.rollback();
                    return false;
                }

                String oldRole;
                String oldStatus;
                String approvalMethod;

                try (PreparedStatement select =
                             conn.prepareStatement(selectSql)) {

                    select.setInt(1, userId);

                    try (ResultSet rs = select.executeQuery()) {

                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }

                        oldRole = rs.getString("roles");
                        oldStatus = rs.getString("account_status");
                        approvalMethod = rs.getString("approval_method");
                    }
                }

                // PROTECT THE FIRST ADMIN
                if ("SYSTEM_BOOTSTRAP".equals(approvalMethod)
                        && (!newRole.equals("ADMIN")
                        || !newStatus.equals("APPROVED"))) {

                    conn.rollback();

                    System.err.println(
                            "The original bootstrap ADMIN cannot be demoted "
                                    + "or deactivated through this operation."
                    );

                    return false;
                }

                // PREVENT CREATING ADDITIONAL ADMIN ACCOUNTS
                if (newRole.equals("ADMIN")
                        && !oldRole.equals("ADMIN")) {

                    conn.rollback();

                    System.err.println(
                            "Additional ADMIN assignments are restricted."
                    );

                    return false;
                }

                boolean newlyApproved =
                        "APPROVED".equals(newStatus)
                                && !"APPROVED".equals(oldStatus);

                try (PreparedStatement update =
                             conn.prepareStatement(updateSql)) {

                    update.setString(1, newRole);
                    update.setString(2, newStatus);

                    update.setInt(3, newlyApproved ? 1 : 0);
                    update.setInt(4, adminId);

                    update.setInt(5, newlyApproved ? 1 : 0);
                    update.setInt(6, newlyApproved ? 1 : 0);

                    update.setInt(7, userId);

                    if (update.executeUpdate() != 1) {
                        conn.rollback();
                        return false;
                    }
                }

                String description =
                        "Admin ID " + adminId
                                + " updated User ID " + userId
                                + " | Role: " + oldRole + " -> " + newRole
                                + " | Status: " + oldStatus + " -> " + newStatus;

                insertActivityLog(
                        conn,
                        adminId,
                        "USER_UPDATED",
                        description
                );

                if (newlyApproved) {

                    insertActivityLog(
                            conn,
                            adminId,
                            "USER_APPROVED",
                            "Admin ID " + adminId
                                    + " approved User ID " + userId
                                    + " through user status update."
                    );
                }

                conn.commit();
                return true;

            } catch (SQLException e) {

                conn.rollback();
                throw e;
            }

        } catch (SQLException e) {

            System.err.println(
                    "Unable to update user: " + e.getMessage()
            );

            return false;
        }
    }


    // ==========================================
    // 13. GET APPROVED USER ID
    // ==========================================
    public int getApprovedUserId(
            String username,
            String password) {

        String sql = """
            SELECT id
            FROM users
            WHERE username = ?
              AND password = ?
              AND account_status = 'APPROVED'
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, username);
            pstmt.setString(2, password);

            try (ResultSet rs = pstmt.executeQuery()) {

                if (rs.next()) {
                    return rs.getInt("id");
                }
            }

        } catch (SQLException e) {

            System.err.println(
                    "Unable to retrieve user ID: " + e.getMessage()
            );
        }

        return -1;
    }


    // ==========================================
    // 14. VERIFY APPROVED ADMIN
    // ==========================================
    private boolean isApprovedAdmin(
            Connection conn,
            int adminId) throws SQLException {

        String sql = """
            SELECT id
            FROM users
            WHERE id = ?
              AND UPPER(roles) = 'ADMIN'
              AND account_status = 'APPROVED'
            """;

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, adminId);

            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next();
            }
        }
    }


    // ==========================================
    // 15. INSERT AUDIT LOG
    // ==========================================
    private void insertActivityLog(
            Connection conn,
            int userId,
            String actionType,
            String description
    ) throws SQLException {

        String sql = """
            INSERT INTO activity_logs
            (user_id, action_type, description)
            VALUES (?, ?, ?)
            """;

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {

            if (userId <= 0) {
                pstmt.setNull(1, Types.INTEGER);
            } else {
                pstmt.setInt(1, userId);
            }

            pstmt.setString(2, actionType);
            pstmt.setString(3, description);

            pstmt.executeUpdate();
        }
    }
}






