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
public class AssetLocationResponse {
    private Long id;
    private String code;
    private String label;
    private String locationType;
    private Long parentId;
    private String parentLabel;
    private String geoCode;
    private String geoLabel;
    private String path;
    private Integer depth;
    private Integer sortOrder;
    private Integer childrenCount;
    private Long assetsCount;
    private Long degradedCount;
    private BigDecimal totalValue;

    @Builder.Default
    private List<AssetLocationResponse> children = new ArrayList<>();

    @Builder.Default
    private List<LocationBreakdownItemResponse> directChildren = new ArrayList<>();

    @Builder.Default
    private List<LocationBreakdownItemResponse> breakdownByBuilding = new ArrayList<>();

    @Builder.Default
    private List<LocationBreakdownItemResponse> breakdownByFloor = new ArrayList<>();

    @Builder.Default
    private List<LocationBreakdownItemResponse> breakdownByRoom = new ArrayList<>();

    @Builder.Default
    private List<LocationStateItemResponse> stateDistribution = new ArrayList<>();
}
