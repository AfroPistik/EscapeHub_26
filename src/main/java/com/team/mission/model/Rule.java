package com.team.mission.model;

public sealed interface Rule permits RequiresAll, RevealWhen {
    String id();
}