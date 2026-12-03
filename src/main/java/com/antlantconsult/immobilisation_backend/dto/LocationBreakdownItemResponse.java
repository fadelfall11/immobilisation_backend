package com.antlantconsult.immobilisation_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LocationBreakdownItemResponse {
    private Long id;
    private String code;
    private String label;
    private String locationType;
    private Long assetsCount;
    private Long degradedCount;
    private BigDecimal totalValue;
}
