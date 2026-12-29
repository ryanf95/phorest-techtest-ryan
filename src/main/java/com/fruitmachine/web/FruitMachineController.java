package com.fruitmachine.web;

import com.fruitmachine.domain.SpinOutcome;
import com.fruitmachine.service.FruitMachineService;
import com.fruitmachine.service.MachineSnapshot;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/machines")
@Tag(name = "Fruit Machines", description = "Configure, inspect, and play virtual fruit machines")
public class FruitMachineController {

    private final FruitMachineService service;

    public FruitMachineController(FruitMachineService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List all configured fruit machines")
    public List<MachineStateResponse> listMachines() {
        return service.listMachines().stream()
                .map(MachineStateResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Read the current state and configuration of a fruit machine")
    @ApiResponse(responseCode = "200", description = "Machine state returned")
    @ApiResponse(responseCode = "404", description = "Machine not found")
    public MachineStateResponse getState(
            @Parameter(description = "Machine identifier (e.g. 'default')", example = "default")
            @PathVariable String id
    ) {
        return MachineStateResponse.from(service.getState(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Create or reconfigure a fruit machine (resets float and free plays)")
    @ApiResponse(responseCode = "200", description = "Machine configured")
    @ApiResponse(responseCode = "400", description = "Invalid configuration parameters")
    public MachineStateResponse configure(
            @Parameter(description = "Machine identifier (1-64 alphanumeric, '-' or '_')", example = "default")
            @PathVariable String id,
            @Valid @RequestBody ConfigureMachineRequest request
    ) {
        MachineSnapshot snapshot = service.configure(
                id,
                request.toDomainConfig(),
                request.startingFloatPence()
        );
        return MachineStateResponse.from(snapshot);
    }

    @PostMapping("/{id}/play")
    @Operation(summary = "Play a single spin on the fruit machine")
    @ApiResponse(responseCode = "200", description = "Spin completed and machine state updated")
    @ApiResponse(responseCode = "404", description = "Machine not found")
    public PlayResponse play(
            @Parameter(description = "Machine identifier (e.g. 'default')", example = "default")
            @PathVariable String id,
            @Parameter(description = "Override whether to return the full slots array (auto-omitted above 1000 slots)")
            @RequestParam(required = false) Boolean includeSlots
    ) {
        SpinOutcome outcome = service.play(id);
        return PlayResponse.from(id, outcome, includeSlots);
    }
}
