package com.familytree.account;

import com.familytree.auth.AuthService;
import com.familytree.auth.CurrentUser;
import com.familytree.auth.UserDto;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/me")
public class AccountController {

    private final AccountService accounts;
    private final AuthService auth;

    public AccountController(AccountService accounts, AuthService auth) {
        this.accounts = accounts;
        this.auth = auth;
    }

    @GetMapping
    public UserDto me() {
        return UserDto.from(accounts.get(CurrentUser.id()));
    }

    @PutMapping
    public UserDto update(@Valid @RequestBody ProfileRequest req) {
        return accounts.updateProfile(CurrentUser.id(), req);
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void password(@Valid @RequestBody PasswordRequest req) {
        accounts.changePassword(CurrentUser.id(), req);
    }

    @GetMapping("/export")
    public ResponseEntity<Map<String, Object>> export() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"familytree-export.json\"")
                .contentType(MediaType.APPLICATION_JSON)
                .body(accounts.export(CurrentUser.id()));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete() {
        accounts.delete(CurrentUser.id());
    }

    @PostMapping("/logout-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutAll() {
        auth.logoutEverywhere(CurrentUser.id());
    }
}
