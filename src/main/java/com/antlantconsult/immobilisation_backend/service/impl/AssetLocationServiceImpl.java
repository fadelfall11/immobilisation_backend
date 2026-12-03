package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.*;
import com.antlantconsult.immobilisation_backend.entity.AssetLocation;
import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.exception.ResourceNotFoundException;
import com.antlantconsult.immobilisation_backend.mapper.ImmobilisationMapper;
import com.antlantconsult.immobilisation_backend.repository.AssetLocationRepository;
import com.antlantconsult.immobilisation_backend.repository.GeoRefRepository;
import com.antlantconsult.immobilisation_backend.repository.ImmobilisationRepository;
import com.antlantconsult.immobilisation_backend.service.AssetLocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AssetLocationServiceImpl implements AssetLocationService {

    private static final Map<String, Integer> DEPTHS = Map.of(
            "SITE", 0,
            "BUILDING", 1,
            "FLOOR", 2,
            "ROOM", 3
    );

    private static final Map<String, String> PARENT_TYPES = Map.of(
            "BUILDING", "SITE",
            "FLOOR", "BUILDING",
            "ROOM", "FLOOR"
    );

    private final AssetLocationRepository assetLocationRepository;
    private final ImmobilisationRepository immobilisationRepository;
    private final ImmobilisationMapper immobilisationMapper;
    private final GeoRefRepository geoRefRepository;

    @Override
    @Transactional(readOnly = true)
    public List<AssetLocationResponse> getTree() {
        return buildTreeResponses(assetLocationRepository.findAllActive(), immobilisationRepository.findAllByDeletedAtIsNull());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetLocationResponse> search(String query, String locationType, Long parentId) {
        String normalizedQuery = normalize(query);
        String normalizedType = normalize(locationType);
        List<AssetLocation> allLocations = assetLocationRepository.findAllActive();
        List<Immobilisation> assets = immobilisationRepository.findAllByDeletedAtIsNull();
        Map<Long, AssetLocation> byId = allLocations.stream().collect(Collectors.toMap(AssetLocation::getId, Function.identity()));

        return allLocations.stream()
                .filter(location -> normalizedType == null || normalizedType.equals(location.getLocationType()))
                .filter(location -> parentId == null || Objects.equals(parentId, location.getParentId()))
                .filter(location -> normalizedQuery == null ||
                        containsIgnoreCase(location.getCode(), normalizedQuery) ||
                        containsIgnoreCase(location.getLabel(), normalizedQuery) ||
                        containsIgnoreCase(buildPath(location, byId), normalizedQuery))
                .map(location -> toResponse(location, allLocations, assets, byId))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public AssetLocationResponse getById(Long id) {
        List<AssetLocation> allLocations = assetLocationRepository.findAllActive();
        List<Immobilisation> assets = immobilisationRepository.findAllByDeletedAtIsNull();
        Map<Long, AssetLocation> byId = allLocations.stream().collect(Collectors.toMap(AssetLocation::getId, Function.identity()));
        AssetLocation location = byId.get(id);
        if (location == null) {
            throw new ResourceNotFoundException("Localisation introuvable: " + id);
        }
        return toResponse(location, allLocations, assets, byId);
    }

    @Override
    @Transactional
    public AssetLocationResponse create(AssetLocationCreateRequest request, Integer userId) {
        String code = normalizeRequired(request.getCode(), "Le code de localisation est requis");
        String label = normalizeLabel(request.getLabel());
        String locationType = normalizeType(request.getLocationType());

        if (assetLocationRepository.existsActiveCode(code, null)) {
            throw new BusinessException("Une localisation avec ce code existe déjà");
        }

        AssetLocation parent = validateParent(locationType, request.getParentId(), null);
        String geoCode = resolveGeoCode(locationType, normalize(request.getGeoCode()), parent);

        AssetLocation saved = assetLocationRepository.save(AssetLocation.builder()
                .code(code)
                .label(label)
                .locationType(locationType)
                .parentId(parent != null ? parent.getId() : null)
                .geoCode(geoCode)
                .sortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0)
                .createdBy(userId)
                .createdAt(LocalDateTime.now())
                .build());

        return getById(saved.getId());
    }

    @Override
    @Transactional
    public AssetLocationResponse update(Long id, AssetLocationCreateRequest request, Integer userId) {
        AssetLocation current = assetLocationRepository.findActiveById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Localisation introuvable: " + id));

        String code = normalizeRequired(request.getCode(), "Le code de localisation est requis");
        String label = normalizeLabel(request.getLabel());
        String locationType = normalizeType(request.getLocationType());

        if (assetLocationRepository.existsActiveCode(code, id)) {
            throw new BusinessException("Une localisation avec ce code existe déjà");
        }

        AssetLocation parent = validateParent(locationType, request.getParentId(), id);
        String geoCode = resolveGeoCode(locationType, normalize(request.getGeoCode()), parent);

        current.setCode(code);
        current.setLabel(label);
        current.setLocationType(locationType);
        current.setParentId(parent != null ? parent.getId() : null);
        current.setGeoCode(geoCode);
        current.setSortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0);
        current.setUpdatedBy(userId);
        current.setUpdatedAt(LocalDateTime.now());
        assetLocationRepository.save(current);

        return getById(id);
    }

    @Override
    @Transactional
    public void delete(Long id, Integer userId) {
        AssetLocation current = assetLocationRepository.findActiveById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Localisation introuvable: " + id));

        if (assetLocationRepository.existsActiveChildren(id)) {
            throw new BusinessException("Impossible de supprimer une localisation qui possède des sous-niveaux");
        }

        boolean hasAssets = immobilisationRepository.findAllByDeletedAtIsNull().stream()
                .anyMatch(asset -> Objects.equals(asset.getLocationId(), id));
        if (hasAssets) {
            throw new BusinessException("Impossible de supprimer une localisation liée à des immobilisations");
        }

        current.setDeletedBy(userId);
        current.setDeletedAt(LocalDateTime.now());
        assetLocationRepository.save(current);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ImmobilisationListResponse> getImmobilisations(Long locationId, String etat, String search) {
        List<AssetLocation> allLocations = assetLocationRepository.findAllActive();
        Map<Long, AssetLocation> byId = allLocations.stream().collect(Collectors.toMap(AssetLocation::getId, Function.identity()));
        AssetLocation location = byId.get(locationId);
        if (location == null) {
            throw new ResourceNotFoundException("Localisation introuvable: " + locationId);
        }

        Set<Long> descendants = collectDescendantIds(locationId, allLocations);
        String etatFilter = normalize(etat);
        String searchFilter = normalize(search);

        return immobilisationRepository.findAllByDeletedAtIsNull().stream()
                .filter(asset -> asset.getLocationId() != null && descendants.contains(asset.getLocationId()))
                .filter(asset -> etatFilter == null || containsIgnoreCase(asset.getEtat(), etatFilter))
                .filter(asset -> searchFilter == null ||
                        containsIgnoreCase(asset.getCodeFull(), searchFilter) ||
                        containsIgnoreCase(asset.getLibelle(), searchFilter) ||
                        containsIgnoreCase(asset.getBarcodeValue(), searchFilter))
                .map(asset -> enrichListResponse(immobilisationMapper.toListResponse(asset), asset, byId))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public LocationDashboardResponse getDashboard() {
        List<AssetLocation> allLocations = assetLocationRepository.findAllActive();
        List<Immobilisation> assets = immobilisationRepository.findAllByDeletedAtIsNull();
        Map<Long, AssetLocation> byId = allLocations.stream().collect(Collectors.toMap(AssetLocation::getId, Function.identity()));

        List<LocationBreakdownItemResponse> bySite = allLocations.stream()
                .filter(location -> "SITE".equals(location.getLocationType()))
                .map(location -> toBreakdown(location, allLocations, assets))
                .collect(Collectors.toList());

        List<LocationBreakdownItemResponse> byBuilding = allLocations.stream()
                .filter(location -> "BUILDING".equals(location.getLocationType()))
                .map(location -> toBreakdown(location, allLocations, assets))
                .collect(Collectors.toList());

        List<LocationBreakdownItemResponse> byFloor = allLocations.stream()
                .filter(location -> "FLOOR".equals(location.getLocationType()))
                .map(location -> toBreakdown(location, allLocations, assets))
                .collect(Collectors.toList());

        List<LocationBreakdownItemResponse> byRoom = allLocations.stream()
                .filter(location -> "ROOM".equals(location.getLocationType()))
                .map(location -> toBreakdown(location, allLocations, assets))
                .collect(Collectors.toList());

        return LocationDashboardResponse.builder()
                .totalSites(countByType(allLocations, "SITE"))
                .totalBuildings(countByType(allLocations, "BUILDING"))
                .totalFloors(countByType(allLocations, "FLOOR"))
                .totalRooms(countByType(allLocations, "ROOM"))
                .assignedAssets((long) assets.stream().filter(asset -> asset.getLocationId() != null).count())
                .totalValue(sumValues(assets))
                .bySite(bySite)
                .byBuilding(byBuilding)
                .byFloor(byFloor)
                .byRoom(byRoom)
                .stateDistribution(buildStateDistribution(assets))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AssetLocation getRequiredRoom(Long id) {
        AssetLocation location = assetLocationRepository.findActiveById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Localisation introuvable: " + id));
        if (!"ROOM".equals(location.getLocationType())) {
            throw new BusinessException("Veuillez sélectionner un local valide");
        }
        return location;
    }

    private List<AssetLocationResponse> buildTreeResponses(List<AssetLocation> allLocations, List<Immobilisation> assets) {
        Map<Long, AssetLocation> byId = allLocations.stream().collect(Collectors.toMap(AssetLocation::getId, Function.identity()));
        Map<Long, List<AssetLocation>> childrenByParent = allLocations.stream()
                .filter(location -> location.getParentId() != null)
                .collect(Collectors.groupingBy(AssetLocation::getParentId));

        List<AssetLocation> roots = allLocations.stream()
                .filter(location -> location.getParentId() == null)
                .sorted(Comparator.comparing(AssetLocation::getSortOrder).thenComparing(AssetLocation::getLabel))
                .toList();

        return roots.stream()
                .map(root -> buildTreeNode(root, allLocations, assets, byId, childrenByParent))
                .collect(Collectors.toList());
    }

    private AssetLocationResponse buildTreeNode(
            AssetLocation location,
            List<AssetLocation> allLocations,
            List<Immobilisation> assets,
            Map<Long, AssetLocation> byId,
            Map<Long, List<AssetLocation>> childrenByParent
    ) {
        AssetLocationResponse response = toResponse(location, allLocations, assets, byId);
        List<AssetLocationResponse> children = childrenByParent.getOrDefault(location.getId(), List.of()).stream()
                .sorted(Comparator.comparing(AssetLocation::getSortOrder).thenComparing(AssetLocation::getLabel))
                .map(child -> buildTreeNode(child, allLocations, assets, byId, childrenByParent))
                .collect(Collectors.toList());
        response.setChildren(children);
        return response;
    }

    private AssetLocationResponse toResponse(
            AssetLocation location,
            List<AssetLocation> allLocations,
            List<Immobilisation> assets,
            Map<Long, AssetLocation> byId
    ) {
        Set<Long> descendants = collectDescendantIds(location.getId(), allLocations);
        List<Immobilisation> scopedAssets = assets.stream()
                .filter(asset -> asset.getLocationId() != null && descendants.contains(asset.getLocationId()))
                .collect(Collectors.toList());

        List<AssetLocation> directChildren = allLocations.stream()
                .filter(item -> Objects.equals(item.getParentId(), location.getId()))
                .sorted(Comparator.comparing(AssetLocation::getSortOrder).thenComparing(AssetLocation::getLabel))
                .toList();

        return AssetLocationResponse.builder()
                .id(location.getId())
                .code(location.getCode())
                .label(location.getLabel())
                .locationType(location.getLocationType())
                .parentId(location.getParentId())
                .parentLabel(location.getParent() != null ? location.getParent().getLabel() : null)
                .geoCode(location.getGeoCode())
                .geoLabel(location.getGeoRef() != null ? location.getGeoRef().getLibelle() : null)
                .path(buildPath(location, byId))
                .depth(DEPTHS.getOrDefault(location.getLocationType(), 0))
                .sortOrder(location.getSortOrder())
                .childrenCount(directChildren.size())
                .assetsCount((long) scopedAssets.size())
                .degradedCount(scopedAssets.stream().filter(this::isDegraded).count())
                .totalValue(sumValues(scopedAssets))
                .directChildren(directChildren.stream().map(child -> toBreakdown(child, allLocations, assets)).collect(Collectors.toList()))
                .breakdownByBuilding(buildTypedBreakdown(location, "BUILDING", allLocations, assets))
                .breakdownByFloor(buildTypedBreakdown(location, "FLOOR", allLocations, assets))
                .breakdownByRoom(buildTypedBreakdown(location, "ROOM", allLocations, assets))
                .stateDistribution(buildStateDistribution(scopedAssets))
                .build();
    }

    private List<LocationBreakdownItemResponse> buildTypedBreakdown(
            AssetLocation scope,
            String locationType,
            List<AssetLocation> allLocations,
            List<Immobilisation> assets
    ) {
        Set<Long> descendants = collectDescendantIds(scope.getId(), allLocations);
        return allLocations.stream()
                .filter(location -> descendants.contains(location.getId()))
                .filter(location -> locationType.equals(location.getLocationType()))
                .sorted(Comparator.comparing(AssetLocation::getSortOrder).thenComparing(AssetLocation::getLabel))
                .map(location -> toBreakdown(location, allLocations, assets))
                .collect(Collectors.toList());
    }

    private LocationBreakdownItemResponse toBreakdown(AssetLocation location, List<AssetLocation> allLocations, List<Immobilisation> assets) {
        Set<Long> descendants = collectDescendantIds(location.getId(), allLocations);
        List<Immobilisation> scopedAssets = assets.stream()
                .filter(asset -> asset.getLocationId() != null && descendants.contains(asset.getLocationId()))
                .collect(Collectors.toList());

        return LocationBreakdownItemResponse.builder()
                .id(location.getId())
                .code(location.getCode())
                .label(location.getLabel())
                .locationType(location.getLocationType())
                .assetsCount((long) scopedAssets.size())
                .degradedCount(scopedAssets.stream().filter(this::isDegraded).count())
                .totalValue(sumValues(scopedAssets))
                .build();
    }

    private List<LocationStateItemResponse> buildStateDistribution(List<Immobilisation> assets) {
        Map<String, List<Immobilisation>> byState = assets.stream()
                .collect(Collectors.groupingBy(asset -> normalizeState(asset.getEtat())));

        return byState.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> LocationStateItemResponse.builder()
                        .etat(entry.getKey())
                        .count((long) entry.getValue().size())
                        .totalValue(sumValues(entry.getValue()))
                        .build())
                .collect(Collectors.toList());
    }

    private ImmobilisationListResponse enrichListResponse(
            ImmobilisationListResponse response,
            Immobilisation asset,
            Map<Long, AssetLocation> byId
    ) {
        AssetLocation location = asset.getLocationId() != null ? byId.get(asset.getLocationId()) : null;
        if (location != null) {
            response.setLocationId(location.getId());
            response.setLocationCode(location.getCode());
            response.setLocationLabel(location.getLabel());
            response.setLocationPath(buildPath(location, byId));
        }
        return response;
    }

    private Set<Long> collectDescendantIds(Long rootId, List<AssetLocation> allLocations) {
        Map<Long, List<AssetLocation>> childrenByParent = allLocations.stream()
                .filter(location -> location.getParentId() != null)
                .collect(Collectors.groupingBy(AssetLocation::getParentId));
        Set<Long> ids = new LinkedHashSet<>();
        Deque<Long> stack = new ArrayDeque<>();
        stack.push(rootId);
        while (!stack.isEmpty()) {
            Long current = stack.pop();
            if (!ids.add(current)) {
                continue;
            }
            for (AssetLocation child : childrenByParent.getOrDefault(current, List.of())) {
                stack.push(child.getId());
            }
        }
        return ids;
    }

    private String buildPath(AssetLocation location, Map<Long, AssetLocation> byId) {
        List<String> labels = new ArrayList<>();
        AssetLocation current = location;
        Set<Long> guard = new HashSet<>();
        while (current != null && current.getId() != null && guard.add(current.getId())) {
            labels.add(current.getLabel());
            current = current.getParentId() != null ? byId.get(current.getParentId()) : null;
        }
        Collections.reverse(labels);
        return String.join(" / ", labels);
    }

    private AssetLocation validateParent(String locationType, Long parentId, Long currentId) {
        if ("SITE".equals(locationType)) {
            if (parentId != null) {
                throw new BusinessException("Un site ne peut pas avoir de parent");
            }
            return null;
        }
        if (parentId == null) {
            throw new BusinessException("Le parent est requis pour ce niveau de localisation");
        }

        AssetLocation parent = assetLocationRepository.findActiveById(parentId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent introuvable: " + parentId));

        String expectedParentType = PARENT_TYPES.get(locationType);
        if (!Objects.equals(expectedParentType, parent.getLocationType())) {
            throw new BusinessException("Le parent doit être de type " + expectedParentType);
        }
        if (currentId != null && Objects.equals(currentId, parentId)) {
            throw new BusinessException("Une localisation ne peut pas être son propre parent");
        }
        if (currentId != null) {
            ensureNoCycle(currentId, parent);
        }
        return parent;
    }

    private void ensureNoCycle(Long currentId, AssetLocation parent) {
        AssetLocation cursor = parent;
        while (cursor != null) {
            if (Objects.equals(cursor.getId(), currentId)) {
                throw new BusinessException("La hiérarchie de localisation contient une boucle");
            }
            cursor = cursor.getParentId() != null
                    ? assetLocationRepository.findActiveById(cursor.getParentId()).orElse(null)
                    : null;
        }
    }

    private String resolveGeoCode(String locationType, String requestedGeoCode, AssetLocation parent) {
        if ("SITE".equals(locationType)) {
            String geoCode = normalizeRequired(requestedGeoCode, "Le code géographique du site est requis");
            geoRefRepository.findByGeoCode(geoCode)
                    .orElseThrow(() -> new ResourceNotFoundException("Référentiel géographique non trouvé: " + geoCode));
            return geoCode;
        }
        if (parent == null) {
            throw new BusinessException("Parent requis pour déterminer le code géographique");
        }
        return parent.getGeoCode();
    }

    private Long countByType(List<AssetLocation> allLocations, String type) {
        return (long) allLocations.stream().filter(location -> type.equals(location.getLocationType())).count();
    }

    private BigDecimal sumValues(List<Immobilisation> assets) {
        return assets.stream()
                .map(Immobilisation::getValeur)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private boolean containsIgnoreCase(String value, String query) {
        return value != null && value.toUpperCase().contains(query);
    }

    private boolean isDegraded(Immobilisation asset) {
        String state = normalizeState(asset.getEtat());
        return state.contains("DEGRADE") || state.contains("REPAR") || state.contains("HORS");
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().toUpperCase();
    }

    private String normalizeRequired(String value, String message) {
        String normalized = normalize(value);
        if (normalized == null) {
            throw new BusinessException(message);
        }
        return normalized;
    }

    private String normalizeType(String value) {
        return normalizeRequired(value, "Le type de localisation est requis");
    }

    private String normalizeLabel(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException("Le libellé est requis");
        }
        return value.trim();
    }

    private String normalizeState(String value) {
        return value == null || value.isBlank() ? "NON_RENSEIGNE" : value.trim().toUpperCase();
    }
}
