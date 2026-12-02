package com.team.mission.api;

public sealed interface ApplyResult permits Applied, Rejected {}

record Applied(MissionState newState) implements ApplyResult {}

record Rejected(String reason) implements ApplyResult {}