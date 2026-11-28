package com.example.claims;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.UUID;

import static org.springframework.http.HttpStatus.*;
import static com.example.claims.Claim.Status.*;

@Service
@Transactional(readOnly = true)
class ClaimService {
	private final ClaimRepository claims;
	private final ClaimDecisionEvents decisionEvents;

	ClaimService(ClaimRepository claims, ClaimDecisionEvents decisionEvents) {
	    this.claims = claims;
	    this.decisionEvents = decisionEvents;
	}

    @Transactional
    ClaimView submit(String claimant, SubmitClaim request) {
        Claim claim = new Claim();
        claim.claimant = claimant;
        claim.type = request.type();
        claim.incidentDate = request.incidentDate();
        claim.description = request.description();
        return ClaimView.from(claims.save(claim));
    }

    List<ClaimView> mine(String claimant) {
        return claims.findByClaimant(claimant).stream().map(ClaimView::from).toList();
    }

    List<ClaimView> queue() {
        return claims.findByStatus(SUBMITTED).stream().map(ClaimView::from).toList();
    }

    List<ClaimView> assigned(String officer) {
        return claims.findByOfficer(officer).stream().map(ClaimView::from).toList();
    }

    ClaimView detail(UUID id, String username, boolean staff) {
        Claim claim = load(id);
        boolean allowed = staff ? claim.status == SUBMITTED || username.equals(claim.officer)
                                : username.equals(claim.claimant);
        if (!allowed) {
            throw new ResponseStatusException(NOT_FOUND, "Claim not found");
        }
        return ClaimView.from(claim);
    }

    @Transactional
    ClaimView pickUp(UUID id, String officer) {
        Claim claim = load(id);
        requireStatus(claim, SUBMITTED);
        claim.officer = officer;
        claim.status = IN_REVIEW;
        return ClaimView.from(claim);
    }

    @Transactional
    ClaimView requestInfo(UUID id, String officer, String message) {
        Claim claim = assignedClaim(id, officer);
        requireStatus(claim, IN_REVIEW);
        if (claim.informationRequest != null) {
            throw new ResponseStatusException(CONFLICT, "This demo supports one information request per claim");
        }
        claim.informationRequest = message;
        claim.status = NEEDS_INFO;
        return ClaimView.from(claim);
    }

    @Transactional
    ClaimView respond(UUID id, String claimant, String message) {
        Claim claim = load(id);
        if (!claimant.equals(claim.claimant)) {
            throw new ResponseStatusException(NOT_FOUND, "Claim not found");
        }
        requireStatus(claim, NEEDS_INFO);
        claim.informationResponse = message;
        claim.status = IN_REVIEW;
        return ClaimView.from(claim);
    }

//    @Transactional
//    ClaimView decide(UUID id, String officer, ClaimDecision decision) {
//        
//    	Claim claim = assignedClaim(id, officer);
//    	
//        requireStatus(claim, IN_REVIEW);
//        
//        claim.status = decision.outcome() == Decision.APPROVED ? APPROVED : REJECTED;
//        claim.decisionReason = decision.reason();
//        return ClaimView.from(claim);
//    }
    @Transactional
    ClaimView decide(UUID id, String officer, ClaimDecision decision) {

        Claim claim = assignedClaim(id, officer);

        requireStatus(claim, IN_REVIEW);

        claim.status = decision.outcome() == Decision.APPROVED
                ? APPROVED
                : REJECTED;

        claim.decisionReason = decision.reason();

        decisionEvents.enqueue(claim.id, claim.status.name());

        return ClaimView.from(claim);
    }
    private Claim assignedClaim(UUID id, String officer) {
        Claim claim = load(id);
        if (!officer.equals(claim.officer)) {
            throw new ResponseStatusException(NOT_FOUND, "Claim not found");
        }
        return claim;
    }

    private Claim load(UUID id) {
        return claims.findById(id).orElseThrow(() ->
                new ResponseStatusException(NOT_FOUND, "Claim not found"));
    }

    private void requireStatus(Claim claim, Claim.Status expected) {
        if (claim.status != expected) {
            throw new ResponseStatusException(CONFLICT, "Expected status " + expected);
        }
    }
}
