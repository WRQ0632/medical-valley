package com.medicalvalley.server.modules.parking;

public record ParkingSpaceItem(
    long id,
    String spaceNo,
    String location,
    String plate,
    String enterprise,
    String ownerName,
    String status,
    String entryTime
) {
}
