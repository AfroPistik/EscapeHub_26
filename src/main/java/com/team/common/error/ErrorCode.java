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

    // external sources
    EXTERNAL_BAD_GATEWAY,
    // journal
    EVIDENCE_NOT_REVEALED,
    EVIDENCE_ALREADY_IN_JOURNAL,
 feature/E6-S2-external-lookup-puzzle
    SESSION_NOT_ACTIVE,
    
    // external lookup
    EXTERNAL_SOURCE_TIMEOUT,
    EXTERNAL_SOURCE_RATE_LIMITED,
    EXTERNAL_SOURCE_ERROR

    SESSION_NOT_ACTIVE
     master
}
