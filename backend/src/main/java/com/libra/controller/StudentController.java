package com.libra.controller;

import com.libra.dto.CreateStudentRequest;
import com.libra.dto.PageResponse;
import com.libra.dto.UpdatePreferencesRequest;
import com.libra.dto.UpdateStudentRequest;
import com.libra.dto.UserSummary;
import com.libra.security.LibraUserPrincipal;
import com.libra.service.MemberService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Librarian-only REST endpoints for listing, creating, and updating student accounts.
 */
@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final MemberService memberService;

    public StudentController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<UserSummary>> listStudents(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(memberService.listStudents(q, page, size));
    }

    @PostMapping
    public ResponseEntity<UserSummary> createStudent(@Valid @RequestBody CreateStudentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(memberService.createStudent(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UserSummary> updateStudent(
            @PathVariable String id,
            @Valid @RequestBody UpdateStudentRequest request) {
        return ResponseEntity.ok(memberService.updateStudentProfile(id, request));
    }

    @PatchMapping("/me/preferences")
    public ResponseEntity<UserSummary> updateOwnPreferences(
            @Valid @RequestBody UpdatePreferencesRequest request,
            @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.ok(memberService.updateSelfPreferences(principal.getId(), request));
    }
}
