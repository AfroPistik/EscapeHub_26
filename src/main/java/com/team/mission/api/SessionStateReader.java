package com.team.mission.api;

public interface SessionStateReader {
    MissionState stateOf(long sessionId);
}