package com.team.mission.api;

/** Port που ορίζουμε εμείς και υλοποιεί το Squad 1. Μέχρι τότε: StubSessionStateReader. */
public interface SessionStateReader {
    MissionState stateOf(long sessionId);
}