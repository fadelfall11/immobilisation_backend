package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "inventaire_lignes")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventaireLigne {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", nullable = false)
    private SessionInventaire session;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "immobilisation_id", nullable = false)
    private Immobilisation immobilisation;

    @Column(name = "present")
    @Builder.Default
    private Boolean present = false;

    @Column(name = "qr_code_scanne", length = 100)
    private String qrCodeScanne;

    @Column(name = "ecart_constate")
    @Builder.Default
    private Boolean ecartConstate = false;

    @Column(name = "remarques", length = 500)
    private String remarques;

    @Column(name = "date_scan", columnDefinition = "DATETIME2")
    private LocalDateTime dateScan;

    @Column(name = "scanne_par")
    private Integer scannePar;
}
