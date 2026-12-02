

package com.scc.model;

public record User(
        int id,
        String fullName,
        String username,
        String role,
        String accountStatus,
        Integer approvedBy,
        String approvedAt,
        String approvalMethod,
        String approvedByUsername
) {

    // ==========================================
    // BACKWARD-COMPATIBLE CONSTRUCTOR
    // ==========================================
    public User(
            int id,
            String fullName,
            String username,
            String role,
            String accountStatus
    ) {

        this(
                id,
                fullName,
                username,
                role,
                accountStatus,
                null,
                null,
                "NONE",
                null
        );
    }

    // ==========================================
    // CONSTRUCTOR WITHOUT APPROVER USERNAME
    // ==========================================
    public User(
            int id,
            String fullName,
            String username,
            String role,
            String accountStatus,
            Integer approvedBy,
            String approvedAt,
            String approvalMethod
    ) {

        this(
                id,
                fullName,
                username,
                role,
                accountStatus,
                approvedBy,
                approvedAt,
                approvalMethod,
                null
        );
    }
}

