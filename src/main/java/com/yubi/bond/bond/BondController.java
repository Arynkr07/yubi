package com.yubi.bond.bond;

import com.yubi.bond.cashflow.CashFlowScheduleResponse;
import com.yubi.bond.cashflow.CashFlowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/bonds")
@Tag(name = "Bonds", description = "Bond master CRUD and cash-flow schedule endpoints")
public class BondController {

    private final BondService bondService;
    private final CashFlowService cashFlowService;

    public BondController(BondService bondService, CashFlowService cashFlowService) {
        this.bondService = bondService;
        this.cashFlowService = cashFlowService;
    }

    @PostMapping
    @Operation(summary = "Create a new bond instrument")
    public ResponseEntity<BondResponse> createBond(@Valid @RequestBody CreateBondRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bondService.createBond(request));
    }

    @GetMapping
    @Operation(summary = "List all registered bonds")
    public ResponseEntity<List<BondResponse>> listBonds() {
        return ResponseEntity.ok(bondService.listBonds());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a bond by ID")
    public ResponseEntity<BondResponse> getBond(@PathVariable UUID id) {
        return ResponseEntity.ok(bondService.getBond(id));
    }

    @GetMapping("/{id}/cashflows")
    @Operation(summary = "Generate full cash-flow schedule for a bond")
    public ResponseEntity<CashFlowScheduleResponse> getCashFlows(@PathVariable UUID id) {
        BondSpecification spec = bondService.getBondSpecification(id);
        return ResponseEntity.ok(cashFlowService.generateSchedule(spec));
    }
}
