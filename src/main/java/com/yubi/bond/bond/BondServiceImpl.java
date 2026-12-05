package com.yubi.bond.bond;

import com.yubi.bond.common.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class BondServiceImpl implements BondService {

    private final BondRepository bondRepository;
    private final BondMapper bondMapper;

    public BondServiceImpl(BondRepository bondRepository, BondMapper bondMapper) {
        this.bondRepository = bondRepository;
        this.bondMapper = bondMapper;
    }

    @Override
    @Transactional
    public BondResponse createBond(CreateBondRequest request) {
        BondSpecification spec = bondMapper.toSpecification(request);
        BondValidator.validateForDefinition(spec);
        BondEntity saved = bondRepository.save(bondMapper.toEntity(request));
        return bondMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BondResponse> listBonds() {
        return bondRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(bondMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BondResponse getBond(UUID id) {
        return bondMapper.toResponse(findEntityOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public BondSpecification getBondSpecification(UUID id) {
        return bondMapper.toSpecification(findEntityOrThrow(id));
    }

    private BondEntity findEntityOrThrow(UUID id) {
        return bondRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bond not found with id: " + id));
    }
}
