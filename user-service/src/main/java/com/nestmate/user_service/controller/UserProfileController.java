package com.nestmate.user_service.controller;

import com.nestmate.user_service.dto.UserProfileRequest;
import com.nestmate.user_service.dto.UserProfileResponse;
import com.nestmate.user_service.service.UserProfileService;
import com.nestmate.user_service.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/profile")
public class UserProfileController {

    @Autowired
    private UserProfileService userProfileService;

    @GetMapping("/{userId}")
    public ResponseEntity<UserProfileResponse> getProfile(@PathVariable Long userId,
                                                          @RequestAttribute("userId") Long tokenUserId){
        // You may only read your own profile
        if (!userId.equals(tokenUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(userProfileService.getProfile(userId));
    }

    @PostMapping
    public UserProfileResponse saveProfile(@RequestBody UserProfileRequest userProfileRequest,
                                           @RequestAttribute("userId") Long tokenUserId){
        // Ignore whatever userId the client sent; the owner is whoever the token says
        userProfileRequest.setUserId(tokenUserId);
        return userProfileService.saveProfile(userProfileRequest);
    }
}
