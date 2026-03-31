package com.medicalvalley.server.modules.space;

public record SpaceItem(
    long id,
    String code,
    String name,
    String location,
    String building,
    int floor,
    int area,
    int capacity,
    String status,
    String enterprise
) {
}
