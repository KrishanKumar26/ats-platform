package com.ats.platform.user.controller;

import com.ats.platform.auth.dto.UserSummaryResponse;
import com.ats.platform.common.dto.ApiResponse;
import com.ats.platform.common.exception.ResourceNotFoundException;
import com.ats.platform.security.UserPrincipal;
import com.ats.platform.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;

    @GetMapping("/me")
    public ApiResponse<UserSummaryResponse> me(@AuthenticationPrincipal UserPrincipal principal) {
        var user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return ApiResponse.ok(UserSummaryResponse.from(user));
    }
}
