package com.sismics.docs.core.constant;

/**
 * Audit log types. 
 *
 * @author bgamard 
 */
public enum AuditLogType {
    /**
     * Create.
     */
    CREATE,
    
    /**
     * Update.
     */
    UPDATE,

    /**
     * Delete.
     */
    DELETE,

    /**
     * Checkout.
     */
    CHECKOUT,

    /**
     * Checkin.
     */
    CHECKIN,

    /**
     * Access denied.
     */
    ACCESS_DENIED,

    /**
     * Classified document access.
     */
    SECRET_LEVEL_ACCESS,

    /**
     * Export.
     */
    EXPORT,

    /**
     * Mass operation.
     */
    MASS_OPERATION
}
