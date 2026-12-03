package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.ImmobilisationCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.ImmobilisationResponse;
import com.antlantconsult.immobilisation_backend.entity.AnalyticRef;
import com.antlantconsult.immobilisation_backend.entity.AssetLocation;
import com.antlantconsult.immobilisation_backend.entity.Fournisseur;
import com.antlantconsult.immobilisation_backend.entity.GeoRef;
import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import com.antlantconsult.immobilisation_backend.entity.NatureRef;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.exception.DuplicateCodeException;
import com.antlantconsult.immobilisation_backend.exception.ResourceNotFoundException;
import com.antlantconsult.immobilisation_backend.mapper.ImmobilisationMapper;
import com.antlantconsult.immobilisation_backend.repository.AnalyticRefRepository;
import com.antlantconsult.immobilisation_backend.repository.AssetLocationRepository;
import com.antlantconsult.immobilisation_backend.repository.FournisseurRepository;
import com.antlantconsult.immobilisation_backend.repository.GeoRefRepository;
import com.antlantconsult.immobilisation_backend.repository.ImmobilisationRepository;
import com.antlantconsult.immobilisation_backend.repository.NatureRefRepository;
import com.antlantconsult.immobilisation_backend.repository.PlanAmortissementRepository;
import com.antlantconsult.immobilisation_backend.service.MouvementService;
import com.antlantconsult.immobilisation_backend.util.DbSessionContextHelper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.ParameterMode;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.StoredProcedureQuery;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImmobilisationServiceImplCreateTest {

    private record RegisteredParam(String name, Class<?> type, ParameterMode mode) {
    }

    private static final class TestHarness {
        final List<RegisteredParam> registeredParams = new ArrayList<>();
        final Map<String, Object> setParams = new LinkedHashMap<>();
        final Map<String, Object> outputValues = new LinkedHashMap<>();
        final AtomicBoolean spCreated = new AtomicBoolean(false);
        final AtomicBoolean spExecuted = new AtomicBoolean(false);
        final AtomicInteger capturedUserId = new AtomicInteger(-1);
        final AtomicReference<RuntimeException> executeException = new AtomicReference<>();

        Optional<AssetLocation> activeLocation = Optional.empty();
        List<AssetLocation> allActiveLocations = List.of();
        Optional<GeoRef> geoRef = Optional.of(new GeoRef());
        Optional<AnalyticRef> analyticRef = Optional.of(new AnalyticRef());
        Optional<NatureRef> natureRef = Optional.of(new NatureRef());
        Optional<Fournisseur> fournisseur = Optional.of(new Fournisseur());
        Optional<Immobilisation> detailedById = Optional.empty();
        ImmobilisationResponse mappedResponse = ImmobilisationResponse.builder().build();

        ImmobilisationServiceImpl createService() {
            StoredProcedureQuery spProxy = (StoredProcedureQuery) Proxy.newProxyInstance(
                    StoredProcedureQuery.class.getClassLoader(),
                    new Class<?>[]{StoredProcedureQuery.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "registerStoredProcedureParameter" -> {
                            registeredParams.add(new RegisteredParam(
                                    (String) args[0], (Class<?>) args[1], (ParameterMode) args[2]));
                            yield proxy;
                        }
                        case "setParameter" -> {
                            setParams.put((String) args[0], args[1]);
                            yield proxy;
                        }
                        case "execute" -> {
                            spExecuted.set(true);
                            RuntimeException ex = executeException.get();
                            if (ex != null) {
                                throw ex;
                            }
                            yield Boolean.TRUE;
                        }
                        case "getOutputParameterValue" -> outputValues.get((String) args[0]);
                        default -> null;
                    }
            );

            EntityManager emProxy = (EntityManager) Proxy.newProxyInstance(
                    EntityManager.class.getClassLoader(),
                    new Class<?>[]{EntityManager.class},
                    (proxy, method, args) -> {
                        if ("createStoredProcedureQuery".equals(method.getName())
                                && "sp_create_immobilisation".equals(args[0])) {
                            spCreated.set(true);
                            return spProxy;
                        }
                        return null;
                    }
            );

            ImmobilisationRepository immoRepo = interfaceStub(ImmobilisationRepository.class, (m, a) ->
                    "findDetailedById".equals(m) ? detailedById : Optional.empty());
            AssetLocationRepository locRepo = interfaceStub(AssetLocationRepository.class, (m, a) -> switch (m) {
                case "findActiveById" -> activeLocation;
                case "findAllActive" -> allActiveLocations;
                default -> null;
            });
            GeoRefRepository geoRepo = interfaceStub(GeoRefRepository.class, (m, a) ->
                    "findByGeoCode".equals(m) ? geoRef : Optional.empty());
            AnalyticRefRepository analyticRepo = interfaceStub(AnalyticRefRepository.class, (m, a) ->
                    "findByAnalyticCode".equals(m) ? analyticRef : Optional.empty());
            NatureRefRepository natureRepo = interfaceStub(NatureRefRepository.class, (m, a) ->
                    "findByNatureCode".equals(m) ? natureRef : Optional.empty());
            FournisseurRepository fournisseurRepo = interfaceStub(FournisseurRepository.class, (m, a) ->
                    "findById".equals(m) ? fournisseur : Optional.empty());
            PlanAmortissementRepository planRepo = interfaceStub(PlanAmortissementRepository.class, (m, a) ->
                    "existsByImmobilisationId".equals(m) ? false : null);
            ImmobilisationMapper mapper = interfaceStub(ImmobilisationMapper.class, (m, a) ->
                    "toResponse".equals(m) ? mappedResponse : null);
            MouvementService mouvementService = interfaceStub(MouvementService.class, (m, a) -> null);

            DbSessionContextHelper sessionHelper = new DbSessionContextHelper() {
                @Override
                public void setUserId(Integer userId) {
                    capturedUserId.set(userId != null ? userId : -1);
                }
            };

            return new ImmobilisationServiceImpl(
                    immoRepo, locRepo, geoRepo, analyticRepo, natureRepo,
                    fournisseurRepo, planRepo, mapper, mouvementService, emProxy, sessionHelper
            );
        }
    }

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
    void createImmobilisation_shouldPassAll13InAnd3OutParametersInExactOrder() {
        TestHarness harness = new TestHarness();
        AssetLocation site = AssetLocation.builder()
                .id(1L).code("SITE-1").label("Siège").locationType("SITE").geoCode("AAA").build();
        AssetLocation room = AssetLocation.builder()
                .id(10L).code("ROOM-101").label("Bureau 101").locationType("ROOM").parentId(1L).geoCode("AAA").build();
        harness.activeLocation = Optional.of(room);
        harness.allActiveLocations = List.of(site, room);
        harness.outputValues.put("out_id", 42L);
        harness.outputValues.put("out_code_full", "AAA21P001");
        harness.outputValues.put("out_barcode", "IMMOB-AAA21P001");
        harness.detailedById = Optional.of(Immobilisation.builder()
                .id(42L).codeFull("AAA21P001").barcodeValue("IMMOB-AAA21P001")
                .locationId(10L).description("Poste comptable avec station d'accueil").build());
        harness.mappedResponse = ImmobilisationResponse.builder()
                .id(42L).codeFull("AAA21P001").barcodeValue("IMMOB-AAA21P001")
                .locationId(10L).description("Poste comptable avec station d'accueil").build();

        ImmobilisationCreateRequest req = ImmobilisationCreateRequest.builder()
                .locationId(10L)
                .analyticCode("21")
                .natureCode("p")
                .libelle("PC Portable Dell")
                .description("Poste comptable avec station d'accueil")
                .dateAcquisition(LocalDate.of(2026, 3, 15))
                .valeur(850000.0)
                .tauxAmortissement(25.0)
                .methodeAmortissement("LINEAIRE")
                .fournisseurId(5)
                .barcodePrefix("  IMMOB  ")
                .build();

        ImmobilisationResponse result = harness.createService().createImmobilisation(req, 7);

        assertThat(harness.spCreated.get()).isTrue();
        assertThat(harness.spExecuted.get()).isTrue();
        assertThat(harness.capturedUserId.get()).isEqualTo(7);
        assertThat(result.getId()).isEqualTo(42L);
        assertThat(result.getCodeFull()).isEqualTo("AAA21P001");
        assertThat(result.getBarcodeValue()).isEqualTo("IMMOB-AAA21P001");
        assertThat(result.getLocationId()).isEqualTo(10L);
        assertThat(result.getLocationPath()).isEqualTo("Siège / Bureau 101");

        assertThat(harness.registeredParams).containsExactly(
                new RegisteredParam("geo_code", String.class, ParameterMode.IN),
                new RegisteredParam("analytic_code", String.class, ParameterMode.IN),
                new RegisteredParam("nature_code", String.class, ParameterMode.IN),
                new RegisteredParam("libelle", String.class, ParameterMode.IN),
                new RegisteredParam("date_acquisition", Date.class, ParameterMode.IN),
                new RegisteredParam("valeur", BigDecimal.class, ParameterMode.IN),
                new RegisteredParam("taux_amort", BigDecimal.class, ParameterMode.IN),
                new RegisteredParam("methode_amort", String.class, ParameterMode.IN),
                new RegisteredParam("fournisseur_id", Integer.class, ParameterMode.IN),
                new RegisteredParam("description", String.class, ParameterMode.IN),
                new RegisteredParam("location_id", Long.class, ParameterMode.IN),
                new RegisteredParam("created_by", Integer.class, ParameterMode.IN),
                new RegisteredParam("barcode_prefix", String.class, ParameterMode.IN),
                new RegisteredParam("out_id", Long.class, ParameterMode.OUT),
                new RegisteredParam("out_code_full", String.class, ParameterMode.OUT),
                new RegisteredParam("out_barcode", String.class, ParameterMode.OUT)
        );

        assertThat(harness.setParams)
                .containsEntry("geo_code", "AAA")
                .containsEntry("analytic_code", "21")
                .containsEntry("nature_code", "P")
                .containsEntry("libelle", "PC Portable Dell")
                .containsEntry("date_acquisition", Date.valueOf(LocalDate.of(2026, 3, 15)))
                .containsEntry("valeur", BigDecimal.valueOf(850000.0))
                .containsEntry("taux_amort", BigDecimal.valueOf(25.0))
                .containsEntry("methode_amort", "LINEAIRE")
                .containsEntry("fournisseur_id", 5)
                .containsEntry("description", "Poste comptable avec station d'accueil")
                .containsEntry("location_id", 10L)
                .containsEntry("created_by", 7)
                .containsEntry("barcode_prefix", "IMMOB");
    }

    @Test
    void createImmobilisation_shouldRejectNonRoomLocationBeforeCallingStoredProcedure() {
        TestHarness harness = new TestHarness();
        harness.activeLocation = Optional.of(AssetLocation.builder()
                .id(3L).code("FL-1").label("Étage 1").locationType("FLOOR").geoCode("AAA").build());

        ImmobilisationCreateRequest req = baseRequest();
        req.setLocationId(3L);

        assertThatThrownBy(() -> harness.createService().createImmobilisation(req, 1))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ROOM");
        assertThat(harness.spCreated.get()).isFalse();
    }

    @Test
    void createImmobilisation_shouldRejectUnknownFournisseurBeforeCallingStoredProcedure() {
        TestHarness harness = new TestHarness();
        harness.fournisseur = Optional.empty();

        ImmobilisationCreateRequest req = baseRequest();
        req.setFournisseurId(99);

        assertThatThrownBy(() -> harness.createService().createImmobilisation(req, 1))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Fournisseur");
        assertThat(harness.spCreated.get()).isFalse();
    }

    @Test
    void createImmobilisation_shouldThrowDuplicateCodeExceptionOnlyOnUniqueViolationWithoutLeakingSqlDetails() {
        TestHarness harness = new TestHarness();
        SQLException sqlEx = new SQLException(
                "Violation of UNIQUE KEY constraint 'UQ__immobili__code_full'. Cannot insert duplicate key in object 'dbo.immobilisations'.",
                "23000", 2627);
        harness.executeException.set(new PersistenceException("could not execute statement", sqlEx));

        assertThatThrownBy(() -> harness.createService().createImmobilisation(baseRequest(), 1))
                .isInstanceOf(DuplicateCodeException.class)
                .satisfies(ex -> {
                    assertThat(ex.getMessage()).doesNotContain("dbo.immobilisations");
                    assertThat(ex.getMessage()).doesNotContain("UQ__immobili");
                    assertThat(ex.getMessage()).doesNotContain("SQL");
                });
    }

    @Test
    void createImmobilisation_shouldNotTurnGenericDatabaseErrorIntoDuplicateCodeExceptionOrLeakSqlMessage() {
        TestHarness harness = new TestHarness();
        SQLException sqlEx = new SQLException(
                "Procedure or function sp_create_immobilisation has too many arguments specified on dbo.immobilisations.",
                "S0001", 8144);
        harness.executeException.set(new PersistenceException("Error calling CallableStatement", sqlEx));

        assertThatThrownBy(() -> harness.createService().createImmobilisation(baseRequest(), 1))
                .isInstanceOf(IllegalStateException.class)
                .isNotInstanceOf(DuplicateCodeException.class)
                .satisfies(ex -> {
                    assertThat(ex.getMessage()).doesNotContain("sp_create_immobilisation");
                    assertThat(ex.getMessage()).doesNotContain("too many arguments");
                    assertThat(ex.getMessage()).doesNotContain("dbo.");
                });
    }

    @Test
    void createImmobilisation_shouldThrowBusinessExceptionOnSequenceLimitError() {
        TestHarness harness = new TestHarness();
        SQLException sqlEx = new SQLException(
                "Limite de 999 séquences atteinte pour cette combinaison geo/analytic/nature.",
                "S0001", 50000);
        harness.executeException.set(new PersistenceException("SP raised error", sqlEx));

        assertThatThrownBy(() -> harness.createService().createImmobilisation(baseRequest(), 1))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("999");
    }

    @Test
    void createImmobilisation_shouldRejectNullOutIdFromStoredProcedure() {
        TestHarness harness = new TestHarness();
        harness.outputValues.put("out_id", null);

        assertThatThrownBy(() -> harness.createService().createImmobilisation(baseRequest(), 1))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("aucun identifiant");
    }

    @Test
    void createRequest_shouldRejectBarcodePrefixLongerThan20Chars() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        ImmobilisationCreateRequest req = baseRequest();
        req.setBarcodePrefix("PREFIX_TROP_LONG_21_C");

        Set<ConstraintViolation<ImmobilisationCreateRequest>> violations = validator.validate(req);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("barcodePrefix"));
    }

    private ImmobilisationCreateRequest baseRequest() {
        return ImmobilisationCreateRequest.builder()
                .geoCode("AAA")
                .analyticCode("21")
                .natureCode("P")
                .libelle("Ordinateur")
                .dateAcquisition(LocalDate.of(2026, 1, 10))
                .valeur(500000.0)
                .tauxAmortissement(20.0)
                .methodeAmortissement("LINEAIRE")
                .build();
    }
}
