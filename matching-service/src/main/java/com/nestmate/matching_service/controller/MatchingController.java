package com.nestmate.matching_service.controller;

import com.nestmate.matching_service.dto.ListingResponse;
import com.nestmate.matching_service.service.MatchingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.ResourceAccessException;

import java.util.List;

@RestController
@RequestMapping("/match")
public class MatchingController {

    @Autowired
    private MatchingService matchingService;

    @GetMapping("/{userId}")
    public List<ListingResponse> getMatchedListings(@PathVariable Long userId, @RequestHeader("Authorization") String authHeader){

//        String token = authHeader.substring(7);
        return matchingService.getMatchedListings(userId, authHeader);
    }

    // If user-service / listing-service reject the call (e.g. 401 expired token),
    // return that same status to the client instead of a generic 500.
    // This is what lets the frontend know it should refresh its token.
    @ExceptionHandler(HttpClientErrorException.class)
    public ResponseEntity<String> handleDownstreamError(HttpClientErrorException e) {
        return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
    }

    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<String> handleServiceDown(ResourceAccessException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body("A required service is unavailable. Please try again shortly.");
    }

}
