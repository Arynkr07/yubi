package com.yubi.bond.bond;

import java.util.List;
import java.util.UUID;

public interface BondService {

    BondResponse createBond(CreateBondRequest request);

    List<BondResponse> listBonds();

    BondResponse getBond(UUID id);

    BondSpecification getBondSpecification(UUID id);
}
