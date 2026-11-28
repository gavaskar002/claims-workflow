package com.example.claims;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/claims")
class ClaimController {
    private final ClaimService service;

    ClaimController(ClaimService service) {
        this.service = service;
    }

    @PostMapping
    ResponseEntity<ClaimView> submit(Principal actor, @Valid @RequestBody SubmitClaim request) {
        ClaimView claim = service.submit(actor.getName(), request);
        return ResponseEntity.created(URI.create("/api/claims/" + claim.id())).body(claim);
    }

    @GetMapping("/mine")
    List<ClaimView> mine(Principal actor) {
        return service.mine(actor.getName());
    }

    @GetMapping("/queue")
    List<ClaimView> queue() {
        return service.queue();
    }

    @GetMapping("/assigned")
    List<ClaimView> assigned(Principal actor) {
        return service.assigned(actor.getName());
    }

    @GetMapping("/{id}")
    ClaimView detail(@PathVariable UUID id, Authentication actor) {
        boolean staff = actor.getAuthorities().stream()
                .anyMatch(role -> role.getAuthority().equals("ROLE_STAFF"));
        return service.detail(id, actor.getName(), staff);
    }

    @PostMapping("/{id}/pickup")
    ClaimView pickup(@PathVariable UUID id, Principal actor) {
        return service.pickUp(id, actor.getName());
    }

    @PostMapping("/{id}/request-info")
    ClaimView requestInfo(@PathVariable UUID id, Principal actor,
                          @Valid @RequestBody ClaimMessage request) {
        return service.requestInfo(id, actor.getName(), request.message());
    }

    @PostMapping("/{id}/respond")
    ClaimView respond(@PathVariable UUID id, Principal actor,
                      @Valid @RequestBody ClaimMessage request) {
        return service.respond(id, actor.getName(), request.message());
    }

    @PostMapping("/{id}/decision")
    ClaimView decide(@PathVariable UUID id, Principal actor,
                     @Valid @RequestBody ClaimDecision request) {
        return service.decide(id, actor.getName(), request);
    }
}
