package com.team.common.error;

public enum ErrorCode {
    // generic (same as the OpenAPI draft)
    VALIDATION_ERROR,
    METHOD_NOT_ALLOWED,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT,
    INTERNAL_SERVER_ERROR,

    // auth
    EMAIL_TAKEN,
    USERNAME_TAKEN,
    INVALID_CREDENTIALS,
    // external sources & rate limiting
    RATE_LIMIT_EXCEEDED,
    EXTERNAL_SERVICE_UNAVAILABLE,
    // teams
    TEAM_NOT_FOUND,
    USER_NOT_FOUND,
    NOT_A_MEMBER,
    INVALID_INVITE_CODE,
    ALREADY_MEMBER,
    OWNER_CANNOT_LEAVE,
    OWNER_CANNOT_REMOVE_SELF,

    // session & journal
    SESSION_NOT_ACTIVE,
    EVIDENCE_NOT_REVEALED,
    EVIDENCE_ALREADY_IN_JOURNAL,

    // external sources
    EXTERNAL_SERVICE_UNAVAILABLE,
    EXTERNAL_BAD_GATEWAY
}