package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.AssetLocationCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.ImmobilisationCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.ImmobilisationResponse;
import com.antlantconsult.immobilisation_backend.dto.MouvementCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.MouvementResponse;
import com.antlantconsult.immobilisation_backend.dto.ScanRequest;
import com.antlantconsult.immobilisation_backend.entity.AnalyticRef;
import com.antlantconsult.immobilisation_backend.entity.GeoRef;
import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import com.antlantconsult.immobilisation_backend.entity.Mouvement;
import com.antlantconsult.immobilisation_backend.entity.NatureRef;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.exception.DuplicateCodeException;
import com.antlantconsult.immobilisation_backend.mapper.ImmobilisationMapper;
import com.antlantconsult.immobilisation_backend.mapper.MouvementMapper;
import com.antlantconsult.immobilisation_backend.repository.AnalyticRefRepository;
import com.antlantconsult.immobilisation_backend.repository.AssetLocationRepository;
import com.antlantconsult.immobilisation_backend.repository.FournisseurRepository;
import com.antlantconsult.immobilisation_backend.repository.GeoRefRepository;
import com.antlantconsult.immobilisation_backend.repository.ImmobilisationRepository;
import com.antlantconsult.immobilisation_backend.repository.MouvementRepository;
import com.antlantconsult.immobilisation_backend.repository.NatureRefRepository;
import com.antlantconsult.immobilisation_backend.repository.PlanAmortissementRepository;
import com.antlantconsult.immobilisation_backend.service.MouvementService;
import com.antlantconsult.immobilisation_backend.util.DbSessionContextHelper;
import jakarta.persistence.Column;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.StoredProcedureQuery;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CodificationLengthsTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @FunctionalInterface
    private interface MethodStub {
        Object invoke(String methodName, Object[] args);
    }

    @SuppressWarnings("unchecked")
    private static <T> T interfaceStub(Class<T> iface, MethodStub stub) {
        return (T) Proxy.newProxyInstance(
                iface.getClassLoader(),
                new Class<?>[]{iface},
                (proxy, method, args) -> stub.invoke(method.getName(), args)
        );
    }

    @Test
    void entities_shouldDeclareAlignedColumnDefinitionsAndUniqueness() throws NoSuchFieldException {
        Field codeFullField = Immobilisation.class.getDeclaredField("codeFull");
        Column codeFullCol = codeFullField.getAnnotation(Column.class);
        assertThat(codeFullCol.columnDefinition()).isEqualTo("NVARCHAR(17)");
        assertThat(codeFullCol.nullable()).isFalse();
        assertThat(codeFullCol.unique()).isTrue();

        Field origineGeoField = Mouvement.class.getDeclaredField("origineGeo");
        Column origineGeoCol = origineGeoField.getAnnotation(Column.class);
        assertThat(origineGeoCol.columnDefinition()).isEqualTo("NVARCHAR(10)");

        Field destinationGeoField = Mouvement.class.getDeclaredField("destinationGeo");
        Column destinationGeoCol = destinationGeoField.getAnnotation(Column.class);
        assertThat(destinationGeoCol.columnDefinition()).isEqualTo("NVARCHAR(10)");
    }

    @ParameterizedTest
    @ValueSource(strings = {"AAA", "1AAA", "EDE B1", "SITE10CHAR"})
    void dtos_shouldAcceptGeoCodesOf3_4_6_And10Characters(String geoCode) {
        ImmobilisationCreateRequest immoReq = ImmobilisationCreateRequest.builder()
                .geoCode(geoCode)
                .analyticCode("21")
                .natureCode("1A")
                .libelle("Matériel test")
                .dateAcquisition(LocalDate.of(2026, 2, 1))
                .valeur(100000.0)
                .tauxAmortissement(20.0)
                .methodeAmortissement("LINEAIRE")
                .build();
        assertThat(validator.validate(immoReq)).isEmpty();

        MouvementCreateRequest mvtReq = MouvementCreateRequest.builder()
                .immobilisationId(1L)
                .typeMouvement("TRANSFERT")
                .origineGeo(geoCode)
                .destinationGeo(geoCode)
                .build();
        assertThat(validator.validate(mvtReq)).isEmpty();

        ScanRequest scanReq = ScanRequest.builder()
                .barcodeValue("BC-123")
                .nouveauGeoCode(geoCode)
                .build();
        assertThat(validator.validate(scanReq)).isEmpty();

        AssetLocationCreateRequest locReq = AssetLocationCreateRequest.builder()
                .code("SITE-01")
                .label("Site principal")
                .locationType("SITE")
                .geoCode(geoCode)
                .build();
        assertThat(validator.validate(locReq)).isEmpty();
    }

    @Test
    void dtos_shouldRejectGeoCodeOver10AndAnalyticOrNatureOver2() {
        ImmobilisationCreateRequest req = ImmobilisationCreateRequest.builder()
                .geoCode("GEO_11_CHAR")
                .analyticCode("123")
                .natureCode("1AB")
                .libelle("Matériel test")
                .dateAcquisition(LocalDate.of(2026, 2, 1))
                .valeur(100000.0)
                .tauxAmortissement(20.0)
                .methodeAmortissement("LINEAIRE")
                .build();

        Set<ConstraintViolation<ImmobilisationCreateRequest>> violations = validator.validate(req);
        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .contains("geoCode", "analyticCode", "natureCode");
    }

    @ParameterizedTest
    @ValueSource(strings = {"AAA", "1AAA", "EDE B1", "SITE10CHAR"})
    void mouvementService_shouldPersistFullGeoCodesWithoutTruncation(String geoCode) {
        AtomicReference<Mouvement> savedEntityRef = new AtomicReference<>();
        Immobilisation immo = Immobilisation.builder().id(1L).codeFull("SITE10CHAR211A001").build();

        ImmobilisationRepository immoRepo = interfaceStub(ImmobilisationRepository.class, (m, a) ->
                "findById".equals(m) ? Optional.of(immo) : Optional.empty());
        MouvementRepository mvtRepo = interfaceStub(MouvementRepository.class, (m, a) -> {
            if ("save".equals(m)) {
                Mouvement entity = (Mouvement) a[0];
                entity.setId(100L);
                savedEntityRef.set(entity);
                return entity;
            }
            return null;
        });
        MouvementMapper mapper = interfaceStub(MouvementMapper.class, (m, a) -> {
            Mouvement entity = (Mouvement) a[0];
            return MouvementResponse.builder()
                    .id(entity.getId())
                    .immobilisationId(entity.getImmobilisation().getId())
                    .immobilisationCodeFull(entity.getImmobilisation().getCodeFull())
                    .origineGeo(entity.getOrigineGeo())
                    .destinationGeo(entity.getDestinationGeo())
                    .typeMouvement(entity.getTypeMouvement())
                    .build();
        });
        DbSessionContextHelper sessionHelper = new DbSessionContextHelper() {
            @Override
            public void setUserId(Integer userId) {
            }
        };

        MouvementServiceImpl service = new MouvementServiceImpl(mvtRepo, immoRepo, mapper, sessionHelper);

        MouvementResponse response = service.createMouvement(MouvementCreateRequest.builder()
                .immobilisationId(1L)
                .typeMouvement("transfert")
                .origineGeo("  " + geoCode.toLowerCase() + "  ")
                .destinationGeo(geoCode)
                .commentaire("Test longueur géo")
                .build(), 1);

        assertThat(savedEntityRef.get().getOrigineGeo()).isEqualTo(geoCode);
        assertThat(savedEntityRef.get().getDestinationGeo()).isEqualTo(geoCode);
        assertThat(response.getOrigineGeo()).isEqualTo(geoCode);
        assertThat(response.getDestinationGeo()).isEqualTo(geoCode);
        assertThat(response.getImmobilisationCodeFull()).hasSize(17);
    }

    @Test
    void mouvementService_shouldRejectGeoCodeLongerThan10Characters() {
        Immobilisation immo = Immobilisation.builder().id(1L).codeFull("AAA21P001").build();
        ImmobilisationRepository immoRepo = interfaceStub(ImmobilisationRepository.class, (m, a) ->
                "findById".equals(m) ? Optional.of(immo) : Optional.empty());
        MouvementRepository mvtRepo = interfaceStub(MouvementRepository.class, (m, a) -> null);
        MouvementMapper mapper = interfaceStub(MouvementMapper.class, (m, a) -> null);
        DbSessionContextHelper sessionHelper = new DbSessionContextHelper() {
            @Override
            public void setUserId(Integer userId) {
            }
        };

        MouvementServiceImpl service = new MouvementServiceImpl(mvtRepo, immoRepo, mapper, sessionHelper);

        assertThatThrownBy(() -> service.createMouvement(MouvementCreateRequest.builder()
                .immobilisationId(1L)
                .typeMouvement("TRANSFERT")
                .origineGeo("AAA")
                .destinationGeo("TOO_LONG_11")
                .build(), 1))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("10 caractères");
    }

    @ParameterizedTest
    @ValueSource(strings = {"AAA", "1AAA", "EDE B1", "SITE10CHAR"})
    void transfererAndScanner_shouldPassFullGeoCodeToMouvementWithoutTruncation(String destGeo) {
        AtomicReference<MouvementCreateRequest> capturedMouvement = new AtomicReference<>();
        Immobilisation immo = Immobilisation.builder()
                .id(5L)
                .codeFull("SITE10CHAR211A001")
                .currentGeoCode("EDE B1")
                .barcodeValue("BC-SITE10CHAR211A001")
                .build();

        ImmobilisationRepository immoRepo = interfaceStub(ImmobilisationRepository.class, (m, a) -> switch (m) {
            case "findById", "findByIdForUpdate", "findDetailedById" -> Optional.of(immo);
            case "findByBarcodeValue" -> Optional.of(immo);
            case "save" -> a[0];
            default -> Optional.empty();
        });
        AssetLocationRepository locRepo = interfaceStub(AssetLocationRepository.class, (m, a) -> List.of());
        GeoRefRepository geoRepo = interfaceStub(GeoRefRepository.class, (m, a) ->
                "findByGeoCode".equals(m) ? Optional.of(GeoRef.builder().geoCode((String) a[0]).build()) : Optional.empty());
        AnalyticRefRepository analyticRepo = interfaceStub(AnalyticRefRepository.class, (m, a) -> Optional.empty());
        NatureRefRepository natureRepo = interfaceStub(NatureRefRepository.class, (m, a) -> Optional.empty());
        FournisseurRepository fournisseurRepo = interfaceStub(FournisseurRepository.class, (m, a) -> Optional.empty());
        PlanAmortissementRepository planRepo = interfaceStub(PlanAmortissementRepository.class, (m, a) -> false);
        ImmobilisationMapper mapper = interfaceStub(ImmobilisationMapper.class, (m, a) ->
                ImmobilisationResponse.builder()
                        .id(immo.getId())
                        .codeFull(immo.getCodeFull())
                        .currentGeoCode(immo.getCurrentGeoCode())
                        .build());
        MouvementService mouvementService = interfaceStub(MouvementService.class, (m, a) -> {
            if ("createMouvement".equals(m)) {
                capturedMouvement.set((MouvementCreateRequest) a[0]);
            }
            return null;
        });
        EntityManager em = interfaceStub(EntityManager.class, (m, a) -> null);
        DbSessionContextHelper sessionHelper = new DbSessionContextHelper() {
            @Override
            public void setUserId(Integer userId) {
            }
        };

        ImmobilisationServiceImpl service = new ImmobilisationServiceImpl(
                immoRepo, locRepo, geoRepo, analyticRepo, natureRepo, fournisseurRepo, planRepo,
                mapper, mouvementService, em, sessionHelper
        );

        ImmobilisationResponse transferResp = service.transferer(5L, destGeo, 1);
        assertThat(transferResp.getCurrentGeoCode()).isEqualTo(destGeo);
        assertThat(capturedMouvement.get().getOrigineGeo()).isEqualTo("EDE B1");
        assertThat(capturedMouvement.get().getDestinationGeo()).isEqualTo(destGeo);

        ImmobilisationResponse scanResp = service.scanner("BC-SITE10CHAR211A001", destGeo, 1);
        assertThat(scanResp.getCurrentGeoCode()).isEqualTo(destGeo);
        assertThat(capturedMouvement.get().getDestinationGeo()).isEqualTo(destGeo);
    }

    @Test
    void createImmobilisation_shouldSupport17CharCodeFullAndEnforceUniqueness() {
        String expectedCodeFull17 = "SITE10CHAR211A001"; // 10 + 2 + 2 + 3 = 17 chars
        String expectedBarcode = "PREFIX_20_CHARS_MAX1-" + expectedCodeFull17; // 38 chars

        AtomicReference<RuntimeException> executeException = new AtomicReference<>();
        StoredProcedureQuery spProxy = (StoredProcedureQuery) Proxy.newProxyInstance(
                StoredProcedureQuery.class.getClassLoader(),
                new Class<?>[]{StoredProcedureQuery.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "registerStoredProcedureParameter", "setParameter" -> proxy;
                    case "execute" -> {
                        if (executeException.get() != null) {
                            throw executeException.get();
                        }
                        yield Boolean.TRUE;
                    }
                    case "getOutputParameterValue" -> switch ((String) args[0]) {
                        case "out_id" -> 99L;
                        case "out_code_full" -> expectedCodeFull17;
                        case "out_barcode" -> expectedBarcode;
                        default -> null;
                    };
                    default -> null;
                }
        );

        EntityManager emProxy = interfaceStub(EntityManager.class, (m, a) -> spProxy);
        Immobilisation entity17 = Immobilisation.builder()
                .id(99L)
                .codeFull(expectedCodeFull17)
                .geoCode("SITE10CHAR")
                .analyticCode("21")
                .natureCode("1A")
                .sequenceCode("001")
                .barcodeValue(expectedBarcode)
                .build();
        ImmobilisationRepository immoRepo = interfaceStub(ImmobilisationRepository.class, (m, a) ->
                "findDetailedById".equals(m) ? Optional.of(entity17) : Optional.empty());
        AssetLocationRepository locRepo = interfaceStub(AssetLocationRepository.class, (m, a) -> List.of());
        GeoRefRepository geoRepo = interfaceStub(GeoRefRepository.class, (m, a) -> Optional.of(new GeoRef()));
        AnalyticRefRepository analyticRepo = interfaceStub(AnalyticRefRepository.class, (m, a) -> Optional.of(new AnalyticRef()));
        NatureRefRepository natureRepo = interfaceStub(NatureRefRepository.class, (m, a) -> Optional.of(new NatureRef()));
        FournisseurRepository fournisseurRepo = interfaceStub(FournisseurRepository.class, (m, a) -> Optional.empty());
        PlanAmortissementRepository planRepo = interfaceStub(PlanAmortissementRepository.class, (m, a) -> false);
        ImmobilisationMapper mapper = interfaceStub(ImmobilisationMapper.class, (m, a) ->
                ImmobilisationResponse.builder()
                        .id(99L)
                        .codeFull(expectedCodeFull17)
                        .barcodeValue(expectedBarcode)
                        .build());
        MouvementService mouvementService = interfaceStub(MouvementService.class, (m, a) -> null);
        DbSessionContextHelper sessionHelper = new DbSessionContextHelper() {
            @Override
            public void setUserId(Integer userId) {
            }
        };

        ImmobilisationServiceImpl service = new ImmobilisationServiceImpl(
                immoRepo, locRepo, geoRepo, analyticRepo, natureRepo, fournisseurRepo, planRepo,
                mapper, mouvementService, emProxy, sessionHelper
        );

        ImmobilisationCreateRequest req = ImmobilisationCreateRequest.builder()
                .geoCode("SITE10CHAR")
                .analyticCode("21")
                .natureCode("1A")
                .libelle("Actif code 17 chars")
                .dateAcquisition(LocalDate.of(2026, 2, 1))
                .valeur(250000.0)
                .tauxAmortissement(20.0)
                .methodeAmortissement("LINEAIRE")
                .barcodePrefix("PREFIX_20_CHARS_MAX1")
                .build();

        ImmobilisationResponse resp = service.createImmobilisation(req, 1);
        assertThat(resp.getCodeFull()).isEqualTo(expectedCodeFull17).hasSize(17);
        assertThat(resp.getBarcodeValue()).isEqualTo(expectedBarcode).hasSize(38);

        executeException.set(new PersistenceException(
                "duplicate", new SQLException("Violation of UNIQUE KEY constraint", "23000", 2627)));
        assertThatThrownBy(() -> service.createImmobilisation(req, 1))
                .isInstanceOf(DuplicateCodeException.class);
    }
}
