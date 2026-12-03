package com.antlantconsult.immobilisation_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LocationDashboardResponse {
    private Long totalSites;
    private Long totalBuildings;
    private Long totalFloors;
    private Long totalRooms;
    private Long assignedAssets;
    private BigDecimal totalValue;

    @Builder.Default
    private List<LocationBreakdownItemResponse> bySite = new ArrayList<>();

    @Builder.Default
    private List<LocationBreakdownItemResponse> byBuilding = new ArrayList<>();

    @Builder.Default
    private List<LocationBreakdownItemResponse> byFloor = new ArrayList<>();

    @Builder.Default
    private List<LocationBreakdownItemResponse> byRoom = new ArrayList<>();

    @Builder.Default
    private List<LocationStateItemResponse> stateDistribution = new ArrayList<>();
}
