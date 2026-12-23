package com.nestmate.user_service.controller;

import com.nestmate.user_service.dto.*;
import com.nestmate.user_service.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private UserService userService;

    @PostMapping("/register")
    public ResponseEntity<String> register(@RequestBody RegisterRequest request){
        String role = request.getRole();
        if (!"SEEKER".equals(role) && !"LANDLORD".equals(role)) {
            return ResponseEntity.badRequest().body("Role must be SEEKER or LANDLORD");
        }
        return ResponseEntity.ok(userService.register(request));
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request){
        return userService.login(request);
    }

    @PostMapping("/refresh")
    public RefreshResponse refreshRequest(@RequestBody RefreshRequest request){
        return userService.refresh(request);
    }
}
